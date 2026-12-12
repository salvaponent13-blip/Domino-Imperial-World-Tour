package com.example.dominograndprix.data

/**
 * Enlaces externos que se abren desde los ajustes.
 *
 * La politica de privacidad es obligatoria en Google Play para cualquier app que muestre
 * anuncios, y AdMob la exige accesible desde la propia app. Se deja en una constante para no
 * repartir URLs por la UI: si esta vacia, el boton simplemente no se muestra (mejor un enlace
 * ausente que uno roto).
 */
object AppLinks {

    /**
     * URL publicada de la politica de privacidad (Google Sites del estudio).
     *
     * Tiene que ser la version publicada (`/view/...`), no la del editor (`/d/.../edit`):
     * el enlace del editor solo abre para el desarrollador y muestra el formulario vacio.
     */
    const val PRIVACY_POLICY_URL: String =
        "https://sites.google.com/view/domino-imperial-privacy/inicio"

    val hasPrivacyPolicy: Boolean
        get() = PRIVACY_POLICY_URL.isNotBlank()
}
