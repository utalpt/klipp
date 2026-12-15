package se.gendut.klipp.engine

import android.content.Context
import android.net.Uri

/**
 * Klipp Lab: titles and captions (SDR images) in an export that keeps HDR (HDR · keep, Dolby Vision · keep HDR). Media3
 * draws them into the chain's linear BT.2020 light ([androidx.media3.effect.KlippSdrOverlay]); this says where SDR white
 * goes there, as ITU-R BT.2408 puts it (203 cd/m²): for HLG at 75 % of the signal, for PQ at 203 of 10 000 cd/m².
 * Set by the export from its first HDR clip's transfer before the chain is built.
 */
object HdrTitles17u {
    /** HLG: the signal 0.75 back to linear light (inverse OETF of BT.2100), PQ: 203 / 10 000. */
    const val HLG_WHITE = 0.2647f
    const val PQ_WHITE = 0.0203f
    @Volatile var white: Float = HLG_WHITE

    /** Linear BT.709 → BT.2020 (ITU-R BT.2087), scaled to [white], column-major for GL; alpha unchanged. */
    fun matrix(w: Float = white): FloatArray = floatArrayOf(
        0.6274f * w, 0.0691f * w, 0.0164f * w, 0f,
        0.3293f * w, 0.9195f * w, 0.0880f * w, 0f,
        0.0433f * w, 0.0114f * w, 0.8956f * w, 0f,
        0f, 0f, 0f, 1f,
    )

    /** Blocking. From the first video clip whose transfer is known: PQ → [PQ_WHITE], else [HLG_WHITE]. */
    fun setFor(context: Context, uris: List<Uri>) {
        val kind = uris.asSequence().mapNotNull { runCatching { Hdr17u.of(context, it) }.getOrNull() }.firstOrNull()
        white = if (kind == Hdr17u.Kind.PQ) PQ_WHITE else HLG_WHITE
        se.gendut.klipp.CrashReport.note("export: titles into HDR at ${if (kind == Hdr17u.Kind.PQ) "PQ" else "HLG"} SDR white ($white)")
    }
}
