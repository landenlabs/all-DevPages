package com.landenlabs.all_devpages.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.abs

/** "+05:30" / "-05:00" / "+00:00" (never "Z"). */
fun formatOffset(o: ZoneOffset): String {
    val s = o.totalSeconds
    val h = abs(s) / 3600; val m = (abs(s) % 3600) / 60
    return "%s%02d:%02d".format(if (s < 0) "-" else "+", h, m)
}

/** One clock change: daylight saving starts (spring forward) or ends (fall back). */
data class ClockChange(
    val instant: Instant,
    /** Local wall-clock time just before / after the change, e.g. 02:00 -> 03:00. */
    val localBefore: LocalDateTime,
    val localAfter: LocalDateTime,
    val offsetBefore: ZoneOffset,
    val offsetAfter: ZoneOffset,
    /** True when daylight saving time is in effect after this change. */
    val toDaylight: Boolean,
) {
    val year: Int get() = localBefore.year
}

/** All offset changes in [years] for [zone], in time order. Empty for zones without DST. */
fun clockChanges(zone: ZoneId, years: IntRange): List<ClockChange> {
    val rules = zone.rules
    val start = ZonedDateTime.of(years.first, 1, 1, 0, 0, 0, 0, zone).toInstant().minusSeconds(1)
    val end = ZonedDateTime.of(years.last + 1, 1, 1, 0, 0, 0, 0, zone).toInstant()
    val out = mutableListOf<ClockChange>()
    var t = rules.nextTransition(start)
    while (t != null && t.instant < end) {
        out += ClockChange(t.instant, t.dateTimeBefore, t.dateTimeAfter, t.offsetBefore, t.offsetAfter, rules.isDaylightSavings(t.instant))
        t = rules.nextTransition(t.instant)
    }
    return out
}
