package com.example.smusic.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {
    @Test
    fun formatDuration_formatsZeroAndNegativeAsZeroSeconds() {
        assertEquals("0:00", formatDuration(0L))
        assertEquals("0:00", formatDuration(-5000L))
    }

    @Test
    fun formatDuration_formatsMinutesAndSeconds() {
        assertEquals("0:09", formatDuration(9_500L))
        assertEquals("1:00", formatDuration(60_000L))
        assertEquals("3:45", formatDuration(225_000L))
    }

    @Test
    fun formatDuration_formatsHoursWhenOverOneHour() {
        assertEquals("1:01:01", formatDuration(3_661_000L))
    }
}
