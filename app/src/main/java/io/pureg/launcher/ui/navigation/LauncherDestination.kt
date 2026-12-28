package io.pureg.launcher.ui.navigation

import androidx.annotation.StringRes
import io.pureg.launcher.R

enum class LauncherDestination(
    @StringRes val labelRes: Int,
) {
    HOME(R.string.nav_home),
    WATCH_NEXT(R.string.nav_watch_next),
    APPS(R.string.nav_apps),
    SETTINGS(R.string.nav_settings);

    companion object {
        val primaryTabs: List<LauncherDestination> = listOf(HOME, WATCH_NEXT, APPS)
    }
}

/**
 * Categorias unificadas das Definições PureG Pro (5 painéis modulares):
 * 1. [APPEARANCE] — Aparência & Ecrã Inicial (Tema, Dia/Noite, Ícones, Escala de foco, Barra/Widgets).
 * 2. [BACKGROUND_LOCK] — Fundo & Protetor de Ecrã (Wallpaper Dinâmico/Estático, Meteorologia, Protetor de Ecrã).
 * 3. [WATCH_NEXT] — Continuar a Ver (Apresentação e Cartões, Acesso READ_TV_LISTINGS, Serviços + Metadados TMDB).
 * 4. [GENERAL_SYSTEM] — Geral & Sistema (Idioma no topo, Botão Home/Teclas/Launcher Stock, Notificações Multimédia).
 * 5. [ADVANCED_ABOUT] — Avançado & Sobre (Memória & Desempenho, Integrações & Manutenção, Atualizações, Sobre & Privacidade).
 */
enum class SettingsSection {
    APPEARANCE,
    BACKGROUND_LOCK,
    WATCH_NEXT,
    GENERAL_SYSTEM,
    ADVANCED_ABOUT,
    ;

    companion object {
        /**
         * As 5 categorias unificadas apresentadas em todos os perfis e flavors
         * (funcionalidades exclusivas `github` são filtradas internamente em [ADVANCED_ABOUT]).
         */
        fun visibleOrder(
            includeDebloat: Boolean = false,
            includeDevLab: Boolean = false,
        ): List<SettingsSection> = listOf(
            APPEARANCE,
            BACKGROUND_LOCK,
            WATCH_NEXT,
            GENERAL_SYSTEM,
            ADVANCED_ABOUT,
        )

        /**
         * Migra a secção guardada em DataStore/navegação para as novas categorias.
         * Garante que nenhuma preferência ou deep-link antigo deixa de resolver.
         */
        fun migrateLegacySection(raw: String?): SettingsSection? = when (raw?.uppercase()) {
            "APPEARANCE" -> APPEARANCE
            "DYNAMIC_WALLPAPER", "SCREENSAVER", "BACKGROUND_LOCK" -> BACKGROUND_LOCK
            "WATCH_NEXT" -> WATCH_NEXT
            "SYSTEM", "SYSTEM_PERFORMANCE", "GENERAL_SYSTEM" -> GENERAL_SYSTEM
            "CLEANYOURTV", "PUREG_DEBLOAT", "DEV_LAB", "ABOUT", "ADVANCED_ABOUT" -> ADVANCED_ABOUT
            else -> null
        }
    }
}
