package io.pureg.launcher.feature.personalmessage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PersonalMessageParserTest {

    @Test
    fun `normalizeFeedUrl remove commit hash de Gist e exige HTTPS`() {
        val rawWithCommit =
            "  https://gist.githubusercontent.com/exemplo/abc123def456/raw/0123456789abcdef0123456789abcdef01234567/mensagens.txt  "
        assertEquals(
            "https://gist.githubusercontent.com/exemplo/abc123def456/raw/mensagens.txt",
            PersonalMessageParser.normalizeFeedUrl(rawWithCommit),
        )

        val alreadyLatest =
            "https://gist.githubusercontent.com/exemplo/abc123def456/raw/mensagens.txt"
        assertEquals(
            alreadyLatest,
            PersonalMessageParser.normalizeFeedUrl(alreadyLatest),
        )

        val genericHttps = "https://example.com/public/notas.txt"
        assertEquals(genericHttps, PersonalMessageParser.normalizeFeedUrl(genericHttps))

        assertNull(PersonalMessageParser.normalizeFeedUrl("http://gist.githubusercontent.com/exemplo/id/raw/notas.txt"))
        assertNull(PersonalMessageParser.normalizeFeedUrl("http://example.com/notas.txt"))
        assertNull(PersonalMessageParser.normalizeFeedUrl("gist.githubusercontent.com/exemplo/id/raw/notas.txt"))
        assertNull(PersonalMessageParser.normalizeFeedUrl("   "))
    }

    @Test
    fun `parseFeed tolera BOM espacos comentarios e linhas vazias sem vazar metadados`() {
        val raw = """
            |${'\uFEFF'}
            |# Comentário inicial
            |   --- Separador visual ---
            |AVISO:   Nota de exemplo 1
            |aviso : Nota de exemplo 2
            |AVISO:
            |SURPRESA:
            |data 25-11 : Mensagem de data especial
            |DATA 01/01: Mensagem de ano novo
            |DATA 99-99: Data inválida ignorada
            |
            |   Primeira mensagem diária de exemplo
            |Segunda mensagem diária de exemplo   
        """.trimMargin()

        val parsed = PersonalMessageParser.parseFeed(raw)

        assertEquals(listOf("Nota de exemplo 1", "Nota de exemplo 2"), parsed.prompts)
        assertNull(parsed.surpriseRaw)
        assertEquals(2, parsed.specialDateEntries.size)
        assertEquals(
            listOf(
                "Primeira mensagem diária de exemplo",
                "Segunda mensagem diária de exemplo",
            ),
            parsed.dailyMessages,
        )
    }

    @Test
    fun `avisos rodam com deslocacao por ciclo mesmo quando mensagens sao multiplo de avisos`() {
        val prompts = (0 until 30).map { "Aviso $it" }
        val dailyMessages = (0 until 90).map { "Mensagem $it" }
        val feed = ParsedPersonalMessageFeed(
            prompts = prompts,
            dailyMessages = dailyMessages,
        )

        val day10 = LocalDate.of(2026, 1, 10)
        val day100 = day10.plusDays(90)
        val day190 = day10.plusDays(180)

        val resolvedDay10 = PersonalMessageParser.resolveForDate(feed, day10)!!
        val resolvedDay100 = PersonalMessageParser.resolveForDate(feed, day100)!!
        val resolvedDay190 = PersonalMessageParser.resolveForDate(feed, day190)!!

        // A mesma mensagem repete-se ao fim de 90 e 180 dias...
        assertEquals("Mensagem 10", resolvedDay10.messageText)
        assertEquals("Mensagem 10", resolvedDay100.messageText)
        assertEquals("Mensagem 10", resolvedDay190.messageText)

        // ...mas o aviso muda em cada ciclo graças a (dayOfYear + dayOfYear / prompts.size) % prompts.size
        assertEquals("Aviso 10", resolvedDay10.promptText)
        assertEquals("Aviso 13", resolvedDay100.promptText)
        assertEquals("Aviso 16", resolvedDay190.promptText)
    }

    @Test
    fun `respeita prioridade estrita SURPRESA maior que DATA DD-MM maior que diaria e fallback sem aviso`() {
        val feed = PersonalMessageParser.parseFeed(
            """
            SURPRESA: Mensagem surpresa prioritária
            DATA 25-11: Mensagem de data especial
            Mensagem diária normal
            """.trimIndent(),
        )

        val today = LocalDate.of(2026, 11, 25)
        val withSurprise = PersonalMessageParser.resolveForDate(
            feed = feed,
            date = today,
            fallbackPrompt = "Tens uma nova mensagem hoje",
        )!!
        assertEquals(PersonalMessageSource.SURPRISE, withSurprise.source)
        assertEquals("Tens uma nova mensagem hoje", withSurprise.promptText)
        assertEquals("Mensagem surpresa prioritária", withSurprise.messageText)

        val withoutSurprise = feed.copy(surpriseRaw = null)
        val withSpecialDate = PersonalMessageParser.resolveForDate(withoutSurprise, today)!!
        assertEquals(PersonalMessageSource.SPECIAL_DATE, withSpecialDate.source)
        assertEquals("Mensagem de data especial", withSpecialDate.messageText)

        val otherDay = LocalDate.of(2026, 11, 26)
        val dailyOnly = PersonalMessageParser.resolveForDate(withoutSurprise, otherDay)!!
        assertEquals(PersonalMessageSource.DAILY, dailyOnly.source)
        assertEquals("Mensagem diária normal", dailyOnly.messageText)
    }

    @Test
    fun `separador pipe define aviso especifico e mensagem em qualquer origem`() {
        val feed = PersonalMessageParser.parseFeed(
            """
            AVISO: Aviso geral rotativo
            SURPRESA: Aviso surpresa | Texto completo da surpresa com | extra
            DATA 10-05: Aviso da data | Mensagem da data especial
            Aviso específico diário | Mensagem diária personalizada
            """.trimIndent(),
        )

        val surpriseResolved = PersonalMessageParser.resolveForDate(feed, LocalDate.of(2026, 5, 10))!!
        assertEquals("Aviso surpresa", surpriseResolved.promptText)
        assertEquals("Texto completo da surpresa com | extra", surpriseResolved.messageText)
        assertTrue(surpriseResolved.isCustomPrompt)

        val dateResolved = PersonalMessageParser.resolveForDate(
            feed.copy(surpriseRaw = null),
            LocalDate.of(2026, 5, 10),
        )!!
        assertEquals("Aviso da data", dateResolved.promptText)
        assertEquals("Mensagem da data especial", dateResolved.messageText)
        assertTrue(dateResolved.isCustomPrompt)

        val dailyResolved = PersonalMessageParser.resolveForDate(
            feed.copy(surpriseRaw = null),
            LocalDate.of(2026, 5, 11),
        )!!
        assertEquals("Aviso específico diário", dailyResolved.promptText)
        assertEquals("Mensagem diária personalizada", dailyResolved.messageText)
        assertTrue(dailyResolved.isCustomPrompt)
    }

    @Test
    fun `assinatura fecha automaticamente em novo dia e ao alterar SURPRESA`() {
        val dailyFeed = PersonalMessageParser.parseFeed(
            """
            AVISO: Aviso único
            Mensagem única diária
            """.trimIndent(),
        )
        val day1 = LocalDate.of(2026, 6, 1)
        val day2 = LocalDate.of(2026, 6, 2)

        val day1Resolved = PersonalMessageParser.resolveForDate(dailyFeed, day1)!!
        val day2Resolved = PersonalMessageParser.resolveForDate(dailyFeed, day2)!!

        // Mesmo aviso e mesma mensagem, mas data yyyy-MM-dd mudou -> volta a fechado
        assertNotEquals(day1Resolved.signature, day2Resolved.signature)
        assertFalse(day2Resolved.signature == day1Resolved.signature)

        val surpriseFeedA = PersonalMessageParser.parseFeed("SURPRESA: Surpresa A")
        val surpriseA1 = PersonalMessageParser.resolveForDate(surpriseFeedA, day1)!!
        val surpriseA2 = PersonalMessageParser.resolveForDate(surpriseFeedA, day2)!!
        assertEquals(surpriseA1.signature, surpriseA2.signature)

        val surpriseFeedB = PersonalMessageParser.parseFeed("SURPRESA: Surpresa B")
        val surpriseB = PersonalMessageParser.resolveForDate(surpriseFeedB, day2)!!
        assertNotEquals(surpriseA1.signature, surpriseB.signature)
        assertNotNull(surpriseB.signature)
    }
}
