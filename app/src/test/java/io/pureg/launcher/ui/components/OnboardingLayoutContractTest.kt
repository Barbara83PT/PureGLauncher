package io.pureg.launcher.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Contrato de layout/navegação do Assistente (correção de raiz):
 * cabeçalho fixo + corpo rolável `weight(1f)` com altura finita + rodapé fixo,
 * safe area TV 48/27.dp, pontes de foco corpo↔rodapé sem ressalto e zero
 * Ellipsis indevido nos títulos/legendas dos passos.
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
    fun `corpo rolavel finito com folga para escala de foco`() {
        val s = readSource()
        assertTrue("safe area vertical 27dp", s.contains(".padding(horizontal = 48.dp, vertical = 27.dp)"))
        assertTrue("corpo com weight(1f)", s.contains(".weight(1f)"))
        assertTrue("corpo rolável vertical", s.contains(".verticalScroll(onboardingScrollState)"))
        assertTrue("folga interna p/ scale 1.03", s.contains(".padding(horizontal = 6.dp, vertical = 18.dp)"))
        assertTrue("scroll state dedicado", s.contains("val onboardingScrollState = rememberScrollState()"))
        assertTrue("scroll volta ao topo em cada passo", s.contains("onboardingScrollState.scrollTo(0)"))
    }

    @Test
    fun `pontes de foco corpo-rodapé sem ressalto`() {
        val s = readSource()
        assertTrue("requester do rodapé", s.contains("val footerFocusRequester = remember { FocusRequester() }"))
        assertTrue("requester do primeiro item do corpo", s.contains("val bodyFirstFocusRequester = remember { FocusRequester() }"))
        assertTrue("último item do corpo desce ao rodapé", s.contains("down = footerFocusRequester"))
        assertTrue("rodapé sobe ao corpo", s.contains("up = bodyFirstFocusRequester"))
        assertTrue("rodapé terminal sem bounce", s.contains("down = FocusRequester.Cancel"))
        assertTrue("footer aceita modifier de foco", s.contains("modifier: Modifier = Modifier") && s.contains("modifier = modifier"))
    }

    @Test
    fun `sem Ellipsis indevido nos passos`() {
        val s = readSource()
        // A coluna de passos já não corta títulos/legendas com Ellipsis.
        val stepsBlock = s.substringAfter("stepSummaries.forEachIndexed").substringBefore("Box(\n                        modifier = Modifier\n                            .width(56.dp)")
        assertFalse("títulos dos passos sem Ellipsis", stepsBlock.contains("TextOverflow.Ellipsis"))
        assertTrue("textos dos passos com Visible", stepsBlock.contains("TextOverflow.Visible"))
    }

    @Test
    fun `foco inicial previsível por passo`() {
        val s = readSource()
        assertTrue("passo de tema foca a família ativa", s.contains("step2FocusRequester(firstKey).requestFocus()"))
        assertTrue("restantes passos focam o controlo principal", s.contains("primaryFocusRequester.requestFocus()"))
    }

    @Test
    fun `chips de iluminação do passo 2 com altura mínima 48dp`() {
        val s = readSource()
        assertTrue("minHeight 48dp nos chips Dia/Noite/Auto", s.contains("defaultMinSize(minHeight = 48.dp)"))
        assertTrue("conteúdo do tile centrado verticalmente", s.contains("Alignment.CenterVertically"))
    }
}
