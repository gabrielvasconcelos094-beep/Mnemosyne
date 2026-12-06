package app.mnemosyne.srs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class FsrsSchedulerTest {
    private val scheduler = FsrsSpacedRepetition(enableFuzzing = false)
    private val t0 = Instant.parse("2026-01-01T10:00:00Z")

    @Test
    fun `new card follows the default learning steps`() {
        val s0 = scheduler.newState(t0)
        assertEquals(t0, s0.due)
        assertNull(scheduler.retrievability(s0, t0))

        // java-fsrs default learning steps are 1 min and 10 min.
        val again = scheduler.review(s0, Rating.AGAIN, t0)
        assertEquals(Duration.ofMinutes(1), Duration.between(t0, again.due))
        val good = scheduler.review(s0, Rating.GOOD, t0)
        assertEquals(Duration.ofMinutes(10), Duration.between(t0, good.due))
        assertEquals(Phase.LEARNING, good.phase)
    }

    @Test
    fun `graduates to review and lengthens intervals`() {
        var s = scheduler.newState(t0)
        var now = t0
        s = scheduler.review(s, Rating.GOOD, now); now = s.due
        s = scheduler.review(s, Rating.GOOD, now)
        assertEquals(Phase.REVIEW, s.phase)
        val first = Duration.between(now, s.due)
        assertTrue("first interval $first", first >= Duration.ofDays(1))
        now = s.due
        s = scheduler.review(s, Rating.GOOD, now)
        val second = Duration.between(now, s.due)
        assertTrue("$second should exceed $first", second > first)
        assertEquals(3, s.reps)
    }

    @Test
    fun `lapse on a review card moves it to relearning`() {
        var s = scheduler.newState(t0)
        s = scheduler.review(s, Rating.EASY, t0)
        assertEquals(Phase.REVIEW, s.phase)
        val lapsed = scheduler.review(s, Rating.AGAIN, s.due)
        assertEquals(Phase.RELEARNING, lapsed.phase)
        assertEquals(1, lapsed.lapses)
        assertTrue(lapsed.stability!! < s.stability!!)
    }

    @Test
    fun `retrievability decays with time`() {
        val s = scheduler.review(scheduler.newState(t0), Rating.EASY, t0)
        val soon = scheduler.retrievability(s, t0.plus(Duration.ofDays(1)))!!
        val later = scheduler.retrievability(s, t0.plus(Duration.ofDays(60)))!!
        assertTrue(soon > later)
        assertTrue(soon <= 1.0 && later > 0.0)
    }

    @Test
    fun `higher desired retention schedules sooner`() {
        val strict = FsrsSpacedRepetition(desiredRetention = 0.95, enableFuzzing = false)
        val loose = FsrsSpacedRepetition(desiredRetention = 0.8, enableFuzzing = false)
        val a = strict.review(strict.newState(t0), Rating.EASY, t0)
        val b = loose.review(loose.newState(t0), Rating.EASY, t0)
        assertTrue(a.due < b.due)
    }

    @Test
    fun `interval labels`() {
        assertEquals("10 min", formatInterval(t0, t0.plus(Duration.ofMinutes(10))))
        assertEquals("3 d", formatInterval(t0, t0.plus(Duration.ofDays(3))))
        assertEquals("2 meses", formatInterval(t0, t0.plus(Duration.ofDays(65))))
    }
}
