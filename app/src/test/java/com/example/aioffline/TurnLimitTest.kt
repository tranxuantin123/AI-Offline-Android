package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A05.42 (Tín: "AI làm việc bị giới hạn 10 phút"): a turn that keeps working goes on; only a stuck one stops itself. */
class TurnLimitTest {
    private val m = 60_000L

    @Test fun aWorkingTurnIsNotStoppedAtTenMinutes() {
        assertNull(AutoTaskService.stopReason(now = 15 * m, began = 0, changed = 14 * m))
        assertNull(AutoTaskService.stopReason(now = 119 * m, began = 0, changed = 100 * m))
        assertEquals("Đã dừng: 20 phút không có tiến triển.", AutoTaskService.stopReason(now = 45 * m, began = 0, changed = 25 * m))
        assertEquals("Đã dừng sau 3 giờ.", AutoTaskService.stopReason(now = 180 * m, began = 0, changed = 179 * m))
    }
}
