package app.eizo.tv.player

import app.eizo.tv.data.model.SponsorSegmentUi

data class SponsorSkipNotice(
    val segment: SponsorSegmentUi,
    val returnPositionMs: Long,
    val createdAtMs: Long = System.currentTimeMillis(),
)

/**
 * Tracks SponsorBlock segments for the active video, prevents skip loops,
 * and supports one-click Undo back to the segment start.
 */
class SponsorBlockEngine {
    private var segments: List<SponsorSegmentUi> = emptyList()
    private val skippedKeys = HashSet<String>()
    private var lastSkip: SponsorSkipNotice? = null

    fun setSegments(newSegments: List<SponsorSegmentUi>) {
        segments = newSegments.sortedBy { it.startMs }
        skippedKeys.clear()
        lastSkip = null
    }

    fun clear() {
        segments = emptyList()
        skippedKeys.clear()
        lastSkip = null
    }

    fun currentSegments(): List<SponsorSegmentUi> = segments

    /**
     * Checks if [positionMs] has entered an unskipped SponsorBlock segment.
     * Returns the [SponsorSkipNotice] (target seek is `notice.segment.endMs`) or null.
     */
    fun checkSkip(positionMs: Long): SponsorSkipNotice? {
        if (segments.isEmpty()) return null
        val match = segments.firstOrNull { seg ->
            seg.isSkipAction &&
                positionMs >= seg.startMs &&
                positionMs < (seg.endMs - 400L) &&
                !skippedKeys.contains(seg.key())
        } ?: return null

        skippedKeys.add(match.key())
        val notice = SponsorSkipNotice(
            segment = match,
            returnPositionMs = match.startMs,
        )
        lastSkip = notice
        return notice
    }

    fun consumeUndoPositionMs(): Long? {
        val current = lastSkip ?: return null
        // Keep its key in skippedKeys so seeking back won't immediately skip it again.
        skippedKeys.add(current.segment.key())
        lastSkip = null
        return current.returnPositionMs
    }

    private fun SponsorSegmentUi.key(): String = "${startMs}_${endMs}_$category"
}
