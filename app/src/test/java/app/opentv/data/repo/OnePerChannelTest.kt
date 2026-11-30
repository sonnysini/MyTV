package app.opentv.data.repo

import app.opentv.data.model.Programme
import org.junit.Assert.assertEquals
import org.junit.Test

class OnePerChannelTest {
    private val h = 3_600_000L
    private fun p(feed: Long, start: Long, end: Long) =
        Programme(feedId = feed, epgChannelId = "Rai1.it", startUtcMillis = start, endUtcMillis = end, title = "x")

    @Test
    fun guideWithAHoleNowLosesToOneThatCoversNow() {
        val now = 10 * h
        // Feed 1: fuller schedule, but nothing between 9h and 12h.
        val full = (0 until 9).map { p(1, it * h, (it + 1) * h) } + (12 until 20).map { p(1, it * h, (it + 1) * h) }
        // Feed 2: fewer entries, but knows what's on now.
        val thin = listOf(p(2, 8 * h, 11 * h), p(2, 11 * h, 13 * h))
        val kept = EpgRepository.onePerChannel(full + thin, now)
        assertEquals(setOf(2L), kept.map { it.feedId }.toSet())
    }

    @Test
    fun whenBothCoverNowTheCleanerScheduleWins() {
        val now = 10 * h
        val a = (0 until 20).map { p(1, it * h, (it + 1) * h) }
        val b = listOf(p(2, 9 * h, 11 * h))
        assertEquals(setOf(1L), EpgRepository.onePerChannel(a + b, now).map { it.feedId }.toSet())
    }
}
