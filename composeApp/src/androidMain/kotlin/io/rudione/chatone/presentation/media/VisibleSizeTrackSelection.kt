package io.rudione.chatone.presentation.media

import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.upstream.BandwidthMeter
import com.google.common.collect.ImmutableList
import io.rudione.chatone.domain.stream.VisibleQualityLimit

@UnstableApi
internal class VisibleSizeTrackSelectionFactory : AdaptiveTrackSelection.Factory() {

    @Volatile
    private var visibleHeight = 0

    fun showAt(visibleHeight: Int) {
        this.visibleHeight = visibleHeight
    }

    override fun createAdaptiveTrackSelection(
        group: TrackGroup,
        tracks: IntArray,
        type: Int,
        bandwidthMeter: BandwidthMeter,
        adaptationCheckpoints: ImmutableList<AdaptiveTrackSelection.AdaptationCheckpoint>
    ): AdaptiveTrackSelection = object : AdaptiveTrackSelection(
        group,
        tracks,
        type,
        bandwidthMeter,
        DEFAULT_MIN_DURATION_FOR_QUALITY_INCREASE_MS.toLong(),
        DEFAULT_MAX_DURATION_FOR_QUALITY_DECREASE_MS.toLong(),
        DEFAULT_MIN_DURATION_TO_RETAIN_AFTER_DISCARD_MS.toLong(),
        REPLACEABLE_WIDTH,
        REPLACEABLE_HEIGHT,
        DEFAULT_BANDWIDTH_FRACTION,
        DEFAULT_BUFFERED_FRACTION_TO_LIVE_EDGE_FOR_QUALITY_INCREASE,
        adaptationCheckpoints,
        Clock.DEFAULT
    ) {
        override fun canSelectFormat(format: Format, trackBitrate: Int, effectiveBitrate: Long): Boolean =
            format.height <= tallestUseful() && super.canSelectFormat(format, trackBitrate, effectiveBitrate)

        private fun tallestUseful(): Int =
            VisibleQualityLimit.tallestUseful(length(), visibleHeight) { getFormat(it).height }
    }

    private companion object {
        const val REPLACEABLE_WIDTH = 1280
        const val REPLACEABLE_HEIGHT = 720
    }
}
