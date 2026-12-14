package net.sourceforge.opencamera.capabilities;

import net.sourceforge.opencamera.capabilities.CapabilityDiscoverySource.DeviceEnvironment;
import net.sourceforge.opencamera.capabilities.CapabilityDiscoverySource.ProbeOutcome;
import net.sourceforge.opencamera.capabilities.CapabilityModels.AudioInputInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.EncoderProfileInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.MotionSensorInfo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Pure-Java capability enumeration orchestrator.
 *  Strictly gates camera discovery on explicit CAMERA permission grant, maps framework
 *  IDs at the boundary, probes logical and physical cameras safely, and degrades
 *  gracefully on null, limited, disconnected, or permission-denied conditions.
 *  Never triggers or requests microphone (RECORD_AUDIO) permission.
 */
public final class CapabilityEnumerator {
    private CapabilityEnumerator() {
    }

    public static DeviceCapabilitySnapshot enumerate(CapabilityDiscoverySource source) {
        if( source == null ) {
            return new DeviceCapabilitySnapshot.Builder()
                    .setDiscoveryStatus(CapabilityModels.STATUS_UNAVAILABLE, "null_discovery_source")
                    .build();
        }

        DeviceEnvironment env = source.readDeviceEnvironment();
        if( env == null ) {
            return new DeviceCapabilitySnapshot.Builder()
                    .setDiscoveryStatus(CapabilityModels.STATUS_UNAVAILABLE, "null_device_environment")
                    .build();
        }

        List<String> warnings = new ArrayList<>();
        List<MotionSensorInfo> sensors = safeReadMotionSensors(source, warnings);
        List<AudioInputInfo> audioInputs = safeReadAudioInputs(source, warnings);

        DeviceCapabilitySnapshot.Builder builder = new DeviceCapabilitySnapshot.Builder()
                .setDeviceInfo(
                        env.manufacturer,
                        env.model,
                        env.androidRelease,
                        env.sdkInt,
                        env.firmwareBuild,
                        env.buildFingerprint
                )
                .setAppInfo(env.appVersionName, env.appVersionCode)
                .setSelectedBackend(env.selectedBackend)
                .setCameraPermissionGranted(env.cameraPermissionGranted)
                .setLargeHeapMb(env.largeHeapMb)
                .setIsSamsung(env.isSamsung)
                .setVendorExtensionsBlocked(env.vendorExtensionsBlocked, env.vendorExtensionBlockReason)
                .setMotionSensors(sensors)
                .setAudioInputs(audioInputs);

        if( !env.cameraPermissionGranted ) {
            warnings.add("camera_permission_denied_before_discovery");
            return builder
                    .setDiscoveryStatus(CapabilityModels.STATUS_PERMISSION_DENIED, "camera_permission_denied")
                    .setWarnings(warnings)
                    .build();
        }

        ProbeOutcome<List<String>> idListOutcome;
        try {
            idListOutcome = source.listLogicalCameraIds();
        }
        catch(Throwable t) {
            idListOutcome = ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, safeMessage(t));
        }

        if( idListOutcome == null || idListOutcome.value == null || idListOutcome.value.isEmpty() ) {
            String status = (idListOutcome != null && idListOutcome.status != null && !CapabilityModels.STATUS_OK.equals(idListOutcome.status))
                    ? idListOutcome.status
                    : CapabilityModels.STATUS_UNAVAILABLE;
            String err = (idListOutcome != null && idListOutcome.error != null)
                    ? idListOutcome.error
                    : "no_logical_cameras_reported";
            warnings.add(err);
            return builder
                    .setDiscoveryStatus(status, err)
                    .setWarnings(warnings)
                    .build();
        }

        List<String> logicalIds = idListOutcome.value;
        List<CameraCapabilitySnapshot> cameras = new ArrayList<>();
        List<EncoderProfileInfo> encoderProfiles = new ArrayList<>();

        int usableCount = 0;
        int failedCount = 0;
        boolean sawLimitedOnly = true;
        boolean sawPermissionDenied = false;
        boolean sawDisconnected = false;

        for(int appIdx = 0; appIdx < logicalIds.size(); appIdx++) {
            String frameworkId = logicalIds.get(appIdx);
            if( frameworkId == null || frameworkId.trim().isEmpty() ) {
                failedCount++;
                warnings.add("null_or_empty_camera_id_at_index_" + appIdx);
                cameras.add(new CameraCapabilitySnapshot.Builder()
                        .setAppCameraIndex(appIdx)
                        .setFrameworkId("")
                        .setLogicalCameraId("")
                        .setBackend(env.selectedBackend)
                        .setDiscoveryState(CapabilityModels.STATUS_UNAVAILABLE)
                        .setDiscoveryError("null_or_empty_camera_id")
                        .build());
                continue;
            }

            ProbeOutcome<CameraCapabilitySnapshot> outcome = safeProbeLogical(source, appIdx, frameworkId);
            CameraCapabilitySnapshot logicalSnap = materialiseOutcomeSnapshot(
                    outcome, appIdx, frameworkId, frameworkId, null, false, env.selectedBackend
            );
            cameras.add(logicalSnap);

            if( logicalSnap.isUsable() ) {
                usableCount++;
                if( CapabilityModels.STATUS_OK.equals(logicalSnap.discoveryState)
                        && !CapabilityModels.HW_LEGACY.equals(logicalSnap.hardwareLevel)
                        && !CapabilityModels.HW_LIMITED.equals(logicalSnap.hardwareLevel) ) {
                    sawLimitedOnly = false;
                }
            }
            else {
                failedCount++;
                if( CapabilityModels.STATUS_PERMISSION_DENIED.equals(logicalSnap.discoveryState) ) {
                    sawPermissionDenied = true;
                }
                else if( CapabilityModels.STATUS_DISCONNECTED.equals(logicalSnap.discoveryState) ) {
                    sawDisconnected = true;
                }
                if( logicalSnap.discoveryError != null ) {
                    warnings.add("camera_" + frameworkId + ":" + logicalSnap.discoveryError);
                }
            }

            // Probe each physical sub-camera safely without colliding or aborting logical discovery.
            Set<String> seenPhysical = new LinkedHashSet<>(logicalSnap.physicalCameraIds);
            for(String physicalId : seenPhysical) {
                if( physicalId == null || physicalId.trim().isEmpty() ) {
                    continue;
                }
                ProbeOutcome<CameraCapabilitySnapshot> physOutcome =
                        safeProbePhysical(source, appIdx, frameworkId, physicalId);
                CameraCapabilitySnapshot physSnap = materialiseOutcomeSnapshot(
                        physOutcome, appIdx, physicalId, frameworkId, physicalId, true, env.selectedBackend
                );
                cameras.add(physSnap);
                if( !physSnap.isUsable() && physSnap.discoveryError != null ) {
                    warnings.add("physical_" + frameworkId + "_" + physicalId + ":" + physSnap.discoveryError);
                }
            }

            // Query encoder profiles for this camera boundary index (CamcorderProfile/EncoderProfiles).
            try {
                List<EncoderProfileInfo> profiles = source.readEncoderProfiles(appIdx, frameworkId);
                if( profiles != null ) {
                    encoderProfiles.addAll(profiles);
                }
            }
            catch(Throwable t) {
                warnings.add("encoder_profiles_" + frameworkId + ":" + safeMessage(t));
            }
        }

        String aggregateStatus;
        String aggregateError = null;
        if( usableCount == 0 ) {
            if( sawPermissionDenied ) {
                aggregateStatus = CapabilityModels.STATUS_PERMISSION_DENIED;
                aggregateError = "all_cameras_permission_denied";
            }
            else if( sawDisconnected ) {
                aggregateStatus = CapabilityModels.STATUS_DISCONNECTED;
                aggregateError = "all_cameras_disconnected";
            }
            else {
                aggregateStatus = CapabilityModels.STATUS_UNAVAILABLE;
                aggregateError = "no_usable_cameras";
            }
        }
        else if( failedCount > 0 ) {
            aggregateStatus = CapabilityModels.STATUS_PARTIAL;
        }
        else if( sawLimitedOnly ) {
            aggregateStatus = CapabilityModels.STATUS_LIMITED;
        }
        else {
            aggregateStatus = CapabilityModels.STATUS_OK;
        }

        return builder
                .setDiscoveryStatus(aggregateStatus, aggregateError)
                .setWarnings(warnings)
                .setCameras(cameras)
                .setEncoderProfiles(encoderProfiles)
                .build();
    }

    private static List<MotionSensorInfo> safeReadMotionSensors(CapabilityDiscoverySource source, List<String> warnings) {
        try {
            List<MotionSensorInfo> list = source.readMotionSensors();
            return list != null ? list : new ArrayList<MotionSensorInfo>();
        }
        catch(Throwable t) {
            warnings.add("motion_sensors:" + safeMessage(t));
            return new ArrayList<>();
        }
    }

    private static List<AudioInputInfo> safeReadAudioInputs(CapabilityDiscoverySource source, List<String> warnings) {
        try {
            List<AudioInputInfo> list = source.readAudioInputs();
            return list != null ? list : new ArrayList<AudioInputInfo>();
        }
        catch(Throwable t) {
            warnings.add("audio_inputs:" + safeMessage(t));
            return new ArrayList<>();
        }
    }

    private static ProbeOutcome<CameraCapabilitySnapshot> safeProbeLogical(
            CapabilityDiscoverySource source,
            int appIdx,
            String frameworkId
    ) {
        try {
            ProbeOutcome<CameraCapabilitySnapshot> out = source.probeLogicalCamera(appIdx, frameworkId);
            return out != null ? out : ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, "null_probe_outcome");
        }
        catch(Throwable t) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, safeMessage(t));
        }
    }

    private static ProbeOutcome<CameraCapabilitySnapshot> safeProbePhysical(
            CapabilityDiscoverySource source,
            int appIdx,
            String logicalId,
            String physicalId
    ) {
        try {
            ProbeOutcome<CameraCapabilitySnapshot> out = source.probePhysicalCamera(appIdx, logicalId, physicalId);
            return out != null ? out : ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, "null_physical_outcome");
        }
        catch(Throwable t) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, safeMessage(t));
        }
    }

    private static CameraCapabilitySnapshot materialiseOutcomeSnapshot(
            ProbeOutcome<CameraCapabilitySnapshot> outcome,
            int appIdx,
            String frameworkId,
            String logicalId,
            String physicalId,
            boolean isPhysicalSubCamera,
            String backend
    ) {
        if( outcome.value != null ) {
            return outcome.value;
        }
        String state = outcome.status != null && !CapabilityModels.STATUS_OK.equals(outcome.status)
                ? outcome.status
                : CapabilityModels.STATUS_UNAVAILABLE;
        return new CameraCapabilitySnapshot.Builder()
                .setAppCameraIndex(appIdx)
                .setFrameworkId(frameworkId)
                .setLogicalCameraId(logicalId)
                .setPhysicalCameraId(physicalId)
                .setIsPhysicalSubCamera(isPhysicalSubCamera)
                .setBackend(backend)
                .setDiscoveryState(state)
                .setDiscoveryError(outcome.error != null ? outcome.error : "missing_camera_snapshot")
                .build();
    }

    private static String safeMessage(Throwable t) {
        String name = t.getClass().getSimpleName();
        String msg = t.getMessage();
        return (msg != null && !msg.trim().isEmpty()) ? (name + ":" + msg.trim()) : name;
    }
}
