package io.pureg.launcher.ui.theme

/**
 * Estilo visual dos menus da PureG Launcher (escolha exclusiva entre 3 temas):
 * - [GOOGLE_TV]: TV Material (Google TV) — foco limpo, borda branca/ice nítida e leitura a 2–3 m.
 * - [LIQUID_GLASS]: Liquid Glass / tvOS — camadas translúcidas de vidro com reflexos subtis.
 * - [NOTHING_OS]: Nothing OS — minimalismo monocromático de alto contraste com tipografia técnica e destaque único.
 */
enum class MenuThemeMode(val storedValue: String) {
    GOOGLE_TV("GOOGLE_TV"),
    LIQUID_GLASS("LIQUID_GLASS"),
    NOTHING_OS("NOTHING_OS");

    companion object {
        fun fromStored(raw: String?): MenuThemeMode =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) } ?: GOOGLE_TV
    }
}
