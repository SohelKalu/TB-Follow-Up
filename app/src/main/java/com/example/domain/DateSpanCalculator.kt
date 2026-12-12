package com.example.domain

data class DateSpanCalculation(
    val startDate: CalendarDate,
    val dateAfter56Days: CalendarDate,
    val dateAfter168Days: CalendarDate
) {
    /**
     * Normalized progress (0f..1f) of [referenceDate] along the 0..168 day span,
     * or null if [referenceDate] falls outside the span.
     */
    fun progressFractionFor(referenceDate: CalendarDate): Float? {
        val elapsed = startDate.daysUntil(referenceDate)
        return if (elapsed in 0L..OFFSET_LONG_DAYS) {
            elapsed.toFloat() / OFFSET_LONG_DAYS.toFloat()
        } else {
            null
        }
    }

    companion object {
        const val OFFSET_SHORT_DAYS = 56L
        const val OFFSET_LONG_DAYS = 168L
        const val INTERVAL_BETWEEN_MILESTONES_DAYS = 112L
    }
}

object DateSpanCalculator {
    fun calculate(startDate: CalendarDate): DateSpanCalculation = DateSpanCalculation(
        startDate = startDate,
        dateAfter56Days = startDate.plusDays(DateSpanCalculation.OFFSET_SHORT_DAYS),
        dateAfter168Days = startDate.plusDays(DateSpanCalculation.OFFSET_LONG_DAYS)
    )
}
