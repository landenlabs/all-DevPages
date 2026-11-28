package com.landenlabs.all_devpages.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class TimeZonesTest {
    @Test fun offsetFormat() {
        assertEquals("-05:00", formatOffset(ZoneOffset.ofHours(-5)))
        assertEquals("+05:30", formatOffset(ZoneOffset.ofHoursMinutes(5, 30)))
        assertEquals("+00:00", formatOffset(ZoneOffset.UTC))
        assertEquals("-03:30", formatOffset(ZoneOffset.ofHoursMinutes(-3, -30)))
    }

    /** US rules: second Sunday of March, first Sunday of November, at 02:00 local. */
    @Test fun newYork2026and2027() {
        val c = clockChanges(ZoneId.of("America/New_York"), 2026..2027)
        assertEquals(4, c.size)
        assertEquals(LocalDateTime.of(2026, 3, 8, 2, 0), c[0].localBefore); assertTrue(c[0].toDaylight)
        assertEquals(LocalDateTime.of(2026, 3, 8, 3, 0), c[0].localAfter)
        assertEquals(LocalDateTime.of(2026, 11, 1, 2, 0), c[1].localBefore); assertTrue(!c[1].toDaylight)
        assertEquals(LocalDateTime.of(2027, 3, 14, 2, 0), c[2].localBefore)
        assertEquals(LocalDateTime.of(2027, 11, 7, 2, 0), c[3].localBefore)
        assertEquals("-05:00", formatOffset(c[0].offsetBefore)); assertEquals("-04:00", formatOffset(c[0].offsetAfter))
    }

    /** EU rules: last Sunday of March / October at 01:00 UTC. */
    @Test fun london2026() {
        val c = clockChanges(ZoneId.of("Europe/London"), 2026..2026)
        assertEquals(LocalDateTime.of(2026, 3, 29, 1, 0), c[0].localBefore)
        assertEquals(LocalDateTime.of(2026, 10, 25, 2, 0), c[1].localBefore)
    }

    @Test fun zonesWithoutDst() {
        assertTrue(clockChanges(ZoneId.of("Asia/Tokyo"), 2026..2027).isEmpty())
        assertTrue(clockChanges(ZoneId.of("UTC"), 2026..2027).isEmpty())
    }
}
