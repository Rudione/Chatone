package io.rudione.chatone.data.download

import android.annotation.SuppressLint
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import io.rudione.chatone.domain.download.MediaRemuxer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

class AndroidMediaRemuxer : MediaRemuxer {
    override val isSupported: Boolean = true

    override suspend fun remux(input: String, output: String, audioOnly: Boolean): Boolean = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            extractor.setDataSource(input)
            val created = MediaMuxer(output, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = created
            val tracks = HashMap<Int, Int>()
            var bufferSize = MIN_BUFFER_BYTES
            for (track in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(track)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                val audio = mime.startsWith(AUDIO_PREFIX)
                val video = mime.startsWith(VIDEO_PREFIX)
                if (!audio && !(video && !audioOnly)) continue
                extractor.selectTrack(track)
                tracks[track] = created.addTrack(format)
                if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    bufferSize = maxOf(bufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
            }
            if (tracks.isEmpty()) return@withContext false
            created.start()
            started = true
            copySamples(extractor, created, tracks, ByteBuffer.allocateDirect(bufferSize), firstSampleTime(input, tracks.keys))
            created.stop()
            started = false
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            extractor.release()
        }
    }

    @SuppressLint("WrongConstant")
    private suspend fun copySamples(extractor: MediaExtractor, muxer: MediaMuxer, tracks: Map<Int, Int>, buffer: ByteBuffer, base: Long) {
        val info = MediaCodec.BufferInfo()
        var steps = 0
        while (true) {
            if (++steps % CANCEL_CHECK_EVERY == 0) coroutineContext.ensureActive()
            val track = extractor.sampleTrackIndex
            if (track < 0) break
            buffer.clear()
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) break
            val target = tracks[track]
            val time = extractor.sampleTime
            if (target != null && time >= 0) {
                val keyFrame = extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
                info.set(0, size, (time - base).coerceAtLeast(0L), if (keyFrame) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                muxer.writeSampleData(target, buffer, info)
            }
            extractor.advance()
        }
    }

    private fun firstSampleTime(input: String, tracks: Set<Int>): Long {
        var first = Long.MAX_VALUE
        tracks.forEach { track ->
            val probe = MediaExtractor()
            runCatching {
                probe.setDataSource(input)
                probe.selectTrack(track)
                probe.sampleTime.takeIf { it >= 0 }?.let { first = minOf(first, it) }
            }
            probe.release()
        }
        return if (first == Long.MAX_VALUE) 0L else first
    }

    private companion object {
        const val MIN_BUFFER_BYTES = 4 * 1024 * 1024
        const val CANCEL_CHECK_EVERY = 256
        const val AUDIO_PREFIX = "audio/"
        const val VIDEO_PREFIX = "video/"
    }
}
