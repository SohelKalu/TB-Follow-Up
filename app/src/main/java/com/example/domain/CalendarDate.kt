package com.example.domain

import java.util.Calendar
import java.util.Locale

enum class DateFormatStyle(val label: String) {
    DD_MM_YYYY("16/01/2027"),
    LONG_INTL("16 Jan 2027"),
    LONG_US("Jan 16, 2027"),
    ISO("2027-01-16");

    fun next(): DateFormatStyle = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromName(name: String?): DateFormatStyle =
            entries.firstOrNull { it.name == name } ?: DD_MM_YYYY
    }
}

/**
 * Immutable, timezone-independent Gregorian calendar date compatible with minSdk 24+.
 * Uses Howard Hinnant's proleptic Gregorian civil/epoch-day algorithms so adding exact
 * day offsets (+56, +168) is immune to Daylight Saving Time transitions and leap-year edge cases.
 */
data class CalendarDate(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<CalendarDate> {

    init {
        require(month in 1..12) { "Month must be 1..12, got $month" }
        val maxDay = daysInMonth(year, month)
        require(day in 1..maxDay) { "Day must be 1..$maxDay for $year-$month, got $day" }
    }

    fun toEpochDay(): Long {
        val y = year.toLong() - if (month <= 2) 1L else 0L
        val era = (if (y >= 0L) y else y - 399L) / 400L
        val yoe = y - era * 400L // [0, 399]
        val m = month.toLong()
        val doy = (153L * (m + if (m > 2L) -3L else 9L) + 2L) / 5L + day.toLong() - 1L // [0, 365]
        val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy // [0, 146096]
        return era * 146097L + doe - 719468L
    }

    fun plusDays(days: Long): CalendarDate = fromEpochDay(toEpochDay() + days)

    fun daysUntil(other: CalendarDate): Long = other.toEpochDay() - toEpochDay()

    fun toUtcMidnightMillis(): Long = toEpochDay() * MILLIS_PER_DAY

    /**
     * Converts this date to local midnight milliseconds for CalendarContract event intents.
     */
    fun toLocalMidnightMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(year, month - 1, day, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /**
     * Returns ISO day of week: Monday = 1 .. Sunday = 7.
     */
    fun isoDayOfWeek(): Int {
        // 1970-01-01 (epochDay 0) was Thursday (4).
        val mod = ((toEpochDay() + 3L) % 7L + 7L) % 7L
        return (mod + 1L).toInt()
    }

    fun dayOfWeekName(): String = DAY_NAMES[isoDayOfWeek() - 1]

    fun shortDayOfWeekName(): String = SHORT_DAY_NAMES[isoDayOfWeek() - 1]

    fun monthName(): String = MONTH_NAMES[month - 1]

    fun shortMonthName(): String = SHORT_MONTH_NAMES[month - 1]

    fun dayOfYear(): Int {
        val startOfYear = CalendarDate(year, 1, 1).toEpochDay()
        return (toEpochDay() - startOfYear).toInt() + 1
    }

    fun totalDaysInYear(): Int = if (isLeapYear(year)) 366 else 365

    /**
     * Computes ISO-8601 week number (1..53).
     */
    fun isoWeekNumber(): Int {
        val dow = isoDayOfWeek()
        val thursday = plusDays((4 - dow).toLong())
        val firstJan = CalendarDate(thursday.year, 1, 1)
        val dayDiff = thursday.toEpochDay() - firstJan.toEpochDay()
        return (dayDiff / 7L).toInt() + 1
    }

    fun format(style: DateFormatStyle): String = when (style) {
        DateFormatStyle.DD_MM_YYYY -> formatDdMmYyyy()
        DateFormatStyle.LONG_INTL -> "$day ${monthName()} $year"
        DateFormatStyle.LONG_US -> "${monthName()} $day, $year"
        DateFormatStyle.ISO -> formatIso()
    }

    fun formatCompact(style: DateFormatStyle = DateFormatStyle.DD_MM_YYYY): String = when (style) {
        DateFormatStyle.DD_MM_YYYY -> formatDdMmYyyy()
        DateFormatStyle.LONG_INTL -> "$day ${shortMonthName()} $year"
        DateFormatStyle.LONG_US -> "${shortMonthName()} $day, $year"
        DateFormatStyle.ISO -> formatIso()
    }

    fun formatDdMmYyyy(): String = String.format(Locale.US, "%02d/%02d/%04d", day, month, year)

    fun formatReadableDmy(): String = "$day ${shortMonthName()} $year"

    fun formatIso(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    override fun compareTo(other: CalendarDate): Int = toEpochDay().compareTo(other.toEpochDay())

    companion object {
        const val MILLIS_PER_DAY = 86_400_000L
        const val MIN_SUPPORTED_YEAR = 1900
        const val MAX_SUPPORTED_YEAR = 2199

        private val MONTH_NAMES = arrayOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )

        private val SHORT_MONTH_NAMES = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )

        private val DAY_NAMES = arrayOf(
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
        )

        private val SHORT_DAY_NAMES = arrayOf(
            "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"
        )

        fun isLeapYear(year: Int): Boolean =
            (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> 0
        }

        fun fromEpochDay(epochDay: Long): CalendarDate {
            val z = epochDay + 719468L
            val era = (if (z >= 0L) z else z - 146096L) / 146097L
            val doe = z - era * 146097L // [0, 146096]
            val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L // [0, 399]
            val y = yoe + era * 400L
            val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L) // [0, 365]
            val mp = (5L * doy + 2L) / 153L // [0, 11]
            val d = doy - (153L * mp + 2L) / 5L + 1L // [1, 31]
            val m = mp + if (mp < 10L) 3L else -9L // [1, 12]
            val finalYear = y + if (m <= 2L) 1L else 0L
            return CalendarDate(finalYear.toInt(), m.toInt(), d.toInt())
        }

        fun fromUtcMidnightMillis(utcMillis: Long): CalendarDate {
            val epochDay = Math.floorDiv(utcMillis, MILLIS_PER_DAY)
            return fromEpochDay(epochDay)
        }

        fun today(): CalendarDate {
            val cal = Calendar.getInstance()
            return CalendarDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }
    }
}
