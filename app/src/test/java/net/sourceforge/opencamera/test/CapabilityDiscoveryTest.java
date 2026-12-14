package net.sourceforge.opencamera.test;

import net.sourceforge.opencamera.cameracontroller.CameraController2;
import net.sourceforge.opencamera.capabilities.CameraCapabilitySnapshot;
import net.sourceforge.opencamera.capabilities.CapabilityDiscoverySource;
import net.sourceforge.opencamera.capabilities.CapabilityEnumerator;
import net.sourceforge.opencamera.capabilities.CapabilityModels;
import net.sourceforge.opencamera.capabilities.CapabilityModels.AudioInputInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.EncoderProfileInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.ExposureCompInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.ExtensionInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.HighSpeedVideoMode;
import net.sourceforge.opencamera.capabilities.CapabilityModels.MotionSensorInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.SizeInfo;
import net.sourceforge.opencamera.capabilities.DeviceCapabilitySnapshot;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/** Plain JVM fixture tests for 02a capability discovery and resilience against
 *  null, limited, disconnected, and permission-denied device conditions.
 */
public class CapabilityDiscoveryTest {

    private static CapabilityDiscoverySource.DeviceEnvironment sampleEnv(
            String manufacturer,
            String model,
            boolean cameraGranted,
            boolean vendorExtBlocked
    ) {
        return new CapabilityDiscoverySource.DeviceEnvironment(
                manufacturer,
                model,
                "17",
                37,
                "TEST_BUILD [BP2A; 001]",
                "samsung/a35xjv/a35x:17/TEST/001:user/release-keys",
                "1.57",
                97,
                CapabilityModels.BACKEND_CAMERA2,
                cameraGranted,
                512,
                "samsung".equalsIgnoreCase(manufacturer),
                vendorExtBlocked,
                vendorExtBlocked ? "blocked_device_extension_list" : null
        );
    }

    private static CameraCapabilitySnapshot sampleLogicalBackSnapshot(
            int index,
            String id,
            String hwLevel,
            String discoveryState,
            List<String> physicalIds
    ) {
        return new CameraCapabilitySnapshot.Builder()
                .setAppCameraIndex(index)
                .setFrameworkId(id)
                .setLogicalCameraId(id)
                .setFacing(CapabilityModels.FACING_BACK)
                .setBackend(CapabilityModels.BACKEND_CAMERA2)
                .setHardwareLevel(hwLevel)
                .setLimitedOrBetter(!CapabilityModels.HW_LEGACY.equals(hwLevel))
                .setDiscoveryState(discoveryState)
                .setFocalLengthsMm(Collections.singletonList(4.7f))
                .setSensorPhysicalSizeMm(6.4f, 4.8f)
                .setViewAngles(67.0f, 52.0f)
                .setApertures(Arrays.asList(1.8f, 2.2f))
                .setZoomRange(true, 1.0f, 10.0f)
                .setPhysicalCameraIds(physicalIds)
                .setOutputFormats(Arrays.asList("JPEG", "YUV_420_888", "RAW_SENSOR", "JPEG_R"))
                .setStillSizes(Arrays.asList(
                        new SizeInfo(8160, 6120, false, true, 0),
                        new SizeInfo(4080, 3060, true, false, 0)))
                .setRawSizes(Collections.singletonList(new SizeInfo(4080, 3060, true, false, 0)))
                .setJpegRSizes(Collections.singletonList(new SizeInfo(4080, 3060, false, false, 0)))
                .setHighSpeedVideoModes(Collections.singletonList(new HighSpeedVideoMode(1920, 1080, 120, 120)))
                .setRawSupported(true)
                .setJpegRSupported(true)
                .setAeModes(Arrays.asList("OFF", "ON", "ON_AUTO_FLASH"))
                .setAfModes(Arrays.asList("OFF", "AUTO", "CONTINUOUS_PICTURE"))
                .setAwbModes(Arrays.asList("OFF", "AUTO", "DAYLIGHT"))
                .setFlashSupported(true)
                .setFlashModes(Arrays.asList("off", "auto", "on", "torch"))
                .setOpticalStabilizationSupported(true)
                .setVideoStabilizationSupported(true)
                .setBurstSupported(!CapabilityModels.HW_LEGACY.equals(hwLevel))
                .setIsoRange(true, 50, 3200)
                .setExposureTimeRange(true, 100_000L, 1_000_000_000L)
                .setExposureComp(new ExposureCompInfo(true, -20, 20, 0.1f))
                .setExtensions(Arrays.asList(
                        new ExtensionInfo(4, "NIGHT", true, true, null, true,
                                Collections.singletonList(new SizeInfo(4080, 3060, false, false, 0)),
                                Collections.singletonList(new SizeInfo(1440, 1080, false, false, 0))),
                        new ExtensionInfo(3, "HDR", true, false, "blocked_vendor_hdr_extension", false,
                                Collections.singletonList(new SizeInfo(4080, 3060, false, false, 0)),
                                Collections.singletonList(new SizeInfo(1440, 1080, false, false, 0)))))
                .build();
    }

    @Test
    public void testNullSourceAndNullEnvironment() {
        DeviceCapabilitySnapshot nullSourceSnap = CapabilityEnumerator.enumerate(null);
        assertEquals(CapabilityModels.STATUS_UNAVAILABLE, nullSourceSnap.discoveryStatus);
        assertEquals("null_discovery_source", nullSourceSnap.discoveryError);
        assertTrue(nullSourceSnap.cameras.isEmpty());

        CapabilityDiscoverySource nullEnvSource = new CapabilityDiscoverySource() {
            @Override public DeviceEnvironment readDeviceEnvironment() { return null; }
            @Override public ProbeOutcome<List<String>> listLogicalCameraIds() { fail("must not probe when env null"); return null; }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probeLogicalCamera(int i, String id) { return null; }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probePhysicalCamera(int i, String l, String p) { return null; }
            @Override public List<EncoderProfileInfo> readEncoderProfiles(int i, String id) { return null; }
            @Override public List<MotionSensorInfo> readMotionSensors() { return null; }
            @Override public List<AudioInputInfo> readAudioInputs() { return null; }
        };
        DeviceCapabilitySnapshot nullEnvSnap = CapabilityEnumerator.enumerate(nullEnvSource);
        assertEquals(CapabilityModels.STATUS_UNAVAILABLE, nullEnvSnap.discoveryStatus);
        assertEquals("null_device_environment", nullEnvSnap.discoveryError);
    }

    @Test
    public void testPermissionDeniedGatesCameraDiscovery() {
        final boolean[] calledCameraApi = {false};
        CapabilityDiscoverySource deniedSource = new CapabilityDiscoverySource() {
            @Override
            public DeviceEnvironment readDeviceEnvironment() {
                return sampleEnv("samsung", "SM-A356E", false, false);
            }

            @Override
            public ProbeOutcome<List<String>> listLogicalCameraIds() {
                calledCameraApi[0] = true;
                return ProbeOutcome.ok(Collections.singletonList("0"));
            }

            @Override
            public ProbeOutcome<CameraCapabilitySnapshot> probeLogicalCamera(int i, String id) {
                calledCameraApi[0] = true;
                return null;
            }

            @Override
            public ProbeOutcome<CameraCapabilitySnapshot> probePhysicalCamera(int i, String l, String p) {
                calledCameraApi[0] = true;
                return null;
            }

            @Override
            public List<EncoderProfileInfo> readEncoderProfiles(int i, String id) {
                calledCameraApi[0] = true;
                return Collections.emptyList();
            }

            @Override
            public List<MotionSensorInfo> readMotionSensors() {
                return Collections.singletonList(
                        new MotionSensorInfo(4, "GYROSCOPE", "Test Gyro", "Vendor", 34.9f, 5000));
            }

            @Override
            public List<AudioInputInfo> readAudioInputs() {
                return Collections.singletonList(
                        new AudioInputInfo(0, 15, "BUILTIN_MIC", true,
                                Collections.singletonList(48000), Collections.singletonList(2)));
            }
        };

        DeviceCapabilitySnapshot snap = CapabilityEnumerator.enumerate(deniedSource);
        assertFalse("Must not probe camera APIs before CAMERA permission grant", calledCameraApi[0]);
        assertFalse(snap.cameraPermissionGranted);
        assertEquals(CapabilityModels.STATUS_PERMISSION_DENIED, snap.discoveryStatus);
        assertEquals("camera_permission_denied", snap.discoveryError);
        assertTrue(snap.cameras.isEmpty());
        assertTrue(snap.encoderProfiles.isEmpty());
        assertEquals(1, snap.motionSensors.size());
        assertEquals(1, snap.audioInputs.size());
    }

    @Test
    public void testLimitedAndMissingStreamMapCases() {
        CapabilityDiscoverySource limitedSource = new CapabilityDiscoverySource() {
            @Override public DeviceEnvironment readDeviceEnvironment() {
                return sampleEnv("Generic", "LimitedPhone", true, false);
            }
            @Override public ProbeOutcome<List<String>> listLogicalCameraIds() {
                return ProbeOutcome.ok(Arrays.asList(null, "0"));
            }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probeLogicalCamera(int appIdx, String id) {
                if( "0".equals(id) ) {
                    return ProbeOutcome.ok(new CameraCapabilitySnapshot.Builder()
                            .setAppCameraIndex(appIdx)
                            .setFrameworkId(id)
                            .setLogicalCameraId(id)
                            .setHardwareLevel(CapabilityModels.HW_LIMITED)
                            .setLimitedOrBetter(true)
                            .setDiscoveryState(CapabilityModels.STATUS_LIMITED)
                            .setDiscoveryError("null_stream_configuration_map")
                            .build());
                }
                return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, "unexpected");
            }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probePhysicalCamera(int i, String l, String p) { return null; }
            @Override public List<EncoderProfileInfo> readEncoderProfiles(int i, String id) { return null; }
            @Override public List<MotionSensorInfo> readMotionSensors() { return null; }
            @Override public List<AudioInputInfo> readAudioInputs() { return null; }
        };

        DeviceCapabilitySnapshot snap = CapabilityEnumerator.enumerate(limitedSource);
        assertEquals(CapabilityModels.STATUS_PARTIAL, snap.discoveryStatus);
        assertEquals(2, snap.cameras.size());
        assertEquals(CapabilityModels.STATUS_UNAVAILABLE, snap.cameras.get(0).discoveryState);
        assertEquals(CapabilityModels.STATUS_LIMITED, snap.cameras.get(1).discoveryState);
        assertTrue(snap.cameras.get(1).isUsable());
        assertTrue(snap.warnings.contains("null_or_empty_camera_id_at_index_0"));
    }

    @Test
    public void testAllLimitedDeviceStatusAndEmptyIdList() {
        CapabilityDiscoverySource onlyLimitedSource = new CapabilityDiscoverySource() {
            @Override public DeviceEnvironment readDeviceEnvironment() {
                return sampleEnv("Generic", "LimitedOnly", true, false);
            }
            @Override public ProbeOutcome<List<String>> listLogicalCameraIds() {
                return ProbeOutcome.ok(Collections.singletonList("0"));
            }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probeLogicalCamera(int i, String id) {
                return ProbeOutcome.ok(sampleLogicalBackSnapshot(
                        i, id, CapabilityModels.HW_LIMITED, CapabilityModels.STATUS_OK, null));
            }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probePhysicalCamera(int i, String l, String p) { return null; }
            @Override public List<EncoderProfileInfo> readEncoderProfiles(int i, String id) { return Collections.emptyList(); }
            @Override public List<MotionSensorInfo> readMotionSensors() { return Collections.emptyList(); }
            @Override public List<AudioInputInfo> readAudioInputs() { return Collections.emptyList(); }
        };
        DeviceCapabilitySnapshot limitedSnap = CapabilityEnumerator.enumerate(onlyLimitedSource);
        assertEquals(CapabilityModels.STATUS_LIMITED, limitedSnap.discoveryStatus);

        CapabilityDiscoverySource emptyIdsSource = new CapabilityDiscoverySource() {
            @Override public DeviceEnvironment readDeviceEnvironment() {
                return sampleEnv("Generic", "NoCameras", true, false);
            }
            @Override public ProbeOutcome<List<String>> listLogicalCameraIds() {
                return ProbeOutcome.ok(Collections.<String>emptyList());
            }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probeLogicalCamera(int i, String id) { return null; }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probePhysicalCamera(int i, String l, String p) { return null; }
            @Override public List<EncoderProfileInfo> readEncoderProfiles(int i, String id) { return null; }
            @Override public List<MotionSensorInfo> readMotionSensors() { return null; }
            @Override public List<AudioInputInfo> readAudioInputs() { return null; }
        };
        DeviceCapabilitySnapshot emptySnap = CapabilityEnumerator.enumerate(emptyIdsSource);
        assertEquals(CapabilityModels.STATUS_UNAVAILABLE, emptySnap.discoveryStatus);
        assertEquals("no_logical_cameras_reported", emptySnap.discoveryError);
    }

    @Test
    public void testDisconnectedCameraAndPhysicalIsolation() {
        CapabilityDiscoverySource partialSource = new CapabilityDiscoverySource() {
            @Override public DeviceEnvironment readDeviceEnvironment() {
                return sampleEnv("samsung", "SM-A356E", true, false);
            }
            @Override public ProbeOutcome<List<String>> listLogicalCameraIds() {
                return ProbeOutcome.ok(Arrays.asList("0", "1", "2"));
            }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probeLogicalCamera(int appIdx, String id) {
                if( "0".equals(id) ) {
                    return ProbeOutcome.ok(sampleLogicalBackSnapshot(
                            appIdx, "0", CapabilityModels.HW_FULL, CapabilityModels.STATUS_OK, Arrays.asList("2", "3")));
                }
                if( "1".equals(id) ) {
                    return ProbeOutcome.ok(new CameraCapabilitySnapshot.Builder()
                            .setAppCameraIndex(appIdx)
                            .setFrameworkId("1")
                            .setLogicalCameraId("1")
                            .setFacing(CapabilityModels.FACING_FRONT)
                            .setHardwareLevel(CapabilityModels.HW_FULL)
                            .setLimitedOrBetter(true)
                            .setDiscoveryState(CapabilityModels.STATUS_OK)
                            .setFocalLengthsMm(Collections.singletonList(2.9f))
                            .build());
                }
                return ProbeOutcome.failure(CapabilityModels.STATUS_DISCONNECTED, "CameraAccessException_2");
            }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probePhysicalCamera(int appIdx, String logId, String physId) {
                if( "2".equals(physId) ) {
                    return ProbeOutcome.ok(new CameraCapabilitySnapshot.Builder()
                            .setAppCameraIndex(appIdx)
                            .setFrameworkId("2")
                            .setLogicalCameraId(logId)
                            .setPhysicalCameraId("2")
                            .setIsPhysicalSubCamera(true)
                            .setFacing(CapabilityModels.FACING_BACK)
                            .setHardwareLevel(CapabilityModels.HW_FULL)
                            .setLimitedOrBetter(true)
                            .setDiscoveryState(CapabilityModels.STATUS_OK)
                            .setFocalLengthsMm(Collections.singletonList(1.7f))
                            .setViewAngles(118.0f, 94.0f)
                            .setZoomRange(false, 1.0f, 1.0f)
                            .build());
                }
                return ProbeOutcome.failure(CapabilityModels.STATUS_DISCONNECTED, "CameraAccessException_2");
            }
            @Override public List<EncoderProfileInfo> readEncoderProfiles(int i, String id) {
                if( "2".equals(id) ) {
                    throw new IllegalStateException("profile error on disconnected camera");
                }
                return Collections.singletonList(new EncoderProfileInfo(
                        i, id, 8, "2160P", 3840, 2160, 30, 48_000_000,
                        2, "video/hevc", 1, 8, 0, 3, 48000, 2, 128000, true));
            }
            @Override public List<MotionSensorInfo> readMotionSensors() {
                return Arrays.asList(
                        new MotionSensorInfo(4, "GYROSCOPE", "LSM6DSO", "STMicro", 34.9f, 2000),
                        new MotionSensorInfo(1, "ACCELEROMETER", "LSM6DSO", "STMicro", 78.4f, 2000));
            }
            @Override public List<AudioInputInfo> readAudioInputs() {
                return Arrays.asList(
                        new AudioInputInfo(0, 15, "BUILTIN_MIC", true,
                                Arrays.asList(44100, 48000), Arrays.asList(1, 2)),
                        new AudioInputInfo(1, 7, "BLUETOOTH_SCO", false,
                                Collections.singletonList(16000), Collections.singletonList(1)));
            }
        };

        DeviceCapabilitySnapshot snap = CapabilityEnumerator.enumerate(partialSource);
        assertEquals(CapabilityModels.STATUS_PARTIAL, snap.discoveryStatus);
        assertEquals(3, snap.getLogicalCameras().size());
        assertEquals(2, snap.getPhysicalSubCameras("0").size());

        CameraCapabilitySnapshot phys2 = snap.findCamera(0, "2");
        assertNotNull(phys2);
        assertTrue(phys2.isUsable());
        assertFalse(phys2.zoomSupported);
        assertEquals(1.7f, phys2.focalLengthsMm.get(0), 0.001f);

        CameraCapabilitySnapshot phys3 = snap.findCamera(0, "3");
        assertNotNull(phys3);
        assertEquals(CapabilityModels.STATUS_DISCONNECTED, phys3.discoveryState);
        assertFalse(phys3.isUsable());

        CameraCapabilitySnapshot cam2 = snap.findCamera(2, null);
        assertNotNull(cam2);
        assertEquals(CapabilityModels.STATUS_DISCONNECTED, cam2.discoveryState);

        assertTrue(snap.hasUsableGyroAndAccel());
        assertEquals(2, snap.audioInputs.size());
        assertEquals(2, snap.encoderProfiles.size());
        assertTrue(snap.warnings.contains("camera_2:CameraAccessException_2"));
        assertTrue(snap.warnings.contains("physical_0_3:CameraAccessException_2"));
        assertTrue(snap.warnings.contains("encoder_profiles_2:IllegalStateException:profile error on disconnected camera"));

        CameraCapabilitySnapshot logical0 = snap.findCamera(0, null);
        assertNotNull(logical0);
        assertTrue(logical0.isExtensionAppAllowed(4)); // NIGHT allowed
        assertFalse(logical0.isExtensionAppAllowed(3)); // HDR blocked by policy
        assertEquals("blocked_vendor_hdr_extension", logical0.findExtension(3).exclusionReason);
        assertEquals(8160, logical0.maxStillSize().width);
        assertFalse(logical0.maxStillSize().supportsBurst);
        assertTrue(logical0.jpegRSupported);
        assertEquals(1, logical0.highSpeedVideoModes.size());
        assertEquals("1920x1080@120-120fps", logical0.highSpeedVideoModes.get(0).label());
        assertEquals(1, snap.getEncoderProfilesForCamera(0).size());

        // Verify vendor extension blocklist shared helper
        assertTrue(CameraController2.isVendorExtensionsBlocked("Nokia G42 5G"));
        assertFalse(CameraController2.isVendorExtensionsBlocked("SM-A356E"));

        // Verify all-disconnected returns DISCONNECTED
        CapabilityDiscoverySource allDiscSource = new CapabilityDiscoverySource() {
            @Override public DeviceEnvironment readDeviceEnvironment() { return sampleEnv("samsung", "SM-A356E", true, false); }
            @Override public ProbeOutcome<List<String>> listLogicalCameraIds() { return ProbeOutcome.ok(Collections.singletonList("0")); }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probeLogicalCamera(int i, String id) {
                return ProbeOutcome.failure(CapabilityModels.STATUS_DISCONNECTED, "disconnected");
            }
            @Override public ProbeOutcome<CameraCapabilitySnapshot> probePhysicalCamera(int i, String l, String p) { return null; }
            @Override public List<EncoderProfileInfo> readEncoderProfiles(int i, String id) { return null; }
            @Override public List<MotionSensorInfo> readMotionSensors() { return null; }
            @Override public List<AudioInputInfo> readAudioInputs() { return null; }
        };
        DeviceCapabilitySnapshot allDiscSnap = CapabilityEnumerator.enumerate(allDiscSource);
        assertEquals(CapabilityModels.STATUS_DISCONNECTED, allDiscSnap.discoveryStatus);
        assertEquals("all_cameras_disconnected", allDiscSnap.discoveryError);
    }

    @Test
    public void testImmutabilityOfCollections() {
        CameraCapabilitySnapshot cam = sampleLogicalBackSnapshot(0, "0", CapabilityModels.HW_FULL, CapabilityModels.STATUS_OK, Arrays.asList("2"));
        try {
            cam.stillSizes.clear();
            fail("stillSizes must be unmodifiable");
        }
        catch(UnsupportedOperationException expected) {
        }
        try {
            cam.extensions.clear();
            fail("extensions must be unmodifiable");
        }
        catch(UnsupportedOperationException expected) {
        }
    }
}
