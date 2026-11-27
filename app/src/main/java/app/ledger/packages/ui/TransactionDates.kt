package app.ledger.packages.ui

import java.util.Calendar
import java.util.TimeZone

/** Pure editor projection; never reads storage or changes time unless a date is chosen. */
internal object TransactionDates {
    fun onSelectedDate(original: Long, year: Int, month: Int, day: Int,
                       timeZone: TimeZone = TimeZone.getDefault()): Long {
        val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = original }
        // Keep the exact instant, including the later occurrence of a DST overlap.
        if (calendar.get(Calendar.YEAR) == year && calendar.get(Calendar.MONTH) == month &&
            calendar.get(Calendar.DAY_OF_MONTH) == day) return original
        calendar.set(year, month, day)
        return calendar.timeInMillis
    }
}
