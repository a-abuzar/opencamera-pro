package net.sourceforge.opencamera.capabilities;

import android.Manifest;
import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraExtensionCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.DynamicRangeProfiles;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.CamcorderProfile;
import android.media.EncoderProfiles;
import android.media.MediaRecorder;
import android.os.Build;
import android.util.Range;
import android.util.Rational;
import android.util.SizeF;

import androidx.annotation.RequiresApi;
import androidx.core.content.ContextCompat;

import net.sourceforge.opencamera.MyDebug;
import net.sourceforge.opencamera.cameracontroller.CameraController;
import net.sourceforge.opencamera.cameracontroller.CameraController2;
import net.sourceforge.opencamera.cameracontroller.CameraControllerManager1;
import net.sourceforge.opencamera.cameracontroller.CameraControllerManager2;
import net.sourceforge.opencamera.capabilities.CapabilityModels.AudioInputInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.EncoderProfileInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.ExposureCompInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.ExtensionInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.HighSpeedVideoMode;
import net.sourceforge.opencamera.capabilities.CapabilityModels.MotionSensorInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.SizeInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Android-backed CapabilityDiscoverySource reading public Camera2/Camera1 metadata,
 *  CamcorderProfile/EncoderProfiles, motion sensors, and audio input descriptors.
 *  Never triggers permission prompts and never requests microphone (RECORD_AUDIO) permission.
 */
public final class AndroidCapabilityDiscoverySource implements CapabilityDiscoverySource {
    private static final String TAG = "AndroidCapDiscovery";

    public interface ActiveCameraContextProvider {
        CameraController.CameraFeatures getActiveCameraFeatures(int appCameraIndex, String physicalCameraId);
        CameraController.CameraFeaturesCache getCameraFeaturesCache(String frameworkId);
    }

    private final Context appContext;
    private final boolean usingCamera2Backend;
    private final ActiveCameraContextProvider activeProvider;

    public AndroidCapabilityDiscoverySource(
            Context context,
            boolean usingCamera2Backend,
            ActiveCameraContextProvider activeProvider
    ) {
        this.appContext = context.getApplicationContext();
        this.usingCamera2Backend = usingCamera2Backend;
        this.activeProvider = activeProvider;
    }

    @Override
    public DeviceEnvironment readDeviceEnvironment() {
        String manufacturer = safeStr(Build.MANUFACTURER);
        String model = safeStr(Build.MODEL);
        String androidRelease = safeStr(Build.VERSION.RELEASE);
        int sdkInt = Build.VERSION.SDK_INT;
        String firmwareBuild = safeStr(Build.DISPLAY) + " [" + safeStr(Build.ID) + "; " + safeStr(Build.VERSION.INCREMENTAL) + "]";
        String fingerprint = safeStr(Build.FINGERPRINT);

        String appVersionName = "";
        int appVersionCode = 0;
        try {
            PackageInfo pInfo = appContext.getPackageManager().getPackageInfo(appContext.getPackageName(), 0);
            if( pInfo != null ) {
                appVersionName = safeStr(pInfo.versionName);
                appVersionCode = pInfo.versionCode;
            }
        }
        catch(Throwable ignored) {
        }

        boolean cameraGranted = ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;

        int largeHeapMb = 0;
        try {
            ActivityManager am = (ActivityManager)appContext.getSystemService(Context.ACTIVITY_SERVICE);
            if( am != null ) {
                largeHeapMb = am.getLargeMemoryClass();
            }
        }
        catch(Throwable ignored) {
        }

        boolean isSamsung = manufacturer.toLowerCase(Locale.US).contains("samsung");
        boolean vendorExtBlocked = CameraController2.isVendorExtensionsBlocked(model);
        String blockReason = vendorExtBlocked ? "blocked_device_extension_list" : null;
        String backend = usingCamera2Backend ? CapabilityModels.BACKEND_CAMERA2 : CapabilityModels.BACKEND_CAMERA1;

        return new DeviceEnvironment(
                manufacturer,
                model,
                androidRelease,
                sdkInt,
                firmwareBuild,
                fingerprint,
                appVersionName,
                appVersionCode,
                backend,
                cameraGranted,
                largeHeapMb,
                isSamsung,
                vendorExtBlocked,
                blockReason
        );
    }

    @Override
    public ProbeOutcome<List<String>> listLogicalCameraIds() {
        if( ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_PERMISSION_DENIED, "camera_permission_denied");
        }

        if( !usingCamera2Backend ) {
            try {
                CameraControllerManager1 cm1 = new CameraControllerManager1();
                int count = cm1.getNumberOfCameras();
                if( count <= 0 ) {
                    return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, "camera1_no_cameras");
                }
                List<String> ids = new ArrayList<>(count);
                for(int i = 0; i < count; i++) {
                    ids.add(String.valueOf(i));
                }
                return ProbeOutcome.ok(ids);
            }
            catch(Throwable t) {
                return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, classifyException(t));
            }
        }

        CameraManager manager = (CameraManager)appContext.getSystemService(Context.CAMERA_SERVICE);
        if( manager == null ) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, "camera_service_null");
        }
        try {
            String[] rawIds = manager.getCameraIdList();
            if( rawIds == null || rawIds.length == 0 ) {
                return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, "empty_camera_id_list");
            }
            List<String> ids = new ArrayList<>(rawIds.length);
            Collections.addAll(ids, rawIds);
            return ProbeOutcome.ok(ids);
        }
        catch(SecurityException e) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_PERMISSION_DENIED, "SecurityException:" + safeStr(e.getMessage()));
        }
        catch(CameraAccessException e) {
            return ProbeOutcome.failure(mapCameraAccessReason(e.getReason()), "CameraAccessException_" + e.getReason());
        }
        catch(Throwable t) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, classifyException(t));
        }
    }

    @Override
    public ProbeOutcome<CameraCapabilitySnapshot> probeLogicalCamera(int appCameraIndex, String frameworkId) {
        if( ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_PERMISSION_DENIED, "camera_permission_denied");
        }
        if( !usingCamera2Backend ) {
            return probeCamera1(appCameraIndex, frameworkId);
        }
        return probeCamera2(appCameraIndex, frameworkId, frameworkId, null, false);
    }

    @Override
    public ProbeOutcome<CameraCapabilitySnapshot> probePhysicalCamera(
            int appCameraIndex,
            String logicalFrameworkId,
            String physicalFrameworkId
    ) {
        if( ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_PERMISSION_DENIED, "camera_permission_denied");
        }
        if( !usingCamera2Backend ) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, "physical_cameras_not_supported_in_camera1");
        }
        return probeCamera2(appCameraIndex, physicalFrameworkId, logicalFrameworkId, physicalFrameworkId, true);
    }

    private ProbeOutcome<CameraCapabilitySnapshot> probeCamera1(int appCameraIndex, String frameworkId) {
        CameraControllerManager1 cm1 = new CameraControllerManager1();
        String facing = mapFacing(cm1.getFacing(appCameraIndex));
        CameraController.CameraFeatures active = activeProvider != null
                ? activeProvider.getActiveCameraFeatures(appCameraIndex, null)
                : null;
        if( active == null ) {
            CameraCapabilitySnapshot snap = new CameraCapabilitySnapshot.Builder()
                    .setAppCameraIndex(appCameraIndex)
                    .setFrameworkId(frameworkId)
                    .setLogicalCameraId(frameworkId)
                    .setFacing(facing)
                    .setBackend(CapabilityModels.BACKEND_CAMERA1)
                    .setHardwareLevel(CapabilityModels.HW_LEGACY)
                    .setLimitedOrBetter(false)
                    .setDiscoveryState(CapabilityModels.STATUS_UNOPENED_CAMERA1)
                    .setDiscoveryError("camera1_closed_not_opened_for_scan")
                    .build();
            return ProbeOutcome.ok(snap);
        }

        List<SizeInfo> stillSizes = convertControllerSizes(active.picture_sizes, false);
        List<SizeInfo> previewSizes = convertControllerSizes(active.preview_sizes, false);
        List<SizeInfo> videoSizes = convertControllerSizes(active.video_sizes, false);
        List<String> formats = Collections.singletonList("JPEG");
        float maxZoomRatio = 1.0f;
        if( active.is_zoom_supported && active.zoom_ratios != null && !active.zoom_ratios.isEmpty() ) {
            maxZoomRatio = active.zoom_ratios.get(active.zoom_ratios.size() - 1) / 100.0f;
        }
        CameraCapabilitySnapshot snap = new CameraCapabilitySnapshot.Builder()
                .setAppCameraIndex(appCameraIndex)
                .setFrameworkId(frameworkId)
                .setLogicalCameraId(frameworkId)
                .setFacing(facing)
                .setBackend(CapabilityModels.BACKEND_CAMERA1)
                .setHardwareLevel(CapabilityModels.HW_LEGACY)
                .setLimitedOrBetter(false)
                .setDiscoveryState(CapabilityModels.STATUS_LIMITED)
                .setViewAngles(active.view_angle_x, active.view_angle_y)
                .setMinimumFocusDistanceDiopters(active.minimum_focus_distance)
                .setZoomRange(active.is_zoom_supported, 1.0f, maxZoomRatio)
                .setOutputFormats(formats)
                .setStillSizes(stillSizes)
                .setPreviewSizes(previewSizes)
                .setVideoSizes(videoSizes)
                .setFlashSupported(active.supported_flash_values != null && !active.supported_flash_values.isEmpty())
                .setFlashModes(active.supported_flash_values)
                .setAfModes(active.supported_focus_values)
                .setMaxAfRegions(active.max_num_focus_areas)
                .setAeLockSupported(active.is_exposure_lock_supported)
                .setAwbLockSupported(active.is_white_balance_lock_supported)
                .setOpticalStabilizationSupported(active.is_optical_stabilization_supported)
                .setVideoStabilizationSupported(active.is_video_stabilization_supported)
                .setExposureComp(new ExposureCompInfo(
                        active.min_exposure != 0 || active.max_exposure != 0,
                        active.min_exposure,
                        active.max_exposure,
                        active.exposure_step))
                .setExpoBracketing(active.supports_expo_bracketing, active.max_expo_bracketing_n_images)
                .setBurstSupported(active.supports_burst)
                .build();
        return ProbeOutcome.ok(snap);
    }

    private ProbeOutcome<CameraCapabilitySnapshot> probeCamera2(
            int appCameraIndex,
            String frameworkId,
            String logicalId,
            String physicalId,
            boolean isPhysicalSubCamera
    ) {
        CameraManager manager = (CameraManager)appContext.getSystemService(Context.CAMERA_SERVICE);
        if( manager == null ) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, "camera_service_null");
        }

        CameraCharacteristics chars;
        try {
            chars = manager.getCameraCharacteristics(frameworkId);
        }
        catch(SecurityException e) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_PERMISSION_DENIED, "SecurityException:" + safeStr(e.getMessage()));
        }
        catch(CameraAccessException e) {
            return ProbeOutcome.failure(mapCameraAccessReason(e.getReason()), "CameraAccessException_" + e.getReason());
        }
        catch(Throwable t) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, classifyException(t));
        }

        if( chars == null ) {
            return ProbeOutcome.failure(CapabilityModels.STATUS_UNAVAILABLE, "null_characteristics");
        }

        CameraCapabilitySnapshot.Builder b = new CameraCapabilitySnapshot.Builder()
                .setAppCameraIndex(appCameraIndex)
                .setFrameworkId(frameworkId)
                .setLogicalCameraId(logicalId)
                .setPhysicalCameraId(physicalId)
                .setIsPhysicalSubCamera(isPhysicalSubCamera)
                .setBackend(CapabilityModels.BACKEND_CAMERA2)
                .setFacing(mapCamera2Facing(chars.get(CameraCharacteristics.LENS_FACING)));

        Integer rawLevel = chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL);
        String hwLevel = CameraControllerManager2.hardwareLevelToString(rawLevel);
        boolean limitedOrBetter = CameraControllerManager2.isHardwareLevelSupported(
                chars, CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED);
        b.setHardwareLevel(hwLevel);
        b.setLimitedOrBetter(limitedOrBetter);

        // Optics & sensor geometry
        float[] focalArr = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
        List<Float> focalList = new ArrayList<>();
        if( focalArr != null ) {
            for(float f : focalArr) {
                focalList.add(f);
            }
        }
        b.setFocalLengthsMm(focalList);

        SizeF sensorPhys = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
        if( sensorPhys != null ) {
            b.setSensorPhysicalSizeMm(sensorPhys.getWidth(), sensorPhys.getHeight());
        }
        SizeF viewAngles = CameraControllerManager2.computeViewAngles(chars);
        b.setViewAngles(viewAngles.getWidth(), viewAngles.getHeight());

        float[] apertureArr = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES);
        List<Float> apertureList = new ArrayList<>();
        if( apertureArr != null ) {
            for(float a : apertureArr) {
                apertureList.add(a);
            }
        }
        b.setApertures(apertureList);

        Float minFocusDist = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE);
        float minFocusDiopters = minFocusDist != null ? minFocusDist : 0.0f;
        b.setMinimumFocusDistanceDiopters(minFocusDiopters);

        // Capabilities
        int[] caps = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);
        boolean capRaw = false;
        boolean capManualPost = false;
        boolean capHighSpeed = false;
        boolean cap10Bit = false;
        boolean capLogicalMulti = false;
        if( caps != null ) {
            for(int c : caps) {
                if( c == CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW ) capRaw = true;
                else if( c == CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING ) capManualPost = true;
                else if( c == CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_CONSTRAINED_HIGH_SPEED_VIDEO ) capHighSpeed = true;
                else if( c == CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DYNAMIC_RANGE_TEN_BIT ) cap10Bit = true;
                else if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                        && c == CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA ) capLogicalMulti = true;
            }
        }

        // Physical sub-cameras (logical camera only)
        if( !isPhysicalSubCamera && capLogicalMulti && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ) {
            try {
                Set<String> physIds = chars.getPhysicalCameraIds();
                if( physIds != null && physIds.size() > 1 ) {
                    List<String> sortedPhys = new ArrayList<>(physIds);
                    Collections.sort(sortedPhys);
                    b.setPhysicalCameraIds(sortedPhys);
                }
            }
            catch(Throwable ignored) {
            }
        }

        // Zoom ranges
        if( isPhysicalSubCamera ) {
            b.setZoomRange(false, 1.0f, 1.0f);
        }
        else if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ) {
            try {
                Range<Float> zoomRange = chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE);
                if( zoomRange != null ) {
                    b.setZoomRange(zoomRange.getUpper() > 1.0f, zoomRange.getLower(), zoomRange.getUpper());
                }
                else {
                    Float maxDig = chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM);
                    float maxZ = maxDig != null ? maxDig : 1.0f;
                    b.setZoomRange(maxZ > 1.0f, 1.0f, maxZ);
                }
            }
            catch(AssertionError | IllegalArgumentException ignored) {
                b.setZoomRange(false, 1.0f, 1.0f);
            }
        }
        else {
            Float maxDig = chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM);
            float maxZ = maxDig != null ? maxDig : 1.0f;
            b.setZoomRange(maxZ > 1.0f, 1.0f, maxZ);
        }

        // StreamConfigurationMap
        StreamConfigurationMap configs = null;
        String mapError = null;
        try {
            configs = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        }
        catch(IllegalArgumentException | NullPointerException e) {
            mapError = "stream_config_map:" + classifyException(e);
        }

        List<SizeInfo> stillSizes = new ArrayList<>();
        if( configs == null ) {
            b.setDiscoveryState(CapabilityModels.STATUS_LIMITED);
            b.setDiscoveryError(mapError != null ? mapError : "null_stream_configuration_map");
        }
        else {
            b.setDiscoveryState(limitedOrBetter ? CapabilityModels.STATUS_OK : CapabilityModels.STATUS_LIMITED);
            populateStreamConfigs(b, chars, configs, limitedOrBetter, capRaw, cap10Bit, capHighSpeed, isPhysicalSubCamera, stillSizes);
        }

        // AE / AF / AWB / Flash / Stabilization / Tonemap
        int[] aeModesRaw = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_MODES);
        List<String> aeModes = mapAeModes(aeModesRaw);
        b.setAeModes(aeModes);

        Range<Integer> evRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE);
        Rational evStep = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP);
        boolean evSupported = evRange != null && (evRange.getLower() != 0 || evRange.getUpper() != 0);
        b.setExposureComp(new ExposureCompInfo(
                evSupported,
                evRange != null ? evRange.getLower() : 0,
                evRange != null ? evRange.getUpper() : 0,
                evStep != null ? evStep.floatValue() : 0.0f));

        Boolean aeLock = chars.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE);
        b.setAeLockSupported(aeLock != null && aeLock);
        Boolean awbLock = chars.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE);
        b.setAwbLockSupported(awbLock != null && awbLock);

        int[] afModesRaw = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);
        List<String> afModes = mapAfModes(afModesRaw);
        b.setAfModes(afModes);
        Integer maxAfReg = chars.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF);
        b.setMaxAfRegions(maxAfReg != null ? maxAfReg : 0);
        b.setManualFocusSupported(afModes.contains("OFF") && minFocusDiopters > 0.0f);

        int[] awbModesRaw = chars.get(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES);
        List<String> awbModes = mapAwbModes(awbModesRaw);
        b.setAwbModes(awbModes);
        boolean manualKelvin = awbModes.contains("OFF") && capManualPost;
        b.setManualKelvinRange(manualKelvin, manualKelvin ? 1000 : 0, manualKelvin ? 15000 : 0);

        boolean isoSupported = false;
        boolean expSupported = false;
        if( limitedOrBetter ) {
            Range<Integer> isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE);
            if( isoRange != null ) {
                isoSupported = true;
                b.setIsoRange(true, isoRange.getLower(), isoRange.getUpper());
                Range<Long> expRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE);
                if( expRange != null ) {
                    expSupported = true;
                    b.setExposureTimeRange(true, expRange.getLower(), expRange.getUpper());
                }
            }
        }

        Boolean hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
        boolean flashSupported = hasFlash != null && hasFlash;
        b.setFlashSupported(flashSupported);
        List<String> flashModes = new ArrayList<>();
        if( flashSupported ) {
            flashModes.add("off");
            if( aeModes.contains("ON_AUTO_FLASH") ) flashModes.add("auto");
            if( aeModes.contains("ON_ALWAYS_FLASH") ) flashModes.add("on");
            flashModes.add("torch");
            if( aeModes.contains("ON_AUTO_FLASH_REDEYE") ) flashModes.add("red_eye");
        }
        b.setFlashModes(flashModes);

        int[] oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION);
        b.setOpticalStabilizationSupported(containsInt(oisModes, CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON));
        int[] vstabModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES);
        b.setVideoStabilizationSupported(containsInt(vstabModes, CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_ON));

        Integer maxCurvePts = chars.get(CameraCharacteristics.TONEMAP_MAX_CURVE_POINTS);
        int[] tonemapModes = chars.get(CameraCharacteristics.TONEMAP_AVAILABLE_TONE_MAP_MODES);
        boolean tonemapSupported = maxCurvePts != null && maxCurvePts >= 64
                && containsInt(tonemapModes, CameraCharacteristics.TONEMAP_MODE_CONTRAST_CURVE);
        b.setTonemapCurve(tonemapSupported, maxCurvePts != null ? maxCurvePts : 0);

        b.setBurstSupported(limitedOrBetter);
        b.setExpoBracketing(evSupported || (isoSupported && expSupported), (isoSupported && expSupported) ? 5 : 3);
        b.setFocusBracketingSupported(afModes.contains("OFF") && minFocusDiopters > 0.0f);

        // Vendor extensions (API 31+, standalone logical cameras only)
        if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isPhysicalSubCamera ) {
            b.setExtensions(probeExtensions(manager, frameworkId, stillSizes));
        }

        return ProbeOutcome.ok(b.build());
    }

    private void populateStreamConfigs(
            CameraCapabilitySnapshot.Builder b,
            CameraCharacteristics chars,
            StreamConfigurationMap configs,
            boolean limitedOrBetter,
            boolean capRaw,
            boolean cap10Bit,
            boolean capHighSpeed,
            boolean isPhysicalSubCamera,
            List<SizeInfo> outStillSizes
    ) {
        int[] rawFormats = configs.getOutputFormats();
        List<String> formatNames = new ArrayList<>();
        if( rawFormats != null ) {
            for(int fmt : rawFormats) {
                formatNames.add(formatCodeToString(fmt));
            }
        }
        b.setOutputFormats(formatNames);

        android.util.Size[] regularJpeg = configs.getOutputSizes(ImageFormat.JPEG);
        android.util.Size[] highResJpeg = configs.getHighResolutionOutputSizes(ImageFormat.JPEG);
        Map<String, SizeInfo> mergedStill = new LinkedHashMap<>();
        if( highResJpeg != null ) {
            for(android.util.Size s : highResJpeg) {
                String key = s.getWidth() + "x" + s.getHeight();
                mergedStill.put(key, new SizeInfo(s.getWidth(), s.getHeight(), false, true, 0));
            }
        }
        if( regularJpeg != null ) {
            for(android.util.Size s : regularJpeg) {
                String key = s.getWidth() + "x" + s.getHeight();
                SizeInfo existing = mergedStill.get(key);
                if( existing == null || existing.isHighResolution ) {
                    mergedStill.put(key, new SizeInfo(s.getWidth(), s.getHeight(), limitedOrBetter, false, 0));
                }
            }
        }
        outStillSizes.addAll(mergedStill.values());
        sortSizesDesc(outStillSizes);
        b.setStillSizes(outStillSizes);

        List<SizeInfo> rawSizes = new ArrayList<>();
        if( capRaw ) {
            android.util.Size[] rawArr = configs.getOutputSizes(ImageFormat.RAW_SENSOR);
            if( rawArr != null ) {
                for(android.util.Size s : rawArr) {
                    rawSizes.add(new SizeInfo(s.getWidth(), s.getHeight(), true, false, 0));
                }
                sortSizesDesc(rawSizes);
            }
        }
        b.setRawSupported(capRaw && !rawSizes.isEmpty());
        b.setRawSizes(rawSizes);

        List<SizeInfo> jpegRSizes = new ArrayList<>();
        boolean supportsJpegR = false;
        if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && cap10Bit ) {
            supportsJpegR = queryJpegRSupport(chars, configs, regularJpeg, highResJpeg, jpegRSizes);
        }
        b.setJpegRSupported(supportsJpegR);
        b.setJpegRSizes(jpegRSizes);

        List<SizeInfo> previewSizes = toSizeInfoList(configs.getOutputSizes(SurfaceTexture.class), limitedOrBetter, false);
        sortSizesDesc(previewSizes);
        b.setPreviewSizes(previewSizes);

        List<SizeInfo> videoSizes = new ArrayList<>();
        android.util.Size[] vidArr = configs.getOutputSizes(MediaRecorder.class);
        if( vidArr != null ) {
            for(android.util.Size s : vidArr) {
                int maxFps = 0;
                try {
                    long minDur = configs.getOutputMinFrameDuration(MediaRecorder.class, s);
                    if( minDur > 0L ) {
                        maxFps = (int)Math.round(1_000_000_000.0 / (double)minDur);
                    }
                }
                catch(Throwable ignored) {
                }
                videoSizes.add(new SizeInfo(s.getWidth(), s.getHeight(), false, false, maxFps));
            }
            sortSizesDesc(videoSizes);
        }
        b.setVideoSizes(videoSizes);

        List<HighSpeedVideoMode> hsModes = new ArrayList<>();
        if( capHighSpeed && !isPhysicalSubCamera ) {
            try {
                android.util.Size[] hsSizes = configs.getHighSpeedVideoSizes();
                if( hsSizes != null ) {
                    for(android.util.Size s : hsSizes) {
                        if( s.getWidth() > 4096 || s.getHeight() > 2160 ) {
                            continue;
                        }
                        Range<Integer>[] ranges = configs.getHighSpeedVideoFpsRangesFor(s);
                        if( ranges != null ) {
                            for(Range<Integer> r : ranges) {
                                // Match CameraController2 constrained high-speed filter (fixed lower == upper rate)
                                if( r.getLower().intValue() == r.getUpper().intValue() ) {
                                    hsModes.add(new HighSpeedVideoMode(s.getWidth(), s.getHeight(), r.getLower(), r.getUpper()));
                                }
                            }
                        }
                    }
                }
            }
            catch(Throwable ignored) {
            }
        }
        b.setHighSpeedVideoModes(hsModes);
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private static boolean queryJpegRSupport(
            CameraCharacteristics chars,
            StreamConfigurationMap configs,
            android.util.Size[] regularJpeg,
            android.util.Size[] highResJpeg,
            List<SizeInfo> outJpegRSizes
    ) {
        try {
            android.util.Size[] regularJpegR = configs.getOutputSizes(ImageFormat.JPEG_R);
            if( regularJpegR == null || regularJpegR.length == 0 ) {
                return false;
            }
            for(android.util.Size s : regularJpegR) {
                outJpegRSizes.add(new SizeInfo(s.getWidth(), s.getHeight(), false, false, 0));
            }
            sortSizesDesc(outJpegRSizes);

            if( !sizeSubset(regularJpeg, regularJpegR) ) {
                return false;
            }
            if( highResJpeg != null && highResJpeg.length > 0 ) {
                android.util.Size[] highResJpegR = configs.getHighResolutionOutputSizes(ImageFormat.JPEG_R);
                if( highResJpegR == null || !sizeSubset(highResJpeg, highResJpegR) ) {
                    return false;
                }
            }
            DynamicRangeProfiles profiles = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_DYNAMIC_RANGE_PROFILES);
            return profiles != null && profiles.getSupportedProfiles().contains(DynamicRangeProfiles.HLG10);
        }
        catch(Throwable t) {
            return false;
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.S)
    private List<ExtensionInfo> probeExtensions(
            CameraManager manager,
            String frameworkId,
            List<SizeInfo> baseStillSizes
    ) {
        List<ExtensionInfo> result = new ArrayList<>();
        boolean deviceBlocked = CameraController2.isVendorExtensionsBlocked(Build.MODEL);
        CameraController.CameraFeaturesCache cached = activeProvider != null
                ? activeProvider.getCameraFeaturesCache(frameworkId)
                : null;

        try {
            CameraExtensionCharacteristics extChars = manager.getCameraExtensionCharacteristics(frameworkId);
            if( extChars == null ) {
                return result;
            }
            List<Integer> extIds = extChars.getSupportedExtensions();
            if( extIds == null ) {
                return result;
            }
            for(int extId : extIds) {
                List<SizeInfo> stillSizes = new ArrayList<>();
                List<SizeInfo> previewSizes = new ArrayList<>();
                boolean zoomSupported = false;

                if( cached != null && cached.supported_extensions != null && cached.supported_extensions.contains(extId) ) {
                    stillSizes = toSizeInfoListArr(cached.getExtensionPictureSizes(extId), false);
                    previewSizes = toSizeInfoListArr(cached.getExtensionPreviewSizes(extId), false);
                    zoomSupported = cached.supported_extensions_zoom != null && cached.supported_extensions_zoom.contains(extId);
                }
                else {
                    try {
                        stillSizes = toSizeInfoListArr(extChars.getExtensionSupportedSizes(extId, ImageFormat.JPEG), false);
                        previewSizes = toSizeInfoListArr(extChars.getExtensionSupportedSizes(extId, SurfaceTexture.class), false);
                        if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ) {
                            Set<CaptureRequest.Key> keys = extChars.getAvailableCaptureRequestKeys(extId);
                            zoomSupported = keys != null && keys.contains(CaptureRequest.CONTROL_ZOOM_RATIO);
                        }
                    }
                    catch(Throwable ignored) {
                    }
                }

                sortSizesDesc(stillSizes);
                sortSizesDesc(previewSizes);

                String exclusionReason = null;
                boolean appAllowed = true;
                if( deviceBlocked ) {
                    appAllowed = false;
                    exclusionReason = "blocked_device_extension_list";
                }
                else if( CameraController2.isExtensionPolicyBlocked(extId) ) {
                    appAllowed = false;
                    exclusionReason = "blocked_vendor_hdr_extension";
                }
                else if( stillSizes.isEmpty() || previewSizes.isEmpty() || baseStillSizes.isEmpty() ) {
                    appAllowed = false;
                    exclusionReason = "no_matching_sizes";
                }

                result.add(new ExtensionInfo(
                        extId,
                        CameraController2.extensionIdToName(extId),
                        true,
                        appAllowed,
                        exclusionReason,
                        zoomSupported,
                        stillSizes,
                        previewSizes
                ));
            }
        }
        catch(Throwable ignored) {
        }
        return result;
    }

    @Override
    public List<EncoderProfileInfo> readEncoderProfiles(int appCameraIndex, String frameworkId) {
        List<EncoderProfileInfo> list = new ArrayList<>();
        if( ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ) {
            return list;
        }
        int camIntId;
        try {
            camIntId = Integer.parseInt(frameworkId);
        }
        catch(NumberFormatException e) {
            return list;
        }

        int[] qualities = new int[]{
                CamcorderProfile.QUALITY_HIGH,
                CamcorderProfile.QUALITY_2160P,
                CamcorderProfile.QUALITY_1080P,
                CamcorderProfile.QUALITY_720P,
                CamcorderProfile.QUALITY_480P,
                CamcorderProfile.QUALITY_CIF,
                CamcorderProfile.QUALITY_QVGA,
                CamcorderProfile.QUALITY_QCIF,
                CamcorderProfile.QUALITY_LOW,
                CamcorderProfile.QUALITY_HIGH_SPEED_HIGH,
                CamcorderProfile.QUALITY_HIGH_SPEED_2160P,
                CamcorderProfile.QUALITY_HIGH_SPEED_1080P,
                CamcorderProfile.QUALITY_HIGH_SPEED_720P,
                CamcorderProfile.QUALITY_HIGH_SPEED_480P,
                CamcorderProfile.QUALITY_HIGH_SPEED_LOW
        };
        String[] qualityNames = new String[]{
                "HIGH", "2160P", "1080P", "720P", "480P", "CIF", "QVGA", "QCIF", "LOW",
                "HIGH_SPEED_HIGH", "HIGH_SPEED_2160P", "HIGH_SPEED_1080P", "HIGH_SPEED_720P", "HIGH_SPEED_480P", "HIGH_SPEED_LOW"
        };

        for(int i = 0; i < qualities.length; i++) {
            int q = qualities[i];
            String qName = qualityNames[i];
            try {
                if( !CamcorderProfile.hasProfile(camIntId, q) ) {
                    continue;
                }
                if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ) {
                    EncoderProfileInfo ep31 = readApi31EncoderProfile(appCameraIndex, frameworkId, q, qName);
                    if( ep31 != null ) {
                        list.add(ep31);
                        continue;
                    }
                }
                CamcorderProfile cp = CamcorderProfile.get(camIntId, q);
                if( cp != null ) {
                    list.add(new EncoderProfileInfo(
                            appCameraIndex,
                            frameworkId,
                            q,
                            qName,
                            cp.videoFrameWidth,
                            cp.videoFrameHeight,
                            cp.videoFrameRate,
                            cp.videoBitRate,
                            cp.videoCodec,
                            null,
                            0,
                            8,
                            0,
                            cp.audioCodec,
                            cp.audioSampleRate,
                            cp.audioChannels,
                            cp.audioBitRate,
                            false
                    ));
                }
            }
            catch(Throwable ignored) {
            }
        }
        return list;
    }

    @RequiresApi(api = Build.VERSION_CODES.S)
    private static EncoderProfileInfo readApi31EncoderProfile(
            int appCameraIndex,
            String frameworkId,
            int quality,
            String qualityName
    ) {
        try {
            EncoderProfiles eps = CamcorderProfile.getAll(frameworkId, quality);
            if( eps == null || eps.getVideoProfiles().isEmpty() ) {
                return null;
            }
            EncoderProfiles.VideoProfile vp = eps.getVideoProfiles().get(0);
            EncoderProfiles.AudioProfile ap = eps.getAudioProfiles().isEmpty() ? null : eps.getAudioProfiles().get(0);
            int chroma = 0;
            int bitDepth = 8;
            int hdrFormat = 0;
            if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ) {
                chroma = vp.getChromaSubsampling();
                bitDepth = vp.getBitDepth();
                hdrFormat = vp.getHdrFormat();
            }
            return new EncoderProfileInfo(
                    appCameraIndex,
                    frameworkId,
                    quality,
                    qualityName,
                    vp.getWidth(),
                    vp.getHeight(),
                    vp.getFrameRate(),
                    vp.getBitrate(),
                    vp.getCodec(),
                    vp.getMediaType(),
                    chroma,
                    bitDepth,
                    hdrFormat,
                    ap != null ? ap.getCodec() : -1,
                    ap != null ? ap.getSampleRate() : 0,
                    ap != null ? ap.getChannels() : 0,
                    ap != null ? ap.getBitrate() : 0,
                    true
            );
        }
        catch(Throwable ignored) {
            return null;
        }
    }

    @Override
    public List<MotionSensorInfo> readMotionSensors() {
        List<MotionSensorInfo> list = new ArrayList<>();
        try {
            SensorManager sm = (SensorManager)appContext.getSystemService(Context.SENSOR_SERVICE);
            if( sm == null ) {
                return list;
            }
            int[] types = new int[]{
                    Sensor.TYPE_GYROSCOPE,
                    Sensor.TYPE_GYROSCOPE_UNCALIBRATED,
                    Sensor.TYPE_ACCELEROMETER,
                    Sensor.TYPE_ROTATION_VECTOR,
                    Sensor.TYPE_MAGNETIC_FIELD
            };
            String[] typeNames = new String[]{
                    "GYROSCOPE",
                    "GYROSCOPE_UNCALIBRATED",
                    "ACCELEROMETER",
                    "ROTATION_VECTOR",
                    "MAGNETIC_FIELD"
            };
            for(int i = 0; i < types.length; i++) {
                Sensor s = sm.getDefaultSensor(types[i]);
                if( s != null ) {
                    list.add(new MotionSensorInfo(
                            types[i],
                            typeNames[i],
                            safeStr(s.getName()),
                            safeStr(s.getVendor()),
                            s.getMaximumRange(),
                            s.getMinDelay()
                    ));
                }
            }
        }
        catch(Throwable ignored) {
        }
        return list;
    }

    @Override
    public List<AudioInputInfo> readAudioInputs() {
        // Queries AudioManager.getDevices(GET_DEVICES_INPUTS) without touching RECORD_AUDIO permission,
        // and intentionally omits hardware MAC addresses or user-named Bluetooth product strings.
        List<AudioInputInfo> list = new ArrayList<>();
        try {
            AudioManager am = (AudioManager)appContext.getSystemService(Context.AUDIO_SERVICE);
            if( am == null ) {
                return list;
            }
            AudioDeviceInfo[] devices = am.getDevices(AudioManager.GET_DEVICES_INPUTS);
            if( devices == null ) {
                return list;
            }
            for(int i = 0; i < devices.length; i++) {
                AudioDeviceInfo d = devices[i];
                if( d == null || !d.isSource() ) {
                    continue;
                }
                int type = d.getType();
                List<Integer> sampleRates = intArrayToList(d.getSampleRates());
                List<Integer> channelCounts = intArrayToList(d.getChannelCounts());
                boolean isBuiltIn = (type == AudioDeviceInfo.TYPE_BUILTIN_MIC
                        || type == AudioDeviceInfo.TYPE_TELEPHONY
                        || type == AudioDeviceInfo.TYPE_FM_TUNER);
                list.add(new AudioInputInfo(
                        i,
                        type,
                        audioTypeToString(type),
                        isBuiltIn,
                        sampleRates,
                        channelCounts
                ));
            }
        }
        catch(Throwable ignored) {
        }
        return list;
    }

    private static boolean sizeSubset(android.util.Size[] required, android.util.Size[] candidate) {
        if( required == null || required.length == 0 ) {
            return true;
        }
        if( candidate == null || candidate.length == 0 ) {
            return false;
        }
        Set<String> candidateSet = new LinkedHashSet<>(candidate.length);
        for(android.util.Size s : candidate) {
            candidateSet.add(s.getWidth() + "x" + s.getHeight());
        }
        for(android.util.Size req : required) {
            if( !candidateSet.contains(req.getWidth() + "x" + req.getHeight()) ) {
                return false;
            }
        }
        return true;
    }

    private static List<SizeInfo> convertControllerSizes(List<CameraController.Size> sizes, boolean isHighRes) {
        List<SizeInfo> out = new ArrayList<>();
        if( sizes == null ) {
            return out;
        }
        for(CameraController.Size s : sizes) {
            out.add(new SizeInfo(s.width, s.height, s.supports_burst, isHighRes, 0));
        }
        sortSizesDesc(out);
        return out;
    }

    private static List<SizeInfo> toSizeInfoList(android.util.Size[] sizes, boolean supportsBurst, boolean isHighRes) {
        List<SizeInfo> out = new ArrayList<>();
        if( sizes == null ) {
            return out;
        }
        for(android.util.Size s : sizes) {
            out.add(new SizeInfo(s.getWidth(), s.getHeight(), supportsBurst, isHighRes, 0));
        }
        return out;
    }

    private static List<SizeInfo> toSizeInfoListArr(List<android.util.Size> sizes, boolean supportsBurst) {
        List<SizeInfo> out = new ArrayList<>();
        if( sizes == null ) {
            return out;
        }
        for(android.util.Size s : sizes) {
            out.add(new SizeInfo(s.getWidth(), s.getHeight(), supportsBurst, false, 0));
        }
        return out;
    }

    private static void sortSizesDesc(List<SizeInfo> sizes) {
        Collections.sort(sizes, new Comparator<SizeInfo>() {
            @Override
            public int compare(SizeInfo a, SizeInfo b) {
                int cmp = Long.compare(b.pixelCount(), a.pixelCount());
                return cmp != 0 ? cmp : Integer.compare(b.width, a.width);
            }
        });
    }

    private static String mapCamera2Facing(Integer facing) {
        if( facing == null ) return CapabilityModels.FACING_UNKNOWN;
        switch( facing ) {
            case CameraCharacteristics.LENS_FACING_BACK:
                return CapabilityModels.FACING_BACK;
            case CameraCharacteristics.LENS_FACING_FRONT:
                return CapabilityModels.FACING_FRONT;
            case CameraCharacteristics.LENS_FACING_EXTERNAL:
                return CapabilityModels.FACING_EXTERNAL;
            default:
                return CapabilityModels.FACING_UNKNOWN;
        }
    }

    private static String mapFacing(CameraController.Facing facing) {
        if( facing == null ) return CapabilityModels.FACING_UNKNOWN;
        switch( facing ) {
            case FACING_BACK:
                return CapabilityModels.FACING_BACK;
            case FACING_FRONT:
                return CapabilityModels.FACING_FRONT;
            case FACING_EXTERNAL:
                return CapabilityModels.FACING_EXTERNAL;
            default:
                return CapabilityModels.FACING_UNKNOWN;
        }
    }

    private static String mapCameraAccessReason(int reason) {
        if( reason == CameraAccessException.CAMERA_DISCONNECTED || reason == CameraAccessException.CAMERA_IN_USE ) {
            return CapabilityModels.STATUS_DISCONNECTED;
        }
        return CapabilityModels.STATUS_UNAVAILABLE;
    }

    private static String classifyException(Throwable t) {
        String name = t.getClass().getSimpleName();
        String msg = t.getMessage();
        return (msg != null && !msg.trim().isEmpty()) ? (name + ":" + msg.trim()) : name;
    }

    private static List<String> mapAeModes(int[] modes) {
        List<String> list = new ArrayList<>();
        if( modes == null ) return list;
        for(int m : modes) {
            switch( m ) {
                case CameraCharacteristics.CONTROL_AE_MODE_OFF: list.add("OFF"); break;
                case CameraCharacteristics.CONTROL_AE_MODE_ON: list.add("ON"); break;
                case CameraCharacteristics.CONTROL_AE_MODE_ON_AUTO_FLASH: list.add("ON_AUTO_FLASH"); break;
                case CameraCharacteristics.CONTROL_AE_MODE_ON_ALWAYS_FLASH: list.add("ON_ALWAYS_FLASH"); break;
                case CameraCharacteristics.CONTROL_AE_MODE_ON_AUTO_FLASH_REDEYE: list.add("ON_AUTO_FLASH_REDEYE"); break;
                case CameraCharacteristics.CONTROL_AE_MODE_ON_EXTERNAL_FLASH: list.add("ON_EXTERNAL_FLASH"); break;
                default: list.add("AE_" + m); break;
            }
        }
        return list;
    }

    private static List<String> mapAfModes(int[] modes) {
        List<String> list = new ArrayList<>();
        if( modes == null ) return list;
        for(int m : modes) {
            switch( m ) {
                case CameraCharacteristics.CONTROL_AF_MODE_OFF: list.add("OFF"); break;
                case CameraCharacteristics.CONTROL_AF_MODE_AUTO: list.add("AUTO"); break;
                case CameraCharacteristics.CONTROL_AF_MODE_MACRO: list.add("MACRO"); break;
                case CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_VIDEO: list.add("CONTINUOUS_VIDEO"); break;
                case CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_PICTURE: list.add("CONTINUOUS_PICTURE"); break;
                case CameraCharacteristics.CONTROL_AF_MODE_EDOF: list.add("EDOF"); break;
                default: list.add("AF_" + m); break;
            }
        }
        return list;
    }

    private static List<String> mapAwbModes(int[] modes) {
        List<String> list = new ArrayList<>();
        if( modes == null ) return list;
        for(int m : modes) {
            switch( m ) {
                case CameraCharacteristics.CONTROL_AWB_MODE_OFF: list.add("OFF"); break;
                case CameraCharacteristics.CONTROL_AWB_MODE_AUTO: list.add("AUTO"); break;
                case CameraCharacteristics.CONTROL_AWB_MODE_INCANDESCENT: list.add("INCANDESCENT"); break;
                case CameraCharacteristics.CONTROL_AWB_MODE_FLUORESCENT: list.add("FLUORESCENT"); break;
                case CameraCharacteristics.CONTROL_AWB_MODE_WARM_FLUORESCENT: list.add("WARM_FLUORESCENT"); break;
                case CameraCharacteristics.CONTROL_AWB_MODE_DAYLIGHT: list.add("DAYLIGHT"); break;
                case CameraCharacteristics.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT: list.add("CLOUDY_DAYLIGHT"); break;
                case CameraCharacteristics.CONTROL_AWB_MODE_TWILIGHT: list.add("TWILIGHT"); break;
                case CameraCharacteristics.CONTROL_AWB_MODE_SHADE: list.add("SHADE"); break;
                default: list.add("AWB_" + m); break;
            }
        }
        return list;
    }

    private static String formatCodeToString(int fmt) {
        switch( fmt ) {
            case ImageFormat.JPEG: return "JPEG";
            case ImageFormat.RAW_SENSOR: return "RAW_SENSOR";
            case ImageFormat.RAW_PRIVATE: return "RAW_PRIVATE";
            case ImageFormat.RAW10: return "RAW10";
            case ImageFormat.RAW12: return "RAW12";
            case ImageFormat.YUV_420_888: return "YUV_420_888";
            case ImageFormat.PRIVATE: return "PRIVATE";
            case ImageFormat.DEPTH_JPEG: return "DEPTH_JPEG";
            case ImageFormat.DEPTH_POINT_CLOUD: return "DEPTH_POINT_CLOUD";
            case ImageFormat.HEIC: return "HEIC";
            case ImageFormat.Y8: return "Y8";
            default:
                if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && fmt == ImageFormat.JPEG_R ) {
                    return "JPEG_R";
                }
                return "FMT_" + fmt;
        }
    }

    private static String audioTypeToString(int type) {
        switch( type ) {
            case AudioDeviceInfo.TYPE_BUILTIN_MIC: return "BUILTIN_MIC";
            case AudioDeviceInfo.TYPE_WIRED_HEADSET: return "WIRED_HEADSET";
            case AudioDeviceInfo.TYPE_USB_DEVICE: return "USB_DEVICE";
            case AudioDeviceInfo.TYPE_USB_ACCESSORY: return "USB_ACCESSORY";
            case AudioDeviceInfo.TYPE_BLUETOOTH_SCO: return "BLUETOOTH_SCO";
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP: return "BLUETOOTH_A2DP";
            case AudioDeviceInfo.TYPE_LINE_ANALOG: return "LINE_ANALOG";
            case AudioDeviceInfo.TYPE_LINE_DIGITAL: return "LINE_DIGITAL";
            case AudioDeviceInfo.TYPE_TELEPHONY: return "TELEPHONY";
            case AudioDeviceInfo.TYPE_REMOTE_SUBMIX: return "REMOTE_SUBMIX";
            default:
                if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && type == AudioDeviceInfo.TYPE_USB_HEADSET ) {
                    return "USB_HEADSET";
                }
                if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET ) {
                    return "BLE_HEADSET";
                }
                return "AUDIO_TYPE_" + type;
        }
    }

    private static List<Integer> intArrayToList(int[] arr) {
        List<Integer> out = new ArrayList<>();
        if( arr != null ) {
            for(int v : arr) {
                out.add(v);
            }
        }
        return out;
    }

    private static boolean containsInt(int[] arr, int target) {
        if( arr == null ) return false;
        for(int v : arr) {
            if( v == target ) return true;
        }
        return false;
    }

    private static String safeStr(String s) {
        return s == null ? "" : s;
    }
}
