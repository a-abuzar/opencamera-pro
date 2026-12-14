package net.sourceforge.opencamera.capabilities;

import net.sourceforge.opencamera.capabilities.CapabilityModels.ExtensionInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.HighSpeedVideoMode;
import net.sourceforge.opencamera.capabilities.CapabilityModels.SizeInfo;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.DisabledControlReason;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RawOutputMode;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RequestedCaptureSettings;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RequestedMode;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.ResolvedCapturePlan;

import java.util.ArrayList;
import java.util.List;

/** Pure-Java deterministic capability resolver enforcing hardware support, Samsung
 *  safeguards, mode-switch compatibility resets, support reasons, and return-to-Auto.
 */
public final class CapabilityResolver {
    private CapabilityResolver() {
    }

    /** Resolves requested mode + settings against active lens and immutable device snapshot. */
    public static ResolvedCapturePlan resolve(
            CameraCapabilitySnapshot activeLens,
            RequestedMode requestedMode,
            RequestedCaptureSettings requestedSettings,
            DeviceCapabilitySnapshot deviceSnapshot
    ) {
        RequestedMode reqMode = requestedMode != null ? requestedMode : RequestedMode.NATURAL;
        RequestedCaptureSettings req = requestedSettings != null
                ? requestedSettings
                : RequestedCaptureSettings.safeAutoDefaults();
        List<DisabledControlReason> reasons = new ArrayList<>();

        if( deviceSnapshot == null || !deviceSnapshot.cameraPermissionGranted ) {
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_MODE,
                    "camera_permission_denied",
                    "Camera permission is required before activating capture controls"));
            RequestedMode safeMode = reqMode.isVideo ? RequestedMode.VIDEO_STANDARD : RequestedMode.NATURAL;
            return buildFallbackPlan(activeLens, reqMode, safeMode, "camera_permission_denied", reasons);
        }

        if( activeLens == null || !activeLens.isUsable() ) {
            String errCode = activeLens == null ? "null_active_lens" : ("lens_" + activeLens.discoveryState.toLowerCase(java.util.Locale.ROOT));
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_MODE,
                    errCode,
                    "Active camera lens is unavailable (" + errCode + ")"));
            RequestedMode safeMode = reqMode.isVideo ? RequestedMode.VIDEO_STANDARD : RequestedMode.NATURAL;
            return buildFallbackPlan(activeLens, reqMode, safeMode, errCode, reasons);
        }

        boolean isCamera2 = CapabilityModels.BACKEND_CAMERA2.equals(activeLens.backend);
        int largeHeapMb = deviceSnapshot.largeHeapMb > 0 ? deviceSnapshot.largeHeapMb : 512;
        boolean fallbackTriggered = false;
        String fallbackReason = null;

        // 1. Validate requested mode against hardware, memory, Samsung, and extension policies.
        RequestedMode effectiveMode = reqMode;
        DisabledControlReason modeBlock = validateMode(activeLens, reqMode, req, deviceSnapshot, isCamera2, largeHeapMb);
        if( modeBlock != null ) {
            reasons.add(modeBlock);
            fallbackTriggered = true;
            fallbackReason = modeBlock.reasonCode;
            effectiveMode = reqMode.isVideo ? RequestedMode.VIDEO_STANDARD : RequestedMode.NATURAL;
        }

        RequestedCaptureSettings.Builder out = req.toBuilder();

        // 2. Manual exposure (ISO / shutter) + preview/capture Samsung caps + EV lock.
        boolean manualExposureAllowed = !effectiveMode.isExtension
                && effectiveMode != RequestedMode.PANORAMA
                && effectiveMode != RequestedMode.HDR_BRACKET
                && effectiveMode != RequestedMode.EXPO_BRACKETING
                && activeLens.isoSupported
                && activeLens.exposureTimeSupported;
        long previewCapNs = activeLens.exposureTimeSupported
                ? Math.min(activeLens.maxExposureTimeNs, SamsungSafeguards.PREVIEW_MAX_EXPOSURE_NS)
                : 0L;
        long captureCapNs = activeLens.exposureTimeSupported
                ? SamsungSafeguards.effectiveMaxCaptureExposureNs(effectiveMode, activeLens.maxExposureTimeNs)
                : 0L;

        if( req.manualExposureRequested && !manualExposureAllowed ) {
            String code = effectiveMode.isExtension
                    ? "manual_blocked_in_extension"
                    : (!activeLens.isoSupported || !activeLens.exposureTimeSupported
                        ? "manual_exposure_unsupported_on_lens"
                        : "manual_exposure_incompatible_with_mode");
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_MANUAL_EXPOSURE,
                    code,
                    "Manual ISO/shutter reset to Auto because of " + code));
            out.setManualExposure(false, 0, 0L);
        }
        else if( !manualExposureAllowed ) {
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_MANUAL_EXPOSURE,
                    (!activeLens.isoSupported || !activeLens.exposureTimeSupported)
                            ? "manual_exposure_unsupported_on_lens"
                            : "manual_exposure_unavailable_in_mode",
                    "Manual ISO and shutter speed unavailable for current lens/mode"));
        }
        else if( req.manualExposureRequested ) {
            int clampedIso = clampInt(req.manualIso, activeLens.minIso, activeLens.maxIso);
            if( clampedIso != req.manualIso ) {
                reasons.add(new DisabledControlReason(
                        CapabilityPolicyModels.CTRL_ISO,
                        "iso_clamped_to_sensor_range",
                        "Requested ISO adjusted to sensor range [" + activeLens.minIso + ", " + activeLens.maxIso + "]"));
            }
            long clampedExp = SamsungSafeguards.clampCaptureExposureNs(
                    effectiveMode, req.exposureTimeNs, activeLens.minExposureTimeNs, activeLens.maxExposureTimeNs);
            if( clampedExp != req.exposureTimeNs ) {
                reasons.add(new DisabledControlReason(
                        CapabilityPolicyModels.CTRL_SHUTTER_SPEED,
                        "exposure_clamped_to_mode_safeguard",
                        "Exposure time clamped to [" + activeLens.minExposureTimeNs + ", " + captureCapNs + "] ns"));
            }
            out.setManualExposure(true, clampedIso, clampedExp);
        }

        // Manual focus + Kelvin WB + EV Comp
        if( req.manualFocusRequested && (!activeLens.manualFocusSupported || effectiveMode.isExtension) ) {
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_MANUAL_FOCUS,
                    activeLens.manualFocusSupported ? "manual_focus_blocked_in_extension" : "fixed_focus_lens",
                    "Lens is fixed-focus or mode restricts manual focus distance"));
            out.setManualFocus(false, 0.0f);
        }
        else if( !activeLens.manualFocusSupported ) {
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_MANUAL_FOCUS,
                    "fixed_focus_lens",
                    "Manual focus unavailable on fixed-focus lens"));
        }
        else if( req.manualFocusRequested && activeLens.minimumFocusDistanceDiopters > 0.0f ) {
            float clampedDist = Math.max(0.0f, Math.min(req.focusDistanceDiopters, activeLens.minimumFocusDistanceDiopters));
            out.setManualFocus(true, clampedDist);
        }

        if( req.manualKelvinRequested && (!activeLens.manualKelvinSupported || effectiveMode.isExtension) ) {
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_MANUAL_KELVIN,
                    activeLens.manualKelvinSupported ? "manual_kelvin_blocked_in_extension" : "manual_kelvin_unsupported",
                    "Manual white-balance Kelvin unavailable on this lens/mode"));
            out.setManualKelvin(false, 5000);
        }
        else if( req.manualKelvinRequested ) {
            out.setManualKelvin(true, clampInt(req.kelvin, activeLens.minKelvin, activeLens.maxKelvin));
        }

        if( !activeLens.exposureComp.supported ) {
            if( req.evIndex != 0 ) {
                out.setEvIndex(0);
            }
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_EV_COMP,
                    "ev_compensation_unsupported",
                    "Exposure compensation unsupported"));
        }
        else {
            out.setEvIndex(clampInt(req.evIndex, activeLens.exposureComp.minIndex, activeLens.exposureComp.maxIndex));
        }

        if( req.aeLock && !activeLens.aeLockSupported ) {
            out.setAeLock(false);
            reasons.add(new DisabledControlReason(CapabilityPolicyModels.CTRL_AE_LOCK, "ae_lock_unsupported", "AE lock unsupported"));
        }
        if( req.awbLock && !activeLens.awbLockSupported ) {
            out.setAwbLock(false);
            reasons.add(new DisabledControlReason(CapabilityPolicyModels.CTRL_AWB_LOCK, "awb_lock_unsupported", "AWB lock unsupported"));
        }

        // 3. RAW validation matching MyApplicationInterface.isRawAllowed + lens support
        boolean rawAllowed = isRawAllowedForMode(activeLens, effectiveMode, req, largeHeapMb);
        if( req.rawMode != RawOutputMode.NONE && !rawAllowed ) {
            String rawCode = !activeLens.rawSupported
                    ? "raw_unsupported_on_lens"
                    : "raw_incompatible_with_mode";
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_RAW,
                    rawCode,
                    "RAW request cleared because " + rawCode));
            out.setRawMode(RawOutputMode.NONE);
        }
        else if( !rawAllowed ) {
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_RAW,
                    !activeLens.rawSupported ? "raw_unsupported_on_lens" : "raw_unavailable_in_mode",
                    "RAW capture unavailable for current lens/mode"));
        }

        RawOutputMode effectiveRaw = rawAllowed ? req.rawMode : RawOutputMode.NONE;

        // 4. JPEG_R (Ultra HDR) validation matching MyApplicationInterface.getJpegRPref + lens support
        boolean jpegRAllowed = isJpegRAllowed(activeLens, effectiveMode, effectiveRaw, deviceSnapshot.sdkInt);
        if( req.jpegRRequested && !jpegRAllowed ) {
            String jrCode = !activeLens.jpegRSupported || deviceSnapshot.sdkInt < 34
                    ? "jpeg_r_unsupported"
                    : (effectiveRaw == RawOutputMode.RAW_ONLY ? "jpeg_r_incompatible_with_raw_only" : "jpeg_r_incompatible_with_mode");
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_JPEG_R,
                    jrCode,
                    "JPEG_R Ultra HDR cleared because " + jrCode));
            out.setJpegRRequested(false);
        }
        else if( !jpegRAllowed ) {
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_JPEG_R,
                    (!activeLens.jpegRSupported || deviceSnapshot.sdkInt < 34) ? "jpeg_r_unsupported" : "jpeg_r_unavailable_in_mode",
                    "JPEG_R Ultra HDR unavailable for current lens/mode"));
        }

        // 5. Fast burst & Samsung restriction validation
        boolean fastBurstAllowed = isCamera2
                && largeHeapMb >= SamsungSafeguards.MIN_HEAP_FAST_BURST_MB
                && activeLens.burstSupported
                && !effectiveMode.isExtension
                && !effectiveMode.isVideo
                && !SamsungSafeguards.isFastBurstRestricted(deviceSnapshot.isSamsung, effectiveMode);
        if( req.fastBurstRequested && !fastBurstAllowed ) {
            String fbCode = SamsungSafeguards.isFastBurstRestricted(deviceSnapshot.isSamsung, effectiveMode)
                    ? "samsung_fast_burst_restricted_for_bracketing"
                    : "fast_burst_unavailable";
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_FAST_BURST,
                    fbCode,
                    "Fast burst disabled (" + fbCode + ")"));
            out.setFastBurstRequested(false);
        }

        // 6. Still resolution filtering (burst support, max-res/50MP guard, 18MP HDR/NR cap, extension match, panorama width cap)
        SizeInfo selectedStillSize = resolveStillSize(activeLens, effectiveMode, req.stillWidth, req.stillHeight);
        if( req.stillWidth > 0 && req.stillHeight > 0 && selectedStillSize != null
                && (selectedStillSize.width != req.stillWidth || selectedStillSize.height != req.stillHeight) ) {
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_RESOLUTION,
                    "resolution_adjusted_for_mode_or_burst",
                    "Requested size " + req.stillWidth + "x" + req.stillHeight
                            + " incompatible with " + effectiveMode.name() + "; using " + selectedStillSize.dimensionsLabel()));
        }
        if( selectedStillSize != null ) {
            out.setStillSize(selectedStillSize.width, selectedStillSize.height);
        }
        else {
            out.setStillSize(0, 0);
        }

        // 7. Zoom control on logical vs physical streams, panorama, and extensions
        boolean zoomAllowed = isZoomAllowed(activeLens, effectiveMode);
        if( !zoomAllowed ) {
            String zCode = activeLens.isPhysicalSubCamera
                    ? "zoom_disabled_on_physical_stream"
                    : (effectiveMode == RequestedMode.PANORAMA ? "zoom_disabled_in_panorama" : "zoom_unsupported_for_extension");
            reasons.add(new DisabledControlReason(CapabilityPolicyModels.CTRL_ZOOM, zCode, "Zoom reset to 1.0x (" + zCode + ")"));
            out.setZoomRatio(1.0f);
        }
        else {
            float clampedZoom = Math.max(activeLens.minZoomRatio, Math.min(req.zoomRatio, activeLens.maxZoomRatio));
            if( Math.abs(clampedZoom - req.zoomRatio) > 0.001f ) {
                reasons.add(new DisabledControlReason(
                        CapabilityPolicyModels.CTRL_ZOOM,
                        "zoom_clamped_to_lens_range",
                        "Zoom clamped to [" + activeLens.minZoomRatio + ", " + activeLens.maxZoomRatio + "]"));
            }
            out.setZoomRatio(clampedZoom);
        }

        // 8. High-speed video validation
        HighSpeedVideoMode defaultFixedHs = findFirstFixedHighSpeedMode(activeLens);
        boolean highSpeedVideoAllowed = isCamera2
                && !activeLens.isPhysicalSubCamera
                && defaultFixedHs != null;
        if( effectiveMode == RequestedMode.VIDEO_HIGH_SPEED ) {
            HighSpeedVideoMode match = findMatchingHighSpeedMode(activeLens, req.videoWidth, req.videoHeight, req.videoFps);
            if( match == null ) {
                reasons.add(new DisabledControlReason(
                        CapabilityPolicyModels.CTRL_HIGH_SPEED_VIDEO,
                        "high_speed_profile_adjusted",
                        "Requested high-speed profile unsupported; adjusted to " + defaultFixedHs.label()));
                out.setVideoProfile(defaultFixedHs.width, defaultFixedHs.height, defaultFixedHs.maxFps);
            }
            else {
                out.setVideoProfile(match.width, match.height, match.maxFps);
            }
        }
        else if( req.videoFps > 60 ) {
            // Mode switch away from high-speed video must clear incompatible high FPS request.
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_HIGH_SPEED_VIDEO,
                    "high_speed_fps_cleared_on_mode_switch",
                    "High-speed FPS (" + req.videoFps + ") cleared outside high-speed video mode"));
            out.setVideoProfile(req.videoWidth, req.videoHeight, 30);
        }

        // 9. Stabilization separation (EIS vs OIS) and auto-stabilise
        boolean videoStabActive = effectiveMode.isVideo
                && activeLens.videoStabilizationSupported
                && req.videoStabilizationRequested;
        if( req.videoStabilizationRequested && (!effectiveMode.isVideo || !activeLens.videoStabilizationSupported) ) {
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_VIDEO_STABILIZATION,
                    effectiveMode.isVideo ? "video_stabilization_unsupported" : "video_stabilization_video_only",
                    "Video EIS cleared"));
            out.setVideoStabilizationRequested(false);
        }
        boolean oisActive = activeLens.opticalStabilizationSupported
                && req.opticalStabilizationRequested
                && !videoStabActive;
        if( videoStabActive && req.opticalStabilizationRequested && activeLens.opticalStabilizationSupported ) {
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_OPTICAL_STABILIZATION,
                    "ois_superseded_by_video_stabilization",
                    "OIS disabled while electronic video stabilization is active"));
        }
        else if( !activeLens.opticalStabilizationSupported ) {
            if( req.opticalStabilizationRequested ) {
                out.setOpticalStabilizationRequested(false);
            }
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_OPTICAL_STABILIZATION,
                    "ois_unsupported_on_lens",
                    "Optical stabilization unsupported on active lens"));
        }

        boolean autoStabiliseActive = !effectiveMode.isVideo
                && largeHeapMb >= SamsungSafeguards.MIN_HEAP_AUTO_STABILISE_MB
                && effectiveRaw != RawOutputMode.RAW_ONLY
                && effectiveMode != RequestedMode.PANORAMA
                && req.autoStabiliseRequested;
        if( req.autoStabiliseRequested && !autoStabiliseActive ) {
            reasons.add(new DisabledControlReason(
                    CapabilityPolicyModels.CTRL_AUTO_STABILISE,
                    "auto_stabilise_incompatible",
                    "Digital auto-level disabled for RAW-only, Panorama, or Video"));
            out.setAutoStabiliseRequested(false);
        }

        return new ResolvedCapturePlan(
                activeLens,
                reqMode,
                effectiveMode,
                out.build(),
                selectedStillSize,
                previewCapNs,
                captureCapNs,
                manualExposureAllowed,
                rawAllowed,
                jpegRAllowed,
                fastBurstAllowed,
                zoomAllowed,
                highSpeedVideoAllowed,
                oisActive,
                videoStabActive,
                autoStabiliseActive,
                fallbackTriggered,
                fallbackReason,
                reasons
        );
    }

    /** Resolves an explicit mode transition from prevMode to nextMode, resetting any
     *  request from the previous mode that is invalid in the destination mode.
     */
    public static ResolvedCapturePlan resolveModeSwitch(
            CameraCapabilitySnapshot activeLens,
            RequestedMode fromMode,
            RequestedMode toMode,
            RequestedCaptureSettings currentSettings,
            DeviceCapabilitySnapshot deviceSnapshot
    ) {
        RequestedCaptureSettings candidate = currentSettings != null
                ? currentSettings
                : RequestedCaptureSettings.safeAutoDefaults();
        if( fromMode != null && fromMode.isVideo && (toMode == null || !toMode.isVideo) ) {
            candidate = candidate.toBuilder()
                    .setVideoProfile(candidate.videoWidth, candidate.videoHeight, 30)
                    .setVideoStabilizationRequested(false)
                    .build();
        }
        return resolve(activeLens, toMode, candidate, deviceSnapshot);
    }

    /** Returns a guaranteed safe-Auto plan resetting manual exposure, manual focus, manual Kelvin,
     *  locks, EV offset, RAW/JPEG_R, and picking conservative verified defaults for the lens.
     */
    public static ResolvedCapturePlan returnToSafeAuto(
            CameraCapabilitySnapshot activeLens,
            RequestedMode targetMode,
            DeviceCapabilitySnapshot deviceSnapshot
    ) {
        RequestedMode safeMode = (targetMode != null && targetMode.isVideo)
                ? RequestedMode.VIDEO_STANDARD
                : RequestedMode.NATURAL;
        RequestedCaptureSettings.Builder safe = RequestedCaptureSettings.safeAutoDefaults().toBuilder()
                .setManualExposure(false, 0, 0L)
                .setEvIndex(0)
                .setAeLock(false)
                .setManualFocus(false, 0.0f)
                .setManualKelvin(false, 5000)
                .setAwbLock(false)
                .setRawMode(RawOutputMode.NONE)
                .setJpegRRequested(false)
                .setZoomRatio(1.0f)
                .setFastBurstRequested(deviceSnapshot == null || !deviceSnapshot.isSamsung)
                .setOpticalStabilizationRequested(activeLens != null && activeLens.opticalStabilizationSupported)
                .setVideoStabilizationRequested(false)
                .setAutoStabiliseRequested(false);
        return resolve(activeLens, safeMode, safe.build(), deviceSnapshot);
    }

    private static DisabledControlReason validateMode(
            CameraCapabilitySnapshot lens,
            RequestedMode mode,
            RequestedCaptureSettings req,
            DeviceCapabilitySnapshot device,
            boolean isCamera2,
            int largeHeapMb
    ) {
        if( mode.isExtension ) {
            if( mode == RequestedMode.EXTENSION_HDR || mode.extensionId == SamsungSafeguards.EXTENSION_HDR_ID ) {
                return new DisabledControlReason(
                        CapabilityPolicyModels.CTRL_VENDOR_EXTENSION,
                        "blocked_vendor_hdr_extension",
                        "Vendor HDR extension is blocked by safeguard policy (use Open Camera HDR)");
            }
            if( lens.isPhysicalSubCamera ) {
                return new DisabledControlReason(
                        CapabilityPolicyModels.CTRL_VENDOR_EXTENSION,
                        "extension_disallowed_on_physical_stream",
                        "Camera2 vendor extensions require a standalone logical camera");
            }
            if( device.vendorExtensionsBlocked ) {
                return new DisabledControlReason(
                        CapabilityPolicyModels.CTRL_VENDOR_EXTENSION,
                        "blocked_device_extension_list",
                        "Vendor extensions excluded on this device model");
            }
            ExtensionInfo ext = lens.findExtension(mode.extensionId);
            if( ext == null || !ext.advertised || !ext.appAllowed ) {
                String code = (ext != null && ext.exclusionReason != null)
                        ? ext.exclusionReason
                        : "extension_unsupported_on_lens";
                return new DisabledControlReason(
                        CapabilityPolicyModels.CTRL_VENDOR_EXTENSION,
                        code,
                        "Requested extension " + mode.name() + " unavailable (" + code + ")");
            }
            return null;
        }

        switch( mode ) {
            case HDR_BRACKET:
                if( req.imageCaptureIntent ) {
                    return new DisabledControlReason(CapabilityPolicyModels.CTRL_MODE, "hdr_disabled_for_capture_intent", "HDR disabled in capture intent");
                }
                if( largeHeapMb < SamsungSafeguards.MIN_HEAP_HDR_MB || !lens.expoBracketingSupported ) {
                    return new DisabledControlReason(CapabilityPolicyModels.CTRL_MODE, "hdr_bracketing_unsupported", "HDR requires large heap >= 128 MB and exposure bracketing");
                }
                return null;
            case EXPO_BRACKETING:
                if( req.imageCaptureIntent || !lens.expoBracketingSupported ) {
                    return new DisabledControlReason(CapabilityPolicyModels.CTRL_MODE, "expo_bracketing_unsupported", "Exposure bracketing unavailable");
                }
                return null;
            case FOCUS_BRACKETING:
                if( req.imageCaptureIntent || !lens.focusBracketingSupported ) {
                    return new DisabledControlReason(CapabilityPolicyModels.CTRL_MODE, "focus_bracketing_unsupported", "Focus bracketing requires adjustable focus");
                }
                return null;
            case FAST_BURST:
                if( req.imageCaptureIntent || !isCamera2 || largeHeapMb < SamsungSafeguards.MIN_HEAP_FAST_BURST_MB || !lens.burstSupported ) {
                    return new DisabledControlReason(CapabilityPolicyModels.CTRL_MODE, "fast_burst_unsupported", "Fast burst requires Camera2, burst support, and 512 MB heap");
                }
                return null;
            case NR_LOW_LIGHT:
            case NIGHT_HANDHELD:
            case MAX_DETAIL:
            case MOTION:
                if( device.sdkInt < 24 || !isCamera2 || largeHeapMb < SamsungSafeguards.MIN_HEAP_NR_MB || !lens.burstSupported || !lens.exposureTimeSupported ) {
                    return new DisabledControlReason(
                            CapabilityPolicyModels.CTRL_MODE,
                            "multiframe_burst_exposure_unsupported",
                            mode.name() + " requires Android 7+, Camera2 LIMITED+, burst support, exposure time control, and >= 512 MB heap");
                }
                return null;
            case PANORAMA:
                if( req.imageCaptureIntent || largeHeapMb < SamsungSafeguards.MIN_HEAP_PANORAMA_MB || !device.hasUsableGyroAndAccel() ) {
                    return new DisabledControlReason(
                            CapabilityPolicyModels.CTRL_MODE,
                            "panorama_requirements_unmet",
                            "Panorama requires gyroscope, accelerometer, and >= 256 MB heap");
                }
                return null;
            case VIDEO_HIGH_SPEED:
                if( !isCamera2 || lens.isPhysicalSubCamera || findFirstFixedHighSpeedMode(lens) == null ) {
                    String code = lens.isPhysicalSubCamera
                            ? "high_speed_disallowed_on_physical_stream"
                            : "high_speed_video_unsupported";
                    return new DisabledControlReason(
                            CapabilityPolicyModels.CTRL_HIGH_SPEED_VIDEO,
                            code,
                            "Constrained high-speed video unavailable (" + code + ")");
                }
                return null;
            default:
                return null;
        }
    }

    private static boolean isRawAllowedForMode(
            CameraCapabilitySnapshot lens,
            RequestedMode mode,
            RequestedCaptureSettings req,
            int largeHeapMb
    ) {
        if( !lens.rawSupported || req.imageCaptureIntent || mode.isVideo || mode.isExtension ) {
            return false;
        }
        switch( mode ) {
            case NATURAL:
            case CLASSIC:
            case DRO:
            case NIGHT_TRIPOD:
                return true;
            case EXPO_BRACKETING:
                return req.allowBurstRawPreference && largeHeapMb >= SamsungSafeguards.MIN_HEAP_BURST_RAW_MB;
            case HDR_BRACKET:
                return req.hdrSaveBaseExpo && req.allowBurstRawPreference && largeHeapMb >= SamsungSafeguards.MIN_HEAP_BURST_RAW_MB;
            case FOCUS_BRACKETING:
                return req.allowBurstRawPreference && largeHeapMb >= SamsungSafeguards.MIN_HEAP_BURST_RAW_MB;
            default:
                return false;
        }
    }

    private static boolean isJpegRAllowed(
            CameraCapabilitySnapshot lens,
            RequestedMode mode,
            RawOutputMode rawMode,
            int sdkInt
    ) {
        if( sdkInt < 34 || !lens.jpegRSupported ) {
            return false;
        }
        if( mode.isVideo || mode.isExtension || rawMode == RawOutputMode.RAW_ONLY ) {
            return false;
        }
        return mode != RequestedMode.NR_LOW_LIGHT
                && mode != RequestedMode.NIGHT_HANDHELD
                && mode != RequestedMode.MAX_DETAIL
                && mode != RequestedMode.MOTION
                && mode != RequestedMode.HDR_BRACKET
                && mode != RequestedMode.PANORAMA;
    }

    private static boolean isZoomAllowed(CameraCapabilitySnapshot lens, RequestedMode mode) {
        if( lens.isPhysicalSubCamera || !lens.zoomSupported || mode == RequestedMode.PANORAMA ) {
            return false;
        }
        if( mode.isExtension ) {
            ExtensionInfo ext = lens.findExtension(mode.extensionId);
            return ext != null && ext.zoomSupported;
        }
        return true;
    }

    private static SizeInfo resolveStillSize(
            CameraCapabilitySnapshot lens,
            RequestedMode mode,
            int reqWidth,
            int reqHeight
    ) {
        if( mode.isVideo ) {
            return null;
        }
        List<SizeInfo> pool = lens.stillSizes;
        if( mode.isExtension ) {
            ExtensionInfo ext = lens.findExtension(mode.extensionId);
            if( ext != null && !ext.stillSizes.isEmpty() ) {
                pool = ext.stillSizes;
            }
        }
        if( pool.isEmpty() ) {
            return null;
        }

        boolean requiresBurst = isBurstCaptureMode(mode);
        boolean cap18Mp = (mode == RequestedMode.HDR_BRACKET
                || mode == RequestedMode.NR_LOW_LIGHT
                || mode == RequestedMode.NIGHT_HANDHELD
                || mode == RequestedMode.MOTION);
        boolean capPanorama = (mode == RequestedMode.PANORAMA);

        SizeInfo firstValid = null;
        SizeInfo firstStandardValid = null;
        for(SizeInfo s : pool) {
            if( !isSizeEligible(s, requiresBurst, cap18Mp, capPanorama) ) {
                continue;
            }
            if( firstValid == null ) {
                firstValid = s;
            }
            if( !s.isHighResolution && firstStandardValid == null ) {
                firstStandardValid = s;
            }
            if( reqWidth > 0 && reqHeight > 0 && s.width == reqWidth && s.height == reqHeight ) {
                return s;
            }
        }
        if( reqWidth <= 0 && reqHeight <= 0 && firstStandardValid != null ) {
            return firstStandardValid;
        }
        return firstValid != null ? firstValid : pool.get(pool.size() - 1);
    }

    private static boolean isBurstCaptureMode(RequestedMode mode) {
        return mode == RequestedMode.FAST_BURST
                || mode == RequestedMode.NR_LOW_LIGHT
                || mode == RequestedMode.NIGHT_HANDHELD
                || mode == RequestedMode.MAX_DETAIL
                || mode == RequestedMode.MOTION
                || mode == RequestedMode.HDR_BRACKET
                || mode == RequestedMode.EXPO_BRACKETING;
    }

    private static boolean isSizeEligible(SizeInfo s, boolean requiresBurst, boolean cap18Mp, boolean capPanorama) {
        if( requiresBurst && (!s.supportsBurst || s.isHighResolution) ) {
            return false;
        }
        if( cap18Mp && s.pixelCount() > SamsungSafeguards.HDR_NR_MAX_MEGAPIXELS ) {
            return false;
        }
        if( capPanorama && s.width > SamsungSafeguards.PANORAMA_MAX_WIDTH ) {
            return false;
        }
        return true;
    }

    private static HighSpeedVideoMode findFirstFixedHighSpeedMode(CameraCapabilitySnapshot lens) {
        if( lens == null ) {
            return null;
        }
        for(HighSpeedVideoMode m : lens.highSpeedVideoModes) {
            if( m.minFps == m.maxFps && m.minFps > 60 ) {
                return m;
            }
        }
        return null;
    }

    private static HighSpeedVideoMode findMatchingHighSpeedMode(
            CameraCapabilitySnapshot lens,
            int w,
            int h,
            int fps
    ) {
        for(HighSpeedVideoMode m : lens.highSpeedVideoModes) {
            if( m.minFps != m.maxFps || m.minFps <= 60 ) {
                continue;
            }
            boolean sizeOk = (w <= 0 || h <= 0) || (m.width == w && m.height == h);
            boolean fpsOk = fps <= 0 || (fps >= m.minFps && fps <= m.maxFps);
            if( sizeOk && fpsOk ) {
                return m;
            }
        }
        return null;
    }

    private static ResolvedCapturePlan buildFallbackPlan(
            CameraCapabilitySnapshot lens,
            RequestedMode requestedMode,
            RequestedMode safeMode,
            String reasonCode,
            List<DisabledControlReason> reasons
    ) {
        return new ResolvedCapturePlan(
                lens,
                requestedMode,
                safeMode,
                RequestedCaptureSettings.safeAutoDefaults(),
                null,
                0L,
                0L,
                false,
                false,
                false,
                false,
                false,
                false,
                false,
                false,
                false,
                true,
                reasonCode,
                reasons
        );
    }

    private static int clampInt(int value, int minVal, int maxVal) {
        if( maxVal > minVal ) {
            return Math.max(minVal, Math.min(value, maxVal));
        }
        return value;
    }
}
