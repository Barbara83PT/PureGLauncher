package io.pureg.launcher.i18n

import io.pureg.launcher.core.system.LocaleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringsParityTest {

    @Test
    fun `values e todos os 42 values-star possuem exatamente as mesmas chaves sem duplicados`() {
        val enFile = resolveResourceFile("src/main/res/values/strings.xml")
        assertTrue("Ficheiro base values/strings.xml não encontrado", enFile.isFile)
        val enKeys = parseStringKeys(enFile)
        assertTrue("values/strings.xml não pode estar vazio", enKeys.isNotEmpty())

        val resDir = enFile.parentFile?.parentFile
        assertTrue("Diretório res não encontrado", resDir != null && resDir.isDirectory)
        val localeFiles = resDir!!.listFiles { f -> f.isDirectory && f.name.startsWith("values-") }
            ?.mapNotNull { dir -> File(dir, "strings.xml").takeIf { it.isFile } }
            ?.sortedBy { it.parentFile?.name }
            .orEmpty()

        assertEquals("Esperados 42 locales além do base", 42, localeFiles.size)
        localeFiles.forEach { localeFile ->
            val keys = parseStringKeys(localeFile)
            val label = localeFile.parentFile?.name ?: localeFile.path
            assertEquals("Chaves em falta em $label: ${enKeys - keys}", emptySet<String>(), enKeys - keys)
            assertEquals("Chaves extra em $label: ${keys - enKeys}", emptySet<String>(), keys - enKeys)
        }
    }

    @Test
    fun `locales_config xml esta alinhado com idiomas suportados`() {
        val localesConfig = resolveResourceFile("src/main/res/xml/locales_config.xml")
        assertTrue("locales_config.xml não encontrado", localesConfig.isFile)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(localesConfig)
        val nodes = doc.getElementsByTagName("locale")
        val xmlLocales = buildList {
            for (i in 0 until nodes.length) {
                val element = nodes.item(i) as Element
                val name = element.getAttribute("android:name").ifBlank {
                    element.getAttributeNS("http://schemas.android.com/apk/res/android", "name")
                }
                if (name.isNotBlank()) add(name)
            }
        }
        assertEquals(LocaleHelper.SUPPORTED_LANGUAGE_TAGS, xmlLocales)
    }

    @Test
    fun `B-04 ordem posicional dos placeholders e onboarding_step_counter validos em todos os locales`() {
        val baseFile = resolveResourceFile("src/main/res/values/strings.xml")
        val baseEntries = parseStrings(baseFile)
        val baseCounter = baseEntries.getValue("onboarding_step_counter")
        val orderedBaseSpecs = extractOrderedSpecs(baseCounter)
        assertEquals(listOf("%1\$d", "%2\$d"), orderedBaseSpecs)

        val resDir = baseFile.parentFile?.parentFile
        val localeFiles = resDir!!.listFiles { f -> f.isDirectory && f.name.startsWith("values-") }
            ?.mapNotNull { dir -> File(dir, "strings.xml").takeIf { it.isFile } }
            ?.sortedBy { it.parentFile?.name }
            .orEmpty()
        assertEquals(42, localeFiles.size)

        localeFiles.forEach { localeFile ->
            val locale = localeFile.parentFile?.name ?: localeFile.path
            val entries = parseStrings(localeFile)
            entries.forEach { (key, value) ->
                val expected = extractOrderedSpecs(baseEntries.getValue(key))
                val actual = extractOrderedSpecs(value)
                assertEquals(
                    "Ordem posicional dos placeholders alterada em $locale/$key",
                    expected,
                    actual,
                )
            }
            val counter = entries.getValue("onboarding_step_counter")
            val firstIndex = counter.indexOf("%1\$d")
            val secondIndex = counter.indexOf("%2\$d")
            assertTrue("$locale deve ter %1\$d antes de %2\$d: $counter", firstIndex in 0 until secondIndex)
            assertFalse("$locale não pode usar VEYA: $counter", counter.contains("VEYA"))
            assertFalse("$locale não pode usar OF como separador: $counter", counter.contains("OF"))
        }
    }

    private fun parseStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val result = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            result[element.getAttribute("name")] = element.textContent
        }
        return result
    }

    private fun extractOrderedSpecs(value: String): List<String> =
        Regex("%(?:\\d+\\$)?[sdfox]").findAll(value).map { it.value }.toList()

    private fun resolveResourceFile(relativeFromApp: String): File {
        val direct = File(relativeFromApp)
        if (direct.isFile) return direct
        return File("app/$relativeFromApp")
    }

    private fun parseStringKeys(file: File): Set<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val keys = linkedSetOf<String>()
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            val name = element.getAttribute("name")
            assertTrue("Nome de string vazio em ${file.path}", name.isNotBlank())
            assertTrue(
                "Chave duplicada '$name' em ${file.path}",
                keys.add(name),
            )
            assertTrue(
                "Valor vazio para '$name' em ${file.path}",
                element.textContent.isNotBlank(),
            )
        }
        return keys
    }
}
