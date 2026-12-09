package sk.cvicko.domain

import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RemindersTest {
    @Test
    fun nextSlot() {
        val morning = LocalDateTime(2026, 12, 9, 9, 30)
        assertEquals(LocalDateTime(2026, 12, 9, 15, 0), nextReminderAt(morning, 15))
        val at15 = LocalDateTime(2026, 12, 9, 15, 0)
        assertEquals(LocalDateTime(2026, 12, 10, 15, 0), nextReminderAt(at15, 15))
        assertEquals(LocalDateTime(2026, 12, 9, 18, 0), nextReminderAt(at15, 18))
        assertEquals(LocalDateTime(2027, 1, 1, 18, 0), nextReminderAt(LocalDateTime(2026, 12, 31, 20, 0), 18))
    }

    @Test
    fun onlyWhenPlannedAndNotTrainedYet() {
        val f = Fixture()
        assertTrue(f.journal().trainingReminder(WS, 15)!!.contains("Sila A"))
        assertTrue(f.journal().trainingReminder(WS, 18)!!.contains("presunieš"))
        assertNull(f.journal().trainingReminder(WS.plusDays(4), 15)) // piatok voľno
        f.addSession("Sila B", WS, finished = false)
        assertNull(f.journal().trainingReminder(WS, 18)) // už sa cvičí
    }
}
