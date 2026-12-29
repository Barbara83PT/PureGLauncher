package io.pureg.launcher.ui.screens

import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.apps.AppIconStyleResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regressão do alinhamento do cartão `+ Gerir` com o corpo dos cartões de aplicações
 * nos 3 temas (Glass, Material e Nothing): mesma largura, aspectRatio, forma e alinhamento
 * superior/inferior, sem esticar até à altura da etiqueta de texto.
 */
class HomeManageCardAlignmentTest {

    private fun readSource(relative: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$relative"),
            File("src/main/java/io/pureg/launcher/$relative"),
        )
        return candidates.first { it.isFile }.readText()
    }

    private fun functionBody(source: String, marker: String): String {
        val start = source.indexOf(marker)
        assertTrue("Função $marker não encontrada", start >= 0)
        return source.substring(start)
    }

    @Test
    fun `metricas do cartao Gerir coincidem com o corpo dos cartoes das apps em todas as formas e tamanhos`() {
        for (shape in AppIconShape.entries) {
            for (size in AppIconSize.entries) {
                val metrics = AppIconStyleResolver.metricsFor(shape, size)
                val bodyHeight = metrics.rowCardWidth.value / metrics.shape.aspectRatio
                assertTrue("Altura do corpo deve ser positiva", bodyHeight > 0f)
                assertEquals(
                    "A proporção do corpo deve ser exatamente a da forma ativa",
                    shape.aspectRatio,
                    metrics.rowCardWidth.value / bodyHeight,
                    0.0001f,
                )
            }
        }
    }

    @Test
    fun `cartoes Gerir nos 3 temas usam largura, proporcao, forma e reserva de etiqueta iguais as apps`() {
        val files = listOf(
            "ui/themes/glass/GlassHomeCinematic.kt" to "private fun GlassHomeDockManageCard(",
            "ui/themes/material/MaterialHomeFavorites.kt" to "private fun MaterialManageFavoritesCard(",
            "ui/screens/HomeScreen.kt" to "private fun HomeManageFavoritesButton(",
        )
        for ((path, marker) in files) {
            val body = functionBody(readSource(path), marker)
            assertTrue("$path deve usar a largura real dos cartões", body.contains("iconMetrics.rowCardWidth"))
            assertTrue(
                "$path deve usar o aspectRatio real do corpo do cartão",
                body.contains("aspectRatio(iconMetrics.shape.aspectRatio)"),
            )
            assertTrue(
                "$path deve usar a mesma forma dos cartões de apps",
                body.contains("composeShape()"),
            )
            assertTrue(
                "$path deve usar o mesmo espaçamento vertical 8dp da etiqueta",
                body.contains("verticalArrangement = Arrangement.spacedBy(8.dp)"),
            )
            assertTrue(
                "$path deve reservar exatamente a altura de linha da etiqueta bodyMedium quando showLabels está ativo",
                body.contains("if (showLabels)") &&
                    body.contains("MaterialTheme.typography.bodyMedium.lineHeight.toDp()") &&
                    body.contains("Spacer(modifier = Modifier.height(labelReserve))"),
            )
            assertFalse(
                "$path não pode manter a reserva fixa antiga de 26.dp",
                body.contains("height(26.dp)"),
            )
            assertFalse(
                "$path não pode manter largura/altura fixas antigas",
                body.contains(".height(48.dp)") || body.contains(".height(84.dp)") ||
                    body.contains(".width(112.dp)") || body.contains(".width(116.dp)"),
            )
        }
    }

    @Test
    fun `LazyRow dos favoritos alinha pelo topo para coincidir topo e base do corpo com Gerir`() {
        val files = listOf(
            "ui/themes/glass/GlassHomeCinematic.kt",
            "ui/themes/material/MaterialHomeFavorites.kt",
            "ui/screens/HomeScreen.kt",
        )
        for (path in files) {
            val source = readSource(path)
            val lazyRowStart = source.indexOf("LazyRow(")
            assertTrue("$path deve conter a LazyRow dos favoritos", lazyRowStart >= 0)
            val lazyRowEnd = source.indexOf(") {", lazyRowStart)
            assertTrue("$path deve fechar os parâmetros da LazyRow", lazyRowEnd > lazyRowStart)
            val lazyRowBlock = source.substring(lazyRowStart, lazyRowEnd)
            assertTrue(
                "$path deve alinhar a LazyRow dos favoritos pelo topo",
                lazyRowBlock.contains("verticalAlignment = Alignment.Top"),
            )
            assertFalse(
                "$path não pode centrar verticalmente a LazyRow dos favoritos",
                lazyRowBlock.contains("verticalAlignment = Alignment.CenterVertically"),
            )
        }
    }

    @Test
    fun `cartao de app usa a mesma composable shape e espaçamento 8dp da etiqueta`() {
        val appCard = readSource("ui/components/PureGAppIconCard.kt")
        assertTrue(appCard.contains("verticalArrangement = Arrangement.spacedBy(8.dp)"))
        assertTrue(appCard.contains("aspectRatio(metrics.shape.aspectRatio)"))
        assertTrue(appCard.contains("val cardShape = metrics.shape.composeShape()"))
        assertTrue(appCard.contains("MaterialTheme.typography.bodyMedium.copy("))
    }
}
