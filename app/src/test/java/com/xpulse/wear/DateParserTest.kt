package com.xpulse.wear

import com.xpulse.wear.data.parser.DateParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class DateParserTest {
    @Test
    fun parsesIsoAndRfcDates() {
        val iso = DateParser.parseToMillis("2026-12-27T18:00:00Z", 0L)
        val rfc = DateParser.parseToMillis("Sun, 27 Dec 2026 18:00:00 GMT", 0L)
        assertTrue(iso > 0L)
        assertEquals(iso, rfc)
    }

    @Test
    fun parsesUnixSeconds() {
        val millis = DateParser.parseToMillis("1700000000", 0L)
        assertEquals(1_700_000_000_000L, millis)
    }

    @Test
    fun formatsRelativeTimeByLocale() {
        val now = 1_700_000_000_000L
        val ptBr = Locale.forLanguageTag("pt-BR")
        assertEquals("agora", DateParser.formatRelativeLocalized(now - 20_000L, now, ptBr))
        assertEquals("now", DateParser.formatRelativeLocalized(now - 20_000L, now, Locale.US))
        assertEquals("5m", DateParser.formatRelativeLocalized(now - 5 * 60_000L, now, ptBr))
        assertEquals("2h", DateParser.formatRelativeLocalized(now - 2 * 3_600_000L, now, Locale.US))
        assertEquals("3d", DateParser.formatRelativeLocalized(now - 3 * 86_400_000L, now, Locale.US))
    }
}
