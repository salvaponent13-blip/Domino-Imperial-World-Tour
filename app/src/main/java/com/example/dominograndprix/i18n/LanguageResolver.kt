package com.example.dominograndprix.i18n

import java.util.Locale

/**
 * Decide el idioma con el que arranca la app.
 *
 * Regla: manda siempre la eleccion explicita del jugador. Si nunca ha elegido (primer arranque,
 * o instalo y abrio de golpe), se respeta el idioma del dispositivo cuando esta entre los seis
 * soportados; si no lo esta, ingles, que es el denominador comun para el resto del mundo.
 *
 * Vive fuera de [DominoStrings] a proposito: es logica pura, sin Android ni Compose, y asi se
 * puede probar con tests unitarios de JVM.
 */
object LanguageResolver {

    fun resolveInitialLanguage(savedCode: String?, deviceLanguage: String?): AppLanguage {
        if (!savedCode.isNullOrBlank()) return AppLanguage.fromCode(savedCode)
        val device = deviceLanguage?.lowercase(Locale.ROOT)?.take(2)
        return AppLanguage.entries.firstOrNull { it.code == device } ?: AppLanguage.EN
    }
}
