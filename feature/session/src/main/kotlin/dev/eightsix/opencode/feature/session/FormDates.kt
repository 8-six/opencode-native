package dev.eightsix.opencode.feature.session

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Wire values for the `date`, `time` and `date-time` form formats. */
object FormDates {
    /** A date picker result (UTC midnight in milliseconds) as `yyyy-MM-dd`. */
    fun date(utcMillis: Long): String =
        Instant
            .ofEpochMilli(utcMillis)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
            .toString()

    fun time(
        hour: Int,
        minute: Int,
    ): String = "%02d:%02d:00".format(hour, minute)

    /** The picked local date and time as an ISO instant (UTC). */
    fun dateTime(
        date: String,
        hour: Int,
        minute: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String =
        LocalDate
            .parse(date)
            .atTime(LocalTime.of(hour, minute))
            .atZone(zone)
            .toInstant()
            .toString()
}
