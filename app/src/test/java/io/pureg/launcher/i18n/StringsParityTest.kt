package io.pureg.launcher.i18n

import io.pureg.launcher.core.system.LocaleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringsParityTest {

    @Test
    fun `values e values-pt-rPT possuem exatamente as mesmas chaves sem duplicados`() {
        assertResourcePair(
            enRelative = "src/main/res/values/strings.xml",
            ptRelative = "src/main/res/values-pt-rPT/strings.xml",
        )
    }

    private fun assertResourcePair(enRelative: String, ptRelative: String) {
        val enFile = resolveResourceFile(enRelative)
        val ptFile = resolveResourceFile(ptRelative)

        assertTrue("Ficheiro base $enRelative não encontrado", enFile.isFile)
        assertTrue("Ficheiro $ptRelative não encontrado", ptFile.isFile)

        val enKeys = parseStringKeys(enFile)
        val ptKeys = parseStringKeys(ptFile)

        assertTrue("$enRelative não pode estar vazio", enKeys.isNotEmpty())
        assertEquals("Chaves em falta em PT-PT ($ptRelative): ${enKeys - ptKeys}", emptySet<String>(), enKeys - ptKeys)
        assertEquals("Chaves extra em PT-PT ($ptRelative): ${ptKeys - enKeys}", emptySet<String>(), ptKeys - enKeys)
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
