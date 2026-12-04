package uk.co.rossbeazley.webviewtvapps

import com.google.android.exoplayer2.Format
import com.google.android.exoplayer2.PlaybackException
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.Timeline
import com.google.android.exoplayer2.Tracks
import com.google.android.exoplayer2.analytics.AnalyticsListener
import com.google.android.exoplayer2.source.LoadEventInfo
import com.google.android.exoplayer2.source.MediaLoadData
import com.google.android.exoplayer2.video.VideoSize
import java.io.IOException

class DiagnosticsAnalyticsListener : AnalyticsListener {

    private fun AnalyticsListener.EventTime.describe(): String =
        "pos=${currentPlaybackPositionMs}ms buffered=${totalBufferedDurationMs}ms window=$currentWindowIndex"

    override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
        logI("AN state=${stateName(state)} ${eventTime.describe()}")
    }

    override fun onIsPlayingChanged(eventTime: AnalyticsListener.EventTime, isPlaying: Boolean) {
        logI("AN isPlaying=$isPlaying ${eventTime.describe()}")
    }

    override fun onIsLoadingChanged(eventTime: AnalyticsListener.EventTime, isLoading: Boolean) {
        logI("AN isLoading=$isLoading ${eventTime.describe()}")
    }

    override fun onTimelineChanged(eventTime: AnalyticsListener.EventTime, reason: Int) {
        val timeline = eventTime.currentTimeline
        val window = if (timeline.windowCount > 0) {
            timeline.getWindow(0, Timeline.Window())
        } else {
            null
        }
        logI("AN timeline reason=$reason windows=${timeline.windowCount} " +
                "winStart=${window?.windowStartTimeMs} winDur=${window?.durationMs} ${eventTime.describe()}")
    }

    override fun onPositionDiscontinuity(
        eventTime: AnalyticsListener.EventTime,
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int
    ) {
        logI("AN discontinuity reason=${discontinuityName(reason)} " +
                "${oldPosition.positionMs}->${newPosition.positionMs} ${eventTime.describe()}")
    }

    override fun onTracksChanged(eventTime: AnalyticsListener.EventTime, tracks: Tracks) {
        logI("AN tracks groups=${tracks.groups.size} ${eventTime.describe()}")
    }

    override fun onLoadStarted(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData
    ) {
        logI("AN loadStart uri=${loadEventInfo.uri} dataType=${mediaLoadData.dataType} " +
                "trackType=${mediaLoadData.trackType} range=${mediaLoadData.mediaStartTimeMs}-${mediaLoadData.mediaEndTimeMs}")
    }

    override fun onLoadCompleted(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData
    ) {
        logI("AN loadDone uri=${loadEventInfo.uri} bytes=${loadEventInfo.bytesLoaded} " +
                "durationMs=${loadEventInfo.loadDurationMs}")
    }

    override fun onLoadError(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData,
        error: IOException,
        wasCanceled: Boolean
    ) {
        logW("AN loadError uri=${loadEventInfo.uri} canceled=$wasCanceled msg=${error.message}", error)
    }

    override fun onLoadCanceled(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData
    ) {
        logW("AN loadCanceled uri=${loadEventInfo.uri}")
    }

    override fun onBandwidthEstimate(
        eventTime: AnalyticsListener.EventTime,
        elapsedMs: Int,
        bytesTransferred: Long,
        bitrateEstimate: Long
    ) {
        logI("AN bandwidth bitrate=$bitrateEstimate elapsedMs=$elapsedMs bytes=$bytesTransferred")
    }

    override fun onVideoInputFormatChanged(eventTime: AnalyticsListener.EventTime, format: Format) {
        logI("AN videoFormat ${format.width}x${format.height} fps=${format.frameRate} " +
                "codecs=${format.codecs} bitrate=${format.bitrate} mime=${format.sampleMimeType}")
    }

    override fun onVideoDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long
    ) {
        logI("AN videoDecoder=$decoderName initializedAt=$initializedTimestampMs")
    }

    override fun onVideoSizeChanged(eventTime: AnalyticsListener.EventTime, videoSize: VideoSize) {
        logI("AN videoSize=${videoSize.width}x${videoSize.height} ratio=${videoSize.pixelWidthHeightRatio}")
    }

    override fun onDroppedVideoFrames(
        eventTime: AnalyticsListener.EventTime,
        droppedFrames: Int,
        elapsedMs: Long
    ) {
        logW("AN droppedVideoFrames=$droppedFrames elapsedMs=$elapsedMs ${eventTime.describe()}")
    }

    override fun onVideoFrameProcessingOffset(
        eventTime: AnalyticsListener.EventTime,
        totalProcessingOffsetUs: Long,
        frameCount: Int
    ) {
        logI("AN videoProcessingOffset totalUs=$totalProcessingOffsetUs frames=$frameCount")
    }

    override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
        logI("AN firstFrame output=$output renderTimeMs=$renderTimeMs")
    }

    override fun onAudioInputFormatChanged(eventTime: AnalyticsListener.EventTime, format: Format) {
        logI("AN audioFormat codecs=${format.codecs} mime=${format.sampleMimeType} " +
                "rate=${format.sampleRate} channels=${format.channelCount} bitrate=${format.bitrate}")
    }

    override fun onAudioUnderrun(
        eventTime: AnalyticsListener.EventTime,
        bufferSize: Int,
        bufferSizeMs: Long,
        elapsedSinceLastFeedMs: Long
    ) {
        logW("AN audioUnderrun size=$bufferSize sizeMs=$bufferSizeMs sinceFeedMs=$elapsedSinceLastFeedMs")
    }

    override fun onPlayerError(eventTime: AnalyticsListener.EventTime, error: PlaybackException) {
        logE("AN playerError code=${error.errorCode} name=${error.errorCodeName} msg=${error.message}", error)
    }
}

internal fun stateName(state: Int): String = when (state) {
    Player.STATE_IDLE -> "IDLE"
    Player.STATE_BUFFERING -> "BUFFERING"
    Player.STATE_READY -> "READY"
    Player.STATE_ENDED -> "ENDED"
    else -> "UNKNOWN($state)"
}

internal fun discontinuityName(reason: Int): String = when (reason) {
    Player.DISCONTINUITY_REASON_AUTO_TRANSITION -> "AUTO_TRANSITION"
    Player.DISCONTINUITY_REASON_SEEK -> "SEEK"
    Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT -> "SEEK_ADJUSTMENT"
    Player.DISCONTINUITY_REASON_SKIP -> "SKIP"
    Player.DISCONTINUITY_REASON_REMOVE -> "REMOVE"
    Player.DISCONTINUITY_REASON_INTERNAL -> "INTERNAL"
    else -> "UNKNOWN($reason)"
}
