package dev.eightsix.opencode.feature.session

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class FormDatesTest {
    @Test
    fun dateUsesUtcDay() {
        val midnight =
            java.time.LocalDate
                .of(2026, 12, 12)
                .atStartOfDay(java.time.ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        assertEquals("2026-12-12", FormDates.date(midnight))
    }

    @Test
    fun timeIsPadded() {
        assertEquals("07:05:00", FormDates.time(7, 5))
    }

    @Test
    fun dateTimeConvertsToUtc() {
        assertEquals("2026-12-12T13:30:00Z", FormDates.dateTime("2026-12-12", 10, 30, ZoneId.of("America/Sao_Paulo")))
    }
}
