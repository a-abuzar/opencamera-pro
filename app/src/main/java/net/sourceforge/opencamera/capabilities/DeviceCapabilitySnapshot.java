package net.sourceforge.opencamera.capabilities;

import net.sourceforge.opencamera.capabilities.CapabilityModels.AudioInputInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.EncoderProfileInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.MotionSensorInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Immutable device-wide capability snapshot built by CapabilityEnumerator.
 *  Excludes personal paths, device serials, GPS, media, and personal Bluetooth names.
 */
public final class DeviceCapabilitySnapshot {
    public final String manufacturer;
    public final String model;
    public final String androidRelease;
    public final int sdkInt;
    public final String firmwareBuild;
    public final String buildFingerprint;
    public final String appVersionName;
    public final int appVersionCode;
    public final String selectedBackend;
    public final boolean cameraPermissionGranted;
    public final int largeHeapMb;
    public final boolean isSamsung;
    public final boolean vendorExtensionsBlocked;
    public final String vendorExtensionBlockReason;
    public final String discoveryStatus;
    public final String discoveryError;
    public final List<String> warnings;
    public final List<CameraCapabilitySnapshot> cameras;
    public final List<EncoderProfileInfo> encoderProfiles;
    public final List<MotionSensorInfo> motionSensors;
    public final List<AudioInputInfo> audioInputs;

    private DeviceCapabilitySnapshot(Builder b) {
        this.manufacturer = CapabilityModels.nonNullOrEmpty(b.manufacturer);
        this.model = CapabilityModels.nonNullOrEmpty(b.model);
        this.androidRelease = CapabilityModels.nonNullOrEmpty(b.androidRelease);
        this.sdkInt = b.sdkInt;
        this.firmwareBuild = CapabilityModels.nonNullOrEmpty(b.firmwareBuild);
        this.buildFingerprint = CapabilityModels.nonNullOrEmpty(b.buildFingerprint);
        this.appVersionName = CapabilityModels.nonNullOrEmpty(b.appVersionName);
        this.appVersionCode = b.appVersionCode;
        this.selectedBackend = b.selectedBackend != null ? b.selectedBackend : CapabilityModels.BACKEND_CAMERA2;
        this.cameraPermissionGranted = b.cameraPermissionGranted;
        this.largeHeapMb = b.largeHeapMb;
        this.isSamsung = b.isSamsung;
        this.vendorExtensionsBlocked = b.vendorExtensionsBlocked;
        this.vendorExtensionBlockReason = b.vendorExtensionBlockReason;
        this.discoveryStatus = b.discoveryStatus != null ? b.discoveryStatus : CapabilityModels.STATUS_OK;
        this.discoveryError = b.discoveryError;
        this.warnings = CapabilityModels.immutableList(b.warnings);
        this.cameras = CapabilityModels.immutableList(b.cameras);
        this.encoderProfiles = CapabilityModels.immutableList(b.encoderProfiles);
        this.motionSensors = CapabilityModels.immutableList(b.motionSensors);
        this.audioInputs = CapabilityModels.immutableList(b.audioInputs);
    }

    public List<CameraCapabilitySnapshot> getLogicalCameras() {
        List<CameraCapabilitySnapshot> result = new ArrayList<>();
        for(CameraCapabilitySnapshot c : cameras) {
            if( !c.isPhysicalSubCamera ) {
                result.add(c);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public List<CameraCapabilitySnapshot> getPhysicalSubCameras(String logicalId) {
        List<CameraCapabilitySnapshot> result = new ArrayList<>();
        for(CameraCapabilitySnapshot c : cameras) {
            if( c.isPhysicalSubCamera && logicalId != null && logicalId.equals(c.logicalCameraId) ) {
                result.add(c);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public CameraCapabilitySnapshot findCamera(int appCameraIndex, String physicalCameraId) {
        for(CameraCapabilitySnapshot c : cameras) {
            if( physicalCameraId != null ) {
                if( c.isPhysicalSubCamera
                        && c.appCameraIndex == appCameraIndex
                        && physicalCameraId.equals(c.physicalCameraId) ) {
                    return c;
                }
            }
            else if( !c.isPhysicalSubCamera && c.appCameraIndex == appCameraIndex ) {
                return c;
            }
        }
        return null;
    }

    public boolean hasUsableGyroAndAccel() {
        boolean hasGyro = false;
        boolean hasAccel = false;
        for(MotionSensorInfo s : motionSensors) {
            if( s.sensorType == 4 ) { // Sensor.TYPE_GYROSCOPE
                hasGyro = true;
            }
            else if( s.sensorType == 1 ) { // Sensor.TYPE_ACCELEROMETER
                hasAccel = true;
            }
        }
        return hasGyro && hasAccel;
    }

    public List<EncoderProfileInfo> getEncoderProfilesForCamera(int appCameraIndex) {
        List<EncoderProfileInfo> result = new ArrayList<>();
        for(EncoderProfileInfo ep : encoderProfiles) {
            if( ep.appCameraIndex == appCameraIndex ) {
                result.add(ep);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public static final class Builder {
        private String manufacturer;
        private String model;
        private String androidRelease;
        private int sdkInt;
        private String firmwareBuild;
        private String buildFingerprint;
        private String appVersionName;
        private int appVersionCode;
        private String selectedBackend = CapabilityModels.BACKEND_CAMERA2;
        private boolean cameraPermissionGranted;
        private int largeHeapMb;
        private boolean isSamsung;
        private boolean vendorExtensionsBlocked;
        private String vendorExtensionBlockReason;
        private String discoveryStatus = CapabilityModels.STATUS_OK;
        private String discoveryError;
        private List<String> warnings;
        private List<CameraCapabilitySnapshot> cameras;
        private List<EncoderProfileInfo> encoderProfiles;
        private List<MotionSensorInfo> motionSensors;
        private List<AudioInputInfo> audioInputs;

        public Builder setDeviceInfo(
                String manufacturer,
                String model,
                String androidRelease,
                int sdkInt,
                String firmwareBuild,
                String buildFingerprint
        ) {
            this.manufacturer = manufacturer;
            this.model = model;
            this.androidRelease = androidRelease;
            this.sdkInt = sdkInt;
            this.firmwareBuild = firmwareBuild;
            this.buildFingerprint = buildFingerprint;
            return this;
        }

        public Builder setAppInfo(String versionName, int versionCode) {
            this.appVersionName = versionName;
            this.appVersionCode = versionCode;
            return this;
        }

        public Builder setSelectedBackend(String v) { this.selectedBackend = v; return this; }
        public Builder setCameraPermissionGranted(boolean v) { this.cameraPermissionGranted = v; return this; }
        public Builder setLargeHeapMb(int v) { this.largeHeapMb = v; return this; }
        public Builder setIsSamsung(boolean v) { this.isSamsung = v; return this; }
        public Builder setVendorExtensionsBlocked(boolean blocked, String reason) {
            this.vendorExtensionsBlocked = blocked;
            this.vendorExtensionBlockReason = reason;
            return this;
        }
        public Builder setDiscoveryStatus(String status, String error) {
            this.discoveryStatus = status;
            this.discoveryError = error;
            return this;
        }
        public Builder setWarnings(List<String> v) { this.warnings = v; return this; }
        public Builder setCameras(List<CameraCapabilitySnapshot> v) { this.cameras = v; return this; }
        public Builder setEncoderProfiles(List<EncoderProfileInfo> v) { this.encoderProfiles = v; return this; }
        public Builder setMotionSensors(List<MotionSensorInfo> v) { this.motionSensors = v; return this; }
        public Builder setAudioInputs(List<AudioInputInfo> v) { this.audioInputs = v; return this; }

        public DeviceCapabilitySnapshot build() {
            return new DeviceCapabilitySnapshot(this);
        }
    }
}
