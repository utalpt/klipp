/*
 * Modified for Klipp Lab (utalpt/klipp): new file.
 */
package androidx.media3.effect;

import androidx.media3.common.util.UnstableApi;

/**
 * Klipp Lab: a {@link BitmapOverlay} of ordinary SDR images (titles, captions) on HDR content. Without this, a
 * BitmapOverlay on HDR is taken for an Ultra HDR image and must carry a gainmap - an SDR title failed the export
 * ("Video frame processing error", IllegalArgumentException). With it, the overlay is drawn like a {@link TextOverlay}:
 * its sRGB colours linearised, then {@link #sdrToHdrMatrix()} (BT.709 to BT.2020 and the SDR white's level) applied.
 */
@UnstableApi
public interface KlippSdrOverlay {
  /** Column-major 4×4 matrix from linear BT.709 (1 = SDR white) to the chain's linear BT.2020; alpha unchanged. */
  float[] sdrToHdrMatrix();
}
