package net.sourceforge.opencamera.capabilities;

import net.sourceforge.opencamera.capabilities.CapabilityModels.AudioInputInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.EncoderProfileInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.ExtensionInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.HighSpeedVideoMode;
import net.sourceforge.opencamera.capabilities.CapabilityModels.MotionSensorInfo;
import net.sourceforge.opencamera.capabilities.CapabilityModels.SizeInfo;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RequestedMode;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.ResolvedCapturePlan;
import net.sourceforge.opencamera.capabilities.VerificationRegistry.CombinationRecord;
import net.sourceforge.opencamera.capabilities.VerificationRegistry.VerificationState;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Pure-Java report builder generating both a read-only summary view and deterministic JSON
 *  distinguishing advertised support from tested PASS/FAIL/PENDING/BLOCKED states while
 *  enforcing privacy exclusions (no device serials, personal paths, GPS, or media names).
 */
public final class CapabilityReportGenerator {
    private static final Pattern SENSITIVE_PATH_PATTERN = Pattern.compile(
            "(?i)(/storage/emulated|/sdcard/|DCIM/|C:\\\\Users\\\\|/Users/|IMG_\\d{8}|VID_\\d{8}|ro\\.serialno|GPSLatitude|GPSLongitude)"
    );

    private CapabilityReportGenerator() {
    }

    public static final class GeneratedReport {
        public final String summaryText;
        public final String jsonText;
        public final String conservativeDefaultSummary;
        public final int passedCount;
        public final int failedCount;
        public final int pendingCount;
        public final int blockedCount;
        public final int invalidatedCount;

        public GeneratedReport(
                String summaryText,
                String jsonText,
                String conservativeDefaultSummary,
                int passedCount,
                int failedCount,
                int pendingCount,
                int blockedCount,
                int invalidatedCount
        ) {
            this.summaryText = summaryText;
            this.jsonText = jsonText;
            this.conservativeDefaultSummary = conservativeDefaultSummary;
            this.passedCount = passedCount;
            this.failedCount = failedCount;
            this.pendingCount = pendingCount;
            this.blockedCount = blockedCount;
            this.invalidatedCount = invalidatedCount;
        }
    }

    public static GeneratedReport generate(
            DeviceCapabilitySnapshot snapshot,
            List<CombinationRecord> matrix,
            String generatedUtcIso
    ) {
        if( snapshot == null ) {
            String emptyJson = "{\"error\":\"null_snapshot\"}\n";
            return new GeneratedReport("No capability snapshot available.", emptyJson, "unavailable", 0, 0, 0, 0, 0);
        }

        CameraCapabilitySnapshot primaryBack = selectPrimaryBackCamera(snapshot);
        ResolvedCapturePlan conservativePlan = primaryBack != null
                ? CapabilityResolver.returnToSafeAuto(primaryBack, RequestedMode.NATURAL, snapshot)
                : CapabilityResolver.returnToSafeAuto(null, RequestedMode.NATURAL, snapshot);
        String defaultSummary = formatConservativeDefault(primaryBack, conservativePlan, snapshot);

        int passed = 0;
        int failed = 0;
        int pending = 0;
        int blocked = 0;
        int invalidated = 0;
        if( matrix != null ) {
            for(CombinationRecord r : matrix) {
                if( r.state == VerificationState.PASSED ) passed++;
                else if( r.state == VerificationState.FAILED ) failed++;
                else if( r.state == VerificationState.PENDING ) pending++;
                else if( r.state == VerificationState.BLOCKED_BY_POLICY ) blocked++;
                else if( r.state == VerificationState.INVALIDATED ) invalidated++;
            }
        }

        String text = sanitizeReportText(buildHumanText(
                snapshot, matrix, generatedUtcIso, defaultSummary, passed, failed, pending, blocked, invalidated));
        String json = sanitizeReportText(buildJson(
                snapshot, matrix, generatedUtcIso, primaryBack, conservativePlan, passed, failed, pending, blocked, invalidated));

        return new GeneratedReport(text, json, defaultSummary, passed, failed, pending, blocked, invalidated);
    }

    public static boolean containsSensitiveLeak(String text) {
        return text != null && SENSITIVE_PATH_PATTERN.matcher(text).find();
    }

    public static String sanitizeReportText(String raw) {
        if( raw == null ) {
            return "";
        }
        return raw.replaceAll("(?i)/storage/emulated/[^\\s\"\\\\]+", "[redacted-path]")
                .replaceAll("(?i)/sdcard/[^\\s\"]+", "[redacted-path]")
                .replaceAll("(?i)/Users/[^\\s\"]+", "[redacted-path]")
                .replaceAll("(?i)[A-Z]:\\\\Users\\\\[^\\s\"]+", "[redacted-path]")
                .replaceAll("(?i)DCIM/[^\\s\"]+", "[redacted-path]")
                .replaceAll("(?i)(?:IMG|VID)_\\d{8}[^\\s\"\\\\]*", "[redacted-media]");
    }

    private static CameraCapabilitySnapshot selectPrimaryBackCamera(DeviceCapabilitySnapshot snapshot) {
        CameraCapabilitySnapshot fallbackUsable = null;
        for(CameraCapabilitySnapshot c : snapshot.cameras) {
            if( !c.isUsable() || c.isPhysicalSubCamera ) {
                continue;
            }
            if( CapabilityModels.FACING_BACK.equals(c.facing) ) {
                return c;
            }
            if( fallbackUsable == null ) {
                fallbackUsable = c;
            }
        }
        return fallbackUsable;
    }

    private static String formatConservativeDefault(
            CameraCapabilitySnapshot primaryBack,
            ResolvedCapturePlan plan,
            DeviceCapabilitySnapshot snapshot
    ) {
        if( primaryBack == null || plan.fallbackTriggered ) {
            return "Unavailable (" + (plan.fallbackReason != null ? plan.fallbackReason : "no_usable_camera") + ")";
        }
        String sizeStr = plan.selectedStillSize != null ? plan.selectedStillSize.dimensionsLabel() : "auto";
        String oisStr = plan.opticalStabilizationActive ? "OIS on" : "OIS off/unsupported";
        String burstPolicy = snapshot.isSamsung ? "Samsung HDR/bracket slow-burst safeguard active" : "standard burst";
        return String.format(Locale.ROOT,
                "backend=%s camIndex=%d (id=%s, %s, %s), mode=%s, size=%s (JPEG, RAW=off, JPEG_R=off, zoom=1.0x), %s, %s",
                snapshot.selectedBackend,
                primaryBack.appCameraIndex,
                primaryBack.frameworkId,
                primaryBack.facing,
                primaryBack.hardwareLevel,
                plan.effectiveMode.name(),
                sizeStr,
                oisStr,
                burstPolicy);
    }

    private static String buildHumanText(
            DeviceCapabilitySnapshot snap,
            List<CombinationRecord> matrix,
            String timestampUtc,
            String defaultSummary,
            int passed,
            int failed,
            int pending,
            int blocked,
            int invalidated
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("OPEN CAMERA PRO — DEVICE CAPABILITY REPORT\n");
        sb.append("Privacy scope: excludes serials, personal paths, GPS, and media\n");
        sb.append("Generated (UTC): ").append(CapabilityModels.nonNullOrEmpty(timestampUtc)).append('\n');
        sb.append("Device: ").append(snap.manufacturer).append(' ').append(snap.model)
                .append(" | Android ").append(snap.androidRelease).append(" (SDK ").append(snap.sdkInt).append(")\n");
        sb.append("Firmware: ").append(snap.firmwareBuild).append('\n');
        sb.append("App build: ").append(snap.appVersionName).append(" (").append(snap.appVersionCode).append(")")
                .append(" | Backend: ").append(snap.selectedBackend)
                .append(" | Large heap: ").append(snap.largeHeapMb).append(" MB\n");
        sb.append("Discovery status: ").append(snap.discoveryStatus);
        if( snap.discoveryError != null && !snap.discoveryError.isEmpty() ) {
            sb.append(" (").append(snap.discoveryError).append(')');
        }
        sb.append(" | CAMERA granted: ").append(snap.cameraPermissionGranted).append('\n');

        sb.append("\n--- CONSERVATIVE DEFAULT PROFILE ---\n");
        sb.append(defaultSummary).append('\n');

        sb.append("\n--- VERIFICATION SUMMARY ---\n");
        sb.append(String.format(Locale.ROOT,
                "PASSED=%d  FAILED=%d  PENDING=%d  BLOCKED_BY_POLICY=%d  INVALIDATED=%d\n",
                passed, failed, pending, blocked, invalidated));

        sb.append("\n--- CAMERAS & LENSES (").append(snap.cameras.size()).append(") ---\n");
        for(CameraCapabilitySnapshot c : snap.cameras) {
            sb.append(c.isPhysicalSubCamera ? "  [Physical] " : "[Logical] ");
            sb.append("idx=").append(c.appCameraIndex)
                    .append(" fwId=").append(c.frameworkId);
            if( c.isPhysicalSubCamera ) {
                sb.append(" (of logical ").append(c.logicalCameraId).append(')');
            }
            sb.append(" | ").append(c.facing)
                    .append(" | ").append(c.hardwareLevel)
                    .append(" | state=").append(c.discoveryState);
            if( c.discoveryError != null ) {
                sb.append(" (").append(c.discoveryError).append(')');
            }
            sb.append('\n');
            if( !c.focalLengthsMm.isEmpty() || c.sensorPhysicalWidthMm > 0f ) {
                sb.append(String.format(Locale.ROOT,
                        "    Optics: focal=%s mm, sensor=%.2fx%.2f mm, FOV=%.1fx%.1f deg, minFocus=%.2f D\n",
                        c.focalLengthsMm, c.sensorPhysicalWidthMm, c.sensorPhysicalHeightMm,
                        c.viewAngleX, c.viewAngleY, c.minimumFocusDistanceDiopters));
            }
            sb.append(String.format(Locale.ROOT,
                    "    Zoom: %s (%.2fx..%.2fx) | OIS=%s | VideoStab=%s | Flash=%s\n",
                    c.zoomSupported, c.minZoomRatio, c.maxZoomRatio,
                    c.opticalStabilizationSupported, c.videoStabilizationSupported, c.flashSupported));
            sb.append(String.format(Locale.ROOT,
                    "    Manual: ISO=%s [%d..%d] | Exp=%s [%d..%d ns] | Kelvin=%s | EV=%s [%d..%d] | AE/AWB lock=%s/%s\n",
                    c.isoSupported, c.minIso, c.maxIso,
                    c.exposureTimeSupported, c.minExposureTimeNs, c.maxExposureTimeNs,
                    c.manualKelvinSupported,
                    c.exposureComp.supported, c.exposureComp.minIndex, c.exposureComp.maxIndex,
                    c.aeLockSupported, c.awbLockSupported));
            sb.append(String.format(Locale.ROOT,
                    "    Formats: %s | RAW=%s | JPEG_R=%s | Burst=%s | ExpoBracket=%s (max %d)\n",
                    c.outputFormats, c.rawSupported, c.jpegRSupported,
                    c.burstSupported, c.expoBracketingSupported, c.maxExpoBracketingNImages));
            if( c.maxStillSize() != null ) {
                sb.append("    Max still: ").append(c.maxStillSize().dimensionsLabel())
                        .append(" (burst=").append(c.maxStillSize().supportsBurst)
                        .append(", hiRes=").append(c.maxStillSize().isHighResolution)
                        .append(", totalSizes=").append(c.stillSizes.size()).append(")\n");
            }
            if( !c.physicalCameraIds.isEmpty() ) {
                sb.append("    Physical sub-cameras: ").append(c.physicalCameraIds).append('\n');
            }
            if( !c.highSpeedVideoModes.isEmpty() ) {
                sb.append("    High-speed video modes: ");
                for(int i = 0; i < c.highSpeedVideoModes.size(); i++) {
                    if( i > 0 ) sb.append(", ");
                    sb.append(c.highSpeedVideoModes.get(i).label());
                }
                sb.append('\n');
            }
            if( !c.extensions.isEmpty() ) {
                sb.append("    Extensions: ");
                for(int i = 0; i < c.extensions.size(); i++) {
                    ExtensionInfo ext = c.extensions.get(i);
                    if( i > 0 ) sb.append(", ");
                    sb.append(ext.extensionName).append('[')
                            .append(ext.appAllowed ? "allowed" : ("blocked:" + ext.exclusionReason))
                            .append(", zoom=").append(ext.zoomSupported).append(']');
                }
                sb.append('\n');
            }
        }

        if( matrix != null && !matrix.isEmpty() ) {
            sb.append("\n--- CAPTURE VERIFICATION MATRIX ---\n");
            for(CombinationRecord r : matrix) {
                sb.append(String.format(Locale.ROOT,
                        "  %-14s %-24s adv=%-5s allowed=%-5s [%s]%s\n",
                        r.cameraKey, r.featureKey, r.advertised, r.appAllowed, r.state.name(),
                        (r.reason != null && !r.reason.isEmpty()) ? (" (" + r.reason + ")") : ""));
            }
        }

        sb.append("\n--- ENCODER PROFILES (").append(snap.encoderProfiles.size()).append(") ---\n");
        for(EncoderProfileInfo ep : snap.encoderProfiles) {
            sb.append(String.format(Locale.ROOT,
                    "  cam%d (%s) %s: %dx%d @%dfps bitrate=%d bitDepth=%d hdr=%d api31=%s\n",
                    ep.appCameraIndex, ep.frameworkCameraId, ep.qualityName,
                    ep.width, ep.height, ep.frameRate, ep.videoBitRate,
                    ep.bitDepth, ep.hdrFormat, ep.fromEncoderProfilesApi31));
        }

        sb.append("\n--- MOTION SENSORS (").append(snap.motionSensors.size()).append(") ---\n");
        for(MotionSensorInfo s : snap.motionSensors) {
            sb.append("  ").append(s.typeName).append(": ").append(s.name).append(" (").append(s.vendor).append(")\n");
        }

        sb.append("\n--- AUDIO INPUTS (SANITIZED, NO MIC PERMISSION PROMPT) (").append(snap.audioInputs.size()).append(") ---\n");
        for(AudioInputInfo a : snap.audioInputs) {
            sb.append("  #").append(a.inputIndex).append(' ').append(a.typeName)
                    .append(" (builtIn=").append(a.builtIn)
                    .append(", ch=").append(a.channelCounts)
                    .append(", rates=").append(a.sampleRates).append(")\n");
        }

        if( !snap.warnings.isEmpty() ) {
            sb.append("\n--- WARNINGS ---\n");
            for(String w : snap.warnings) {
                sb.append("  - ").append(w).append('\n');
            }
        }
        return sb.toString();
    }

    private static String buildJson(
            DeviceCapabilitySnapshot snap,
            List<CombinationRecord> matrix,
            String timestampUtc,
            CameraCapabilitySnapshot primaryBack,
            ResolvedCapturePlan conservativePlan,
            int passed,
            int failed,
            int pending,
            int blocked,
            int invalidated
    ) {
        StringBuilder j = new StringBuilder();
        j.append("{\n");
        appendJsonField(j, 2, "schemaVersion", 1, true);
        appendJsonField(j, 2, "privacyScope", "excludes_serials_personal_paths_gps_media", true);
        appendJsonField(j, 2, "generatedUtc", CapabilityModels.nonNullOrEmpty(timestampUtc), true);
        j.append("  \"device\": {\n");
        appendJsonField(j, 4, "manufacturer", snap.manufacturer, true);
        appendJsonField(j, 4, "model", snap.model, true);
        appendJsonField(j, 4, "androidRelease", snap.androidRelease, true);
        appendJsonField(j, 4, "sdkInt", snap.sdkInt, true);
        appendJsonField(j, 4, "firmwareBuild", snap.firmwareBuild, true);
        appendJsonField(j, 4, "buildFingerprint", snap.buildFingerprint, true);
        appendJsonField(j, 4, "appVersionName", snap.appVersionName, true);
        appendJsonField(j, 4, "appVersionCode", snap.appVersionCode, true);
        appendJsonField(j, 4, "selectedBackend", snap.selectedBackend, true);
        appendJsonField(j, 4, "cameraPermissionGranted", snap.cameraPermissionGranted, true);
        appendJsonField(j, 4, "largeHeapMb", snap.largeHeapMb, true);
        appendJsonField(j, 4, "isSamsung", snap.isSamsung, true);
        appendJsonField(j, 4, "vendorExtensionsBlocked", snap.vendorExtensionsBlocked, true);
        appendJsonField(j, 4, "discoveryStatus", snap.discoveryStatus, false);
        j.append("  },\n");

        j.append("  \"conservativeDefaultProfile\": {\n");
        appendJsonField(j, 4, "available", primaryBack != null && !conservativePlan.fallbackTriggered, true);
        appendJsonField(j, 4, "cameraIndex", primaryBack != null ? primaryBack.appCameraIndex : -1, true);
        appendJsonField(j, 4, "frameworkId", primaryBack != null ? primaryBack.frameworkId : "", true);
        appendJsonField(j, 4, "effectiveMode", conservativePlan.effectiveMode.name(), true);
        appendJsonField(j, 4, "stillSize",
                conservativePlan.selectedStillSize != null ? conservativePlan.selectedStillSize.dimensionsLabel() : "", true);
        appendJsonField(j, 4, "rawMode", conservativePlan.resolvedSettings.rawMode.name(), true);
        appendJsonField(j, 4, "jpegR", conservativePlan.resolvedSettings.jpegRRequested, true);
        appendJsonField(j, 4, "manualExposure", conservativePlan.resolvedSettings.manualExposureRequested, true);
        appendJsonField(j, 4, "opticalStabilizationActive", conservativePlan.opticalStabilizationActive, true);
        appendJsonField(j, 4, "samsungFastBurstRestricted", snap.isSamsung, false);
        j.append("  },\n");

        j.append("  \"verificationCounts\": {\n");
        appendJsonField(j, 4, "passed", passed, true);
        appendJsonField(j, 4, "failed", failed, true);
        appendJsonField(j, 4, "pending", pending, true);
        appendJsonField(j, 4, "blockedByPolicy", blocked, true);
        appendJsonField(j, 4, "invalidated", invalidated, false);
        j.append("  },\n");

        j.append("  \"cameras\": [\n");
        for(int i = 0; i < snap.cameras.size(); i++) {
            CameraCapabilitySnapshot c = snap.cameras.get(i);
            j.append("    {\n");
            appendJsonField(j, 6, "appCameraIndex", c.appCameraIndex, true);
            appendJsonField(j, 6, "frameworkId", c.frameworkId, true);
            appendJsonField(j, 6, "logicalCameraId", c.logicalCameraId, true);
            appendJsonField(j, 6, "physicalCameraId", CapabilityModels.nonNullOrEmpty(c.physicalCameraId), true);
            appendJsonField(j, 6, "isPhysicalSubCamera", c.isPhysicalSubCamera, true);
            appendJsonField(j, 6, "facing", c.facing, true);
            appendJsonField(j, 6, "backend", c.backend, true);
            appendJsonField(j, 6, "hardwareLevel", c.hardwareLevel, true);
            appendJsonField(j, 6, "discoveryState", c.discoveryState, true);
            appendJsonField(j, 6, "usable", c.isUsable(), true);
            appendJsonFloatArray(j, 6, "focalLengthsMm", c.focalLengthsMm, true);
            appendJsonNumericField(j, 6, "sensorPhysicalWidthMm", formatFloat(c.sensorPhysicalWidthMm), true);
            appendJsonNumericField(j, 6, "sensorPhysicalHeightMm", formatFloat(c.sensorPhysicalHeightMm), true);
            appendJsonNumericField(j, 6, "viewAngleX", formatFloat(c.viewAngleX), true);
            appendJsonNumericField(j, 6, "viewAngleY", formatFloat(c.viewAngleY), true);
            appendJsonField(j, 6, "zoomSupported", c.zoomSupported, true);
            appendJsonNumericField(j, 6, "minZoomRatio", formatFloat(c.minZoomRatio), true);
            appendJsonNumericField(j, 6, "maxZoomRatio", formatFloat(c.maxZoomRatio), true);
            appendJsonField(j, 6, "rawSupported", c.rawSupported, true);
            appendJsonField(j, 6, "jpegRSupported", c.jpegRSupported, true);
            appendJsonField(j, 6, "burstSupported", c.burstSupported, true);
            appendJsonField(j, 6, "opticalStabilizationSupported", c.opticalStabilizationSupported, true);
            appendJsonField(j, 6, "videoStabilizationSupported", c.videoStabilizationSupported, true);
            appendJsonField(j, 6, "isoSupported", c.isoSupported, true);
            appendJsonField(j, 6, "minIso", c.minIso, true);
            appendJsonField(j, 6, "maxIso", c.maxIso, true);
            appendJsonField(j, 6, "exposureTimeSupported", c.exposureTimeSupported, true);
            appendJsonField(j, 6, "minExposureTimeNs", c.minExposureTimeNs, true);
            appendJsonField(j, 6, "maxExposureTimeNs", c.maxExposureTimeNs, true);
            appendJsonStringArray(j, 6, "physicalCameraIds", c.physicalCameraIds, true);
            appendJsonStringArray(j, 6, "outputFormats", c.outputFormats, true);
            appendJsonSizes(j, 6, "stillSizes", c.stillSizes, true);
            appendJsonExtensions(j, 6, "extensions", c.extensions, false);
            j.append("    }").append(i + 1 < snap.cameras.size() ? "," : "").append('\n');
        }
        j.append("  ],\n");

        j.append("  \"matrix\": [\n");
        int mCount = matrix != null ? matrix.size() : 0;
        for(int i = 0; i < mCount; i++) {
            CombinationRecord r = matrix.get(i);
            j.append("    {");
            j.append("\"cameraKey\":\"").append(escapeJson(r.cameraKey)).append("\",");
            j.append("\"feature\":\"").append(escapeJson(r.featureKey)).append("\",");
            j.append("\"advertised\":").append(r.advertised).append(',');
            j.append("\"appAllowed\":").append(r.appAllowed).append(',');
            j.append("\"state\":\"").append(escapeJson(r.state.name())).append("\",");
            j.append("\"reason\":\"").append(escapeJson(CapabilityModels.nonNullOrEmpty(r.reason))).append("\"");
            j.append("}").append(i + 1 < mCount ? "," : "").append('\n');
        }
        j.append("  ],\n");

        j.append("  \"encoderProfiles\": [\n");
        for(int i = 0; i < snap.encoderProfiles.size(); i++) {
            EncoderProfileInfo ep = snap.encoderProfiles.get(i);
            j.append("    {");
            j.append("\"cameraIndex\":").append(ep.appCameraIndex).append(',');
            j.append("\"frameworkId\":\"").append(escapeJson(ep.frameworkCameraId)).append("\",");
            j.append("\"quality\":\"").append(escapeJson(ep.qualityName)).append("\",");
            j.append("\"width\":").append(ep.width).append(',');
            j.append("\"height\":").append(ep.height).append(',');
            j.append("\"fps\":").append(ep.frameRate).append(',');
            j.append("\"bitDepth\":").append(ep.bitDepth).append(',');
            j.append("\"hdrFormat\":").append(ep.hdrFormat);
            j.append("}").append(i + 1 < snap.encoderProfiles.size() ? "," : "").append('\n');
        }
        j.append("  ],\n");

        j.append("  \"motionSensors\": [\n");
        for(int i = 0; i < snap.motionSensors.size(); i++) {
            MotionSensorInfo s = snap.motionSensors.get(i);
            j.append("    {\"type\":\"").append(escapeJson(s.typeName))
                    .append("\",\"name\":\"").append(escapeJson(s.name)).append("\"}")
                    .append(i + 1 < snap.motionSensors.size() ? "," : "").append('\n');
        }
        j.append("  ],\n");

        j.append("  \"audioInputs\": [\n");
        for(int i = 0; i < snap.audioInputs.size(); i++) {
            AudioInputInfo a = snap.audioInputs.get(i);
            j.append("    {\"index\":").append(a.inputIndex)
                    .append(",\"type\":\"").append(escapeJson(a.typeName))
                    .append("\",\"builtIn\":").append(a.builtIn).append("}")
                    .append(i + 1 < snap.audioInputs.size() ? "," : "").append('\n');
        }
        j.append("  ],\n");

        appendJsonStringArray(j, 2, "warnings", snap.warnings, false);
        j.append("}\n");
        return j.toString();
    }

    private static void appendJsonSizes(StringBuilder j, int indent, String key, List<SizeInfo> list, boolean comma) {
        pad(j, indent).append('"').append(escapeJson(key)).append("\": [");
        for(int i = 0; i < list.size(); i++) {
            SizeInfo s = list.get(i);
            if( i > 0 ) j.append(", ");
            j.append("{\"w\":").append(s.width)
                    .append(",\"h\":").append(s.height)
                    .append(",\"burst\":").append(s.supportsBurst)
                    .append(",\"hiRes\":").append(s.isHighResolution).append('}');
        }
        j.append(']').append(comma ? "," : "").append('\n');
    }

    private static void appendJsonExtensions(StringBuilder j, int indent, String key, List<ExtensionInfo> list, boolean comma) {
        pad(j, indent).append('"').append(escapeJson(key)).append("\": [");
        for(int i = 0; i < list.size(); i++) {
            ExtensionInfo ext = list.get(i);
            if( i > 0 ) j.append(", ");
            j.append("{\"id\":").append(ext.extensionId)
                    .append(",\"name\":\"").append(escapeJson(ext.extensionName))
                    .append("\",\"advertised\":").append(ext.advertised)
                    .append(",\"appAllowed\":").append(ext.appAllowed)
                    .append(",\"reason\":\"").append(escapeJson(CapabilityModels.nonNullOrEmpty(ext.exclusionReason)))
                    .append("\",\"zoom\":").append(ext.zoomSupported).append('}');
        }
        j.append(']').append(comma ? "," : "").append('\n');
    }

    private static void appendJsonStringArray(StringBuilder j, int indent, String key, List<String> list, boolean comma) {
        pad(j, indent).append('"').append(escapeJson(key)).append("\": [");
        for(int i = 0; i < list.size(); i++) {
            if( i > 0 ) j.append(", ");
            j.append('"').append(escapeJson(list.get(i))).append('"');
        }
        j.append(']').append(comma ? "," : "").append('\n');
    }

    private static void appendJsonFloatArray(StringBuilder j, int indent, String key, List<Float> list, boolean comma) {
        pad(j, indent).append('"').append(escapeJson(key)).append("\": [");
        for(int i = 0; i < list.size(); i++) {
            if( i > 0 ) j.append(", ");
            j.append(formatFloat(list.get(i)));
        }
        j.append(']').append(comma ? "," : "").append('\n');
    }

    private static void appendJsonNumericField(StringBuilder j, int indent, String key, String rawNumeric, boolean comma) {
        pad(j, indent).append('"').append(escapeJson(key)).append("\": ").append(rawNumeric)
                .append(comma ? "," : "").append('\n');
    }

    private static void appendJsonField(StringBuilder j, int indent, String key, String value, boolean comma) {
        pad(j, indent).append('"').append(escapeJson(key)).append("\": \"")
                .append(escapeJson(CapabilityModels.nonNullOrEmpty(value)))
                .append('"').append(comma ? "," : "").append('\n');
    }

    private static void appendJsonField(StringBuilder j, int indent, String key, int value, boolean comma) {
        pad(j, indent).append('"').append(escapeJson(key)).append("\": ").append(value)
                .append(comma ? "," : "").append('\n');
    }

    private static void appendJsonField(StringBuilder j, int indent, String key, long value, boolean comma) {
        pad(j, indent).append('"').append(escapeJson(key)).append("\": ").append(value)
                .append(comma ? "," : "").append('\n');
    }

    private static void appendJsonField(StringBuilder j, int indent, String key, boolean value, boolean comma) {
        pad(j, indent).append('"').append(escapeJson(key)).append("\": ").append(value)
                .append(comma ? "," : "").append('\n');
    }

    private static StringBuilder pad(StringBuilder sb, int count) {
        for(int i = 0; i < count; i++) sb.append(' ');
        return sb;
    }

    private static String formatFloat(float v) {
        if( Float.isNaN(v) || Float.isInfinite(v) ) {
            return "0.0";
        }
        return String.format(Locale.ROOT, "%.3f", v);
    }

    private static String escapeJson(String s) {
        if( s == null ) {
            return "";
        }
        String clean = sanitizeReportText(s);
        StringBuilder out = new StringBuilder(clean.length());
        for(int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            switch( c ) {
                case '\\': out.append("\\\\"); break;
                case '"': out.append("\\\""); break;
                case '\b': out.append("\\b"); break;
                case '\f': out.append("\\f"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default:
                    if( c < 0x20 ) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", (int)c));
                    }
                    else {
                        out.append(c);
                    }
            }
        }
        return out.toString();
    }
}
