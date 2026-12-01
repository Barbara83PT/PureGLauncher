package io.pureg.launcher.core.system

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.text.Collator
import java.util.Locale

data class LanguageMenuEntry(
    val tag: String,
    val displayName: String,
    val nativeName: String,
) {
    val isAutomatic: Boolean get() = tag.isEmpty()

    fun labelWithNative(): String =
        if (nativeName.isBlank() || nativeName.equals(displayName, ignoreCase = true)) {
            displayName
        } else {
            "$displayName · $nativeName"
        }
}

/**
 * Helpers para aplicar o idioma escolhido nas definições em Android TV (API 26+).
 */
object LocaleHelper {

    /**
     * Etiquetas de idioma completas suportadas na UI, alinhadas com `locales_config.xml`
     * e `androidResources.localeFilters` (todos os 43 idiomas do projeto).
     */
    val SUPPORTED_LANGUAGE_TAGS: List<String> = listOf(
        "en", "ar", "bn-BD", "cs-CZ", "da-DK", "de-DE", "el-GR", "es-ES", "es-419",
        "fa-IR", "fi-FI", "fr-CA", "fr-FR", "he-IL", "hi-IN", "hu-HU", "id-ID", "it-IT",
        "ja-JP", "kn-IN", "ko-KR", "ml-IN", "mr-IN", "ms-MY", "nb-NO", "nl-NL", "pa-IN",
        "pl-PL", "pt-BR", "pt-PT", "ro-RO", "ru-RU", "sk-SK", "sv-SE", "ta-IN", "te-IN",
        "th-TH", "tr-TR", "uk-UA", "vi-VN", "zh-CN", "zh-HK", "zh-TW",
    )

    fun normalizeSupportedLanguageTag(languageTag: String): String {
        val cleaned = languageTag.trim()
        if (cleaned.isEmpty()) return ""
        SUPPORTED_LANGUAGE_TAGS.firstOrNull { it.equals(cleaned, ignoreCase = true) }?.let { return it }
        if (cleaned.equals("pt", ignoreCase = true)) return "pt-PT"
        val baseLang = cleaned.substringBefore('-').lowercase(Locale.ROOT)
        return SUPPORTED_LANGUAGE_TAGS.firstOrNull {
            it.substringBefore('-').equals(baseLang, ignoreCase = true)
        }.orEmpty()
    }

    private val initialSystemLocale: Locale = runCatching {
        val sysLocales = Resources.getSystem().configuration.locales
        if (!sysLocales.isEmpty) sysLocales[0] else Locale.getDefault()
    }.getOrDefault(Locale.getDefault())

    /**
     * Aplica o idioma configurado.
     * Em Android 13+ utiliza o [LocaleManager] oficial do sistema;
     * em versões anteriores devolve `true` para sinalizar que a atividade deve ser recriada.
     */
    fun applyLanguage(context: Context, languageTag: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            if (localeManager != null) {
                localeManager.applicationLocales = if (languageTag.isBlank()) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(languageTag)
                }
                return false
            }
        }
        return true
    }

    /**
     * Aplica o override de idioma ao contexto base antes da inflação da UI em Android < 13.
     */
    fun wrapContextIfNeeded(base: Context, languageTag: String): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        if (languageTag.isBlank()) {
            val sysLocale = runCatching {
                val sysLocales = Resources.getSystem().configuration.locales
                if (!sysLocales.isEmpty) sysLocales[0] else initialSystemLocale
            }.getOrDefault(initialSystemLocale)
            Locale.setDefault(sysLocale)
            return base
        }

        val locale = Locale.forLanguageTag(languageTag)
        Locale.setDefault(locale)

        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    /**
     * Constrói a lista única do menu de idiomas:
     * 1.º "Automático" (predefinição do sistema) e depois todos os 43 idiomas por ordem alfabética.
     */
    fun buildSortedLanguageEntries(
        automaticLabel: String,
        uiLocale: Locale = Locale.getDefault(),
    ): List<LanguageMenuEntry> {
        val collator = Collator.getInstance(uiLocale).apply {
            strength = Collator.PRIMARY
        }
        val sortedLanguages = SUPPORTED_LANGUAGE_TAGS
            .map { tag ->
                val targetLocale = Locale.forLanguageTag(tag)
                val displayName = targetLocale.getDisplayName(uiLocale)
                    .ifBlank { tag }
                    .replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(uiLocale) else ch.toString()
                    }
                val nativeName = targetLocale.getDisplayName(targetLocale)
                    .ifBlank { displayName }
                    .replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(targetLocale) else ch.toString()
                    }
                LanguageMenuEntry(
                    tag = tag,
                    displayName = displayName,
                    nativeName = nativeName,
                )
            }
            .sortedWith { a, b ->
                val cmp = collator.compare(a.displayName, b.displayName)
                if (cmp != 0) cmp else a.tag.compareTo(b.tag, ignoreCase = true)
            }

        return listOf(
            LanguageMenuEntry(
                tag = "",
                displayName = automaticLabel,
                nativeName = "",
            ),
        ) + sortedLanguages
    }

    /**
     * Resume o idioma selecionado para exibir no cartão da secção Sistema.
     */
    fun formatSelectedLanguageSummary(
        languageTag: String,
        automaticLabel: String,
        systemDefaultLabel: String,
        uiLocale: Locale = Locale.getDefault(),
    ): String {
        val normalized = normalizeSupportedLanguageTag(languageTag)
        if (normalized.isEmpty()) {
            return "$automaticLabel — $systemDefaultLabel"
        }
        val entry = buildSortedLanguageEntries(automaticLabel, uiLocale)
            .firstOrNull { it.tag == normalized }
            ?: return normalized
        return entry.labelWithNative()
    }
}
