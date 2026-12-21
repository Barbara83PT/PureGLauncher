package io.pureg.launcher.feature.seasonal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SeasonalBadgeResolverTest {

    @Test
    fun `todas as 15 janelas sazonais e dias fora de janela`() {
        val north = 38.7
        assertEquals(SeasonalBadge.CHRISTMAS, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 12, 15), north, "pt-PT"))
        assertEquals(SeasonalBadge.CHRISTMAS, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 12, 26), north, "pt-PT"))
        assertEquals(SeasonalBadge.NEW_YEAR, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 12, 31), north, "pt-PT"))
        assertEquals(SeasonalBadge.NEW_YEAR, SeasonalBadgeResolver.resolve(LocalDate.of(2027, 1, 2), north, "pt-PT"))
        assertEquals(SeasonalBadge.LUNAR_NEW_YEAR, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 2, 17), north, "zh-CN"))
        assertEquals(SeasonalBadge.EASTER, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 4, 5), north, "pt-PT"))
        assertEquals(SeasonalBadge.HALLOWEEN, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 10, 31), north, "pt-PT"))
        assertEquals(SeasonalBadge.VALENTINES, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 2, 14), north, "pt-PT"))
        assertEquals(SeasonalBadge.CARNIVAL, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 2, 17), north, "pt-PT"))
        assertEquals(SeasonalBadge.WOMENS_DAY, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 3, 8), north, "pt-PT"))
        assertEquals(SeasonalBadge.EARTH_DAY, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 4, 22), north, "pt-PT"))
        assertEquals(SeasonalBadge.MOON_DAY, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 7, 20), north, "pt-PT"))
        assertEquals(SeasonalBadge.PERSEIDS, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 8, 12), north, "pt-PT"))
        assertEquals(SeasonalBadge.SPRING, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 3, 21), north, "pt-PT"))
        assertEquals(SeasonalBadge.SUMMER, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 6, 21), north, "pt-PT"))
        assertEquals(SeasonalBadge.AUTUMN, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 9, 23), north, "pt-PT"))
        assertEquals(SeasonalBadge.WINTER, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 12, 28), north, "pt-PT"))

        // Dias fora de janela devem devolver null
        assertNull(SeasonalBadgeResolver.resolve(LocalDate.of(2026, 1, 15), north, "pt-PT"))
        assertNull(SeasonalBadgeResolver.resolve(LocalDate.of(2026, 5, 10), north, "pt-PT"))
        assertNull(SeasonalBadgeResolver.resolve(LocalDate.of(2026, 11, 15), north, "pt-PT"))
        assertNull(SeasonalBadgeResolver.resolve(LocalDate.of(2026, 12, 30), north, "pt-PT"))
    }

    @Test
    fun `calculo offline da Pascoa e Carnaval em 2026, 2027 e 2028`() {
        // 2026: Páscoa 5 Abr (Sexta Santa 3 Abr), Carnaval 15–17 Fev
        assertEquals(LocalDate.of(2026, 4, 5), SeasonalBadgeResolver.computeEasterSunday(2026))
        assertEquals(SeasonalBadge.EASTER, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 4, 3), 38.7, "pt-PT"))
        assertEquals(SeasonalBadge.CARNIVAL, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 2, 15), 38.7, "pt-PT"))
        assertEquals(SeasonalBadge.CARNIVAL, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 2, 17), 38.7, "pt-PT"))

        // 2027: Páscoa 28 Mar (Sexta Santa 26 Mar), Carnaval 7–9 Fev
        assertEquals(LocalDate.of(2027, 3, 28), SeasonalBadgeResolver.computeEasterSunday(2027))
        assertEquals(SeasonalBadge.EASTER, SeasonalBadgeResolver.resolve(LocalDate.of(2027, 3, 26), 38.7, "pt-PT"))
        assertEquals(SeasonalBadge.CARNIVAL, SeasonalBadgeResolver.resolve(LocalDate.of(2027, 2, 9), 38.7, "pt-PT"))

        // 2028: Páscoa 16 Abr (Sexta Santa 14 Abr), Carnaval 27–29 Fev
        assertEquals(LocalDate.of(2028, 4, 16), SeasonalBadgeResolver.computeEasterSunday(2028))
        assertEquals(SeasonalBadge.EASTER, SeasonalBadgeResolver.resolve(LocalDate.of(2028, 4, 14), 38.7, "pt-PT"))
        assertEquals(SeasonalBadge.CARNIVAL, SeasonalBadgeResolver.resolve(LocalDate.of(2028, 2, 29), 38.7, "pt-PT"))
    }

    @Test
    fun `inversao automatica das 4 estacoes entre Hemisferio Norte, Sul e fallback null`() {
        // Hemisfério Norte (Lisboa: 38.7) e fallback (latitude == null)
        for (lat in listOf<Double?>(38.7, null)) {
            assertEquals(SeasonalBadge.SPRING, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 3, 20), lat, "pt-PT"))
            assertEquals(SeasonalBadge.SUMMER, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 6, 22), lat, "pt-PT"))
            assertEquals(SeasonalBadge.AUTUMN, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 9, 22), lat, "pt-PT"))
            assertEquals(SeasonalBadge.WINTER, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 12, 27), lat, "pt-PT"))
        }

        // Hemisfério Sul (São Paulo: -23.5)
        val south = -23.5
        assertEquals(SeasonalBadge.AUTUMN, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 3, 20), south, "pt-BR"))
        assertEquals(SeasonalBadge.WINTER, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 6, 22), south, "pt-BR"))
        assertEquals(SeasonalBadge.SPRING, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 9, 22), south, "pt-BR"))
        assertEquals(SeasonalBadge.SUMMER, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 12, 27), south, "pt-BR"))
    }

    @Test
    fun `filtro de locale do Ano Novo Lunar apenas para zh, ko e vi`() {
        val lnyDay1 = LocalDate.of(2026, 2, 17)
        val lnyDay3 = LocalDate.of(2026, 2, 19)
        val lnyDay4 = LocalDate.of(2026, 2, 20)

        assertEquals(SeasonalBadge.LUNAR_NEW_YEAR, SeasonalBadgeResolver.resolve(lnyDay1, 38.7, "zh-CN"))
        assertEquals(SeasonalBadge.LUNAR_NEW_YEAR, SeasonalBadgeResolver.resolve(lnyDay3, 38.7, "ko-KR"))
        assertEquals(SeasonalBadge.LUNAR_NEW_YEAR, SeasonalBadgeResolver.resolve(lnyDay1, 38.7, "vi-VN"))
        assertNull(SeasonalBadgeResolver.resolve(lnyDay4, 38.7, "zh-CN"))

        // Em 2026-02-19 não há Carnaval nem Namorados: pt-PT e en-US devolvem null
        assertNull(SeasonalBadgeResolver.resolve(lnyDay3, 38.7, "pt-PT"))
        assertNull(SeasonalBadgeResolver.resolve(lnyDay3, 38.7, "en-US"))
    }

    @Test
    fun `prioridade em sobreposicoes respeita ordem oficial`() {
        // 2026-02-17: Ano Novo Lunar (zh-CN) vence Carnaval; em pt-PT aparece Carnaval
        assertEquals(SeasonalBadge.LUNAR_NEW_YEAR, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 2, 17), 38.7, "zh-CN"))
        assertEquals(SeasonalBadge.CARNIVAL, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 2, 17), 38.7, "pt-PT"))

        // 2029-02-13: Carnaval (11-13 Fev, Páscoa 1 Abr) sobrepõe-se a Namorados (13-14 Fev) -> VALENTINES vence CARNIVAL;
        // e em zh-CN (Ano Novo Lunar 2029-02-13) -> LUNAR_NEW_YEAR vence VALENTINES
        assertEquals(SeasonalBadge.VALENTINES, SeasonalBadgeResolver.resolve(LocalDate.of(2029, 2, 13), 38.7, "pt-PT"))
        assertEquals(SeasonalBadge.LUNAR_NEW_YEAR, SeasonalBadgeResolver.resolve(LocalDate.of(2029, 2, 13), 38.7, "zh-CN"))

        // 2008-03-22: Sábado Santo (Páscoa 23 Mar) sobrepõe-se ao Equinócio de Março (20-22 Mar) -> EASTER vence SPRING
        assertEquals(SeasonalBadge.EASTER, SeasonalBadgeResolver.resolve(LocalDate.of(2008, 3, 22), 38.7, "pt-PT"))

        // 26 Dez -> CHRISTMAS; 27 Dez -> WINTER (Norte) / SUMMER (Sul)
        assertEquals(SeasonalBadge.CHRISTMAS, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 12, 26), 38.7, "pt-PT"))
        assertEquals(SeasonalBadge.WINTER, SeasonalBadgeResolver.resolve(LocalDate.of(2026, 12, 27), 38.7, "pt-PT"))
    }
}
