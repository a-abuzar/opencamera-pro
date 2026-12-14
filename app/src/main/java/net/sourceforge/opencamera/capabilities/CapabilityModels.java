package net.sourceforge.opencamera.capabilities;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Shared immutable value models and status/facing constants for capability discovery.
 *  Kept pure Java (no Android runtime calls) so JVM unit tests can instantiate and verify fixtures.
 */
public final class CapabilityModels {
    public static final String STATUS_OK = "OK";
    public static final String STATUS_PERMISSION_DENIED = "PERMISSION_DENIED";
    public static final String STATUS_LIMITED = "LIMITED";
    public static final String STATUS_DISCONNECTED = "DISCONNECTED";
    public static final String STATUS_UNAVAILABLE = "UNAVAILABLE";
    public static final String STATUS_PARTIAL = "PARTIAL";
    public static final String STATUS_UNOPENED_CAMERA1 = "UNOPENED_CAMERA1";

    public static final String BACKEND_CAMERA2 = "Camera2";
    public static final String BACKEND_CAMERA1 = "Camera1";

    public static final String FACING_BACK = "BACK";
    public static final String FACING_FRONT = "FRONT";
    public static final String FACING_EXTERNAL = "EXTERNAL";
    public static final String FACING_UNKNOWN = "UNKNOWN";

    public static final String HW_LEGACY = "LEGACY";
    public static final String HW_LIMITED = "LIMITED";
    public static final String HW_FULL = "FULL";
    public static final String HW_LEVEL_3 = "LEVEL_3";
    public static final String HW_EXTERNAL = "EXTERNAL";
    public static final String HW_UNKNOWN = "UNKNOWN";

    private CapabilityModels() {
    }

    public static <T> List<T> immutableList(List<T> source) {
        if( source == null || source.isEmpty() ) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new ArrayList<>(source));
    }

    public static String nonNullOrEmpty(String value) {
        return value == null ? "" : value;
    }

    /** Represents a still, preview, or video stream resolution and its constraints. */
    public static final class SizeInfo {
        public final int width;
        public final int height;
        public final boolean supportsBurst;
        public final boolean isHighResolution;
        public final int maxFps;

        public SizeInfo(int width, int height, boolean supportsBurst, boolean isHighResolution, int maxFps) {
            this.width = width;
            this.height = height;
            this.supportsBurst = supportsBurst;
            this.isHighResolution = isHighResolution;
            this.maxFps = maxFps;
        }

        public long pixelCount() {
            return (long)width * (long)height;
        }

        public String dimensionsLabel() {
            return width + "x" + height;
        }
    }

    /** Represents a constrained high-speed video size and FPS range. */
    public static final class HighSpeedVideoMode {
        public final int width;
        public final int height;
        public final int minFps;
        public final int maxFps;

        public HighSpeedVideoMode(int width, int height, int minFps, int maxFps) {
            this.width = width;
            this.height = height;
            this.minFps = minFps;
            this.maxFps = maxFps;
        }

        public String label() {
            return width + "x" + height + "@" + minFps + "-" + maxFps + "fps";
        }
    }

    /** Represents AE exposure compensation range and step size. */
    public static final class ExposureCompInfo {
        public final boolean supported;
        public final int minIndex;
        public final int maxIndex;
        public final float stepEv;

        public ExposureCompInfo(boolean supported, int minIndex, int maxIndex, float stepEv) {
            this.supported = supported;
            this.minIndex = minIndex;
            this.maxIndex = maxIndex;
            this.stepEv = stepEv;
        }

        public static ExposureCompInfo unsupported() {
            return new ExposureCompInfo(false, 0, 0, 0.0f);
        }
    }

    /** Represents a Camera2 vendor extension discovered on the device and its app policy status. */
    public static final class ExtensionInfo {
        public final int extensionId;
        public final String extensionName;
        public final boolean advertised;
        public final boolean appAllowed;
        public final String exclusionReason;
        public final boolean zoomSupported;
        public final List<SizeInfo> stillSizes;
        public final List<SizeInfo> previewSizes;

        public ExtensionInfo(
                int extensionId,
                String extensionName,
                boolean advertised,
                boolean appAllowed,
                String exclusionReason,
                boolean zoomSupported,
                List<SizeInfo> stillSizes,
                List<SizeInfo> previewSizes
        ) {
            this.extensionId = extensionId;
            this.extensionName = nonNullOrEmpty(extensionName);
            this.advertised = advertised;
            this.appAllowed = appAllowed;
            this.exclusionReason = exclusionReason;
            this.zoomSupported = zoomSupported;
            this.stillSizes = immutableList(stillSizes);
            this.previewSizes = immutableList(previewSizes);
        }
    }

    /** Represents a video/audio encoder profile entry discovered from CamcorderProfile / EncoderProfiles. */
    public static final class EncoderProfileInfo {
        public final int appCameraIndex;
        public final String frameworkCameraId;
        public final int qualityId;
        public final String qualityName;
        public final int width;
        public final int height;
        public final int frameRate;
        public final int videoBitRate;
        public final int videoCodec;
        public final String videoMediaType;
        public final int chromaSubsampling;
        public final int bitDepth;
        public final int hdrFormat;
        public final int audioCodec;
        public final int audioSampleRate;
        public final int audioChannels;
        public final int audioBitRate;
        public final boolean fromEncoderProfilesApi31;

        public EncoderProfileInfo(
                int appCameraIndex,
                String frameworkCameraId,
                int qualityId,
                String qualityName,
                int width,
                int height,
                int frameRate,
                int videoBitRate,
                int videoCodec,
                String videoMediaType,
                int chromaSubsampling,
                int bitDepth,
                int hdrFormat,
                int audioCodec,
                int audioSampleRate,
                int audioChannels,
                int audioBitRate,
                boolean fromEncoderProfilesApi31
        ) {
            this.appCameraIndex = appCameraIndex;
            this.frameworkCameraId = nonNullOrEmpty(frameworkCameraId);
            this.qualityId = qualityId;
            this.qualityName = nonNullOrEmpty(qualityName);
            this.width = width;
            this.height = height;
            this.frameRate = frameRate;
            this.videoBitRate = videoBitRate;
            this.videoCodec = videoCodec;
            this.videoMediaType = videoMediaType;
            this.chromaSubsampling = chromaSubsampling;
            this.bitDepth = bitDepth;
            this.hdrFormat = hdrFormat;
            this.audioCodec = audioCodec;
            this.audioSampleRate = audioSampleRate;
            this.audioChannels = audioChannels;
            this.audioBitRate = audioBitRate;
            this.fromEncoderProfilesApi31 = fromEncoderProfilesApi31;
        }
    }

    /** Represents a motion sensor queried from SensorManager (read-only metadata). */
    public static final class MotionSensorInfo {
        public final int sensorType;
        public final String typeName;
        public final String name;
        public final String vendor;
        public final float maximumRange;
        public final int minDelayUs;

        public MotionSensorInfo(
                int sensorType,
                String typeName,
                String name,
                String vendor,
                float maximumRange,
                int minDelayUs
        ) {
            this.sensorType = sensorType;
            this.typeName = nonNullOrEmpty(typeName);
            this.name = nonNullOrEmpty(name);
            this.vendor = nonNullOrEmpty(vendor);
            this.maximumRange = maximumRange;
            this.minDelayUs = minDelayUs;
        }
    }

    /** Represents a sanitized audio input descriptor (no hardware MAC/address or personal names). */
    public static final class AudioInputInfo {
        public final int inputIndex;
        public final int deviceType;
        public final String typeName;
        public final boolean builtIn;
        public final List<Integer> sampleRates;
        public final List<Integer> channelCounts;

        public AudioInputInfo(
                int inputIndex,
                int deviceType,
                String typeName,
                boolean builtIn,
                List<Integer> sampleRates,
                List<Integer> channelCounts
        ) {
            this.inputIndex = inputIndex;
            this.deviceType = deviceType;
            this.typeName = nonNullOrEmpty(typeName);
            this.builtIn = builtIn;
            this.sampleRates = immutableList(sampleRates);
            this.channelCounts = immutableList(channelCounts);
        }
    }
}
