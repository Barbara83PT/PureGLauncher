package io.pureg.launcher.feature.search

import io.pureg.launcher.BuildConfig
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.ui.navigation.SettingsSection

/** Atalho real para uma categoria das Definições (nunca para secções ocultas no flavor). */
data class SettingsShortcut(
    val section: SettingsSection,
    val queryTerms: List<String>,
)

sealed interface SearchResult {
    data class AppResult(val app: InstalledApp) : SearchResult
    data class ContinueResult(val item: WatchNextProgramItem) : SearchResult
    data class SettingsResult(val section: SettingsSection) : SearchResult
}

/**
 * Motor puro de Pesquisa Global (testável em JVM): apps reais + Continuar a Ver real +
 * atalhos de Definições respeitando o flavor. No Play Store nunca devolve Debloat,
 * Laboratório Dev nem qualquer atalho de VPN local/Dev.
 */
object GlobalSearchEngine {

    val settingsShortcuts: List<SettingsShortcut> = listOf(
        SettingsShortcut(SettingsSection.APPEARANCE, listOf("aparencia", "tema", "variante", "idioma visual", "paleta", "iluminacao")),
        SettingsShortcut(SettingsSection.BACKGROUND_LOCK, listOf("fundo", "ecra", "wallpaper", "protetor", "bloqueio", "meteorologia", "cidade")),
        SettingsShortcut(SettingsSection.WATCH_NEXT, listOf("continuar a ver", "historico", "tmdb", "simkl", "servicos")),
        SettingsShortcut(SettingsSection.PUREG_DEBLOAT, listOf("debloat", "clean", "ponte")),
        SettingsShortcut(SettingsSection.SYSTEM_PERFORMANCE, listOf("sistema", "idioma", "memoria", "dns", "rede", "botao home", "comando")),
        SettingsShortcut(SettingsSection.DEV_LAB, listOf("laboratorio", "dev", "diagnostico", "qa")),
    )

    fun visibleSettingsShortcuts(): List<SettingsShortcut> = settingsShortcuts.filter { shortcut ->
        when (shortcut.section) {
            SettingsSection.PUREG_DEBLOAT -> BuildConfig.ENABLE_COMPANION_BRIDGE
            SettingsSection.DEV_LAB -> BuildConfig.ENABLE_DEV_LAB
            SettingsSection.ABOUT_UPDATES -> false
            else -> true
        }
    }

    /** Minusculas sem acentos: "Aparência" casa com "aparencia" em qualquer locale. */
    fun normalize(text: String): String {
        val decomposed = java.text.Normalizer.normalize(text.lowercase().trim(), java.text.Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{Mn}+"), "")
    }

    fun matches(query: String, vararg fields: String?): Boolean {
        val q = normalize(query)
        if (q.isBlank()) return false
        return fields.any { field ->
            !field.isNullOrBlank() && normalize(field).contains(q)
        }
    }

    fun searchApps(query: String, apps: List<InstalledApp>, blockedPackages: Set<String> = emptySet()): List<SearchResult.AppResult> {
        if (normalize(query).isBlank()) return emptyList()
        return apps.filter { app ->
            !app.isHidden && app.packageName !in blockedPackages && matches(query, app.label, app.packageName)
        }.map { SearchResult.AppResult(it) }
    }

    fun searchContinueWatching(query: String, items: List<WatchNextProgramItem>): List<SearchResult.ContinueResult> {
        if (normalize(query).isBlank()) return emptyList()
        return items.filter { item ->
            matches(query, item.title, item.episodeTitle, item.appLabel, item.packageName)
        }.map { SearchResult.ContinueResult(it) }
    }

    fun searchSettings(query: String, labelFor: (SettingsSection) -> String, subtitleFor: (SettingsSection) -> String = { "" }): List<SearchResult.SettingsResult> {
        if (normalize(query).isBlank()) return emptyList()
        return visibleSettingsShortcuts().filter { shortcut ->
            matches(query, labelFor(shortcut.section), subtitleFor(shortcut.section)) || shortcut.queryTerms.any { term ->
                normalize(term).contains(normalize(query)) || normalize(query).contains(normalize(term))
            }
        }.map { SearchResult.SettingsResult(it.section) }
    }
}
