package com.focusguard.app.res

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LocaleStringsCompletenessTest {

    private fun resDir(): File = listOf(
        File("app/src/main/res"),
        File("src/main/res")
    ).firstOrNull { it.isDirectory }
        ?: error("Could not locate app/src/main/res from ${File(".").absolutePath}")

    private fun parseStrings(xmlFile: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xmlFile)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            val name = el.getAttribute("name")
            if (name.isNotBlank()) {
                map[name] = el.textContent ?: ""
            }
        }
        return map
    }

    private fun extractPlaceholders(value: String): List<String> =
        Regex("%\\d+\\$[sd]").findAll(value).map { it.value }.toList()

    @Test
    fun allLocalesContainAllKeysWithMatchingPlaceholders() {
        val root = resDir()
        val defaultStringsFile = File(root, "values/strings.xml")
        assertTrue(defaultStringsFile.exists())
        val baseMap = parseStrings(defaultStringsFile)
        assertTrue(baseMap.keys.any { it.startsWith("block_") })

        val localeDirs = root.listFiles { f ->
            f.isDirectory && (f.name == "values" || f.name.startsWith("values-"))
        }?.sortedBy { it.name }.orEmpty()

        assertTrue("Expected at least default values/ directory", localeDirs.isNotEmpty())

        for (dir in localeDirs) {
            val stringsXml = File(dir, "strings.xml")
            if (!stringsXml.exists()) continue
            val localeMap = parseStrings(stringsXml)
            val missing = baseMap.keys - localeMap.keys
            assertTrue("${dir.name}/strings.xml missing keys: $missing", missing.isEmpty())

            for ((key, baseValue) in baseMap) {
                val locValue = localeMap[key] ?: continue
                assertEquals(
                    "Placeholder mismatch in ${dir.name}/strings.xml key=$key",
                    extractPlaceholders(baseValue),
                    extractPlaceholders(locValue)
                )
            }
        }
    }
}
