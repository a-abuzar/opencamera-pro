package net.sourceforge.opencamera.test;

import net.sourceforge.opencamera.capabilities.CameraCapabilitySnapshot;
import net.sourceforge.opencamera.capabilities.CapabilityModels;
import net.sourceforge.opencamera.capabilities.CapabilityModels.AudioInputInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.EncoderProfileInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.ExtensionInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.MotionSensorInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.SizeInfo;
import net.sourceforge.opencamera.capabilities.CapabilityReportGenerator;
import net.sourceforge.opencamera.capabilities.CapabilityReportGenerator.GeneratedReport;
import net.sourceforge.opencamera.capabilities.DeviceCapabilitySnapshot;
import net.sourceforge.opencamera.capabilities.SamsungSafeguards;
import net.sourceforge.opencamera.capabilities.VerificationRegistry;
import net.sourceforge.opencamera.capabilities.VerificationRegistry.CombinationRecord;
import net.sourceforge.opencamera.capabilities.VerificationRegistry.InMemoryStore;
import net.sourceforge.opencamera.capabilities.VerificationRegistry.VerificationState;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/** Plain JVM tests for 02c VerificationRegistry invalidation, advertised vs tested state
 *  tracking, report generation, and sensitive data exclusion.
 */
public class CapabilityReportTest {

    private static DeviceCapabilitySnapshot sampleSnapshot(String fingerprint, int versionCode) {
        CameraCapabilitySnapshot main = new CameraCapabilitySnapshot.Builder()
                .setAppCameraIndex(0)
                .setFrameworkId("0")
                .setLogicalCameraId("0")
                .setFacing(CapabilityModels.FACING_BACK)
                .setBackend(CapabilityModels.BACKEND_CAMERA2)
                .setHardwareLevel(CapabilityModels.HW_FULL)
                .setLimitedOrBetter(true)
                .setDiscoveryState(CapabilityModels.STATUS_OK)
                .setFocalLengthsMm(Collections.singletonList(4.7f))
                .setSensorPhysicalSizeMm(6.4f, 4.8f)
                .setViewAngles(68.0f, 53.0f)
                .setZoomRange(true, 1.0f, 10.0f)
                .setStillSizes(Arrays.asList(
                        new SizeInfo(8160, 6120, false, true, 0),
                        new SizeInfo(4080, 3060, true, false, 0)))
                .setVideoSizes(Collections.singletonList(new SizeInfo(3840, 2160, false, false, 30)))
                .setRawSupported(false)
                .setJpegRSupported(false)
                .setBurstSupported(true)
                .setExpoBracketing(true, 5)
                .setIsoRange(true, 50, 3200)
                .setExposureTimeRange(true, 100_000L, 1_000_000_000L)
                .setOpticalStabilizationSupported(true)
                .setVideoStabilizationSupported(true)
                .setExtensions(Arrays.asList(
                        new ExtensionInfo(SamsungSafeguards.EXTENSION_NIGHT_ID, "NIGHT", true, true, null, true,
                                Collections.singletonList(new SizeInfo(4080, 3060, false, false, 0)),
                                Collections.singletonList(new SizeInfo(1440, 1080, false, false, 0))),
                        new ExtensionInfo(SamsungSafeguards.EXTENSION_HDR_ID, "HDR", true, false, "blocked_vendor_hdr_extension", false,
                                Collections.singletonList(new SizeInfo(4080, 3060, false, false, 0)),
                                Collections.singletonList(new SizeInfo(1440, 1080, false, false, 0)))))
                .build();

        return new DeviceCapabilitySnapshot.Builder()
                .setDeviceInfo("samsung", "SM-A356E", "17", 37, "FW_A [BP2A; 100]", fingerprint)
                .setAppInfo("1.57", versionCode)
                .setSelectedBackend(CapabilityModels.BACKEND_CAMERA2)
                .setCameraPermissionGranted(true)
                .setLargeHeapMb(512)
                .setIsSamsung(true)
                .setMotionSensors(Arrays.asList(
                        new MotionSensorInfo(4, "GYROSCOPE", "Gyro", "Vendor", 35f, 2000),
                        new MotionSensorInfo(1, "ACCELEROMETER", "Accel", "Vendor", 78f, 2000)))
                .setAudioInputs(Collections.singletonList(
                        new AudioInputInfo(0, 15, "BUILTIN_MIC", true, Collections.singletonList(48000), Collections.singletonList(2))))
                .setEncoderProfiles(Collections.singletonList(
                        new EncoderProfileInfo(0, "0", 8, "2160P", 3840, 2160, 30, 48_000_000,
                                2, "video/hevc", 1, 8, 0, 3, 48000, 2, 128000, true)))
                .setCameras(Collections.singletonList(main))
                .build();
    }

    private static CombinationRecord findRecord(List<CombinationRecord> matrix, String feature) {
        for(CombinationRecord r : matrix) {
            if( feature.equals(r.featureKey) ) {
                return r;
            }
        }
        return null;
    }

    @Test
    public void testVerificationStatesAndPipelineInvalidation() {
        InMemoryStore store = new InMemoryStore();
        VerificationRegistry registry = new VerificationRegistry(store);
        DeviceCapabilitySnapshot snapV1 = sampleSnapshot("samsung/a35x/17/FW1:user/release-keys", 97);
        CameraCapabilitySnapshot main = snapV1.cameras.get(0);

        registry.recordResult(snapV1, main, VerificationRegistry.FEAT_NATURAL_STILL, true, "verified_jpeg");
        registry.recordResult(snapV1, main, VerificationRegistry.FEAT_EXTENSION_NIGHT, false, "timeout_test");

        List<CombinationRecord> matrix = registry.buildMatrix(snapV1);
        CombinationRecord naturalRec = findRecord(matrix, VerificationRegistry.FEAT_NATURAL_STILL);
        CombinationRecord nightExtRec = findRecord(matrix, VerificationRegistry.FEAT_EXTENSION_NIGHT);
        CombinationRecord hdrExtRec = findRecord(matrix, VerificationRegistry.FEAT_EXTENSION_HDR);
        CombinationRecord rawRec = findRecord(matrix, VerificationRegistry.FEAT_RAW_STILL);
        CombinationRecord manualRec = findRecord(matrix, VerificationRegistry.FEAT_MANUAL_EXPOSURE);

        assertEquals(VerificationState.PASSED, naturalRec.state);
        assertEquals(VerificationState.FAILED, nightExtRec.state);
        assertTrue(hdrExtRec.advertised);
        assertFalse(hdrExtRec.appAllowed);
        assertEquals(VerificationState.BLOCKED_BY_POLICY, hdrExtRec.state);
        assertEquals("blocked_vendor_hdr_extension", hdrExtRec.reason);
        assertEquals(VerificationState.NOT_ADVERTISED, rawRec.state);
        assertEquals(VerificationState.PENDING, manualRec.state);

        // Simulated OTA firmware or pipeline version update invalidates previous PASSED/FAILED tests
        DeviceCapabilitySnapshot snapFw2 = sampleSnapshot("samsung/a35x/17/FW2:user/release-keys", 97);
        List<CombinationRecord> invalidatedMatrix = registry.buildMatrix(snapFw2);
        assertEquals(VerificationState.INVALIDATED, findRecord(invalidatedMatrix, VerificationRegistry.FEAT_NATURAL_STILL).state);
        assertEquals(VerificationState.INVALIDATED, findRecord(invalidatedMatrix, VerificationRegistry.FEAT_EXTENSION_NIGHT).state);
    }

    @Test
    public void testReportGenerationConservativeDefaultAndPrivacyExclusions() {
        InMemoryStore store = new InMemoryStore();
        VerificationRegistry registry = new VerificationRegistry(store);
        DeviceCapabilitySnapshot snap = sampleSnapshot("samsung/a35x/17/FW1:user/release-keys", 97);
        registry.recordResult(snap, snap.cameras.get(0), VerificationRegistry.FEAT_NATURAL_STILL, true, "4080x3060");

        List<CombinationRecord> matrix = registry.buildMatrix(snap);
        GeneratedReport report = CapabilityReportGenerator.generate(snap, matrix, "2026-12-14T09:00:00Z");

        assertEquals(1, report.passedCount);
        assertEquals(0, report.failedCount);
        assertEquals(1, report.blockedCount);
        assertTrue(report.pendingCount > 0);
        assertTrue(report.conservativeDefaultSummary.contains("4080x3060"));
        assertTrue(report.conservativeDefaultSummary.contains("Samsung HDR/bracket slow-burst safeguard active"));

        assertTrue(report.jsonText.contains("\"schemaVersion\": 1"));
        assertTrue(report.jsonText.contains("\"stillSize\": \"4080x3060\""));
        assertTrue(report.jsonText.contains("\"state\":\"BLOCKED_BY_POLICY\""));
        assertTrue(report.jsonText.contains("\"state\":\"PASSED\""));
        assertFalse("Summary report must not contain personal paths, serials, GPS, or media filenames",
                CapabilityReportGenerator.containsSensitiveLeak(report.summaryText));
        assertFalse("JSON report must not contain personal paths, serials, GPS, or media filenames",
                CapabilityReportGenerator.containsSensitiveLeak(report.jsonText));

        // Verify redactor catches synthetic paths if introduced in warnings (both text and JSON)
        String redacted = CapabilityReportGenerator.sanitizeReportText(
                "warn /sdcard/DCIM/OpenCamera/IMG_20261214_120000.jpg and C:\\Users\\owner\\secret");
        assertFalse(CapabilityReportGenerator.containsSensitiveLeak(redacted));

        DeviceCapabilitySnapshot leakySnap = new DeviceCapabilitySnapshot.Builder()
                .setDeviceInfo("samsung", "SM-A356E", "17", 37, "FW_A", "fp")
                .setWarnings(Collections.singletonList("C:\\Users\\owner\\private_path\\IMG_20261214_010101.jpg"))
                .build();
        GeneratedReport leakyReport = CapabilityReportGenerator.generate(leakySnap, Collections.<CombinationRecord>emptyList(), "2026-12-14T09:00:00Z");
        assertFalse(CapabilityReportGenerator.containsSensitiveLeak(leakyReport.summaryText));
        assertFalse(CapabilityReportGenerator.containsSensitiveLeak(leakyReport.jsonText));
        assertTrue(leakyReport.jsonText.contains("[redacted-path]"));
    }
}
