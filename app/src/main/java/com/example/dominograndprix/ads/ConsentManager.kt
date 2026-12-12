package com.example.dominograndprix.ads

import android.app.Activity
import android.util.Log
import com.example.dominograndprix.billing.BillingManager
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Consentimiento RGPD mediante Google UMP (User Messaging Platform).
 *
 * Google exige un CMP certificado para mostrar anuncios a usuarios del EEE y del
 * Reino Unido: sin él las impresiones pueden considerarse no conformes y la cuenta
 * de AdMob puede recibir una restricción. Aquí se actualiza el consentimiento y se
 * muestra el formulario solo cuando la normativa lo exige.
 *
 * Además del formulario inicial, la normativa obliga a poder **cambiar de opinión**:
 * cuando UMP marca [privacyOptionsRequired] la pantalla de ajustes ofrece
 * "Opciones de privacidad". Al cerrar ese formulario se vuelve a leer el estado y, si
 * el usuario ha retirado el consentimiento, se deja de pedir y de mostrar publicidad
 * (incluido el intersticial que ya estuviera precargado).
 *
 * No bloquea el arranque: si el formulario aún no está activo en AdMob, no hay red
 * o el usuario tarda en decidir, la app sigue funcionando sin errores y habilita
 * el SDK de anuncios una vez resuelta la consulta.
 */
object ConsentManager {
    private const val TAG = "ConsentManager"

    @Volatile
    private var requested = false

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    /**
     * True cuando UMP exige que la app ofrezca un acceso permanente a cambiar el
     * consentimiento ("Opciones de privacidad"). Fuera del EEE/Reino Unido suele ser false.
     */
    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    /** Pide/actualiza el consentimiento y ejecuta [onAdsReady] cuando se pueden solicitar anuncios. */
    fun ensureConsent(activity: Activity, onAdsReady: () -> Unit = {}) {
        if (BillingManager.isPro() || AdManager.adsDisabled) return

        val notified = AtomicBoolean(false)
        fun notifyReady() {
            _canRequestAds.value = true
            if (notified.compareAndSet(false, true)) {
                onAdsReady()
            }
        }

        if (requested) {
            if (_canRequestAds.value) notifyReady()
            return
        }
        requested = true

        updateConsent(activity, onAdsReady = ::notifyReady)
    }

    /**
     * Reabre el formulario de privacidad de UMP. Solo debe ofrecerse cuando
     * [privacyOptionsRequired] es true. [onFinished] se invoca siempre, haya o no
     * formulario que mostrar, para que la UI pueda refrescar su estado.
     */
    fun showPrivacyOptionsForm(activity: Activity, onFinished: () -> Unit = {}) {
        val info = try {
            UserMessagingPlatform.getConsentInformation(activity)
        } catch (e: Exception) {
            Log.w(TAG, "UMP no disponible al abrir opciones de privacidad: ${e.message}")
            onFinished()
            return
        }

        if (info.privacyOptionsRequirementStatus != ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) {
            // El formulario ya no es obligatorio (p. ej. el usuario cambió de región).
            _privacyOptionsRequired.value = false
            onFinished()
            return
        }

        try {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                if (formError != null) {
                    Log.w(TAG, "Formulario de privacidad no disponible: ${formError.message}")
                }
                // La decisión puede haber cambiado: hay que releer el estado y, si se
                // retiró el consentimiento, dejar de pedir anuncios de inmediato.
                requested = false
                refreshConsent(activity)
                onFinished()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error mostrando opciones de privacidad: ${e.message}")
            onFinished()
        }
    }

    /** Relee el estado del consentimiento sin volver a mostrar el formulario. */
    fun refreshConsent(activity: Activity) {
        requested = true
        updateConsent(activity, onAdsReady = {})
    }

    /**
     * Consulta UMP, muestra el formulario si toca y sincroniza [canRequestAds] y
     * [privacyOptionsRequired]. Cualquier fallo de red o de configuración se registra
     * y se resuelve con el último estado conocido, nunca lanzando al arranque.
     */
    private fun updateConsent(activity: Activity, onAdsReady: () -> Unit) {
        var consentInfo: ConsentInformation? = null
        try {
            val params = ConsentRequestParameters.Builder().build()
            val info: ConsentInformation = UserMessagingPlatform.getConsentInformation(activity)
            consentInfo = info

            // Si ya existe consentimiento válido de una sesión previa, permitimos cargar sin esperar a la red.
            if (info.canRequestAds()) {
                _canRequestAds.value = true
                onAdsReady()
            }
            syncOptionsRequirement(info)

            info.requestConsentInfoUpdate(
                activity,
                params,
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                        if (formError != null) {
                            Log.w(TAG, "Formulario de consentimiento no disponible aún: ${formError.message}")
                        }
                        applyConsentState(info, onAdsReady)
                    }
                },
                { requestError ->
                    Log.w(TAG, "No se pudo actualizar el consentimiento (${requestError.MessageSafe}).")
                    applyConsentState(info, onAdsReady)
                },
            )
        } catch (e: Exception) {
            // Nunca debe tumbar el arranque de la app.
            Log.w(TAG, "Error inicializando UMP: ${e.message}")
            if (consentInfo?.canRequestAds() == true) {
                _canRequestAds.value = true
                onAdsReady()
            } else {
                Log.i(TAG, "Excepción UMP sin consentimiento previo (canRequestAds=false): no se inicializa AdMob.")
            }
        }
    }

    /**
     * Deja [canRequestAds] y [privacyOptionsRequired] en el estado real que reporta UMP.
     * Si el consentimiento se ha retirado, además descarta el anuncio ya precargado para
     * que no llegue a mostrarse.
     */
    private fun applyConsentState(info: ConsentInformation, onAdsReady: () -> Unit) {
        syncOptionsRequirement(info)
        if (info.canRequestAds()) {
            _canRequestAds.value = true
            onAdsReady()
        } else {
            val hadAds = _canRequestAds.value
            _canRequestAds.value = false
            if (hadAds) {
                AdManager.clear()
                Log.i(TAG, "Consentimiento retirado: se descarta el anuncio precargado.")
            } else {
                Log.i(TAG, "Sin consentimiento válido (canRequestAds=false): no se inicializa AdMob.")
            }
        }
    }

    private fun syncOptionsRequirement(info: ConsentInformation) {
        _privacyOptionsRequired.value =
            info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    private val com.google.android.ump.FormError.MessageSafe: String
        get() = "${errorCode}: ${message}"
}
