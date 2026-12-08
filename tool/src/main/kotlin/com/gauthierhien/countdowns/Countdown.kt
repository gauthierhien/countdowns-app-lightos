package com.gauthierhien.countdowns

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A countdown to a local date and time, like a calendar event: it is not tied to a time zone,
 * so "25 Dec 2026 00:00" stays midnight wherever the phone is.
 */
@Serializable
data class Countdown(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    /** ISO local date-time, e.g. 2026-12-25T00:00 */
    val dateTime: String,
    val allDay: Boolean = false,
    val repeat: Repeat = Repeat.NEVER,
    /**
     * Removes itself a day after it has passed. Off when absent from the file, so countdowns
     * saved before this option existed never disappear by surprise; new ones start with it on.
     * Ignored while the countdown repeats: a repeating countdown never passes.
     */
    val deleteWhenPast: Boolean = false,
) {
    val localDateTime: LocalDateTime get() = LocalDateTime.parse(dateTime)

    /** The stored date, floored to midnight for an all-day countdown. */
    private val anchor: LocalDateTime
        get() = if (allDay) localDateTime.toLocalDate().atStartOfDay() else localDateTime

    /**
     * The first occurrence still to come (today counts for an all-day countdown). Same rule as
     * the iPhone app: one jump measured from the stored date, never from the previous
     * occurrence, so a monthly repeat on the 31st comes back to the 31st after a short month.
     */
    fun nextOccurrence(now: LocalDateTime): LocalDateTime {
        val reference = if (allDay) now.toLocalDate().atStartOfDay() else now
        val step = repeat.step ?: return anchor
        if (!anchor.isBefore(reference)) return anchor
        val (unit, period) = step
        var count = unit.between(anchor, reference) / period * period
        var next = anchor.plus(count, unit)
        var guard = 0
        while (next.isBefore(reference) && guard++ < 8) {
            count += period
            next = anchor.plus(count, unit)
        }
        return next
    }

    /** This countdown as it reads at [now]: a repeating one moved to its next occurrence. */
    fun asOf(now: LocalDateTime): Countdown =
        if (repeat == Repeat.NEVER) this else copy(dateTime = nextOccurrence(now).toString())

    /** Passed for a full day, with "delete when past" on, like the iPhone app's grace period. */
    fun isReadyForDeletion(now: LocalDateTime): Boolean =
        deleteWhenPast && repeat == Repeat.NEVER && !anchor.plusDays(1).isAfter(now)

    companion object {
        fun of(title: String, at: LocalDateTime, allDay: Boolean) = Countdown(
            title = title,
            dateTime = at.truncatedTo(ChronoUnit.MINUTES).toString(),
            allDay = allDay,
        )
    }
}

/** How a countdown repeats. Serialized with the iPhone app's raw values. */
@Serializable
enum class Repeat(val label: String, val step: Pair<ChronoUnit, Long>?) {
    @SerialName("never") NEVER("Never", null),
    @SerialName("daily") DAILY("Every Day", ChronoUnit.DAYS to 1L),
    @SerialName("weekly") WEEKLY("Every Week", ChronoUnit.WEEKS to 1L),
    @SerialName("biweekly") BIWEEKLY("Every Two Weeks", ChronoUnit.WEEKS to 2L),
    @SerialName("monthly") MONTHLY("Every Month", ChronoUnit.MONTHS to 1L),
    @SerialName("yearly") YEARLY("Every Year", ChronoUnit.YEARS to 1L),
}

/** Every countdown as it reads at [now], repeating ones on their next occurrence. */
fun List<Countdown>.asOf(now: LocalDateTime): List<Countdown> = map { it.asOf(now) }

object CountdownOrdering {
    /** All countdowns, oldest first: the order the detail arrows walk through. */
    fun chronological(items: List<Countdown>): List<Countdown> =
        items.sortedWith(compareBy({ it.localDateTime }, { it.title }))

    fun isPast(countdown: Countdown, now: LocalDateTime): Boolean =
        if (countdown.allDay) countdown.localDateTime.toLocalDate().isBefore(now.toLocalDate())
        else countdown.localDateTime.isBefore(now)

    /** The next countdown still to come, or the most recent past one when none is left. */
    fun next(items: List<Countdown>, now: LocalDateTime): Countdown? {
        val sorted = chronological(items)
        return sorted.firstOrNull { !isPast(it, now) } ?: sorted.lastOrNull()
    }

    /** For the list: upcoming soonest first, then past most recent first. */
    fun upcoming(items: List<Countdown>, now: LocalDateTime) =
        chronological(items).filterNot { isPast(it, now) }

    fun past(items: List<Countdown>, now: LocalDateTime) =
        chronological(items).filter { isPast(it, now) }.reversed()
}

/** What the detail screen shows big: a number and its unit, plus a smaller remainder. */
data class Remaining(
    val value: String,
    val unit: String,
    val detail: String?,
)

object RemainingFormatter {
    fun remaining(countdown: Countdown, now: LocalDateTime): Remaining {
        val past = CountdownOrdering.isPast(countdown, now)
        val suffix = if (past) " ago" else ""
        if (countdown.allDay) {
            val days = ChronoUnit.DAYS.between(now.toLocalDate(), countdown.localDateTime.toLocalDate())
            if (days == 0L) return Remaining("Today", "", null)
            val n = kotlin.math.abs(days)
            return Remaining(n.toString(), plural(n, "day", "days") + suffix, null)
        }
        val total = Duration.between(now.truncatedTo(ChronoUnit.MINUTES), countdown.localDateTime).abs()
        val days = total.toDays()
        val hours = total.toHoursPart().toLong()
        val minutes = total.toMinutesPart().toLong()
        return when {
            days > 0 -> Remaining(
                days.toString(),
                plural(days, "day", "days") + suffix,
                "$hours h ${"%02d".format(minutes)} min",
            )
            hours > 0 -> Remaining(
                hours.toString(),
                plural(hours, "hour", "hours") + suffix,
                "$minutes min",
            )
            minutes > 0 -> Remaining(minutes.toString(), plural(minutes, "minute", "minutes") + suffix, null)
            else -> Remaining("Now", "", null)
        }
    }

    /**
     * The two largest units left, like the iPhone list: "01 month 03 weeks", "15 hours 58 minutes".
     * All-day countdowns stop at days. An empty list means today (all day) or now.
     */
    fun twoUnits(countdown: Countdown, now: LocalDateTime): List<Pair<String, String>> {
        val target = if (countdown.allDay) countdown.localDateTime.toLocalDate().atStartOfDay() else countdown.localDateTime
        val start = if (countdown.allDay) now.toLocalDate().atStartOfDay() else now.truncatedTo(ChronoUnit.MINUTES)
        var a = minOf(start, target)
        val b = maxOf(start, target)
        val units = listOf(
            ChronoUnit.YEARS to ("year" to "years"),
            ChronoUnit.MONTHS to ("month" to "months"),
            ChronoUnit.WEEKS to ("week" to "weeks"),
            ChronoUnit.DAYS to ("day" to "days"),
            ChronoUnit.HOURS to ("hour" to "hours"),
            ChronoUnit.MINUTES to ("minute" to "minutes"),
        ).let { if (countdown.allDay) it.take(4) else it }
        val parts = units.map { (unit, names) ->
            val n = unit.between(a, b)
            a = a.plus(n, unit)
            "%02d".format(n) to plural(n, names.first, names.second)
        }
        val first = parts.indexOfFirst { it.first != "00" }
        return if (first < 0) emptyList() else parts.drop(first).take(2)
    }

    private val dateFormat = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    fun date(date: LocalDate): String = dateFormat.format(date)
    fun time(dateTime: LocalDateTime): String = timeFormat.format(dateTime)

    fun when_(countdown: Countdown): String =
        if (countdown.allDay) date(countdown.localDateTime.toLocalDate())
        else "${date(countdown.localDateTime.toLocalDate())}, ${time(countdown.localDateTime)}"

    private fun plural(n: Long, one: String, many: String) = if (n == 1L) one else many

    /** Short unit names, as on watchOS, for labels that do not fit under their figures. */
    fun shortUnit(name: String): String = SHORT_UNITS[name] ?: name

    private val SHORT_UNITS = mapOf(
        "year" to "yr", "years" to "yrs",
        "month" to "mo", "months" to "mos",
        "week" to "wk", "weeks" to "wks",
        "day" to "day", "days" to "days",
        "hour" to "hr", "hours" to "hrs",
        "minute" to "min", "minutes" to "min",
    )
}
