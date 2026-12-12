package com.example.dominograndprix

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.dominograndprix.ads.AdManager
import com.example.dominograndprix.ads.ConsentManager
import com.example.dominograndprix.billing.BillingManager
import com.example.dominograndprix.audio.DominoHaptics
import com.example.dominograndprix.audio.DominoSoundManager
import com.example.dominograndprix.i18n.DominoStrings
import com.example.dominograndprix.theme.DominoGrandPrixTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        DominoStrings.init(this)
        DominoSoundManager.init(this)
        DominoHaptics.init(this)
        // 1. Inicializar facturación primero para cargar el estado PRO local antes de pedir anuncios.
        BillingManager.init(this)
        // 2. Solo si el usuario no es PRO, consultar consentimiento RGPD (UMP) y arrancar AdMob.
        if (!BillingManager.isPro()) {
            ConsentManager.ensureConsent(this) {
                AdManager.initialize(this)
            }
        }

        // Edge-to-edge oficial (el anterior setDecorFitsSystemWindows esta deprecado). La app
        // sigue siendo inmersiva, pero ahora el modo lo declara la API correcta en Android 15+.
        enableEdgeToEdge()
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        setContent {
            DominoGrandPrixTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainNavigation()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        DominoSoundManager.resumeMusic()
        // Una compra PENDING aprobada fuera de la app (banco, Play) debe reflejarse al volver,
        // no en el siguiente arranque.
        BillingManager.onAppForeground()
    }

    override fun onPause() {
        super.onPause()
        DominoSoundManager.pauseMusic()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
