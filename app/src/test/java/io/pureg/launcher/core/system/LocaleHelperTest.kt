package io.pureg.launcher.core.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Collator
import java.util.Locale

class LocaleHelperTest {

    @Test
    fun buildSortedLanguageEntries_putsAutomaticFirstAndSortsRemainingAlphabetically() {
        val uiLocale = Locale.forLanguageTag("pt-PT")
        val entries = LocaleHelper.buildSortedLanguageEntries(
            automaticLabel = "Automático",
            uiLocale = uiLocale,
        )

        assertEquals(1 + LocaleHelper.SUPPORTED_LANGUAGE_TAGS.size, entries.size)
        assertTrue(entries.first().isAutomatic)
        assertEquals("", entries.first().tag)
        assertEquals("Automático", entries.first().displayName)

        val languageEntries = entries.drop(1)
        assertEquals(
            LocaleHelper.SUPPORTED_LANGUAGE_TAGS.toSet(),
            languageEntries.map { it.tag }.toSet(),
        )

        val collator = Collator.getInstance(uiLocale).apply {
            strength = Collator.PRIMARY
        }
        for (i in 0 until languageEntries.lastIndex) {
            val current = languageEntries[i]
            val next = languageEntries[i + 1]
            val cmp = collator.compare(current.displayName, next.displayName)
            assertTrue(
                "Ordem alfabética inválida entre '${current.displayName}' (${current.tag}) e '${next.displayName}' (${next.tag})",
                cmp < 0 || (cmp == 0 && current.tag.compareTo(next.tag, ignoreCase = true) <= 0),
            )
        }
    }

    @Test
    fun formatSelectedLanguageSummary_handlesAutomaticAndExplicitLocale() {
        val ptLocale = Locale.forLanguageTag("pt-PT")
        val autoSummary = LocaleHelper.formatSelectedLanguageSummary(
            languageTag = "",
            automaticLabel = "Automático",
            systemDefaultLabel = "Predefinição do sistema",
            uiLocale = ptLocale,
        )
        assertEquals("Automático — Predefinição do sistema", autoSummary)

        val explicitSummary = LocaleHelper.formatSelectedLanguageSummary(
            languageTag = "pt-PT",
            automaticLabel = "Automático",
            systemDefaultLabel = "Predefinição do sistema",
            uiLocale = ptLocale,
        )
        assertTrue(explicitSummary.isNotBlank())
        assertTrue(!explicitSummary.startsWith("Automático"))
    }
}
