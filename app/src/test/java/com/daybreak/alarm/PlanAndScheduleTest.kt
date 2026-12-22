package com.daybreak.alarm

import com.daybreak.alarm.alarm.AlarmScheduler
import com.daybreak.alarm.data.Alarm
import com.daybreak.alarm.data.RiserPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PlanAndScheduleTest {

    private val start = 20_000L
    private val plan = RiserPlan(alarmId = 1, startMin = 8 * 60, goalMin = 6 * 60 + 30, startDay = start)

    @Test fun firstDayIsAlreadyALittleEarlier() {
        assertTrue(plan.targetMin(start) < plan.startMin)
    }

    @Test fun reachesGoalByDay21AndNeverGoesPastIt() {
        assertEquals(plan.goalMin, plan.targetMin(start + 20))
        for (d in 0..40) assertTrue(plan.targetMin(start + d) >= plan.goalMin)
    }

    @Test fun onlyMovesEveryThreeDaysAndNeverLater() {
        for (d in 1..20) {
            val today = plan.targetMin(start + d)
            val before = plan.targetMin(start + d - 1)
            assertTrue("never later", today <= before)
            if (d % RiserPlan.EVERY_DAYS != 0) assertEquals("steady within 3 days", before, today)
        }
    }

    @Test fun dayCountingAndDone() {
        assertEquals(1, plan.dayNumber(start))
        assertEquals(21, plan.dayNumber(start + 20))
        assertFalse(plan.isDone(start + 20))
        assertTrue(plan.isDone(start + 21))
    }

    @Test fun tinyGapStillWorks() {
        val p = RiserPlan(alarmId = 1, startMin = 420, goalMin = 405, startDay = start)
        assertEquals(405, p.targetMin(start + 30))
    }

    private fun ms(date: LocalDate, h: Int, m: Int) =
        date.atTime(h, m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun reminderOnAFutureDateRingsThen() {
        val tomorrow = LocalDate.now().plusDays(1)
        val r = Alarm(id = 5, hour = 9, minute = 15, reminder = true, date = tomorrow.toEpochDay())
        assertEquals(ms(tomorrow, 9, 15), AlarmScheduler.nextTrigger(r, System.currentTimeMillis(), 0L))
    }

    @Test fun reminderInThePastNeverRings() {
        val yesterday = LocalDate.now().minusDays(1)
        val r = Alarm(id = 6, hour = 9, minute = 0, reminder = true, date = yesterday.toEpochDay())
        assertNull(AlarmScheduler.nextTrigger(r, System.currentTimeMillis(), 0L))
    }

    @Test fun repeatingAlarmAlwaysHasANextRing() {
        val a = Alarm(id = 7, hour = 6, minute = 0, days = (1..7).toSet())
        val next = AlarmScheduler.nextTrigger(a, System.currentTimeMillis(), 0L)
        assertNotNull(next)
        assertTrue(next!! - System.currentTimeMillis() <= 24 * 3_600_000L)
    }
}
