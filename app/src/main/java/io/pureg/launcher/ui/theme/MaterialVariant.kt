package io.pureg.launcher.ui.theme

/**
 * Variantes visuais do tema **PureG Material** ([MenuThemeMode.GOOGLE_TV]),
 * portadas do protótipo `material-lab.html`:
 * - [TONAL]: Material 3 clássico, elevação suave e leitura confortável.
 * - [EXPRESSIVE]: Formas 24–28.dp, foco vibrante com gradiente PureG e escala marcada.
 * - [OLED]: OLED / Slate de alto contraste com preto puro / branco limpo e bordas finas.
 */
enum class MaterialVariant(val storedValue: String) {
    TONAL("TONAL"),
    EXPRESSIVE("EXPRESSIVE"),
    OLED("OLED"),
    ;

    companion object {
        fun fromStored(raw: String?): MaterialVariant =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) } ?: TONAL
    }
}
