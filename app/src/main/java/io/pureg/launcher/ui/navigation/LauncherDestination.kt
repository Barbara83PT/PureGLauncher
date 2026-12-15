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
 * Categorias unificadas das Definições PureG Pro (5 painéis modulares):
 * 1. [APPEARANCE] — Aparência & Ecrã Inicial (Tema/Variante/Paleta, Dia/Noite, Ícones, Barra/Widgets, Mensagem).
 * 2. [BACKGROUND_LOCK] — Fundo & Protetor de Ecrã (Wallpaper Dinâmico/Estático, Cidade, Protetor de Ecrã).
 * 3. [WATCH_NEXT] — Continuar a Ver (Hero & Formato, Simkl, Acesso READ_TV_LISTINGS, Serviços + Avançado TMDB).
 * 4. [GENERAL_SYSTEM] — Geral & Sistema (Idioma no topo, Botão Home/Teclas, Notificações Multimédia, Movimento, Repor).
 * 5. [ADVANCED_ABOUT] — Avançado & Sobre (RAM/Desempenho, DNS Privado, CleanYourTv/Atualizações github, Dev Lab, Sobre & Privacidade).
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
