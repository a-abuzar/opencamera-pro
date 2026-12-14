package net.sourceforge.opencamera.test;

import net.sourceforge.opencamera.capabilities.CameraCapabilitySnapshot;
import net.sourceforge.opencamera.capabilities.CapabilityModels;
import net.sourceforge.opencamera.capabilities.CapabilityModels.ExposureCompInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.ExtensionInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.HighSpeedVideoMode;
import net.sourceforge.opencamera.capabilities.CapabilityModels.MotionSensorInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.SizeInfo;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RawOutputMode;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RequestedCaptureSettings;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RequestedMode;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.ResolvedCapturePlan;
import net.sourceforge.opencamera.capabilities.CapabilityResolver;
import net.sourceforge.opencamera.capabilities.DeviceCapabilitySnapshot;
import net.sourceforge.opencamera.capabilities.SamsungSafeguards;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

/** Plain JVM tests for 02b capability resolver, Samsung safeguards, support reasons,
 *  safe Auto reset, and mode-switch incompatibility removal.
 */
public class CapabilityResolverTest {

    private static DeviceCapabilitySnapshot buildDevice(boolean isSamsung, int sdkInt, int largeHeapMb, boolean extBlocked) {
        return new DeviceCapabilitySnapshot.Builder()
                .setDeviceInfo(isSamsung ? "samsung" : "Generic", isSamsung ? "SM-A356E" : "RefPhone", "17", sdkInt, "BUILD1", "fp")
                .setAppInfo("1.57", 97)
                .setSelectedBackend(CapabilityModels.BACKEND_CAMERA2)
                .setCameraPermissionGranted(true)
                .setLargeHeapMb(largeHeapMb)
                .setIsSamsung(isSamsung)
                .setVendorExtensionsBlocked(extBlocked, extBlocked ? "blocked_device_extension_list" : null)
                .setMotionSensors(Arrays.asList(
                        new MotionSensorInfo(4, "GYROSCOPE", "Gyro", "V", 35f, 2000),
                        new MotionSensorInfo(1, "ACCELEROMETER", "Accel", "V", 78f, 2000)))
                .build();
    }

    private static CameraCapabilitySnapshot buildMainLogicalLens() {
        return new CameraCapabilitySnapshot.Builder()
                .setAppCameraIndex(0)
                .setFrameworkId("0")
                .setLogicalCameraId("0")
                .setIsPhysicalSubCamera(false)
                .setFacing(CapabilityModels.FACING_BACK)
                .setBackend(CapabilityModels.BACKEND_CAMERA2)
                .setHardwareLevel(CapabilityModels.HW_FULL)
                .setLimitedOrBetter(true)
                .setDiscoveryState(CapabilityModels.STATUS_OK)
                .setFocalLengthsMm(Collections.singletonList(4.7f))
                .setSensorPhysicalSizeMm(6.4f, 4.8f)
                .setMinimumFocusDistanceDiopters(10.0f)
                .setManualFocusSupported(true)
                .setZoomRange(true, 1.0f, 10.0f)
                .setPhysicalCameraIds(Arrays.asList("2", "3"))
                .setStillSizes(Arrays.asList(
                        new SizeInfo(8160, 6120, false, true, 0),
                        new SizeInfo(4080, 3060, true, false, 0),
                        new SizeInfo(1920, 1080, true, false, 0)))
                .setRawSupported(true)
                .setJpegRSupported(true)
                .setBurstSupported(true)
                .setExpoBracketing(true, 5)
                .setFocusBracketingSupported(true)
                .setIsoRange(true, 50, 3200)
                .setExposureTimeRange(true, 100_000L, 10_000_000_000L)
                .setManualKelvinRange(true, 1000, 15000)
                .setExposureComp(new ExposureCompInfo(true, -20, 20, 0.1f))
                .setAeLockSupported(true)
                .setAwbLockSupported(true)
                .setOpticalStabilizationSupported(true)
                .setVideoStabilizationSupported(true)
                .setHighSpeedVideoModes(Arrays.asList(
                        new HighSpeedVideoMode(1920, 1080, 120, 120),
                        new HighSpeedVideoMode(1280, 720, 240, 240)))
                .setExtensions(Arrays.asList(
                        new ExtensionInfo(SamsungSafeguards.EXTENSION_NIGHT_ID, "NIGHT", true, true, null, true,
                                Collections.singletonList(new SizeInfo(4080, 3060, false, false, 0)),
                                Collections.singletonList(new SizeInfo(1440, 1080, false, false, 0))),
                        new ExtensionInfo(SamsungSafeguards.EXTENSION_BOKEH_ID, "BOKEH", true, true, null, false,
                                Collections.singletonList(new SizeInfo(4080, 3060, false, false, 0)),
                                Collections.singletonList(new SizeInfo(1440, 1080, false, false, 0))),
                        new ExtensionInfo(SamsungSafeguards.EXTENSION_HDR_ID, "HDR", true, false, "blocked_vendor_hdr_extension", false,
                                Collections.singletonList(new SizeInfo(4080, 3060, false, false, 0)),
                                Collections.singletonList(new SizeInfo(1440, 1080, false, false, 0)))))
                .build();
    }

    private static CameraCapabilitySnapshot buildPhysicalUltrawideLens() {
        return new CameraCapabilitySnapshot.Builder()
                .setAppCameraIndex(0)
                .setFrameworkId("2")
                .setLogicalCameraId("0")
                .setPhysicalCameraId("2")
                .setIsPhysicalSubCamera(true)
                .setFacing(CapabilityModels.FACING_BACK)
                .setBackend(CapabilityModels.BACKEND_CAMERA2)
                .setHardwareLevel(CapabilityModels.HW_FULL)
                .setLimitedOrBetter(true)
                .setDiscoveryState(CapabilityModels.STATUS_OK)
                .setFocalLengthsMm(Collections.singletonList(1.7f))
                .setManualFocusSupported(false)
                .setMinimumFocusDistanceDiopters(0.0f)
                .setZoomRange(false, 1.0f, 1.0f)
                .setStillSizes(Collections.singletonList(new SizeInfo(3264, 2448, true, false, 0)))
                .setRawSupported(false)
                .setJpegRSupported(false)
                .setBurstSupported(true)
                .setIsoRange(true, 50, 1600)
                .setExposureTimeRange(true, 100_000L, 1_000_000_000L)
                .setOpticalStabilizationSupported(false)
                .setVideoStabilizationSupported(true)
                .build();
    }

    @Test
    public void testManualExposureAndSamsungPreviewCaps() {
        DeviceCapabilitySnapshot samsung = buildDevice(true, 37, 512, false);
        CameraCapabilitySnapshot main = buildMainLogicalLens();

        RequestedCaptureSettings overMax = new RequestedCaptureSettings.Builder()
                .setManualExposure(true, 99999, 6_000_000_000L)
                .build();

        // Tripod night allows full sensor 6s capture, while preview stays capped at 0.2s
        ResolvedCapturePlan tripodPlan = CapabilityResolver.resolve(main, RequestedMode.NIGHT_TRIPOD, overMax, samsung);
        assertTrue(tripodPlan.manualExposureAllowed);
        assertEquals(SamsungSafeguards.PREVIEW_MAX_EXPOSURE_NS, tripodPlan.previewExposureCapNs);
        assertEquals(3200, tripodPlan.resolvedSettings.manualIso);
        assertEquals(6_000_000_000L, tripodPlan.resolvedSettings.exposureTimeNs);
        assertTrue(tripodPlan.isControlDisabled(CapabilityPolicyModels.CTRL_ISO));

        // Handheld night (NR) caps capture exposure at 2.0s
        ResolvedCapturePlan nightPlan = CapabilityResolver.resolve(main, RequestedMode.NIGHT_HANDHELD, overMax, samsung);
        assertTrue(nightPlan.manualExposureAllowed);
        assertEquals(SamsungSafeguards.NR_MAX_EXPOSURE_NS, nightPlan.captureExposureCapNs);
        assertEquals(SamsungSafeguards.NR_MAX_EXPOSURE_NS, nightPlan.resolvedSettings.exposureTimeNs);

        // Motion / fast burst caps capture exposure at 0.5s
        ResolvedCapturePlan motionPlan = CapabilityResolver.resolve(main, RequestedMode.MOTION, overMax, samsung);
        assertEquals(SamsungSafeguards.BURST_MAX_EXPOSURE_NS, motionPlan.resolvedSettings.exposureTimeNs);

        // Vendor extension resets manual exposure back to Auto
        ResolvedCapturePlan extPlan = CapabilityResolver.resolve(main, RequestedMode.EXTENSION_NIGHT, overMax, samsung);
        assertFalse(extPlan.manualExposureAllowed);
        assertFalse(extPlan.resolvedSettings.manualExposureRequested);
        assertEquals(0, extPlan.resolvedSettings.manualIso);
        assertEquals(0L, extPlan.resolvedSettings.exposureTimeNs);
        assertTrue(extPlan.isControlDisabled(CapabilityPolicyModels.CTRL_MANUAL_EXPOSURE));
    }

    @Test
    public void testRawAndJpegRConstraints() {
        DeviceCapabilitySnapshot api37 = buildDevice(true, 37, 512, false);
        DeviceCapabilitySnapshot api33 = buildDevice(true, 33, 512, false);
        CameraCapabilitySnapshot main = buildMainLogicalLens();

        RequestedCaptureSettings rawAndJpegR = new RequestedCaptureSettings.Builder()
                .setRawMode(RawOutputMode.JPEG_PLUS_RAW)
                .setJpegRRequested(true)
                .build();

        ResolvedCapturePlan natural = CapabilityResolver.resolve(main, RequestedMode.NATURAL, rawAndJpegR, api37);
        assertTrue(natural.rawAllowed);
        assertTrue(natural.jpegRAllowed);
        assertEquals(RawOutputMode.JPEG_PLUS_RAW, natural.resolvedSettings.rawMode);
        assertTrue(natural.resolvedSettings.jpegRRequested);

        // RAW_ONLY suppresses JPEG_R because no JPEG is saved
        RequestedCaptureSettings rawOnlyAndJpegR = rawAndJpegR.toBuilder()
                .setRawMode(RawOutputMode.RAW_ONLY)
                .build();
        ResolvedCapturePlan rawOnlyPlan = CapabilityResolver.resolve(main, RequestedMode.NATURAL, rawOnlyAndJpegR, api37);
        assertTrue(rawOnlyPlan.rawAllowed);
        assertFalse(rawOnlyPlan.jpegRAllowed);
        assertFalse(rawOnlyPlan.resolvedSettings.jpegRRequested);
        assertEquals("jpeg_r_incompatible_with_raw_only",
                rawOnlyPlan.getDisabledReason(CapabilityPolicyModels.CTRL_JPEG_R).reasonCode);

        // API 33 disables JPEG_R
        ResolvedCapturePlan pre34Plan = CapabilityResolver.resolve(main, RequestedMode.NATURAL, rawAndJpegR, api33);
        assertFalse(pre34Plan.jpegRAllowed);
        assertFalse(pre34Plan.resolvedSettings.jpegRRequested);

        // HDR without save-base-expo clears RAW and clears JPEG_R
        ResolvedCapturePlan hdrPlan = CapabilityResolver.resolve(main, RequestedMode.HDR_BRACKET, rawAndJpegR, api37);
        assertFalse(hdrPlan.rawAllowed);
        assertEquals(RawOutputMode.NONE, hdrPlan.resolvedSettings.rawMode);
        assertFalse(hdrPlan.jpegRAllowed);
        assertFalse(hdrPlan.resolvedSettings.jpegRRequested);

        // HDR with save-base-expo + 512MB heap allows RAW
        RequestedCaptureSettings hdrSaveExpo = rawAndJpegR.toBuilder().setHdrSaveBaseExpo(true).build();
        ResolvedCapturePlan hdrWithExpo = CapabilityResolver.resolve(main, RequestedMode.HDR_BRACKET, hdrSaveExpo, api37);
        assertTrue(hdrWithExpo.rawAllowed);
        assertEquals(RawOutputMode.JPEG_PLUS_RAW, hdrWithExpo.resolvedSettings.rawMode);
    }

    @Test
    public void testBurstSamsungSafeguardsAndMaxResolution() {
        DeviceCapabilitySnapshot samsung = buildDevice(true, 37, 512, false);
        DeviceCapabilitySnapshot nonSamsung = buildDevice(false, 37, 512, false);
        CameraCapabilitySnapshot main = buildMainLogicalLens();

        // Samsung restricts fast burst for HDR and exposure bracketing
        RequestedCaptureSettings fastBurstReq = new RequestedCaptureSettings.Builder()
                .setFastBurstRequested(true)
                .setStillSize(8160, 6120)
                .build();

        ResolvedCapturePlan samsungHdr = CapabilityResolver.resolve(main, RequestedMode.HDR_BRACKET, fastBurstReq, samsung);
        assertFalse(samsungHdr.fastBurstAllowed);
        assertFalse(samsungHdr.resolvedSettings.fastBurstRequested);
        assertEquals("samsung_fast_burst_restricted_for_bracketing",
                samsungHdr.getDisabledReason(CapabilityPolicyModels.CTRL_FAST_BURST).reasonCode);
        // 50MP non-burst max resolution is clamped down to burst-capable 4080x3060 in HDR
        assertEquals(4080, samsungHdr.selectedStillSize.width);
        assertEquals(3060, samsungHdr.selectedStillSize.height);
        assertTrue(samsungHdr.isControlDisabled(CapabilityPolicyModels.CTRL_RESOLUTION));

        // Non-Samsung allows fast burst for HDR, still clamps 50MP down to burst-capable <=18MP 4080x3060
        ResolvedCapturePlan genericHdr = CapabilityResolver.resolve(main, RequestedMode.HDR_BRACKET, fastBurstReq, nonSamsung);
        assertTrue(genericHdr.fastBurstAllowed);
        assertTrue(genericHdr.resolvedSettings.fastBurstRequested);
        assertEquals(4080, genericHdr.selectedStillSize.width);

        // Natural retains explicitly requested 50MP 8160x6120
        ResolvedCapturePlan natural50 = CapabilityResolver.resolve(main, RequestedMode.NATURAL, fastBurstReq, samsung);
        assertEquals(8160, natural50.selectedStillSize.width);
        assertEquals(6120, natural50.selectedStillSize.height);
    }

    @Test
    public void testPhysicalStreamHighSpeedAndExtensionExclusions() {
        DeviceCapabilitySnapshot samsung = buildDevice(true, 37, 512, false);
        CameraCapabilitySnapshot main = buildMainLogicalLens();
        CameraCapabilitySnapshot physUw = buildPhysicalUltrawideLens();

        // Physical sub-camera cannot use extensions, high-speed video, manual focus, or logical zoom
        RequestedCaptureSettings req = new RequestedCaptureSettings.Builder()
                .setManualFocus(true, 5.0f)
                .setZoomRatio(3.0f)
                .setVideoProfile(1920, 1080, 120)
                .build();

        ResolvedCapturePlan physExt = CapabilityResolver.resolve(physUw, RequestedMode.EXTENSION_NIGHT, req, samsung);
        assertTrue(physExt.fallbackTriggered);
        assertEquals(RequestedMode.NATURAL, physExt.effectiveMode);
        assertEquals("extension_disallowed_on_physical_stream", physExt.fallbackReason);
        assertFalse(physExt.zoomAllowed);
        assertEquals(1.0f, physExt.resolvedSettings.zoomRatio, 0.001f);
        assertFalse(physExt.resolvedSettings.manualFocusRequested);

        ResolvedCapturePlan physHs = CapabilityResolver.resolve(physUw, RequestedMode.VIDEO_HIGH_SPEED, req, samsung);
        assertTrue(physHs.fallbackTriggered);
        assertEquals(RequestedMode.VIDEO_STANDARD, physHs.effectiveMode);
        assertEquals("high_speed_disallowed_on_physical_stream", physHs.fallbackReason);
        assertFalse(physHs.highSpeedVideoAllowed);
        assertEquals(30, physHs.resolvedSettings.videoFps);

        // Logical camera supports high-speed 1080p120; EIS disables OIS cleanly
        RequestedCaptureSettings hsVideo = new RequestedCaptureSettings.Builder()
                .setVideoProfile(1920, 1080, 120)
                .setOpticalStabilizationRequested(true)
                .setVideoStabilizationRequested(true)
                .build();
        ResolvedCapturePlan logicalHs = CapabilityResolver.resolve(main, RequestedMode.VIDEO_HIGH_SPEED, hsVideo, samsung);
        assertFalse(logicalHs.fallbackTriggered);
        assertTrue(logicalHs.highSpeedVideoAllowed);
        assertEquals(120, logicalHs.resolvedSettings.videoFps);
        assertTrue(logicalHs.videoStabilizationActive);
        assertFalse(logicalHs.opticalStabilizationActive);
        assertEquals("ois_superseded_by_video_stabilization",
                logicalHs.getDisabledReason(CapabilityPolicyModels.CTRL_OPTICAL_STABILIZATION).reasonCode);

        // Blocked vendor HDR extension triggers fallback to NATURAL even if chipset lists it
        ResolvedCapturePlan hdrExt = CapabilityResolver.resolve(main, RequestedMode.EXTENSION_HDR, req, samsung);
        assertTrue(hdrExt.fallbackTriggered);
        assertEquals(RequestedMode.NATURAL, hdrExt.effectiveMode);
        assertEquals("blocked_vendor_hdr_extension", hdrExt.fallbackReason);

        // Bokeh extension does not support zoom on this lens, while Night extension supports zoom
        ResolvedCapturePlan bokehPlan = CapabilityResolver.resolve(main, RequestedMode.EXTENSION_BOKEH, req, samsung);
        assertFalse(bokehPlan.fallbackTriggered);
        assertFalse(bokehPlan.zoomAllowed);
        assertEquals(1.0f, bokehPlan.resolvedSettings.zoomRatio, 0.001f);

        ResolvedCapturePlan nightExtPlan = CapabilityResolver.resolve(main, RequestedMode.EXTENSION_NIGHT, req, samsung);
        assertTrue(nightExtPlan.zoomAllowed);
        assertEquals(3.0f, nightExtPlan.resolvedSettings.zoomRatio, 0.001f);
    }

    @Test
    public void testModeSwitchCannotRetainIncompatibleRequests() {
        DeviceCapabilitySnapshot samsung = buildDevice(true, 37, 512, false);
        CameraCapabilitySnapshot main = buildMainLogicalLens();

        // Start in NATURAL with RAW + JPEG_R + 50MP + manual ISO/shutter/kelvin/focus + 2.5x zoom + auto-level
        RequestedCaptureSettings proSettings = new RequestedCaptureSettings.Builder()
                .setManualExposure(true, 800, 1_000_000_000L)
                .setManualFocus(true, 4.0f)
                .setManualKelvin(true, 4500)
                .setRawMode(RawOutputMode.JPEG_PLUS_RAW)
                .setJpegRRequested(true)
                .setStillSize(8160, 6120)
                .setZoomRatio(2.5f)
                .setAutoStabiliseRequested(true)
                .build();

        ResolvedCapturePlan naturalPlan = CapabilityResolver.resolve(main, RequestedMode.NATURAL, proSettings, samsung);
        assertEquals(8160, naturalPlan.selectedStillSize.width);
        assertEquals(RawOutputMode.JPEG_PLUS_RAW, naturalPlan.resolvedSettings.rawMode);
        assertTrue(naturalPlan.resolvedSettings.jpegRRequested);

        // Switch -> NIGHT_HANDHELD: must strip RAW, JPEG_R, 50MP, and leave exposure within 2s cap
        ResolvedCapturePlan nightPlan = CapabilityResolver.resolveModeSwitch(
                main, RequestedMode.NATURAL, RequestedMode.NIGHT_HANDHELD, naturalPlan.resolvedSettings, samsung);
        assertEquals(RawOutputMode.NONE, nightPlan.resolvedSettings.rawMode);
        assertFalse(nightPlan.resolvedSettings.jpegRRequested);
        assertEquals(4080, nightPlan.selectedStillSize.width);

        // Switch -> PANORAMA: must strip zoom, manual exposure, RAW, and cap still width <= 2080
        ResolvedCapturePlan panoPlan = CapabilityResolver.resolveModeSwitch(
                main, RequestedMode.NATURAL, RequestedMode.PANORAMA, naturalPlan.resolvedSettings, samsung);
        assertFalse(panoPlan.manualExposureAllowed);
        assertFalse(panoPlan.resolvedSettings.manualExposureRequested);
        assertFalse(panoPlan.zoomAllowed);
        assertEquals(1.0f, panoPlan.resolvedSettings.zoomRatio, 0.001f);
        assertEquals(1920, panoPlan.selectedStillSize.width);
        assertFalse(panoPlan.resolvedSettings.autoStabiliseRequested);

        // Switch -> EXTENSION_NIGHT: strips manual focus, manual exposure, manual Kelvin, RAW, JPEG_R
        ResolvedCapturePlan extPlan = CapabilityResolver.resolveModeSwitch(
                main, RequestedMode.NATURAL, RequestedMode.EXTENSION_NIGHT, naturalPlan.resolvedSettings, samsung);
        assertFalse(extPlan.resolvedSettings.manualExposureRequested);
        assertFalse(extPlan.resolvedSettings.manualFocusRequested);
        assertFalse(extPlan.resolvedSettings.manualKelvinRequested);
        assertEquals(RawOutputMode.NONE, extPlan.resolvedSettings.rawMode);
        assertFalse(extPlan.resolvedSettings.jpegRRequested);

        // Switch -> VIDEO_HIGH_SPEED -> NATURAL clears high-speed FPS & EIS cleanly
        RequestedCaptureSettings hsReq = naturalPlan.resolvedSettings.toBuilder()
                .setVideoProfile(1920, 1080, 120)
                .setVideoStabilizationRequested(true)
                .build();
        ResolvedCapturePlan videoPlan = CapabilityResolver.resolveModeSwitch(
                main, RequestedMode.NATURAL, RequestedMode.VIDEO_HIGH_SPEED, hsReq, samsung);
        assertEquals(120, videoPlan.resolvedSettings.videoFps);
        assertTrue(videoPlan.videoStabilizationActive);

        ResolvedCapturePlan backToNatural = CapabilityResolver.resolveModeSwitch(
                main, RequestedMode.VIDEO_HIGH_SPEED, RequestedMode.NATURAL, videoPlan.resolvedSettings, samsung);
        assertEquals(30, backToNatural.resolvedSettings.videoFps);
        assertFalse(backToNatural.videoStabilizationActive);
    }

    @Test
    public void testReturnToSafeAutoAndDisconnectedFallback() {
        DeviceCapabilitySnapshot samsung = buildDevice(true, 37, 512, false);
        CameraCapabilitySnapshot main = buildMainLogicalLens();

        ResolvedCapturePlan autoPlan = CapabilityResolver.returnToSafeAuto(main, RequestedMode.NIGHT_HANDHELD, samsung);
        assertEquals(RequestedMode.NATURAL, autoPlan.effectiveMode);
        assertFalse(autoPlan.fallbackTriggered);
        assertFalse(autoPlan.resolvedSettings.manualExposureRequested);
        assertFalse(autoPlan.resolvedSettings.manualFocusRequested);
        assertFalse(autoPlan.resolvedSettings.manualKelvinRequested);
        assertEquals(0, autoPlan.resolvedSettings.evIndex);
        assertFalse(autoPlan.resolvedSettings.aeLock);
        assertFalse(autoPlan.resolvedSettings.awbLock);
        assertEquals(RawOutputMode.NONE, autoPlan.resolvedSettings.rawMode);
        assertFalse(autoPlan.resolvedSettings.jpegRRequested);
        assertEquals(1.0f, autoPlan.resolvedSettings.zoomRatio, 0.001f);
        assertEquals(4080, autoPlan.selectedStillSize.width);
        assertTrue(autoPlan.opticalStabilizationActive);

        // Disconnected lens falls back cleanly without crashing
        CameraCapabilitySnapshot disconnected = new CameraCapabilitySnapshot.Builder()
                .setAppCameraIndex(2)
                .setFrameworkId("2")
                .setDiscoveryState(CapabilityModels.STATUS_DISCONNECTED)
                .build();
        ResolvedCapturePlan discPlan = CapabilityResolver.resolve(disconnected, RequestedMode.MAX_DETAIL, null, samsung);
        assertTrue(discPlan.fallbackTriggered);
        assertEquals(RequestedMode.NATURAL, discPlan.effectiveMode);
        assertEquals("lens_disconnected", discPlan.fallbackReason);

        // Variable-only [30..120] high-speed mode is ignored so only fixed high-speed rates qualify
        CameraCapabilitySnapshot variableHsOnly = buildMainLogicalLens();
        CameraCapabilitySnapshot variableOnly = new CameraCapabilitySnapshot.Builder()
                .setAppCameraIndex(variableHsOnly.appCameraIndex)
                .setFrameworkId(variableHsOnly.frameworkId)
                .setLogicalCameraId(variableHsOnly.logicalCameraId)
                .setBackend(CapabilityModels.BACKEND_CAMERA2)
                .setHardwareLevel(CapabilityModels.HW_FULL)
                .setLimitedOrBetter(true)
                .setDiscoveryState(CapabilityModels.STATUS_OK)
                .setHighSpeedVideoModes(Collections.singletonList(new HighSpeedVideoMode(1920, 1080, 30, 120)))
                .build();
        ResolvedCapturePlan varHsPlan = CapabilityResolver.resolve(
                variableOnly, RequestedMode.VIDEO_HIGH_SPEED, null, samsung);
        assertTrue(varHsPlan.fallbackTriggered);
        assertEquals(RequestedMode.VIDEO_STANDARD, varHsPlan.effectiveMode);
        assertEquals("high_speed_video_unsupported", varHsPlan.fallbackReason);
    }
}
