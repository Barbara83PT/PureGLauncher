package io.pureg.launcher.ui.theme

/**
 * Variante visual única e oficial do tema **PureG Material** ([MenuThemeMode.GOOGLE_TV]):
 * - [TONAL]: Material 3 clássico, elevação suave e leitura confortável em Dia e Noite.
 */
enum class MaterialVariant(val storedValue: String) {
    TONAL("TONAL"),
    ;

    companion object {
        /** Normaliza quaisquer valores legados (`EXPRESSIVE`, `OLED`, etc.) para [TONAL]. */
        fun fromStored(raw: String?): MaterialVariant = TONAL
    }
}
