package io.pureg.launcher.feature.apps

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import io.pureg.launcher.R

/**
 * Sub-abas de classificação de aplicações conforme origem de instalação e visibilidade.
 */
enum class AppCategory(@StringRes val labelRes: Int) {
    PLAY_STORE(R.string.apps_tab_play_store),
    OTHER_STORES(R.string.apps_tab_other_stores),
    SIDELOAD_SMARTPHONE(R.string.apps_tab_sideload),
    HIDDEN(R.string.apps_tab_hidden),
    ;

    companion object {
        val visibleSources: List<AppCategory> = listOf(
            PLAY_STORE,
            OTHER_STORES,
            SIDELOAD_SMARTPHONE,
        )
    }
}

/**
 * Categorias funcionais apresentadas no modo de vista "Por Categoria".
 */
enum class AppFunctionalCategory(@StringRes val labelRes: Int) {
    STREAMING_TV(R.string.apps_cat_streaming_tv),
    MUSIC(R.string.apps_cat_music),
    GAMES(R.string.apps_cat_games),
    TOOLS(R.string.apps_cat_tools),
    SIDELOAD(R.string.apps_cat_sideload),
}

/**
 * Modos de vista disponíveis na barra do organizador do ecrã Aplicações.
 */
enum class AppsViewMode(@StringRes val labelRes: Int) {
    CATEGORY(R.string.apps_view_mode_category),
    SOURCE(R.string.apps_view_mode_source),
    ;

    fun next(): AppsViewMode = when (this) {
        CATEGORY -> SOURCE
        SOURCE -> CATEGORY
    }

    companion object {
        fun fromStored(raw: String?): AppsViewMode =
            entries.firstOrNull { it.name == raw } ?: CATEGORY
    }
}

/**
 * Critérios de ordenação persistentes no ecrã Aplicações.
 */
enum class AppsSortOrder(@StringRes val labelRes: Int) {
    MOST_USED(R.string.apps_sort_most_used),
    MANUAL(R.string.apps_sort_manual),
    ALPHABETICAL(R.string.apps_sort_az),
    ;

    fun next(): AppsSortOrder = when (this) {
        MOST_USED -> MANUAL
        MANUAL -> ALPHABETICAL
        ALPHABETICAL -> MOST_USED
    }

    companion object {
        fun fromStored(raw: String?): AppsSortOrder =
            entries.firstOrNull { it.name == raw } ?: MOST_USED
    }
}

/**
 * Opções de filtro disponíveis na barra esquerda do organizador de Aplicações.
 */
sealed interface AppsFilterOption {
    data object All : AppsFilterOption
    data class ByCategory(val category: AppFunctionalCategory) : AppsFilterOption
    data class BySource(val source: AppCategory) : AppsFilterOption
}

@Immutable
data class AppsFilterTab(
    val filter: AppsFilterOption,
    @StringRes val labelRes: Int,
    val count: Int,
)

@Immutable
data class AppFolder(
    val id: String,
    val name: String,
    val packageNames: List<String>,
)

/**
 * Entrada na grelha de Aplicações (pode representar uma pasta ou uma app individual).
 */
sealed interface AppsGridEntry {
    val stableKey: String

    @Immutable
    data class FolderEntry(
        val folder: AppFolder,
        val apps: List<InstalledApp>,
    ) : AppsGridEntry {
        override val stableKey: String = "folder:${folder.id}"
    }

    @Immutable
    data class AppEntry(
        val app: InstalledApp,
    ) : AppsGridEntry {
        override val stableKey: String = app.packageName
    }
}

