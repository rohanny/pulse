package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.HydrationRepository
import com.example.data.PulseDatabase
import com.example.model.DrinkType
import com.example.model.todayDateKey
import com.example.viewmodel.drinkTimestamp
import java.util.Calendar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SelectedDrinkDayTest {
    @Test fun repeatedAddsStayOnSelectedDayAndLeaveTodayAlone() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PulseDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = HydrationRepository(db.hydrationDao())
            val clock = Calendar.getInstance().apply {
                clear()
                set(2026, Calendar.JANUARY, 1, 19, 42, 13)
            }
            val now = clock.timeInMillis
            clock.add(Calendar.DATE, -1)
            val expected = clock.timeInMillis
            clock.set(Calendar.HOUR_OF_DAY, 0)
            clock.set(Calendar.MINUTE, 0)
            clock.set(Calendar.SECOND, 0)
            val selected = clock.timeInMillis
            assertEquals(now, drinkTimestamp(now, now))
            repo.addWaterLog(150, DrinkType.WATER, now).getOrThrow()
            repeat(2) {
                val stamp = drinkTimestamp(selected, now)
                assertEquals(expected, stamp)
                repo.addWaterLog(350, DrinkType.TEA, stamp).getOrThrow()
            }
            assertEquals(150L, repo.getTotalMlForDate(todayDateKey(now)))
            assertEquals(700L, repo.getTotalMlForDate(todayDateKey(selected)))
            val historical = repo.observeLogs().first().filter { it.dateKey == todayDateKey(selected) }
            assertEquals(2, historical.size)
            assertEquals(DrinkType.TEA, historical.first().resolvedDrinkType())
            assertEquals(expected, historical.first().loggedAtEpochMs)
        } finally {
            db.close()
        }
    }
}
