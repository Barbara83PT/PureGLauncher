package io.pureg.launcher.ui.navigation

import androidx.annotation.StringRes
import io.pureg.launcher.R

enum class LauncherDestination(
    @StringRes val labelRes: Int,
) {
    HOME(R.string.nav_home),
    WATCH_NEXT(R.string.nav_watch_next),
    WIDGETS(R.string.nav_widgets),
    APPS(R.string.nav_apps),
    SETTINGS(R.string.nav_settings);

    companion object {
        val primaryTabs: List<LauncherDestination> = listOf(HOME, WATCH_NEXT, APPS, WIDGETS)
    }
}

/**
 * Categorias do painel principal de Definições, na ordem final do desenho.
 *
 * Cada definição existe num **único** sítio lógico (zero duplicados):
 * 1. [APPEARANCE] — Tema, Variante de Vidro, Modo Dia/Noite, Forma/Tamanho dos ícones,
 *    Mensagem Pessoal.
 * 2. [BACKGROUND_LOCK] — Wallpaper Dinâmico + todas as opções do Protetor de Ecrã PureG
 *    (inclui a única ação que abre as definições do Android).
 * 3. [WATCH_NEXT] — Hero, TMDB, Simkl (ligar/abrir em) e Serviços de Streaming.
 * 4. [PUREG_DEBLOAT] — acesso ao PureG Clean Debloat (sem toggles duplicados).
 * 5. [SYSTEM_PERFORMANCE] — Modo Ultra-Leve, Acessibilidade, Definições do Android.
 * 6. [DEV_LAB] — Laboratório Dev (apenas flavor github).
 * 7. [ABOUT_UPDATES] — versão + botão "Atualizar" inline (rodapé do painel).
 */
enum class SettingsSection {
    APPEARANCE,
    BACKGROUND_LOCK,
    WATCH_NEXT,
    PUREG_DEBLOAT,
    SYSTEM_PERFORMANCE,
    DEV_LAB,
    ABOUT_UPDATES,
    ;

    companion object {
        /**
         * Seções reais, na ordem do painel principal.
         * [ABOUT_UPDATES] é sempre o último (rodapé) e [DEV_LAB] só existe no flavor github.
         */
        fun visibleOrder(
            includeDebloat: Boolean,
            includeDevLab: Boolean,
        ): List<SettingsSection> = buildList {
            add(APPEARANCE)
            add(BACKGROUND_LOCK)
            add(WATCH_NEXT)
            if (includeDebloat) add(PUREG_DEBLOAT)
            add(SYSTEM_PERFORMANCE)
            if (includeDevLab) add(DEV_LAB)
            add(ABOUT_UPDATES)
        }

        /**
         * Migra a secção guardada em DataStore/navegação para as novas categorias.
         * Garante que nenhuma preferência ou deep-link antigo deixa de resolver.
         */
        fun migrateLegacySection(raw: String?): SettingsSection? = when (raw?.uppercase()) {
            "APPEARANCE" -> APPEARANCE
            "DYNAMIC_WALLPAPER", "SCREENSAVER", "BACKGROUND_LOCK" -> BACKGROUND_LOCK
            "WATCH_NEXT" -> WATCH_NEXT
            "CLEANYOURTV", "PUREG_DEBLOAT" -> PUREG_DEBLOAT
            "SYSTEM", "SYSTEM_PERFORMANCE" -> SYSTEM_PERFORMANCE
            "DEV_LAB" -> DEV_LAB
            "ABOUT", "ABOUT_UPDATES" -> ABOUT_UPDATES
            else -> null
        }
    }
}
