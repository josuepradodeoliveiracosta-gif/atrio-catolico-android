package br.com.atriocatolico

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MuralArrivalTest {
    private val people = MuralAudience(setOf("friend"), setOf("blocked"))
    private fun question(id: String, time: Long, author: String = "friend") =
        MuralIncomingQuestion(id, author, time)
    private fun batch(vararg q: MuralIncomingQuestion) =
        MuralArrivalBatch(people, mapOf("channel" to q.toList()))

    @Test fun firstLoadOwnCacheBlockedAndOldPageEntriesDoNotAlert() {
        val tracker = MuralArrivalTracker("me")
        assertFalse(tracker.observe(null))
        assertFalse(tracker.observe(batch(question("old", 100))))
        assertFalse(tracker.observe(batch(question("own", 140, "me"), question("blocked", 200, "blocked"))))
        assertFalse(tracker.observe(null))
        assertFalse(tracker.observe(batch(question("backfill", 90))))
        val second = batch(question("new", 210), question("new-2", 210))
        assertTrue(tracker.observe(second))
        assertFalse(tracker.observe(second))
        assertFalse(tracker.observe(batch(question("same-server-time", 210))))
        assertFalse(tracker.observe(batch(question("new", 210))))
    }

    @Test fun asynchronousSourcesAndVisibilityChangesDoNotReplayHistory() {
        val tracker = MuralArrivalTracker("me")
        assertFalse(tracker.observe(MuralArrivalBatch(people, mapOf(
            "channel" to listOf(question("a", 300)),
            "timeline:friend" to listOf(question("t", 100)),
        ))))
        assertTrue(tracker.observe(MuralArrivalBatch(people, mapOf(
            "channel" to listOf(question("a", 300)),
            "timeline:friend" to listOf(question("new-t", 110)),
        ))))
        val expanded = people.copy(friends = people.friends + "other")
        assertFalse(tracker.observe(MuralArrivalBatch(expanded, mapOf(
            "channel" to listOf(question("a", 300)),
            "timeline:other" to listOf(question("now-visible", 320, "other")),
        ))))
        assertTrue(tracker.observe(MuralArrivalBatch(expanded, mapOf(
            "channel" to listOf(question("b", 340)), "timeline:other" to emptyList(),
        ))))
    }

    @Test fun blockedWindowAndPartiallyChangingTailNeverAnnounceOldQuestions() {
        val tracker = MuralArrivalTracker("me")
        val blockedWindow = (200L..211).map { question("blocked-$it", it, "blocked") }
        assertFalse(tracker.observe(batch(*blockedWindow.toTypedArray())))
        assertFalse(tracker.observe(batch(question("newly-loaded-history", 104), *blockedWindow.drop(1).toTypedArray())))
        assertTrue(tracker.observe(batch(question("actually-new", 212))))
    }

    @Test fun oneShotMotionCannotReplayOnReturningToTheFeed() {
        val latch = MuralMotionLatch()
        assertFalse(latch.take(0))
        assertTrue(latch.take(1))
        assertFalse(latch.take(1))
        assertTrue(latch.take(2))
        assertFalse(latch.take(2))
    }

    @Test fun motionStartsAndEndsAtRestAndDoesNotMoveTheTarget() {
        assertEquals(320, MURAL_ALERT_MOTION_MS)
        assertEquals(0f, muralAlertAngle(0f), 0f)
        assertEquals(0f, muralAlertAngle(1f), 0f)
        assertEquals(0f, muralAlertOffsetDp(0f), 0f)
        assertEquals(0f, muralAlertOffsetDp(1f), 0f)
        assertTrue((0..32).map { muralAlertAngle(it / 32f) }.all { it in -5f..5f })
        assertTrue((0..32).map { muralAlertOffsetDp(it / 32f) }.all { it in -2f..2f })
    }
}
