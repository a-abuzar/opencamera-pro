package net.sourceforge.opencamera.capabilities;

import net.sourceforge.opencamera.capabilities.CapabilityModels.SizeInfo;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pure-Java policy request, disable-reason, and resolution plan types for 02b. */
public final class CapabilityPolicyModels {
    public static final String CTRL_MODE = "mode";
    public static final String CTRL_MANUAL_EXPOSURE = "manual_exposure";
    public static final String CTRL_ISO = "iso";
    public static final String CTRL_SHUTTER_SPEED = "shutter_speed";
    public static final String CTRL_EV_COMP = "ev_comp";
    public static final String CTRL_AE_LOCK = "ae_lock";
    public static final String CTRL_MANUAL_FOCUS = "manual_focus";
    public static final String CTRL_MANUAL_KELVIN = "manual_kelvin";
    public static final String CTRL_AWB_LOCK = "awb_lock";
    public static final String CTRL_RAW = "raw";
    public static final String CTRL_JPEG_R = "jpeg_r";
    public static final String CTRL_FAST_BURST = "fast_burst";
    public static final String CTRL_RESOLUTION = "still_resolution";
    public static final String CTRL_ZOOM = "zoom";
    public static final String CTRL_HIGH_SPEED_VIDEO = "high_speed_video";
    public static final String CTRL_OPTICAL_STABILIZATION = "optical_stabilization";
    public static final String CTRL_VIDEO_STABILIZATION = "video_stabilization";
    public static final String CTRL_AUTO_STABILISE = "auto_stabilise";
    public static final String CTRL_VENDOR_EXTENSION = "vendor_extension";

    private CapabilityPolicyModels() {
    }

    public enum RequestedMode {
        NATURAL(false, false, -1),
        CLASSIC(false, false, -1),
        DRO(false, false, -1),
        MOTION(false, false, -1),
        MAX_DETAIL(false, false, -1),
        NR_LOW_LIGHT(false, false, -1),
        NIGHT_HANDHELD(false, false, -1),
        NIGHT_TRIPOD(false, false, -1),
        HDR_BRACKET(false, false, -1),
        EXPO_BRACKETING(false, false, -1),
        FOCUS_BRACKETING(false, false, -1),
        FAST_BURST(false, false, -1),
        PANORAMA(false, false, -1),
        EXTENSION_AUTO(false, true, SamsungSafeguards.EXTENSION_AUTOMATIC_ID),
        EXTENSION_FACE_RETOUCH(false, true, SamsungSafeguards.EXTENSION_FACE_RETOUCH_ID),
        EXTENSION_BOKEH(false, true, SamsungSafeguards.EXTENSION_BOKEH_ID),
        EXTENSION_HDR(false, true, SamsungSafeguards.EXTENSION_HDR_ID),
        EXTENSION_NIGHT(false, true, SamsungSafeguards.EXTENSION_NIGHT_ID),
        VIDEO_STANDARD(true, false, -1),
        VIDEO_HIGH_SPEED(true, false, -1);

        public final boolean isVideo;
        public final boolean isExtension;
        public final int extensionId;

        RequestedMode(boolean isVideo, boolean isExtension, int extensionId) {
            this.isVideo = isVideo;
            this.isExtension = isExtension;
            this.extensionId = extensionId;
        }
    }

    public enum RawOutputMode {
        NONE,
        JPEG_PLUS_RAW,
        RAW_ONLY
    }

    /** Immutable requested camera/control settings submitted for validation. */
    public static final class RequestedCaptureSettings {
        public final boolean manualExposureRequested;
        public final int manualIso;
        public final long exposureTimeNs;
        public final int evIndex;
        public final boolean aeLock;
        public final boolean manualFocusRequested;
        public final float focusDistanceDiopters;
        public final boolean manualKelvinRequested;
        public final int kelvin;
        public final boolean awbLock;
        public final RawOutputMode rawMode;
        public final boolean jpegRRequested;
        public final boolean fastBurstRequested;
        public final boolean hdrSaveBaseExpo;
        public final boolean allowBurstRawPreference;
        public final boolean imageCaptureIntent;
        public final int stillWidth;
        public final int stillHeight;
        public final float zoomRatio;
        public final int videoWidth;
        public final int videoHeight;
        public final int videoFps;
        public final boolean opticalStabilizationRequested;
        public final boolean videoStabilizationRequested;
        public final boolean autoStabiliseRequested;
        public final boolean flashRequested;

        private RequestedCaptureSettings(Builder b) {
            this.manualExposureRequested = b.manualExposureRequested;
            this.manualIso = b.manualIso;
            this.exposureTimeNs = b.exposureTimeNs;
            this.evIndex = b.evIndex;
            this.aeLock = b.aeLock;
            this.manualFocusRequested = b.manualFocusRequested;
            this.focusDistanceDiopters = b.focusDistanceDiopters;
            this.manualKelvinRequested = b.manualKelvinRequested;
            this.kelvin = b.kelvin;
            this.awbLock = b.awbLock;
            this.rawMode = b.rawMode != null ? b.rawMode : RawOutputMode.NONE;
            this.jpegRRequested = b.jpegRRequested;
            this.fastBurstRequested = b.fastBurstRequested;
            this.hdrSaveBaseExpo = b.hdrSaveBaseExpo;
            this.allowBurstRawPreference = b.allowBurstRawPreference;
            this.imageCaptureIntent = b.imageCaptureIntent;
            this.stillWidth = b.stillWidth;
            this.stillHeight = b.stillHeight;
            this.zoomRatio = b.zoomRatio > 0.0f ? b.zoomRatio : 1.0f;
            this.videoWidth = b.videoWidth;
            this.videoHeight = b.videoHeight;
            this.videoFps = b.videoFps;
            this.opticalStabilizationRequested = b.opticalStabilizationRequested;
            this.videoStabilizationRequested = b.videoStabilizationRequested;
            this.autoStabiliseRequested = b.autoStabiliseRequested;
            this.flashRequested = b.flashRequested;
        }

        public static RequestedCaptureSettings safeAutoDefaults() {
            return new Builder().build();
        }

        public Builder toBuilder() {
            return new Builder()
                    .setManualExposure(manualExposureRequested, manualIso, exposureTimeNs)
                    .setEvIndex(evIndex)
                    .setAeLock(aeLock)
                    .setManualFocus(manualFocusRequested, focusDistanceDiopters)
                    .setManualKelvin(manualKelvinRequested, kelvin)
                    .setAwbLock(awbLock)
                    .setRawMode(rawMode)
                    .setJpegRRequested(jpegRRequested)
                    .setFastBurstRequested(fastBurstRequested)
                    .setHdrSaveBaseExpo(hdrSaveBaseExpo)
                    .setAllowBurstRawPreference(allowBurstRawPreference)
                    .setImageCaptureIntent(imageCaptureIntent)
                    .setStillSize(stillWidth, stillHeight)
                    .setZoomRatio(zoomRatio)
                    .setVideoProfile(videoWidth, videoHeight, videoFps)
                    .setOpticalStabilizationRequested(opticalStabilizationRequested)
                    .setVideoStabilizationRequested(videoStabilizationRequested)
                    .setAutoStabiliseRequested(autoStabiliseRequested)
                    .setFlashRequested(flashRequested);
        }

        public static final class Builder {
            private boolean manualExposureRequested;
            private int manualIso;
            private long exposureTimeNs;
            private int evIndex;
            private boolean aeLock;
            private boolean manualFocusRequested;
            private float focusDistanceDiopters;
            private boolean manualKelvinRequested;
            private int kelvin = 5000;
            private boolean awbLock;
            private RawOutputMode rawMode = RawOutputMode.NONE;
            private boolean jpegRRequested;
            private boolean fastBurstRequested = true;
            private boolean hdrSaveBaseExpo;
            private boolean allowBurstRawPreference = true;
            private boolean imageCaptureIntent;
            private int stillWidth;
            private int stillHeight;
            private float zoomRatio = 1.0f;
            private int videoWidth;
            private int videoHeight;
            private int videoFps = 30;
            private boolean opticalStabilizationRequested = true;
            private boolean videoStabilizationRequested;
            private boolean autoStabiliseRequested;
            private boolean flashRequested;

            public Builder setManualExposure(boolean enabled, int iso, long exposureTimeNs) {
                this.manualExposureRequested = enabled;
                this.manualIso = iso;
                this.exposureTimeNs = exposureTimeNs;
                return this;
            }
            public Builder setEvIndex(int v) { this.evIndex = v; return this; }
            public Builder setAeLock(boolean v) { this.aeLock = v; return this; }
            public Builder setManualFocus(boolean enabled, float diopters) {
                this.manualFocusRequested = enabled;
                this.focusDistanceDiopters = diopters;
                return this;
            }
            public Builder setManualKelvin(boolean enabled, int kelvin) {
                this.manualKelvinRequested = enabled;
                this.kelvin = kelvin;
                return this;
            }
            public Builder setAwbLock(boolean v) { this.awbLock = v; return this; }
            public Builder setRawMode(RawOutputMode v) { this.rawMode = v; return this; }
            public Builder setJpegRRequested(boolean v) { this.jpegRRequested = v; return this; }
            public Builder setFastBurstRequested(boolean v) { this.fastBurstRequested = v; return this; }
            public Builder setHdrSaveBaseExpo(boolean v) { this.hdrSaveBaseExpo = v; return this; }
            public Builder setAllowBurstRawPreference(boolean v) { this.allowBurstRawPreference = v; return this; }
            public Builder setImageCaptureIntent(boolean v) { this.imageCaptureIntent = v; return this; }
            public Builder setStillSize(int w, int h) { this.stillWidth = w; this.stillHeight = h; return this; }
            public Builder setZoomRatio(float v) { this.zoomRatio = v; return this; }
            public Builder setVideoProfile(int w, int h, int fps) {
                this.videoWidth = w;
                this.videoHeight = h;
                this.videoFps = fps;
                return this;
            }
            public Builder setOpticalStabilizationRequested(boolean v) { this.opticalStabilizationRequested = v; return this; }
            public Builder setVideoStabilizationRequested(boolean v) { this.videoStabilizationRequested = v; return this; }
            public Builder setAutoStabiliseRequested(boolean v) { this.autoStabiliseRequested = v; return this; }
            public Builder setFlashRequested(boolean v) { this.flashRequested = v; return this; }

            public RequestedCaptureSettings build() {
                return new RequestedCaptureSettings(this);
            }
        }
    }

    /** Explains why a control or requested option was disabled or clamped. */
    public static final class DisabledControlReason {
        public final String controlKey;
        public final String reasonCode;
        public final String message;

        public DisabledControlReason(String controlKey, String reasonCode, String message) {
            this.controlKey = CapabilityModels.nonNullOrEmpty(controlKey);
            this.reasonCode = CapabilityModels.nonNullOrEmpty(reasonCode);
            this.message = CapabilityModels.nonNullOrEmpty(message);
        }
    }

    /** Immutable validated result returned by CapabilityResolver. */
    public static final class ResolvedCapturePlan {
        public final CameraCapabilitySnapshot activeLens;
        public final RequestedMode requestedMode;
        public final RequestedMode effectiveMode;
        public final RequestedCaptureSettings resolvedSettings;
        public final SizeInfo selectedStillSize;
        public final long previewExposureCapNs;
        public final long captureExposureCapNs;
        public final boolean manualExposureAllowed;
        public final boolean rawAllowed;
        public final boolean jpegRAllowed;
        public final boolean fastBurstAllowed;
        public final boolean zoomAllowed;
        public final boolean highSpeedVideoAllowed;
        public final boolean opticalStabilizationActive;
        public final boolean videoStabilizationActive;
        public final boolean autoStabiliseActive;
        public final boolean fallbackTriggered;
        public final String fallbackReason;
        public final List<DisabledControlReason> disabledControls;
        private final Map<String, DisabledControlReason> disabledByKey;

        public ResolvedCapturePlan(
                CameraCapabilitySnapshot activeLens,
                RequestedMode requestedMode,
                RequestedMode effectiveMode,
                RequestedCaptureSettings resolvedSettings,
                SizeInfo selectedStillSize,
                long previewExposureCapNs,
                long captureExposureCapNs,
                boolean manualExposureAllowed,
                boolean rawAllowed,
                boolean jpegRAllowed,
                boolean fastBurstAllowed,
                boolean zoomAllowed,
                boolean highSpeedVideoAllowed,
                boolean opticalStabilizationActive,
                boolean videoStabilizationActive,
                boolean autoStabiliseActive,
                boolean fallbackTriggered,
                String fallbackReason,
                List<DisabledControlReason> disabledControls
        ) {
            this.activeLens = activeLens;
            this.requestedMode = requestedMode;
            this.effectiveMode = effectiveMode;
            this.resolvedSettings = resolvedSettings;
            this.selectedStillSize = selectedStillSize;
            this.previewExposureCapNs = previewExposureCapNs;
            this.captureExposureCapNs = captureExposureCapNs;
            this.manualExposureAllowed = manualExposureAllowed;
            this.rawAllowed = rawAllowed;
            this.jpegRAllowed = jpegRAllowed;
            this.fastBurstAllowed = fastBurstAllowed;
            this.zoomAllowed = zoomAllowed;
            this.highSpeedVideoAllowed = highSpeedVideoAllowed;
            this.opticalStabilizationActive = opticalStabilizationActive;
            this.videoStabilizationActive = videoStabilizationActive;
            this.autoStabiliseActive = autoStabiliseActive;
            this.fallbackTriggered = fallbackTriggered;
            this.fallbackReason = fallbackReason;
            this.disabledControls = CapabilityModels.immutableList(disabledControls);
            Map<String, DisabledControlReason> map = new LinkedHashMap<>();
            for(DisabledControlReason r : this.disabledControls) {
                map.put(r.controlKey, r);
            }
            this.disabledByKey = Collections.unmodifiableMap(map);
        }

        public boolean isControlDisabled(String controlKey) {
            return disabledByKey.containsKey(controlKey);
        }

        public DisabledControlReason getDisabledReason(String controlKey) {
            return disabledByKey.get(controlKey);
        }
    }
}
