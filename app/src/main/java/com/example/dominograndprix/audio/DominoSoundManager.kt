package com.example.dominograndprix.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.dominograndprix.R
import com.example.dominograndprix.data.SettingsStore

/**
 * Gestor global de audio y musica regional de Domino Imperial: World Tour.
 *
 * - Musica de fondo: pistas OGG reproducidas en bucle con MediaPlayer (las sintetiza
 *   `tools/make_music.py` desde cero; ver AUDIO_LICENSES.md).
 * - Efectos: fichas fisicas de acrilico (golpe, doble, robo, toque y toque de paso) con SoundPool.
 * - Musica y efectos se silencian por separado: hay quien quiere las fichas pero no el piano,
 *   y antes el unico interruptor apagaba las dos cosas.
 * - Se pide AudioFocus al sistema: si el jugador esta escuchando musica o podcast, o entra una
 *   llamada, la banda sonora se aparta sola y vuelve cuando el otro audio termina. Sin esto la
 *   app se pisaba con Spotify y el comportamiento dependia del ciclo de vida de la Activity.
 */
object DominoSoundManager {

    /** Musica de fondo activada. */
    var musicEnabled by mutableStateOf(true)
        private set

    /** Efectos de sonido activados (fichas, robos, pasos). */
    var sfxEnabled by mutableStateOf(true)
        private set

    /** Compatibilidad con la UI anterior: "mudo" significaba sin musica. */
    val isMuted: Boolean get() = !musicEnabled

    var currentTrackTitle by mutableStateOf("Tema Imperial")
        private set

    private var appContext: Context? = null
    private var mediaPlayer: MediaPlayer? = null
    private var currentMusicResId: Int = 0

    private var soundPool: SoundPool? = null
    private var sfxClackId: Int = 0
    private var sfxClackStrongId: Int = 0
    private var sfxTapId: Int = 0
    private var sfxDrawId: Int = 0
    private var sfxKnockId: Int = 0

    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var focusHeld = false
    private var resumeOnFocusGain = false
    private var lastVolume = 0.65f

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Otro reproductor toma el control de forma permanente: no reanudar al volver.
                resumeOnFocusGain = false
                focusHeld = false
                pauseInternal()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // Llamada o asistente: guardar si estabamos sonando y reanudar despues.
                resumeOnFocusGain = isPlaying()
                pauseInternal()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                try {
                    mediaPlayer?.setVolume(0.2f, 0.2f)
                } catch (_: Exception) {
                }
            }

            AudioManager.AUDIOFOCUS_GAIN -> {
                try {
                    mediaPlayer?.setVolume(lastVolume, lastVolume)
                } catch (_: Exception) {
                }
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    if (musicEnabled && requestFocus()) startInternal()
                }
            }
        }
    }

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        // Los ajustes elegidos por el jugador se recuperan al arrancar. El "mudo" antiguo
        // (una sola clave para todo) se sigue leyendo como valor por defecto de ambas.
        musicEnabled = SettingsStore.isMusicEnabled(context)
        sfxEnabled = SettingsStore.isSfxEnabled(context)
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            soundPool = SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(attrs)
                .build().apply {
                    sfxClackId = load(appContext, R.raw.sfx_clack, 1)
                    sfxClackStrongId = load(appContext, R.raw.sfx_clack_strong, 1)
                    sfxTapId = load(appContext, R.raw.sfx_tap, 1)
                    sfxDrawId = load(appContext, R.raw.sfx_draw, 1)
                    sfxKnockId = load(appContext, R.raw.sfx_knock, 1)
                }
        } catch (_: Exception) {
        }
    }

    // --- Interruptores independientes ---

    fun toggleMusic() {
        updateMusicEnabled(!musicEnabled)
    }

    fun updateMusicEnabled(enabled: Boolean) {
        musicEnabled = enabled
        appContext?.let { SettingsStore.setMusicEnabled(it, enabled) }
        if (!enabled) {
            pauseInternal()
            abandonFocus()
        } else {
            resumeMusic()
        }
    }

    fun toggleSfx() {
        updateSfxEnabled(!sfxEnabled)
    }

    fun updateSfxEnabled(enabled: Boolean) {
        sfxEnabled = enabled
        appContext?.let { SettingsStore.setSfxEnabled(it, enabled) }
    }

    /** Silencia o restaura todo de golpe (se mantiene por compatibilidad). */
    fun toggleMute() {
        val target = !(musicEnabled && sfxEnabled)
        updateMusicEnabled(target)
        updateSfxEnabled(target)
    }

    // --- Musica ---

    fun playTitleMusic() {
        playMusicRes(R.raw.mus_title, "Backbay Lounge (Club Imperial)", loop = true)
    }

    /**
     * Musica tradicional y regional autentica de cada sede con instrumentos reales
     * de estudio y licencia libre / dominio publico (100% limpia para Google Play).
     */
    fun playVenueMusic(venueId: String?) {
        val (resId, title) = when (venueId) {
            "mexico" -> R.raw.mus_region_mexico to "La Llorona (Mariachi de Garibaldi)"
            "puerto_rico" -> R.raw.mus_region_sanjuan to "Celebración Boricua (San Juan)"
            "cuba" -> R.raw.mus_region_havana to "Ritmo del Malecón (Son Cubano)"
            "new_orleans" -> R.raw.mus_region_neworleans to "The Entertainer (Ragtime de Scott Joplin)"
            "tokyo" -> R.raw.mus_region_tokyo to "Festival de Asakusa (Koto & Shamisen)"
            "las_vegas" -> R.raw.mus_region_lasvegas to "Hot Swing Casino (Las Vegas)"
            "miami" -> R.raw.mus_region_miami to "Brisa de Ocean Drive (Miami)"
            else -> R.raw.mus_region_havana to "Ritmo del Malecón (Son Cubano)"
        }
        playMusicRes(resId, title, loop = true)
    }

    fun playVictoryJingle() {
        playMusicRes(R.raw.mus_win, "¡Victoria en la Mesa!", loop = false)
    }

    fun playDefeatJingle() {
        playMusicRes(R.raw.mus_lose, "Fin de Partida", loop = false)
    }

    private fun playMusicRes(resId: Int, trackTitle: String, loop: Boolean) {
        currentTrackTitle = trackTitle
        if (currentMusicResId == resId && mediaPlayer?.isPlaying == true) {
            return
        }
        currentMusicResId = resId
        val ctx = appContext ?: return

        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null

        if (!musicEnabled) return
        // Sin foco no se reproduce: el jugador esta escuchando otra cosa y la app no debe pisarla.
        if (!requestFocus()) return

        try {
            mediaPlayer = MediaPlayer.create(ctx, resId)?.apply {
                isLooping = loop
                setVolume(lastVolume, lastVolume)
                start()
            }
        } catch (_: Exception) {
        }
    }

    // --- Efectos ---

    fun playTileClack(isDouble: Boolean = false) {
        if (!sfxEnabled) return
        val pool = soundPool ?: return
        val id = if (isDouble) sfxClackStrongId else sfxClackId
        if (id != 0) {
            pool.play(id, 0.95f, 0.95f, 1, 0, if (isDouble) 0.96f else 1.0f)
        }
    }

    fun playTileTap() {
        if (!sfxEnabled) return
        val pool = soundPool ?: return
        if (sfxTapId != 0) {
            pool.play(sfxTapId, 0.7f, 0.7f, 1, 0, 1.0f)
        }
    }

    fun playDrawTile() {
        if (!sfxEnabled) return
        val pool = soundPool ?: return
        if (sfxDrawId != 0) {
            pool.play(sfxDrawId, 0.85f, 0.85f, 1, 0, 1.0f)
        }
    }

    fun playPassKnock() {
        if (!sfxEnabled) return
        val pool = soundPool ?: return
        if (sfxKnockId != 0) {
            pool.play(sfxKnockId, 0.9f, 0.9f, 1, 0, 1.0f)
        }
    }

    // --- Ciclo de vida ---

    fun pauseMusic() {
        pauseInternal()
        abandonFocus()
    }

    fun resumeMusic() {
        if (!musicEnabled) return
        if (mediaPlayer == null && currentMusicResId != 0) {
            playMusicRes(currentMusicResId, currentTrackTitle, loop = true)
            return
        }
        if (requestFocus()) startInternal()
    }

    private fun isPlaying(): Boolean = try {
        mediaPlayer?.isPlaying == true
    } catch (_: Exception) {
        false
    }

    private fun startInternal() {
        try {
            if (mediaPlayer != null && mediaPlayer?.isPlaying == false) {
                mediaPlayer?.setVolume(lastVolume, lastVolume)
                mediaPlayer?.start()
            }
        } catch (_: Exception) {
        }
    }

    private fun pauseInternal() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (_: Exception) {
        }
    }

    private fun requestFocus(): Boolean {
        if (focusHeld) return true
        val ctx = appContext ?: return false
        val manager = audioManager
            ?: (ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.also { audioManager = it }
            ?: return false
        val result = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(gameAudioAttributes())
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(focusListener)
                    .build()
                    .also { focusRequest = it }
                manager.requestAudioFocus(request)
            } else {
                @Suppress("DEPRECATION")
                manager.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        } catch (_: Exception) {
            AudioManager.AUDIOFOCUS_REQUEST_FAILED
        }
        focusHeld = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return focusHeld
    }

    private fun abandonFocus() {
        if (!focusHeld) return
        val manager = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { manager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                manager.abandonAudioFocus(focusListener)
            }
        } catch (_: Exception) {
        }
        focusHeld = false
    }

    private fun gameAudioAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
}
