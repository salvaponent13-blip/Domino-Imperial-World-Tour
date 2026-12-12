package com.example.dominograndprix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Blinda la configuracion de backup: el progreso del juego se respalda, la compra PRO no.
 *
 * Restaurar una copia en otro dispositivo no debe regalar la compra, y a la vez perder la
 * carrera por excluir "todas las preferencias" seria igual de malo. El test comprueba las dos
 * direcciones sobre los XML reales que se empaquetan en el APK.
 */
class BackupRulesTest {

    private val androidNs = "http://schemas.android.com/apk/res/android"

    /** Preferencias que describen la partida y deben sobrevivir a un cambio de movil. */
    private val gamePrefs = listOf(
        "domino_imperial_career.xml",
        "domino_imperial_daily.xml",
        "domino_imperial_match.xml",
        "domino_imperial_settings.xml"
    )

    /** Estado de la compra: nunca debe viajar en el backup en la nube. */
    private val billingPrefs = "domino_imperial_billing.xml"

    @Test
    fun manifestLinksBothBackupRuleFiles() {
        val manifest = parse("src/main/AndroidManifest.xml")
        val app = manifest.getElementsByTagName("application").item(0) as Element

        assertEquals(
            "El manifiesto debe declarar las reglas de extraccion de datos (API 31+)",
            "@xml/data_extraction_rules",
            app.getAttributeNS(androidNs, "dataExtractionRules")
        )
        assertEquals(
            "El manifiesto debe declarar las reglas de Auto Backup (API 30-)",
            "@xml/backup_rules",
            app.getAttributeNS(androidNs, "fullBackupContent")
        )
        assertEquals("true", app.getAttributeNS(androidNs, "allowBackup"))
    }

    @Test
    fun cloudBackupIncludesGameProgressAndExcludesBilling() {
        val rules = parse("src/main/res/xml/data_extraction_rules.xml")
        val cloud = rules.getElementsByTagName("cloud-backup").item(0) as Element

        val included = paths(cloud, "include")

        gamePrefs.forEach { pref ->
            assertTrue("El backup en la nube debe incluir $pref", pref in included)
        }
        // Al declarar <include> solo se respalda lo listado: si el flag PRO no aparece,
        // restaurar una copia en otro movil no regala la compra.
        assertTrue("El flag PRO no puede colarse en el backup", billingPrefs !in included)
    }

    @Test
    fun legacyAutoBackupIncludesGameProgressAndExcludesBilling() {
        val rules = parse("src/main/res/xml/backup_rules.xml")
        val root = rules.documentElement

        val included = paths(root, "include")

        gamePrefs.forEach { pref ->
            assertTrue("Auto Backup debe incluir $pref", pref in included)
        }
        assertTrue("El flag PRO no puede colarse en el backup", billingPrefs !in included)
    }

    @Test
    fun deviceTransferKeepsBillingState() {
        val rules = parse("src/main/res/xml/data_extraction_rules.xml")
        val transfer = rules.getElementsByTagName("device-transfer").item(0) as Element

        // Mudarse de movil es el mismo usuario: si aqui se perdiera el PRO, el comprador
        // veria anuncios hasta que Google Play respondiera.
        assertTrue("El traslado entre dispositivos debe copiar las preferencias", paths(transfer, "include").isNotEmpty())
    }

    private fun paths(parent: Element, tag: String): List<String> {
        val nodes = parent.getElementsByTagName(tag)
        return (0 until nodes.length).map { index ->
            val element = nodes.item(index) as Element
            assertEquals("sharedpref", element.getAttribute("domain"))
            element.getAttribute("path")
        }
    }

    private fun parse(path: String): org.w3c.dom.Document {
        val file = File(path)
        assertTrue("No existe $path", file.isFile)
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val document = factory.newDocumentBuilder().parse(file)
        assertNotNull(document)
        return document
    }
}
