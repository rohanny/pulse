package com.example.ui.screens

import com.example.model.todayDateKey
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class HydrationDashboardTest {
    @Test fun streakIncludesMoreThanOneMonthAndKeepsYesterdayUntilTodayIsComplete() {
        val date = Calendar.getInstance()
        val now = date.timeInMillis
        val totals = mutableMapOf<String, Long>()
        repeat(42) {
            date.add(Calendar.DATE, -1)
            totals[todayDateKey(date.timeInMillis)] = 2500L
        }
        assertEquals(42, computeStreakDays(totals, 2500, now))
        totals[todayDateKey(now)] = 2500L
        assertEquals(43, computeStreakDays(totals, 2500, now))
        date.timeInMillis = now
        date.add(Calendar.DATE, -2)
        totals[todayDateKey(date.timeInMillis)] = 100L
        assertEquals(2, computeStreakDays(totals, 2500, now))
    }

    @Test fun datePickerPreservesLocalDateOnBothSidesOfUtc() {
        val utc = TimeZone.getTimeZone("UTC")
        for (id in listOf("Asia/Kolkata", "America/Los_Angeles")) {
            val zone = TimeZone.getTimeZone(id)
            val local = Calendar.getInstance(zone).apply {
                clear()
                set(2026, Calendar.MARCH, 8)
            }
            val picker = calendarDay(local.timeInMillis, zone, utc)
            assertEquals(local.timeInMillis, calendarDay(picker, utc, zone))
        }
    }
}
