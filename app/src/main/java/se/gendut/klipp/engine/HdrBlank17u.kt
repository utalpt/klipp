package se.gendut.klipp.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File

/**
 * Klipp Lab: black in HDR for the empty stretches of an export that keeps HDR (HDR · keep, Dolby Vision · keep HDR).
 * A layer's empty stretch is a blank image ([BlankFrame]) and Media3's own gap a black bitmap – both SDR, and Media3
 * refuses SDR input once the export is HDR ("VideoFrameProcessor configured for HDR output, but … received SDR input"):
 * a title running past the last clip failed the export there. Instead, a short black HEVC Main 10 file with the
 * export's transfer (HLG or PQ, BT.2020, limited range) is made once per export and clipped to each stretch.
 */
object HdrBlank17u {
    /** The black file of the export running now (set by the export before its chain is built, cleared after). */
    @Volatile var active: File? = null

    /** Blocking (encodes): [seconds] of black at [fps]; null when the phone's encoder can't make it (the old way then). */
    fun make(context: Context, seconds: Double, fps: Double, pq: Boolean): File? {
        val rate = Math.round(fps.takeIf { it.isFinite() && it >= 1.0 } ?: 30.0).toInt()
        val frames = Math.ceil(seconds.coerceAtLeast(1.0) * rate).toInt() + rate
        val out = File(context.cacheDir, "hdr_black_${if (pq) "pq" else "hlg"}_${rate}_$frames.mp4")
        if (out.exists() && out.length() > 0) return out
        val tmp = File(out.path + ".part")
        val w = 640; val h = 360
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        return try {
            val f = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_HEVC, w, h).apply {
                setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10)
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUVP010)
                setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT2020)
                setInteger(MediaFormat.KEY_COLOR_TRANSFER, if (pq) MediaFormat.COLOR_TRANSFER_ST2084 else MediaFormat.COLOR_TRANSFER_HLG)
                setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED)
                setInteger(MediaFormat.KEY_BIT_RATE, 1_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, rate)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            val c = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_HEVC).also { codec = it }
            c.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            c.start()
            val m = MediaMuxer(tmp.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4).also { muxer = it }
            var track = -1
            var sent = 0
            var inputDone = false
            val info = MediaCodec.BufferInfo()
            val deadline = System.nanoTime() + 20_000_000_000L
            while (System.nanoTime() < deadline) {
                if (!inputDone) {
                    val i = c.dequeueInputBuffer(5_000)
                    if (i >= 0) {
                        val pts = sent * 1_000_000L / rate
                        if (sent >= frames) {
                            c.queueInputBuffer(i, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputDone = true
                        } else {
                            val size = fillBlack(c, i, w, h)
                            c.queueInputBuffer(i, 0, size, pts, 0); sent++
                        }
                    }
                }
                val o = c.dequeueOutputBuffer(info, 5_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = m.addTrack(c.outputFormat); m.start() }
                else if (o >= 0) {
                    val buf = c.getOutputBuffer(o)
                    if (buf != null && info.size > 0 && track >= 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        buf.position(info.offset); buf.limit(info.offset + info.size); m.writeSampleData(track, buf, info)
                    }
                    c.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            m.stop()
            if (!tmp.renameTo(out)) error("rename")
            se.gendut.klipp.CrashReport.note("export: HDR black for empty stretches made (${if (pq) "PQ" else "HLG"}, $frames frames at $rate fps)")
            out
        } catch (e: Throwable) {
            se.gendut.klipp.CrashReport.note("export: HDR black not made: ${e.javaClass.simpleName}: ${e.message}")
            tmp.delete(); null
        } finally {
            runCatching { codec?.stop() }; runCatching { codec?.release() }; runCatching { muxer?.release() }
        }
    }

    /** One black P010 frame (10-bit in the high bits: Y 64, Cb/Cr 512) into input buffer [i]; its size. */
    private fun fillBlack(c: MediaCodec, i: Int, w: Int, h: Int): Int {
        val img = c.getInputImage(i)
        if (img != null) {
            val y = img.planes[0]; val u = img.planes[1]; val v = img.planes[2]
            fun put(p: android.media.Image.Plane, pw: Int, ph: Int, value: Int) {
                val b = p.buffer; val lo = (value shl 6 and 0xff).toByte(); val hi = (value shl 6 shr 8).toByte()
                for (r in 0 until ph) for (x in 0 until pw) {
                    val at = r * p.rowStride + x * p.pixelStride
                    if (at + 1 < b.capacity()) { b.put(at, lo); b.put(at + 1, hi) }
                }
            }
            put(y, w, h, 64); put(u, w / 2, h / 2, 512); put(v, w / 2, h / 2, 512)
            return c.getInputBuffer(i)?.capacity() ?: (w * h * 3)
        }
        // no image access: a packed P010 frame (Y, then CbCr interleaved)
        val b = c.getInputBuffer(i) ?: return 0
        b.clear()
        repeat(w * h) { b.putShort((64 shl 6).toShort().let { s -> java.lang.Short.reverseBytes(s) }) }
        repeat(w * h / 2) { b.putShort((512 shl 6).toShort().let { s -> java.lang.Short.reverseBytes(s) }) }
        return b.position()
    }
}
