package net.sourceforge.opencamera.capabilities;

import net.sourceforge.opencamera.capabilities.CapabilityModels.ExposureCompInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.ExtensionInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.HighSpeedVideoMode;
import net.sourceforge.opencamera.capabilities.CapabilityModels.SizeInfo;

import java.util.List;

/** Immutable snapshot of a single logical or physical camera lens discovered on the device.
 *  Pure Java POJO (safe for plain JVM unit tests).
 */
public final class CameraCapabilitySnapshot {
    public final int appCameraIndex;
    public final String frameworkId;
    public final String logicalCameraId;
    public final String physicalCameraId;
    public final boolean isPhysicalSubCamera;
    public final String facing;
    public final String backend;
    public final String hardwareLevel;
    public final boolean limitedOrBetter;
    public final String discoveryState;
    public final String discoveryError;

    // Optics and sensor geometry
    public final List<Float> focalLengthsMm;
    public final float sensorPhysicalWidthMm;
    public final float sensorPhysicalHeightMm;
    public final float viewAngleX;
    public final float viewAngleY;
    public final List<Float> apertures;
    public final float minimumFocusDistanceDiopters;
    public final boolean zoomSupported;
    public final float minZoomRatio;
    public final float maxZoomRatio;
    public final List<String> physicalCameraIds;

    // Sizes and formats
    public final List<String> outputFormats;
    public final List<SizeInfo> stillSizes;
    public final List<SizeInfo> rawSizes;
    public final List<SizeInfo> jpegRSizes;
    public final List<SizeInfo> previewSizes;
    public final List<SizeInfo> videoSizes;
    public final List<HighSpeedVideoMode> highSpeedVideoModes;

    // AE / AF / AWB, flash, stabilization, and formats
    public final List<String> aeModes;
    public final List<String> afModes;
    public final List<String> awbModes;
    public final List<String> flashModes;
    public final ExposureCompInfo exposureComp;
    public final boolean aeLockSupported;
    public final boolean awbLockSupported;
    public final int maxAfRegions;
    public final boolean manualFocusSupported;
    public final boolean isoSupported;
    public final int minIso;
    public final int maxIso;
    public final boolean exposureTimeSupported;
    public final long minExposureTimeNs;
    public final long maxExposureTimeNs;
    public final boolean manualKelvinSupported;
    public final int minKelvin;
    public final int maxKelvin;
    public final boolean flashSupported;
    public final boolean opticalStabilizationSupported;
    public final boolean videoStabilizationSupported;
    public final boolean rawSupported;
    public final boolean jpegRSupported;
    public final boolean burstSupported;
    public final boolean expoBracketingSupported;
    public final int maxExpoBracketingNImages;
    public final boolean focusBracketingSupported;
    public final boolean tonemapCurveSupported;
    public final int tonemapMaxCurvePoints;
    public final List<ExtensionInfo> extensions;

    private CameraCapabilitySnapshot(Builder b) {
        this.appCameraIndex = b.appCameraIndex;
        this.frameworkId = CapabilityModels.nonNullOrEmpty(b.frameworkId);
        this.logicalCameraId = CapabilityModels.nonNullOrEmpty(b.logicalCameraId);
        this.physicalCameraId = b.physicalCameraId;
        this.isPhysicalSubCamera = b.isPhysicalSubCamera;
        this.facing = b.facing != null ? b.facing : CapabilityModels.FACING_UNKNOWN;
        this.backend = b.backend != null ? b.backend : CapabilityModels.BACKEND_CAMERA2;
        this.hardwareLevel = b.hardwareLevel != null ? b.hardwareLevel : CapabilityModels.HW_UNKNOWN;
        this.limitedOrBetter = b.limitedOrBetter;
        this.discoveryState = b.discoveryState != null ? b.discoveryState : CapabilityModels.STATUS_OK;
        this.discoveryError = b.discoveryError;

        this.focalLengthsMm = CapabilityModels.immutableList(b.focalLengthsMm);
        this.sensorPhysicalWidthMm = b.sensorPhysicalWidthMm;
        this.sensorPhysicalHeightMm = b.sensorPhysicalHeightMm;
        this.viewAngleX = b.viewAngleX;
        this.viewAngleY = b.viewAngleY;
        this.apertures = CapabilityModels.immutableList(b.apertures);
        this.minimumFocusDistanceDiopters = b.minimumFocusDistanceDiopters;
        this.zoomSupported = b.zoomSupported;
        this.minZoomRatio = b.minZoomRatio;
        this.maxZoomRatio = b.maxZoomRatio;
        this.physicalCameraIds = CapabilityModels.immutableList(b.physicalCameraIds);

        this.outputFormats = CapabilityModels.immutableList(b.outputFormats);
        this.stillSizes = CapabilityModels.immutableList(b.stillSizes);
        this.rawSizes = CapabilityModels.immutableList(b.rawSizes);
        this.jpegRSizes = CapabilityModels.immutableList(b.jpegRSizes);
        this.previewSizes = CapabilityModels.immutableList(b.previewSizes);
        this.videoSizes = CapabilityModels.immutableList(b.videoSizes);
        this.highSpeedVideoModes = CapabilityModels.immutableList(b.highSpeedVideoModes);

        this.aeModes = CapabilityModels.immutableList(b.aeModes);
        this.afModes = CapabilityModels.immutableList(b.afModes);
        this.awbModes = CapabilityModels.immutableList(b.awbModes);
        this.flashModes = CapabilityModels.immutableList(b.flashModes);
        this.exposureComp = b.exposureComp != null ? b.exposureComp : ExposureCompInfo.unsupported();
        this.aeLockSupported = b.aeLockSupported;
        this.awbLockSupported = b.awbLockSupported;
        this.maxAfRegions = b.maxAfRegions;
        this.manualFocusSupported = b.manualFocusSupported;
        this.isoSupported = b.isoSupported;
        this.minIso = b.minIso;
        this.maxIso = b.maxIso;
        this.exposureTimeSupported = b.exposureTimeSupported;
        this.minExposureTimeNs = b.minExposureTimeNs;
        this.maxExposureTimeNs = b.maxExposureTimeNs;
        this.manualKelvinSupported = b.manualKelvinSupported;
        this.minKelvin = b.minKelvin;
        this.maxKelvin = b.maxKelvin;
        this.flashSupported = b.flashSupported;
        this.opticalStabilizationSupported = b.opticalStabilizationSupported;
        this.videoStabilizationSupported = b.videoStabilizationSupported;
        this.rawSupported = b.rawSupported;
        this.jpegRSupported = b.jpegRSupported;
        this.burstSupported = b.burstSupported;
        this.expoBracketingSupported = b.expoBracketingSupported;
        this.maxExpoBracketingNImages = b.maxExpoBracketingNImages;
        this.focusBracketingSupported = b.focusBracketingSupported;
        this.tonemapCurveSupported = b.tonemapCurveSupported;
        this.tonemapMaxCurvePoints = b.tonemapMaxCurvePoints;
        this.extensions = CapabilityModels.immutableList(b.extensions);
    }

    public boolean isUsable() {
        return CapabilityModels.STATUS_OK.equals(discoveryState)
                || CapabilityModels.STATUS_LIMITED.equals(discoveryState);
    }

    public boolean isExtensionAppAllowed(int extensionId) {
        for(ExtensionInfo ext : extensions) {
            if( ext.extensionId == extensionId ) {
                return ext.appAllowed;
            }
        }
        return false;
    }

    public ExtensionInfo findExtension(int extensionId) {
        for(ExtensionInfo ext : extensions) {
            if( ext.extensionId == extensionId ) {
                return ext;
            }
        }
        return null;
    }

    public SizeInfo maxStillSize() {
        return stillSizes.isEmpty() ? null : stillSizes.get(0);
    }

    public static final class Builder {
        private int appCameraIndex = -1;
        private String frameworkId;
        private String logicalCameraId;
        private String physicalCameraId;
        private boolean isPhysicalSubCamera;
        private String facing = CapabilityModels.FACING_UNKNOWN;
        private String backend = CapabilityModels.BACKEND_CAMERA2;
        private String hardwareLevel = CapabilityModels.HW_UNKNOWN;
        private boolean limitedOrBetter;
        private String discoveryState = CapabilityModels.STATUS_OK;
        private String discoveryError;

        private List<Float> focalLengthsMm;
        private float sensorPhysicalWidthMm;
        private float sensorPhysicalHeightMm;
        private float viewAngleX = 55.0f;
        private float viewAngleY = 43.0f;
        private List<Float> apertures;
        private float minimumFocusDistanceDiopters;
        private boolean zoomSupported;
        private float minZoomRatio = 1.0f;
        private float maxZoomRatio = 1.0f;
        private List<String> physicalCameraIds;

        private List<String> outputFormats;
        private List<SizeInfo> stillSizes;
        private List<SizeInfo> rawSizes;
        private List<SizeInfo> jpegRSizes;
        private List<SizeInfo> previewSizes;
        private List<SizeInfo> videoSizes;
        private List<HighSpeedVideoMode> highSpeedVideoModes;

        private List<String> aeModes;
        private List<String> afModes;
        private List<String> awbModes;
        private List<String> flashModes;
        private ExposureCompInfo exposureComp = ExposureCompInfo.unsupported();
        private boolean aeLockSupported;
        private boolean awbLockSupported;
        private int maxAfRegions;
        private boolean manualFocusSupported;
        private boolean isoSupported;
        private int minIso;
        private int maxIso;
        private boolean exposureTimeSupported;
        private long minExposureTimeNs;
        private long maxExposureTimeNs;
        private boolean manualKelvinSupported;
        private int minKelvin;
        private int maxKelvin;
        private boolean flashSupported;
        private boolean opticalStabilizationSupported;
        private boolean videoStabilizationSupported;
        private boolean rawSupported;
        private boolean jpegRSupported;
        private boolean burstSupported;
        private boolean expoBracketingSupported;
        private int maxExpoBracketingNImages;
        private boolean focusBracketingSupported;
        private boolean tonemapCurveSupported;
        private int tonemapMaxCurvePoints;
        private List<ExtensionInfo> extensions;

        public Builder setAppCameraIndex(int v) { this.appCameraIndex = v; return this; }
        public Builder setFrameworkId(String v) { this.frameworkId = v; return this; }
        public Builder setLogicalCameraId(String v) { this.logicalCameraId = v; return this; }
        public Builder setPhysicalCameraId(String v) { this.physicalCameraId = v; return this; }
        public Builder setIsPhysicalSubCamera(boolean v) { this.isPhysicalSubCamera = v; return this; }
        public Builder setFacing(String v) { this.facing = v; return this; }
        public Builder setBackend(String v) { this.backend = v; return this; }
        public Builder setHardwareLevel(String v) { this.hardwareLevel = v; return this; }
        public Builder setLimitedOrBetter(boolean v) { this.limitedOrBetter = v; return this; }
        public Builder setDiscoveryState(String v) { this.discoveryState = v; return this; }
        public Builder setDiscoveryError(String v) { this.discoveryError = v; return this; }

        public Builder setFocalLengthsMm(List<Float> v) { this.focalLengthsMm = v; return this; }
        public Builder setSensorPhysicalSizeMm(float w, float h) { this.sensorPhysicalWidthMm = w; this.sensorPhysicalHeightMm = h; return this; }
        public Builder setViewAngles(float x, float y) { this.viewAngleX = x; this.viewAngleY = y; return this; }
        public Builder setApertures(List<Float> v) { this.apertures = v; return this; }
        public Builder setMinimumFocusDistanceDiopters(float v) { this.minimumFocusDistanceDiopters = v; return this; }
        public Builder setZoomRange(boolean supported, float min, float max) {
            this.zoomSupported = supported;
            this.minZoomRatio = min;
            this.maxZoomRatio = max;
            return this;
        }
        public Builder setPhysicalCameraIds(List<String> v) { this.physicalCameraIds = v; return this; }

        public Builder setOutputFormats(List<String> v) { this.outputFormats = v; return this; }
        public Builder setStillSizes(List<SizeInfo> v) { this.stillSizes = v; return this; }
        public Builder setRawSizes(List<SizeInfo> v) { this.rawSizes = v; return this; }
        public Builder setJpegRSizes(List<SizeInfo> v) { this.jpegRSizes = v; return this; }
        public Builder setPreviewSizes(List<SizeInfo> v) { this.previewSizes = v; return this; }
        public Builder setVideoSizes(List<SizeInfo> v) { this.videoSizes = v; return this; }
        public Builder setHighSpeedVideoModes(List<HighSpeedVideoMode> v) { this.highSpeedVideoModes = v; return this; }

        public Builder setAeModes(List<String> v) { this.aeModes = v; return this; }
        public Builder setAfModes(List<String> v) { this.afModes = v; return this; }
        public Builder setAwbModes(List<String> v) { this.awbModes = v; return this; }
        public Builder setFlashModes(List<String> v) { this.flashModes = v; return this; }
        public Builder setExposureComp(ExposureCompInfo v) { this.exposureComp = v; return this; }
        public Builder setAeLockSupported(boolean v) { this.aeLockSupported = v; return this; }
        public Builder setAwbLockSupported(boolean v) { this.awbLockSupported = v; return this; }
        public Builder setMaxAfRegions(int v) { this.maxAfRegions = v; return this; }
        public Builder setManualFocusSupported(boolean v) { this.manualFocusSupported = v; return this; }
        public Builder setIsoRange(boolean supported, int min, int max) {
            this.isoSupported = supported;
            this.minIso = min;
            this.maxIso = max;
            return this;
        }
        public Builder setExposureTimeRange(boolean supported, long minNs, long maxNs) {
            this.exposureTimeSupported = supported;
            this.minExposureTimeNs = minNs;
            this.maxExposureTimeNs = maxNs;
            return this;
        }
        public Builder setManualKelvinRange(boolean supported, int min, int max) {
            this.manualKelvinSupported = supported;
            this.minKelvin = min;
            this.maxKelvin = max;
            return this;
        }
        public Builder setFlashSupported(boolean v) { this.flashSupported = v; return this; }
        public Builder setOpticalStabilizationSupported(boolean v) { this.opticalStabilizationSupported = v; return this; }
        public Builder setVideoStabilizationSupported(boolean v) { this.videoStabilizationSupported = v; return this; }
        public Builder setRawSupported(boolean v) { this.rawSupported = v; return this; }
        public Builder setJpegRSupported(boolean v) { this.jpegRSupported = v; return this; }
        public Builder setBurstSupported(boolean v) { this.burstSupported = v; return this; }
        public Builder setExpoBracketing(boolean supported, int maxImages) {
            this.expoBracketingSupported = supported;
            this.maxExpoBracketingNImages = maxImages;
            return this;
        }
        public Builder setFocusBracketingSupported(boolean v) { this.focusBracketingSupported = v; return this; }
        public Builder setTonemapCurve(boolean supported, int maxPoints) {
            this.tonemapCurveSupported = supported;
            this.tonemapMaxCurvePoints = maxPoints;
            return this;
        }
        public Builder setExtensions(List<ExtensionInfo> v) { this.extensions = v; return this; }

        public CameraCapabilitySnapshot build() {
            return new CameraCapabilitySnapshot(this);
        }
    }
}
