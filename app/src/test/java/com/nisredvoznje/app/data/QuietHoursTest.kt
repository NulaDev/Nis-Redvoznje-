package com.nisredvoznje.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietHoursTest {
    @Test fun overMidnight() {
        val from = 23 * 60; val until = 6 * 60
        assertTrue(QuietHours.inRange(23 * 60, from, until))
        assertTrue(QuietHours.inRange(2 * 60, from, until))
        assertFalse(QuietHours.inRange(6 * 60, from, until))
        assertFalse(QuietHours.inRange(12 * 60, from, until))
    }

    @Test fun sameDay() {
        assertTrue(QuietHours.inRange(13 * 60, 12 * 60, 14 * 60))
        assertFalse(QuietHours.inRange(14 * 60, 12 * 60, 14 * 60))
    }

    @Test fun sameTimeIsOff() = assertFalse(QuietHours.inRange(100, 100, 100))
}
