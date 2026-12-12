package com.example

import com.example.domain.CalendarDate
import com.example.domain.DateFormatStyle
import com.example.domain.DateSpanCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DateSpanCalculatorTest {

    @Test
    fun calculatesExact56And168DaysAcrossYearBoundary() {
        val start = CalendarDate(2026, 11, 21) // Saturday
        val result = DateSpanCalculator.calculate(start)

        // +56 days: Nov has 30 (9 left), Dec has 31 (40), Jan 16 (56)
        assertEquals(CalendarDate(2027, 1, 16), result.dateAfter56Days)
        // +168 days: Jan remaining 15 (71), Feb 28 (99), Mar 31 (130), Apr 30 (160), May 8 (168)
        assertEquals(CalendarDate(2027, 5, 8), result.dateAfter168Days)

        // Both 56 (8w) and 168 (24w) are exact multiples of 7 -> same weekday
        assertEquals("Saturday", start.dayOfWeekName())
        assertEquals("Saturday", result.dateAfter56Days.dayOfWeekName())
        assertEquals("Saturday", result.dateAfter168Days.dayOfWeekName())
    }

    @Test
    fun calculatesExactDatesAcrossLeapYearFebruary29() {
        // 2024 is a leap year (Feb has 29 days)
        val start = CalendarDate(2024, 1, 15) // Monday
        val result = DateSpanCalculator.calculate(start)

        // Jan remaining 16 + Feb 29 = 45 -> Mar 11 = +56
        assertEquals(CalendarDate(2024, 3, 11), result.dateAfter56Days)
        // Mar remaining 20 (76) + Apr 30 (106) + May 31 (137) + Jun 30 (167) + Jul 1 (168)
        assertEquals(CalendarDate(2024, 7, 1), result.dateAfter168Days)
        assertEquals("Monday", result.dateAfter56Days.dayOfWeekName())
        assertEquals("Monday", result.dateAfter168Days.dayOfWeekName())
    }

    @Test
    fun calculatesFromLeapDayItself() {
        val leapDay = CalendarDate(2024, 2, 29) // Thursday
        val result = DateSpanCalculator.calculate(leapDay)

        // Mar 31 + Apr 25 = 56
        assertEquals(CalendarDate(2024, 4, 25), result.dateAfter56Days)
        // Apr rem 5 (61) + May 31 (92) + Jun 30 (122) + Jul 31 (153) + Aug 15 (168)
        assertEquals(CalendarDate(2024, 8, 15), result.dateAfter168Days)
        assertEquals("Thursday", leapDay.dayOfWeekName())
        assertEquals("Thursday", result.dateAfter56Days.dayOfWeekName())
        assertEquals("Thursday", result.dateAfter168Days.dayOfWeekName())
    }

    @Test
    fun leapYearRulesHandleCenturyExceptions() {
        assertTrue(CalendarDate.isLeapYear(2000))
        assertTrue(CalendarDate.isLeapYear(2024))
        assertFalse(CalendarDate.isLeapYear(1900))
        assertFalse(CalendarDate.isLeapYear(2100))
        assertEquals(29, CalendarDate.daysInMonth(2024, 2))
        assertEquals(28, CalendarDate.daysInMonth(2100, 2))
    }

    @Test
    fun utcMillisRoundTripMatchesMaterialDatePickerContract() {
        val dates = listOf(
            CalendarDate(1970, 1, 1),
            CalendarDate(1969, 12, 31),
            CalendarDate(2024, 2, 29),
            CalendarDate(2026, 11, 21),
            CalendarDate(2099, 12, 31)
        )
        dates.forEach { date ->
            val millis = date.toUtcMidnightMillis()
            assertEquals(date, CalendarDate.fromUtcMidnightMillis(millis))
        }
    }

    @Test
    fun progressFractionTracksTodayInsideAndOutsideSpan() {
        val start = CalendarDate(2026, 1, 1)
        val calc = DateSpanCalculator.calculate(start)

        assertEquals(0f, calc.progressFractionFor(start)!!, 0.0001f)
        assertEquals(1f / 3f, calc.progressFractionFor(calc.dateAfter56Days)!!, 0.0001f)
        assertEquals(1f, calc.progressFractionFor(calc.dateAfter168Days)!!, 0.0001f)
        assertNull(calc.progressFractionFor(start.plusDays(-1)))
        assertNull(calc.progressFractionFor(calc.dateAfter168Days.plusDays(1)))
    }

    @Test
    fun formattingMatchesAllDisplayStyles() {
        val date = CalendarDate(2027, 1, 16)
        assertEquals("16/01/2027", date.format(DateFormatStyle.DD_MM_YYYY))
        assertEquals("January 16, 2027", date.format(DateFormatStyle.LONG_US))
        assertEquals("16 January 2027", date.format(DateFormatStyle.LONG_INTL))
        assertEquals("2027-01-16", date.format(DateFormatStyle.ISO))
    }
}
