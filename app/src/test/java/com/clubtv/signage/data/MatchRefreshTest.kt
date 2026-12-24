package com.clubtv.signage.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class MatchRefreshTest {

    private fun t(day: Int, h: Int, m: Int = 0) = LocalDateTime.of(2027, 1, day, h, m)

    @Test
    fun neverReadReadsNow() {
        assertEquals(t(2, 9), MatchRefresh.next(t(2, 9), null, 0, null, emptyList()))
    }

    @Test
    fun quietDayReadsEverySixHours() {
        assertEquals(t(5, 14), MatchRefresh.next(t(5, 9), t(5, 8), 0, null, emptyList()))
    }

    @Test
    fun noReadAtNight() {
        // 6 h after 20:00 is 02:00: moved to 06:30.
        assertEquals(t(6, 6, 30), MatchRefresh.next(t(5, 21), t(5, 20), 0, null, emptyList()))
    }

    @Test
    fun firstScoreCheckNinetyMinutesAfterTheStart() {
        // Match at 10:45, read at 09:00: next read when it should be over, 12:15.
        assertEquals(t(2, 12, 15), MatchRefresh.next(t(2, 9, 5), t(2, 9), 0, null, listOf(t(2, 10, 45))))
    }

    @Test
    fun thenEveryHalfHourUntilTheScoreIsIn() {
        assertEquals(t(2, 12, 45), MatchRefresh.next(t(2, 12, 20), t(2, 12, 15), 0, null, listOf(t(2, 10, 45))))
    }

    @Test
    fun givesUpFourHoursAfterTheStart() {
        // Started 10:45, give up at 14:45: last read 14:30, so no more score checks; routine read 6 h later.
        assertEquals(t(2, 20, 30), MatchRefresh.next(t(2, 14, 35), t(2, 14, 30), 0, null, listOf(t(2, 10, 45))))
    }

    @Test
    fun matchesEndingCloseTogetherShareReads() {
        // Ends at 11:30 and 11:45: read at 11:30; the next one not before 12:00.
        val pending = listOf(t(2, 10, 0), t(2, 10, 15))
        assertEquals(t(2, 11, 30), MatchRefresh.next(t(2, 9, 1), t(2, 9), 0, null, pending))
        assertEquals(t(2, 12, 0), MatchRefresh.next(t(2, 11, 31), t(2, 11, 30), 0, null, pending))
    }

    @Test
    fun lateMatchStopsAtMidnight() {
        // Started 21:30: checked 23:00, 23:30, 00:00, then nothing more that night.
        val pending = listOf(t(2, 21, 30))
        assertEquals(t(3, 0, 0), MatchRefresh.next(t(2, 23, 31), t(2, 23, 30), 0, null, pending))
        assertEquals(t(3, 6, 30), MatchRefresh.next(t(3, 0, 1), t(3, 0, 0), 0, null, pending))
    }

    @Test
    fun matchNextWeekDoesNotChangeTheRoutine() {
        assertEquals(t(5, 15), MatchRefresh.next(t(5, 9, 1), t(5, 9), 0, null, listOf(t(9, 10))))
    }

    @Test
    fun errorsBackOff() {
        assertEquals(t(2, 10, 15), MatchRefresh.next(t(2, 10, 1), t(2, 8), 1, t(2, 10), emptyList()))
        assertEquals(t(2, 10, 30), MatchRefresh.next(t(2, 10, 1), t(2, 8), 2, t(2, 10), emptyList()))
        assertEquals(t(2, 11, 0), MatchRefresh.next(t(2, 10, 1), t(2, 8), 3, t(2, 10), emptyList()))
        assertEquals(t(2, 12, 0), MatchRefresh.next(t(2, 10, 1), t(2, 8), 4, t(2, 10), emptyList()))
        assertEquals(t(2, 12, 0), MatchRefresh.next(t(2, 10, 1), t(2, 8), 9, t(2, 10), emptyList()))
    }
}
