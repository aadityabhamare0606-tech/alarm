package com.daybreak.alarm

import com.daybreak.alarm.data.TimeWon
import com.daybreak.alarm.data.WakeRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TimeWonTest {

    private fun record(day: LocalDate, h: Int, m: Int) = WakeRecord(
        day = day.toEpochDay(), alarmMinute = h * 60 + m,
        solvedAt = day.atTime(h, m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        seconds = 10, tries = 1, snoozes = 0, daily = true, score = 90,
    )

    @Test fun wakingEarlierWinsTime() = assertEquals(90, TimeWon.gained(6 * 60 + 30, 8 * 60))

    @Test fun wakingLaterNeverGoesNegative() = assertEquals(0, TimeWon.gained(9 * 60, 8 * 60))

    @Test fun noBaselineMeansNothingWon() = assertEquals(0, TimeWon.gained(6 * 60, -1))

    @Test fun totalCountsEachDayOnce() {
        val d = LocalDate.of(2026, 12, 10)
        val list = listOf(record(d, 7, 0), record(d, 7, 30), record(d.plusDays(1), 6, 30))
        assertEquals(60 + 90, TimeWon.total(list, 8 * 60))
    }

    @Test fun formats() {
        assertEquals("45m", TimeWon.format(45))
        assertEquals("2h", TimeWon.format(120))
        assertEquals("6h 10m", TimeWon.format(370))
    }

    @Test fun worthMatchesYourReason() {
        assertEquals("= 8 workouts", TimeWon.worth(370, "Gym"))
        assertEquals("= 6 study hours", TimeWon.worth(370, "Study"))
        assertNull(TimeWon.worth(20, "Gym"))
    }
}
