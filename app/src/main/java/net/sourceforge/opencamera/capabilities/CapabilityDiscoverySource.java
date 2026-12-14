package net.sourceforge.opencamera.capabilities;

import net.sourceforge.opencamera.capabilities.CapabilityModels.AudioInputInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.EncoderProfileInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.MotionSensorInfo;

import java.util.List;

/** Pure-Java source abstraction consumed by CapabilityEnumerator.
 *  Allows Android discovery and deterministic JVM unit-test fixtures (null, limited,
 *  disconnected, permission-denied) to share the exact enumeration pipeline.
 */
public interface CapabilityDiscoverySource {
    final class DeviceEnvironment {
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

        public DeviceEnvironment(
                String manufacturer,
                String model,
                String androidRelease,
                int sdkInt,
                String firmwareBuild,
                String buildFingerprint,
                String appVersionName,
                int appVersionCode,
                String selectedBackend,
                boolean cameraPermissionGranted,
                int largeHeapMb,
                boolean isSamsung,
                boolean vendorExtensionsBlocked,
                String vendorExtensionBlockReason
        ) {
            this.manufacturer = manufacturer;
            this.model = model;
            this.androidRelease = androidRelease;
            this.sdkInt = sdkInt;
            this.firmwareBuild = firmwareBuild;
            this.buildFingerprint = buildFingerprint;
            this.appVersionName = appVersionName;
            this.appVersionCode = appVersionCode;
            this.selectedBackend = selectedBackend;
            this.cameraPermissionGranted = cameraPermissionGranted;
            this.largeHeapMb = largeHeapMb;
            this.isSamsung = isSamsung;
            this.vendorExtensionsBlocked = vendorExtensionsBlocked;
            this.vendorExtensionBlockReason = vendorExtensionBlockReason;
        }
    }

    /** Outcome wrapper for probing a single camera or ID list cleanly without raw Android exceptions. */
    final class ProbeOutcome<T> {
        public final T value;
        public final String status;
        public final String error;

        private ProbeOutcome(T value, String status, String error) {
            this.value = value;
            this.status = status;
            this.error = error;
        }

        public static <T> ProbeOutcome<T> ok(T value) {
            return new ProbeOutcome<>(value, CapabilityModels.STATUS_OK, null);
        }

        public static <T> ProbeOutcome<T> failure(String status, String error) {
            return new ProbeOutcome<>(null, status, error);
        }
    }

    DeviceEnvironment readDeviceEnvironment();

    /** Returns ordered logical framework camera IDs ("0", "1", ...), or failure outcome. */
    ProbeOutcome<List<String>> listLogicalCameraIds();

    /** Enumerates one logical camera at boundary index appCameraIndex. */
    ProbeOutcome<CameraCapabilitySnapshot> probeLogicalCamera(int appCameraIndex, String frameworkId);

    /** Enumerates one physical sub-camera backing a logical multi-camera. */
    ProbeOutcome<CameraCapabilitySnapshot> probePhysicalCamera(
            int appCameraIndex,
            String logicalFrameworkId,
            String physicalFrameworkId
    );

    List<EncoderProfileInfo> readEncoderProfiles(int appCameraIndex, String frameworkId);

    List<MotionSensorInfo> readMotionSensors();

    List<AudioInputInfo> readAudioInputs();
}
