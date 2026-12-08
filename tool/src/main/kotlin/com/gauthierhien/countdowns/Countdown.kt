package com.gauthierhien.countdowns

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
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
) {
    val localDateTime: LocalDateTime get() = LocalDateTime.parse(dateTime)

    companion object {
        fun of(title: String, at: LocalDateTime, allDay: Boolean) = Countdown(
            title = title,
            dateTime = at.truncatedTo(ChronoUnit.MINUTES).toString(),
            allDay = allDay,
        )
    }
}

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

    private val dateFormat = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    fun date(date: LocalDate): String = dateFormat.format(date)
    fun time(dateTime: LocalDateTime): String = timeFormat.format(dateTime)

    fun when_(countdown: Countdown): String =
        if (countdown.allDay) date(countdown.localDateTime.toLocalDate())
        else "${date(countdown.localDateTime.toLocalDate())}, ${time(countdown.localDateTime)}"

    private fun plural(n: Long, one: String, many: String) = if (n == 1L) one else many
}
