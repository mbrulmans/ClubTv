package com.clubtv.signage.data

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * When to read a season's matches again (SPEC 4.5 "Refresh"), from the matches already known: hockey.be is a public
 * site and its answers are not cached, so the TV asks only when something can have changed.
 *
 * - **Routine**: every [ROUTINE] (a changed time, a new or cancelled match).
 * - **Scores**: a match ends about [FIRST_SCORE_CHECK] after its start; from then, every [SCORE_EVERY] until its score is
 *   in, giving up [SCORE_GIVE_UP] after the start (or at midnight). Matches ending close together share requests.
 * - **Never closer** than [MIN_GAP] after the last read, and nothing at night ([NIGHT_START] to [NIGHT_END]).
 * - **Errors**: retry after 15 min, then 30 min, 1 h, 2 h at most.
 *
 * A busy Saturday costs about one request per half hour for the season being played; a quiet day, four.
 */
object MatchRefresh {

    val ROUTINE: Duration = Duration.ofHours(6)
    val FIRST_SCORE_CHECK: Duration = Duration.ofMinutes(90)
    val SCORE_EVERY: Duration = Duration.ofMinutes(30)
    val SCORE_GIVE_UP: Duration = Duration.ofHours(4)
    val MIN_GAP: Duration = Duration.ofMinutes(30)
    val RETRY_FIRST: Duration = Duration.ofMinutes(15)
    val RETRY_MAX: Duration = Duration.ofHours(2)
    val NIGHT_START: LocalTime = LocalTime.of(0, 30)
    val NIGHT_END: LocalTime = LocalTime.of(6, 30)

    /**
     * The time of the next read.
     * [lastSuccess]: the last good read (null = never: read now). [failures]: failed reads since then, the last one at
     * [lastAttempt]. [pending]: start times of the matches known without a score.
     */
    fun next(
        now: LocalDateTime,
        lastSuccess: LocalDateTime?,
        failures: Int,
        lastAttempt: LocalDateTime?,
        pending: List<LocalDateTime>,
    ): LocalDateTime {
        if (failures > 0 && lastAttempt != null) {
            val wait = RETRY_FIRST.multipliedBy(1L shl (failures - 1).coerceAtMost(4)).coerceAtMost(RETRY_MAX)
            return outOfNight(lastAttempt + wait)
        }
        if (lastSuccess == null) return now

        var next = lastSuccess + ROUTINE
        for (start in pending) {
            val ended = start + FIRST_SCORE_CHECK
            val giveUp = minOf(start + SCORE_GIVE_UP, start.toLocalDate().plusDays(1).atStartOfDay())
            val due = when {
                lastSuccess < ended -> ended // not checked since it ended
                lastSuccess + SCORE_EVERY <= giveUp -> lastSuccess + SCORE_EVERY
                else -> continue // score never came (cancelled, or entered late): the routine read will catch it
            }
            if (due < next) next = due
        }
        next = maxOf(next, lastSuccess + MIN_GAP)
        return outOfNight(next)
    }

    /** A time in the night moves to the morning. */
    private fun outOfNight(t: LocalDateTime): LocalDateTime {
        val time = t.toLocalTime()
        return if (time >= NIGHT_START && time < NIGHT_END) t.toLocalDate().atTime(NIGHT_END) else t
    }

    private fun Duration.coerceAtMost(max: Duration) = if (this > max) max else this
}
