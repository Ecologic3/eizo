package app.eizo.tv.player

import app.eizo.tv.data.model.SponsorSegmentUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SponsorBlockEngineTest {

    @Test
    fun skipsSegmentOnceAndDoesNotReskipAfterUndo() {
        val engine = SponsorBlockEngine()
        engine.setSegments(
            listOf(
                SponsorSegmentUi(
                    startMs = 30_000L,
                    endMs = 60_000L,
                    category = "sponsor",
                    action = "skip",
                )
            )
        )

        assertNull(engine.checkSkip(29_500L))

        val skip = engine.checkSkip(30_200L)
        assertNotNull(skip)
        assertEquals(60_000L, skip!!.segment.endMs)
        assertEquals("sponsor", skip.segment.category)

        // Already skipped - should not trigger again
        assertNull(engine.checkSkip(35_000L))

        // Undo returns to segment start and keeps segment marked skipped
        val undoPos = engine.consumeUndoPositionMs()
        assertEquals(30_000L, undoPos)
        assertNull(engine.checkSkip(30_500L))
    }

    @Test
    fun ignoresMuteOnlySegments() {
        val engine = SponsorBlockEngine()
        engine.setSegments(
            listOf(
                SponsorSegmentUi(
                    startMs = 10_000L,
                    endMs = 20_000L,
                    category = "sponsor",
                    action = "mute",
                )
            )
        )

        assertNull(engine.checkSkip(12_000L))
    }
}
