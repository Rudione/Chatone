package io.rudione.chatone

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import org.w3c.dom.Element

class PrivateDataBackupTest {
    @Test
    fun localDataIsExcludedFromCloudAndDeviceTransfer() {
        val source = File("src/main")
        val parser = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
        val manifest = parser.parse(File(source, "AndroidManifest.xml"))
        val app = manifest.getElementsByTagName("application").item(0) as Element
        val android = "http://schemas.android.com/apk/res/android"
        assertEquals("false", app.getAttributeNS(android, "allowBackup"))
        assertEquals("false", app.getAttributeNS(android, "fullBackupContent"))
        assertEquals("@xml/data_extraction_rules", app.getAttributeNS(android, "dataExtractionRules"))
        val rules = parser.parse(File(source, "res/xml/data_extraction_rules.xml"))
        val expected = setOf("root", "file", "database", "sharedpref", "external",
            "device_root", "device_file", "device_database", "device_sharedpref")
        for (mode in listOf("cloud-backup", "device-transfer")) {
            val section = rules.getElementsByTagName(mode).item(0) as Element
            val exclusions = section.getElementsByTagName("exclude")
            val domains = (0 until exclusions.length).map {
                val exclusion = exclusions.item(it) as Element
                assertEquals(".", exclusion.getAttribute("path"))
                exclusion.getAttribute("domain")
            }
            assertEquals(expected, domains.toSet(), mode)
        }
    }
}
