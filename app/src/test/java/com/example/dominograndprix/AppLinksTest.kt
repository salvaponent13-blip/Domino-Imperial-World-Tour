package com.example.dominograndprix

import com.example.dominograndprix.data.AppLinks
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Blinda el enlace de privacidad: Google Play lo exige y AdMob lo espera accesible, asi que no
 * puede quedarse vacio ni apuntar por error a la URL del editor de Google Sites (que solo abre
 * para el desarrollador y muestra el formulario en blanco).
 */
class AppLinksTest {

    @Test
    fun privacyPolicyIsConfiguredAndPublic() {
        val url = AppLinks.PRIVACY_POLICY_URL

        assertTrue("La politica de privacidad debe estar configurada", AppLinks.hasPrivacyPolicy)
        assertTrue("Debe usar HTTPS", url.startsWith("https://"))
        assertTrue(
            "Debe ser la version publicada de Google Sites (/view/), no el editor",
            url.startsWith("https://sites.google.com/view/")
        )
    }

    @Test
    fun privacyPolicyIsNotTheEditorDraftUrl() {
        val url = AppLinks.PRIVACY_POLICY_URL

        assertFalse("La URL del editor lleva /edit y no sirve en la app", url.contains("/edit"))
        assertFalse("La URL del borrador lleva /d/ y exige sesion de Google", url.contains("/d/"))
        assertFalse("No debe acabar en barra ni tener espacios", url.contains(" ") || url.endsWith("/"))
    }
}
