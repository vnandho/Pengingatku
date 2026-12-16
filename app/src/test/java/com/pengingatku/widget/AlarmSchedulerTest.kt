package com.pengingatku.widget

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AlarmSchedulerTest {
    private fun at(day: Int, hour: Int): Calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")).apply {
        clear()
        set(2026, Calendar.DECEMBER, day, hour, 0, 0)
    }
    private fun reminder(mode: String) = AlarmItem(1, 8, 0, "Tes", "", true, mode)
    @Test fun dailyAfterTimeRollsToTomorrow() {
        assertEquals(at(19, 8).timeInMillis, AlarmScheduler.nextTriggerAt(reminder("daily"), at(18, 9)))
    }
    @Test fun weekdaySkipsWeekend() {
        assertEquals(at(21, 8).timeInMillis, AlarmScheduler.nextTriggerAt(reminder("weekdays"), at(18, 9)))
    }
    @Test fun weekendSkipsWeekdays() {
        assertEquals(at(19, 8).timeInMillis, AlarmScheduler.nextTriggerAt(reminder("weekends"), at(14, 9)))
    }
    @Test fun sameDayBeforeTime() {
        assertEquals(at(18, 8).timeInMillis, AlarmScheduler.nextTriggerAt(reminder("daily"), at(18, 7)))
    }
}
