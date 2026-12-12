package com.example.dominograndprix

import com.example.dominograndprix.i18n.AppLanguage
import com.example.dominograndprix.i18n.LanguageResolver
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * El idioma de arranque lo decide, por este orden: la eleccion guardada del jugador y, si no
 * hay ninguna, el idioma del dispositivo. Antes todo el mundo arrancaba en espanol.
 */
class LanguageResolverTest {

    @Test
    fun savedChoiceWinsOverDeviceLanguage() {
        assertEquals(AppLanguage.DE, LanguageResolver.resolveInitialLanguage("de", "en"))
        assertEquals(AppLanguage.EN, LanguageResolver.resolveInitialLanguage("en", "es"))
    }

    @Test
    fun unsupportedSavedCodeFallsBackToSpanish() {
        // Un guardado corrupto no puede dejar la app sin idioma: se usa el de por defecto.
        assertEquals(AppLanguage.ES, LanguageResolver.resolveInitialLanguage("zz", "fr"))
    }

    @Test
    fun firstLaunchUsesDeviceLanguage() {
        assertEquals(AppLanguage.EN, LanguageResolver.resolveInitialLanguage(null, "en"))
        assertEquals(AppLanguage.FR, LanguageResolver.resolveInitialLanguage(null, "fr"))
        assertEquals(AppLanguage.IT, LanguageResolver.resolveInitialLanguage(null, "it"))
        assertEquals(AppLanguage.PT, LanguageResolver.resolveInitialLanguage(null, "pt"))
        assertEquals(AppLanguage.DE, LanguageResolver.resolveInitialLanguage(null, "de"))
        assertEquals(AppLanguage.ES, LanguageResolver.resolveInitialLanguage(null, "es"))
    }

    @Test
    fun regionVariantsAndCaseAreNormalised() {
        assertEquals(AppLanguage.PT, LanguageResolver.resolveInitialLanguage(null, "pt-BR"))
        assertEquals(AppLanguage.ES, LanguageResolver.resolveInitialLanguage(null, "ES"))
        assertEquals(AppLanguage.FR, LanguageResolver.resolveInitialLanguage(null, "fr-CA"))
    }

    @Test
    fun unsupportedOrMissingDeviceLanguageFallsBackToEnglish() {
        assertEquals(AppLanguage.EN, LanguageResolver.resolveInitialLanguage(null, "ja"))
        assertEquals(AppLanguage.EN, LanguageResolver.resolveInitialLanguage(null, null))
        assertEquals(AppLanguage.EN, LanguageResolver.resolveInitialLanguage("", "ko"))
    }
}
