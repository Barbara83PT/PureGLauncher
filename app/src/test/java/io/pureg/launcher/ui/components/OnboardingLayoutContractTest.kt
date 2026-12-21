package io.pureg.launcher.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Contrato de layout/navegação do Assistente Translúcido em 3 Passos sobre a Home real:
 * painel lateral `<= 470.dp`, safe area TV 48/27.dp, pontes corpo↔rodapé sem ressalto,
 * zero Ellipsis nos rótulos de passos e chips Dia/Noite >= 48.dp.
 */
class OnboardingLayoutContractTest {

    private fun readSource(): String {
        val file = listOf(
            File("src/main/java/io/pureg/launcher/ui/components/OnboardingSetupDialog.kt"),
            File("app/src/main/java/io/pureg/launcher/ui/components/OnboardingSetupDialog.kt"),
        ).firstOrNull { it.exists() } ?: error("OnboardingSetupDialog.kt não encontrado")
        return file.readText()
    }

    @Test
    fun `painel lateral translucido com altura segura 470dp e scroll finito`() {
        val s = readSource()
        assertTrue("safe area 48/27dp", s.contains(".padding(horizontal = 48.dp, vertical = 27.dp)"))
        assertTrue("altura máxima segura 470dp", s.contains(".heightIn(max = 470.dp)"))
        assertTrue("largura Side-Sheet 400..460dp", s.contains(".widthIn(min = 400.dp, max = 460.dp)"))
        assertTrue("corpo com weight(1f)", s.contains(".weight(1f)"))
        assertTrue("corpo rolável vertical", s.contains(".verticalScroll(onboardingScrollState)"))
        assertTrue("scroll state dedicado", s.contains("val onboardingScrollState = rememberScrollState()"))
        assertTrue("scroll volta ao topo em cada passo", s.contains("onboardingScrollState.scrollTo(0)"))
        assertTrue("dim reduzido para mostrar Home real ao vivo", s.contains("setDimAmount(0.16f)"))
    }

    @Test
    fun `pontes de foco corpo-rodapé sem ressalto e foco inicial deterministico`() {
        val s = readSource()
        assertTrue("requester do rodapé", s.contains("val footerFocusRequester = remember { FocusRequester() }"))
        assertTrue("requester do primeiro item do corpo", s.contains("val bodyFirstFocusRequester = remember { FocusRequester() }"))
        assertTrue("último item do corpo desce ao rodapé", s.contains("down = footerFocusRequester"))
        assertTrue(
            "rodapé sobe ao corpo quando há controlos focáveis no corpo",
            s.contains("up = if (hasFocusableBody) bodyFirstFocusRequester else FocusRequester.Cancel"),
        )
        assertTrue("rodapé terminal sem bounce", s.contains("down = FocusRequester.Cancel"))
        assertTrue(
            "foco inicial no primeiro controlo do corpo com fallback seguro para o rodapé",
            s.contains("if (hasFocusableBody) bodyFirstFocusRequester else footerFocusRequester") &&
                s.contains("target.requestFocus()"),
        )
    }

    @Test
    fun `sem Ellipsis indevido nos passos`() {
        val s = readSource()
        val stepsBlock = s.substringAfter("stepTitles.forEachIndexed").substringBefore("PureGGlassDialogSurface")
        assertFalse("títulos dos passos sem Ellipsis", stepsBlock.contains("TextOverflow.Ellipsis"))
        assertTrue("textos dos passos com Visible", stepsBlock.contains("TextOverflow.Visible"))
    }

    @Test
    fun `chips de iluminacao com altura minima 48dp`() {
        val s = readSource()
        assertTrue("minHeight 48dp nos chips Dia/Noite/Auto", s.contains("defaultMinSize(minHeight = 48.dp)"))
        assertTrue("conteúdo do tile centrado verticalmente", s.contains("Alignment.CenterVertically"))
    }
}
