package net.sourceforge.opencamera.capabilities;

import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RequestedMode;

/** Central pure-Java policy constants and Samsung/memory safeguards shared by the
 *  capability resolver and verification reporting.
 *  Preserves upstream CameraController2 / Preview / MainActivity guardrails without
 *  hard-coding device-specific lens indices.
 */
public final class SamsungSafeguards {
    public static final long PREVIEW_MAX_EXPOSURE_NS = 200_000_000L; // 0.2s (CameraController2.max_preview_exposure_time_c)
    public static final long NR_MAX_EXPOSURE_NS = 2_000_000_000L;    // 2.0s (Preview.getMaximumExposureTime NR cap)
    public static final long BURST_MAX_EXPOSURE_NS = 500_000_000L;   // 0.5s (Preview.getMaximumExposureTime burst/bracket cap)

    public static final long HDR_NR_MAX_MEGAPIXELS = 18_000_000L;    // 18MP cap (MyApplicationInterface.getCameraResolutionPref)
    public static final int PANORAMA_MAX_WIDTH = 2080;               // 2080px width cap (choosePanoramaResolution)

    public static final int MIN_HEAP_AUTO_STABILISE_MB = 128;
    public static final int MIN_HEAP_HDR_MB = 128;
    public static final int MIN_HEAP_PANORAMA_MB = 256;
    public static final int MIN_HEAP_FAST_BURST_MB = 512;
    public static final int MIN_HEAP_NR_MB = 512;
    public static final int MIN_HEAP_BURST_RAW_MB = 512;

    public static final int EXTENSION_AUTOMATIC_ID = 0;
    public static final int EXTENSION_FACE_RETOUCH_ID = 1;
    public static final int EXTENSION_BOKEH_ID = 2;
    public static final int EXTENSION_HDR_ID = 3;
    public static final int EXTENSION_NIGHT_ID = 4;

    private SamsungSafeguards() {
    }

    /** Preserves production Samsung fast-burst restriction for HDR and exposure bracketing
     *  so slow burst + CameraController2.adjustPreviewToStill remains intact.
     */
    public static boolean isFastBurstRestricted(boolean isSamsung, RequestedMode mode) {
        if( !isSamsung || mode == null ) {
            return false;
        }
        return mode == RequestedMode.HDR_BRACKET || mode == RequestedMode.EXPO_BRACKETING;
    }

    /** Preserves Camera2 preview exposure cap (0.2s max). */
    public static long clampPreviewExposureNs(long requestedExposureNs, long sensorMinNs, long sensorMaxNs) {
        long maxPreview = sensorMaxNs > 0L ? Math.min(sensorMaxNs, PREVIEW_MAX_EXPOSURE_NS) : PREVIEW_MAX_EXPOSURE_NS;
        return clampRange(requestedExposureNs, sensorMinNs, maxPreview);
    }

    /** Computes maximum allowed capture exposure duration (ns) for the resolved mode. */
    public static long effectiveMaxCaptureExposureNs(RequestedMode mode, long sensorMaxNs) {
        if( sensorMaxNs <= 0L ) {
            return 0L;
        }
        if( mode == RequestedMode.NIGHT_HANDHELD || mode == RequestedMode.NR_LOW_LIGHT ) {
            return Math.min(sensorMaxNs, NR_MAX_EXPOSURE_NS);
        }
        if( mode == RequestedMode.HDR_BRACKET
                || mode == RequestedMode.EXPO_BRACKETING
                || mode == RequestedMode.FOCUS_BRACKETING
                || mode == RequestedMode.FAST_BURST
                || mode == RequestedMode.MAX_DETAIL
                || mode == RequestedMode.MOTION ) {
            return Math.min(sensorMaxNs, BURST_MAX_EXPOSURE_NS);
        }
        return sensorMaxNs;
    }

    public static long clampCaptureExposureNs(RequestedMode mode, long requestedExposureNs, long sensorMinNs, long sensorMaxNs) {
        long effectiveMax = effectiveMaxCaptureExposureNs(mode, sensorMaxNs);
        return clampRange(requestedExposureNs, sensorMinNs, effectiveMax);
    }

    private static long clampRange(long value, long minVal, long maxVal) {
        if( maxVal > 0L && value > maxVal ) {
            return maxVal;
        }
        if( minVal > 0L && value < minVal ) {
            return minVal;
        }
        return value;
    }
}
