package com.example.dominograndprix.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.dominograndprix.data.SettingsStore
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * Gestor del anuncio intersticial de AdMob para Dominó Grand Prix.
 *
 * Características de seguridad y experiencia:
 * - Precarga en segundo plano utilizando el [Context.getApplicationContext] para no fugar
 *   referencias a Activities destruidas.
 * - Cooldown mínimo entre intersticiales (60 segundos) **persistido**, para que reiniciar la
 *   app no sirva para saltárselo.
 * - [show] garantiza la ejecución de [onDismissed] bajo cualquier escenario (sin conexión,
 *   anuncios aún no activos en tienda, fallo de carga, consentimiento retirado o tras cerrar
 *   el anuncio), impidiendo bloqueos de pantalla.
 * - Nunca se muestra nada si UMP no ha dado consentimiento ([ConsentManager.canRequestAds]).
 * - Soporte para desactivación total ([adsDisabled]) con la compra integrada PRO.
 */
object AdManager {
    private const val TAG = "AdManager"
    private const val COOLDOWN_MS = 60_000L

    @Volatile
    var adsDisabled: Boolean = false

    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false
    private var isInitialized = false
    private var lastShownTime = 0L
    private var appContext: Context? = null

    /**
     * Inicializa el SDK de MobileAds y lanza la precarga del primer intersticial
     * cuando el callback de inicialización se completa.
     */
    fun initialize(context: Context) {
        if (adsDisabled) return
        val appCtx = context.applicationContext
        appContext = appCtx
        if (isInitialized) {
            preload(appCtx)
            return
        }
        try {
            MobileAds.initialize(appCtx) { status ->
                isInitialized = true
                Log.d(TAG, "MobileAds inicializado: $status")
                preload(appCtx)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error al inicializar MobileAds: ${e.message}")
        }
    }

    /**
     * Precarga un anuncio intersticial si no hay uno ya listo ni en curso de carga.
     * No hace nada sin consentimiento: pedir anuncios antes de que UMP lo autorice es
     * exactamente lo que AdMob penaliza.
     */
    fun preload(context: Context, adUnitId: String = AdConfig.interstitialUnitId) {
        if (adsDisabled) return
        if (!ConsentManager.canRequestAds.value) return
        appContext = context.applicationContext
        if (interstitialAd != null || isLoading) return
        isLoading = true

        val request = AdRequest.Builder().build()
        InterstitialAd.load(
            context.applicationContext,
            adUnitId,
            request,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    if (adsDisabled || !ConsentManager.canRequestAds.value) {
                        interstitialAd = null
                        isLoading = false
                        return
                    }
                    interstitialAd = ad
                    isLoading = false
                    Log.d(TAG, "Interstitial de AdMob cargado y listo.")
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                    isLoading = false
                    Log.w(TAG, "Fallo al cargar interstitial: ${error.message} (code ${error.code})")
                }
            }
        )
    }

    /** Hay un intersticial cargado y disponible para mostrarse. */
    val isReady: Boolean get() = interstitialAd != null

    /**
     * Muestra el intersticial si está listo y se cumple el tiempo de cooldown.
     * [onDismissed] se invoca siempre para permitir continuar el flujo del juego.
     */
    fun show(activity: Activity, force: Boolean = false, onDismissed: (() -> Unit)? = null) {
        if (adsDisabled || !ConsentManager.canRequestAds.value) {
            onDismissed?.invoke()
            return
        }

        val now = System.currentTimeMillis()
        val last = maxOf(lastShownTime, appContext?.let { SettingsStore.lastInterstitialAt(it) } ?: 0L)
        if (!force && (now - last < COOLDOWN_MS)) {
            Log.d(TAG, "Intersticial pospuesto por cooldown (${(now - last) / 1000}s transcurridos)")
            onDismissed?.invoke()
            return
        }

        val ad = interstitialAd
        if (ad == null) {
            preload(activity)
            onDismissed?.invoke()
            return
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                markShown()
                preload(activity)
                onDismissed?.invoke()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitialAd = null
                preload(activity)
                onDismissed?.invoke()
            }

            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "Intersticial mostrado en pantalla.")
            }
        }

        ad.show(activity)
    }

    private fun markShown() {
        lastShownTime = System.currentTimeMillis()
        appContext?.let { SettingsStore.setLastInterstitialAt(it, lastShownTime) }
    }

    /** Descarta el anuncio en memoria (compra PRO o consentimiento retirado). */
    fun clear() {
        interstitialAd = null
        isLoading = false
    }
}
