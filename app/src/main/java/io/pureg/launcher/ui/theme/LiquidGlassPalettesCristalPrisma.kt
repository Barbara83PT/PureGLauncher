package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Variante **Cristal** (CLEAR_GLASS): estética totalmente transparente e vidrada em toda a UI.
 *
 * Superfícies de vidro fosco realmente translúcidas (painéis a ~35–46 %, cartões a ~7–12 %),
 * com reflexo especular fino nas bordas e sombra suave — o wallpaper respira por trás.
 * O texto mantém contraste WCAG porque é branco puro sobre um *véu* escuro que garante um
 * fundo composto suficientemente escuro em ambos os períodos:
 * - Dia: véu mais denso (`scrim`/`panelScrim` mais opacos) para céus claros.
 * - Noite: véu ligeiramente mais leve, porque a paisagem já é escura.
 */
internal fun buildClearGlassPalette(period: DayPeriod, day: Boolean): LiquidGlassPalette =
    LiquidGlassPalette(
        dayPeriod = period,
        background = Color(0xFF07080B),
        // Painéis flutuantes de Definições / barra superior: vidro leve e respirável.
        // 0xA8 (66 %) garante WCAG AA (>= 4,5:1) do texto branco mesmo sobre céu claro
        // puro, sem depender do scrim de fundo; continua claramente translúcido.
        panelGlass = if (day) Color(0xA80E1116) else Color(0x8C0C0F14),
        panelScrim = if (day) Color(0xC8101318) else Color(0xB80E1116),
        // Cartões de apps quase transparentes (7–12 %).
        cardGlass = if (day) Color(0x1F0A0C10) else Color(0x140A0C10),
        cardFocusedGlass = if (day) Color(0x3A141822) else Color(0x2E141820),
        elevatedGlass = if (day) Color(0x8C14161B) else Color(0x7A14161B),
        surfaceSelected = if (day) Color(0x2EFFFFFF) else Color(0x29FFFFFF),
        surfaceContainerLowest = if (day) Color(0x4D0A0C10) else Color(0x3D0A0C10),
        topBarFloatingBackground = if (day) Color(0xA80E1116) else Color(0x8C0C0F14),
        radialGlow = Color(0xFF0F1114),
        shelfContainer = if (day) Color(0x6B101318) else Color(0x59101318),
        // Reflexo especular: ligeiramente mais forte para o efeito "cristal".
        shelfSpecularBorder = if (day) Color(0x6EFFFFFF) else Color(0x59FFFFFF),
        onGlass = Color(0xFFFFFFFF),
        onGlassSecondary = Color(0xFFC6CAD2),
        onGlassMuted = Color(0xFF8E939D),
        onWallpaper = Color(0xFFF7F8FA),
        onWallpaperMuted = Color(0xFFD6D9DF),
        wallpaperTextShadow = if (day) Color(0xE608090C) else Color(0xCC08090C),
        focusPill = Color(0xFFF4F5F7),
        onFocusPill = Color(0xFF141619),
        borderSoft = if (day) Color(0x2EFFFFFF) else Color(0x24FFFFFF),
        // Borda especular fina: ponto de identidade do Cristal.
        borderStrong = if (day) Color(0x75FFFFFF) else Color(0x66FFFFFF),
        borderSubtle = if (day) Color(0x3DFFFFFF) else Color(0x38FFFFFF),
        borderSelected = Color(0xFFFFFFFF),
        borderFocused = Color(0xFFFFFFFF),
        hudSurface = if (day) Color(0xA8101318) else Color(0x8C101318),
        hudSurfaceFocused = Color(0xFFF4F5F7),
        hudBorder = if (day) Color(0x66FFFFFF) else Color(0x59FFFFFF),
        hudScrimTop = if (day) Color(0xA6101318) else Color(0x8C101318),
        scrim = if (day) Color(0xC20A0C10) else Color(0xAA0A0C10),
        iconBadgeContainer = Color(0x22FFFFFF),
        iconBadgeBorder = Color(0x59FFFFFF),
        iconBadgeTint = Color(0xFFFFFFFF),
        primary = Color(0xFFFFFFFF),
        primaryContainer = Color(0x22FFFFFF),
        tertiary = Color(0xFFD5D8DE),
        tertiaryContainer = Color(0x1FFFFFFF),
        switchOnTrack = Color(0xFFFFFFFF),
        switchOnThumb = Color(0xFF141619),
        switchOffTrack = Color(0x2EFFFFFF),
        accentSequence = listOf(
            Color(0xFFFFFFFF),
            Color(0xFFE8EAEE),
            Color(0xFFC9CDD6),
            Color(0xFF9EA3AD),
        ),
    )

/**
 * Variante **Prisma** (OBSIDIAN_ORIGINAL): fusão das cores de assinatura da PureG com o
 * acabamento translúcido e especular do PureG Glass.
 *
 * Base obsidiana elegante (#07080C, ~88–92 %) que mantém os ícones das apps nas cores
 * originais, atravessada por um prisma de acentos PureG (azul #3359D4, violeta #4F118C,
 * rosa #F420A6, coral #FA6E5F, ciano #3BB8CC) em gradientes subtis de vidro, bordas
 * luminosas e destaques focados com cor PureG. O foco usa a cápsula PureG (gradiente
 * azul→violeta→rosa) com texto branco — assinatura visual do tema.
 */
internal fun buildObsidianPalette(period: DayPeriod): LiquidGlassPalette =
    LiquidGlassPalette(
        dayPeriod = period,
        background = Color(0xFF07080C),
        // Vidro obsidiana translúcido (deixa o wallpaper respirar, mantém as cores).
        panelGlass = Color(0xE6080A10),
        panelScrim = Color(0xF2080A10),
        cardGlass = Color(0xE807090E),
        cardFocusedGlass = Color(0xF50D1018),
        elevatedGlass = Color(0xED0B0D14),
        surfaceSelected = Color(0xFF1A1E2A),
        surfaceContainerLowest = Color(0xD907080C),
        topBarFloatingBackground = Color(0xE6080A10),
        radialGlow = Color(0xFF120E1C),
        shelfContainer = Color(0x8C141826),
        // Borda especular com tinta PureG (azul→ciano).
        shelfSpecularBorder = Color(0x6E7CB4FF),
        onGlass = Color(0xFFF5F7FA),
        onGlassSecondary = Color(0xFF9AA3B2),
        onGlassMuted = Color(0xFF737C8A),
        onWallpaper = Color(0xFFF5F7FA),
        onWallpaperMuted = Color(0xFFC3C9D4),
        wallpaperTextShadow = Color(0xE608090C),
        // Foco: cápsula com o gradiente PureG; conteúdo branco.
        focusPill = Color(0xFFF5F7FA),
        onFocusPill = Color(0xFF0A0B0E),
        // Bordas luminosas com tinta PureG.
        borderSoft = Color(0x2E8CA8FF),
        borderStrong = Color(0x6684A6FF),
        borderSubtle = Color(0x3D6E86E8),
        borderSelected = Color(0xFF7CB4FF),
        borderFocused = Color(0xFF9EC5FF),
        hudSurface = Color(0xE6080A10),
        hudSurfaceFocused = Color(0xFFF5F7FA),
        hudBorder = Color(0x597CB4FF),
        hudScrimTop = Color(0xE6080A10),
        scrim = Color(0xCC060810),
        iconBadgeContainer = Color(0x2484A6FF),
        iconBadgeBorder = Color(0x597CB4FF),
        iconBadgeTint = Color(0xFF9EC5FF),
        primary = Color(0xFF7CB4FF),
        primaryContainer = Color(0x2E4F118C),
        tertiary = Color(0xFFF420A6),
        tertiaryContainer = Color(0x2EF420A6),
        switchOnTrack = Color(0xFF4F118C),
        switchOnThumb = Color(0xFFF5F7FA),
        switchOffTrack = Color(0x2E8CA8FF),
        // Prisma de assinatura PureG: azul → violeta → rosa → coral → ciano.
        accentSequence = listOf(
            Color(0xFF3359D4),
            Color(0xFF4F118C),
            Color(0xFFF420A6),
            Color(0xFFFA6E5F),
            Color(0xFF3BB8CC),
        ),
    )
