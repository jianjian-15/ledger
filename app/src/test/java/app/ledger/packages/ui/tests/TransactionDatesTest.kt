package app.ledger.packages.ui.tests

import app.ledger.packages.ui.TransactionDates
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.util.Calendar
import java.util.TimeZone

class TransactionDatesTest {
    @Test fun choosingSameDatePreservesMillisExactly() {
        val original = Instant.parse("2026-11-26T15:28:37.123Z").toEpochMilli()
        assertEquals(original, TransactionDates.onSelectedDate(original, 2026, Calendar.NOVEMBER, 26, TimeZone.getTimeZone("UTC")))
    }
    @Test fun choosingEarlierDatePreservesTimeOfDayAndMillis() {
        val original = Instant.parse("2026-11-26T15:28:37.123Z").toEpochMilli()
        assertEquals(Instant.parse("2024-02-29T15:28:37.123Z").toEpochMilli(),
            TransactionDates.onSelectedDate(original, 2024, Calendar.FEBRUARY, 29, TimeZone.getTimeZone("UTC")))
    }
    @Test fun dateIsChosenInLocalZoneRatherThanUtc() {
        val original = Instant.parse("2026-11-26T18:28:37.123Z").toEpochMilli()
        assertEquals(Instant.parse("2026-11-24T18:28:37.123Z").toEpochMilli(),
            TransactionDates.onSelectedDate(original, 2026, Calendar.NOVEMBER, 25, TimeZone.getTimeZone("Asia/Shanghai")))
    }
    @Test fun sameDateKeepsLaterDstOverlapInstant() {
        val original = Instant.parse("2026-11-01T06:30:00.123Z").toEpochMilli()
        assertEquals(original, TransactionDates.onSelectedDate(original, 2026, Calendar.NOVEMBER, 1, TimeZone.getTimeZone("America/New_York")))
    }
}
