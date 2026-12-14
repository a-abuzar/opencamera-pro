package net.sourceforge.opencamera.capabilities;

import net.sourceforge.opencamera.capabilities.CapabilityModels.ExtensionInfo;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RawOutputMode;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RequestedCaptureSettings;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RequestedMode;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.ResolvedCapturePlan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Pure-Java tracker separating hardware-advertised support, app-allowed capabilities,
 *  on-device tested passes, tested failures, pending combinations, and firmware/pipeline invalidation.
 */
public final class VerificationRegistry {
    public enum VerificationState {
        NOT_ADVERTISED,
        BLOCKED_BY_POLICY,
        PENDING,
        PASSED,
        FAILED,
        INVALIDATED
    }

    public static final String FEAT_NATURAL_STILL = "NATURAL_STILL";
    public static final String FEAT_MANUAL_EXPOSURE = "MANUAL_EXPOSURE";
    public static final String FEAT_RAW_STILL = "RAW_STILL";
    public static final String FEAT_JPEG_R_STILL = "JPEG_R_STILL";
    public static final String FEAT_FAST_BURST = "FAST_BURST";
    public static final String FEAT_NIGHT_HANDHELD_NR = "NIGHT_HANDHELD_NR";
    public static final String FEAT_HDR_BRACKET = "HDR_BRACKET";
    public static final String FEAT_PANORAMA = "PANORAMA";
    public static final String FEAT_EXTENSION_AUTO = "EXTENSION_AUTO";
    public static final String FEAT_EXTENSION_NIGHT = "EXTENSION_NIGHT";
    public static final String FEAT_EXTENSION_BOKEH = "EXTENSION_BOKEH";
    public static final String FEAT_EXTENSION_BEAUTY = "EXTENSION_FACE_RETOUCH";
    public static final String FEAT_EXTENSION_HDR = "EXTENSION_HDR";
    public static final String FEAT_VIDEO_STANDARD = "VIDEO_STANDARD";
    public static final String FEAT_VIDEO_HIGH_SPEED = "VIDEO_HIGH_SPEED";

    /** Pluggable persistence backend for test verification outcomes (SharedPreferences or in-memory). */
    public interface Store {
        String getPipelineStamp();
        void setPipelineStamp(String stamp);
        Map<String, StoredOutcome> loadAllOutcomes();
        void saveOutcome(String key, StoredOutcome outcome);
        void clearAll();
    }

    public static final class StoredOutcome {
        public final boolean passed;
        public final String detail;
        public final String stamp;

        public StoredOutcome(boolean passed, String detail, String stamp) {
            this.passed = passed;
            this.detail = CapabilityModels.nonNullOrEmpty(detail);
            this.stamp = CapabilityModels.nonNullOrEmpty(stamp);
        }
    }

    public static final class CombinationRecord {
        public final String cameraKey;
        public final int appCameraIndex;
        public final String frameworkId;
        public final String physicalCameraId;
        public final String featureKey;
        public final boolean advertised;
        public final boolean appAllowed;
        public final VerificationState state;
        public final String reason;

        public CombinationRecord(
                String cameraKey,
                int appCameraIndex,
                String frameworkId,
                String physicalCameraId,
                String featureKey,
                boolean advertised,
                boolean appAllowed,
                VerificationState state,
                String reason
        ) {
            this.cameraKey = cameraKey;
            this.appCameraIndex = appCameraIndex;
            this.frameworkId = frameworkId;
            this.physicalCameraId = physicalCameraId;
            this.featureKey = featureKey;
            this.advertised = advertised;
            this.appAllowed = appAllowed;
            this.state = state;
            this.reason = reason;
        }
    }

    /** Simple in-memory store for plain JVM unit tests. */
    public static final class InMemoryStore implements Store {
        private String pipelineStamp = "";
        private final Map<String, StoredOutcome> map = new LinkedHashMap<>();

        @Override
        public String getPipelineStamp() {
            return pipelineStamp;
        }

        @Override
        public void setPipelineStamp(String stamp) {
            this.pipelineStamp = CapabilityModels.nonNullOrEmpty(stamp);
        }

        @Override
        public Map<String, StoredOutcome> loadAllOutcomes() {
            return Collections.unmodifiableMap(new LinkedHashMap<>(map));
        }

        @Override
        public void saveOutcome(String key, StoredOutcome outcome) {
            map.put(key, outcome);
        }

        @Override
        public void clearAll() {
            pipelineStamp = "";
            map.clear();
        }
    }

    private final Store store;

    public VerificationRegistry(Store store) {
        this.store = store != null ? store : new InMemoryStore();
    }

    /** Computes non-sensitive firmware + app build + backend pipeline stamp. */
    public static String buildPipelineStamp(DeviceCapabilitySnapshot snapshot) {
        if( snapshot == null ) {
            return "";
        }
        return snapshot.buildFingerprint + "|" + snapshot.appVersionCode + "|" + snapshot.selectedBackend;
    }

    public static String cameraKeyFor(CameraCapabilitySnapshot cam) {
        if( cam == null ) {
            return "unknown";
        }
        return cam.isPhysicalSubCamera
                ? ("cam" + cam.appCameraIndex + "_phys" + cam.physicalCameraId)
                : ("cam" + cam.appCameraIndex + "_id" + cam.frameworkId);
    }

    public static String recordKey(String cameraKey, String featureKey) {
        return cameraKey + "::" + featureKey;
    }

    /** Records an observed capture test result for the active pipeline stamp. */
    public void recordResult(
            DeviceCapabilitySnapshot snapshot,
            CameraCapabilitySnapshot cam,
            String featureKey,
            boolean passed,
            String detail
    ) {
        if( snapshot == null || cam == null || featureKey == null ) {
            return;
        }
        String currentStamp = buildPipelineStamp(snapshot);
        String camKey = cameraKeyFor(cam);
        store.setPipelineStamp(currentStamp);
        store.saveOutcome(recordKey(camKey, featureKey), new StoredOutcome(passed, detail, currentStamp));
    }

    /** Builds the full advertised vs app-allowed vs tested/failed/pending/invalidated matrix. */
    public List<CombinationRecord> buildMatrix(DeviceCapabilitySnapshot snapshot) {
        List<CombinationRecord> out = new ArrayList<>();
        if( snapshot == null || !snapshot.cameraPermissionGranted ) {
            return out;
        }
        String currentStamp = buildPipelineStamp(snapshot);
        String storedStamp = store.getPipelineStamp();
        boolean stampMismatch = storedStamp != null && !storedStamp.isEmpty() && !storedStamp.equals(currentStamp);
        Map<String, StoredOutcome> outcomes = store.loadAllOutcomes();

        for(CameraCapabilitySnapshot cam : snapshot.cameras) {
            if( !cam.isUsable() ) {
                continue;
            }
            String camKey = cameraKeyFor(cam);
            evaluateCameraCombinations(snapshot, cam, camKey, currentStamp, stampMismatch, outcomes, out);
        }
        return Collections.unmodifiableList(out);
    }

    private static void evaluateCameraCombinations(
            DeviceCapabilitySnapshot snapshot,
            CameraCapabilitySnapshot cam,
            String camKey,
            String currentStamp,
            boolean stampMismatch,
            Map<String, StoredOutcome> outcomes,
            List<CombinationRecord> out
    ) {
        // 1. NATURAL_STILL
        ResolvedCapturePlan natural = CapabilityResolver.resolve(
                cam, RequestedMode.NATURAL, RequestedCaptureSettings.safeAutoDefaults(), snapshot);
        boolean natAdv = !cam.stillSizes.isEmpty();
        out.add(buildRecord(cam, camKey, FEAT_NATURAL_STILL, natAdv, natAdv && !natural.fallbackTriggered,
                null, currentStamp, stampMismatch, outcomes));

        // 2. MANUAL_EXPOSURE
        boolean manualAdv = cam.isoSupported && cam.exposureTimeSupported;
        boolean manualAllowed = natural.manualExposureAllowed;
        String manualReason = manualAllowed ? null : (manualAdv ? "blocked_by_policy" : "manual_exposure_unsupported");
        out.add(buildRecord(cam, camKey, FEAT_MANUAL_EXPOSURE, manualAdv, manualAllowed,
                manualReason, currentStamp, stampMismatch, outcomes));

        // 3. RAW_STILL
        boolean rawAllowed = natural.rawAllowed;
        String rawReason = rawAllowed ? null : (cam.rawSupported ? "raw_disabled_by_policy" : "raw_unsupported");
        out.add(buildRecord(cam, camKey, FEAT_RAW_STILL, cam.rawSupported, rawAllowed,
                rawReason, currentStamp, stampMismatch, outcomes));

        // 4. JPEG_R_STILL
        boolean jrAllowed = natural.jpegRAllowed;
        String jrReason = jrAllowed ? null : (cam.jpegRSupported ? "jpeg_r_disabled_by_policy" : "jpeg_r_unsupported");
        out.add(buildRecord(cam, camKey, FEAT_JPEG_R_STILL, cam.jpegRSupported, jrAllowed,
                jrReason, currentStamp, stampMismatch, outcomes));

        // 5. FAST_BURST
        RequestedCaptureSettings burstReq = new RequestedCaptureSettings.Builder().setFastBurstRequested(true).build();
        ResolvedCapturePlan burstPlan = CapabilityResolver.resolve(cam, RequestedMode.FAST_BURST, burstReq, snapshot);
        boolean burstAllowed = !burstPlan.fallbackTriggered && burstPlan.fastBurstAllowed;
        out.add(buildRecord(cam, camKey, FEAT_FAST_BURST, cam.burstSupported, burstAllowed,
                burstPlan.fallbackReason, currentStamp, stampMismatch, outcomes));

        // 6. NIGHT_HANDHELD_NR
        ResolvedCapturePlan nrPlan = CapabilityResolver.resolve(cam, RequestedMode.NIGHT_HANDHELD, burstReq, snapshot);
        boolean nrAdv = cam.burstSupported && cam.exposureTimeSupported;
        out.add(buildRecord(cam, camKey, FEAT_NIGHT_HANDHELD_NR, nrAdv, !nrPlan.fallbackTriggered,
                nrPlan.fallbackReason, currentStamp, stampMismatch, outcomes));

        // 7. HDR_BRACKET (with Samsung slow-burst safeguard check)
        ResolvedCapturePlan hdrPlan = CapabilityResolver.resolve(
                cam, RequestedMode.HDR_BRACKET, new RequestedCaptureSettings.Builder().setRawMode(RawOutputMode.NONE).build(), snapshot);
        out.add(buildRecord(cam, camKey, FEAT_HDR_BRACKET, cam.expoBracketingSupported, !hdrPlan.fallbackTriggered,
                hdrPlan.fallbackReason, currentStamp, stampMismatch, outcomes));

        // 8. PANORAMA
        ResolvedCapturePlan panoPlan = CapabilityResolver.resolve(
                cam, RequestedMode.PANORAMA, RequestedCaptureSettings.safeAutoDefaults(), snapshot);
        out.add(buildRecord(cam, camKey, FEAT_PANORAMA, !cam.stillSizes.isEmpty(), !panoPlan.fallbackTriggered,
                panoPlan.fallbackReason, currentStamp, stampMismatch, outcomes));

        // 9. Vendor Extensions (explicitly separating advertised vs blocked)
        addExtensionRecord(snapshot, cam, camKey, currentStamp, stampMismatch, outcomes, out,
                FEAT_EXTENSION_AUTO, RequestedMode.EXTENSION_AUTO, SamsungSafeguards.EXTENSION_AUTOMATIC_ID);
        addExtensionRecord(snapshot, cam, camKey, currentStamp, stampMismatch, outcomes, out,
                FEAT_EXTENSION_NIGHT, RequestedMode.EXTENSION_NIGHT, SamsungSafeguards.EXTENSION_NIGHT_ID);
        addExtensionRecord(snapshot, cam, camKey, currentStamp, stampMismatch, outcomes, out,
                FEAT_EXTENSION_BOKEH, RequestedMode.EXTENSION_BOKEH, SamsungSafeguards.EXTENSION_BOKEH_ID);
        addExtensionRecord(snapshot, cam, camKey, currentStamp, stampMismatch, outcomes, out,
                FEAT_EXTENSION_BEAUTY, RequestedMode.EXTENSION_FACE_RETOUCH, SamsungSafeguards.EXTENSION_FACE_RETOUCH_ID);
        addExtensionRecord(snapshot, cam, camKey, currentStamp, stampMismatch, outcomes, out,
                FEAT_EXTENSION_HDR, RequestedMode.EXTENSION_HDR, SamsungSafeguards.EXTENSION_HDR_ID);

        // 10. VIDEO_STANDARD & VIDEO_HIGH_SPEED
        boolean vidAdv = !cam.videoSizes.isEmpty();
        out.add(buildRecord(cam, camKey, FEAT_VIDEO_STANDARD, vidAdv, vidAdv,
                vidAdv ? null : "no_video_sizes", currentStamp, stampMismatch, outcomes));

        boolean hsAdv = !cam.highSpeedVideoModes.isEmpty();
        ResolvedCapturePlan hsPlan = CapabilityResolver.resolve(
                cam, RequestedMode.VIDEO_HIGH_SPEED, RequestedCaptureSettings.safeAutoDefaults(), snapshot);
        out.add(buildRecord(cam, camKey, FEAT_VIDEO_HIGH_SPEED, hsAdv, !hsPlan.fallbackTriggered,
                hsPlan.fallbackReason, currentStamp, stampMismatch, outcomes));
    }

    private static void addExtensionRecord(
            DeviceCapabilitySnapshot snapshot,
            CameraCapabilitySnapshot cam,
            String camKey,
            String currentStamp,
            boolean stampMismatch,
            Map<String, StoredOutcome> outcomes,
            List<CombinationRecord> out,
            String featureKey,
            RequestedMode extMode,
            int extId
    ) {
        ExtensionInfo ext = cam.findExtension(extId);
        boolean advertised = ext != null && ext.advertised;
        ResolvedCapturePlan plan = CapabilityResolver.resolve(
                cam, extMode, RequestedCaptureSettings.safeAutoDefaults(), snapshot);
        boolean allowed = !plan.fallbackTriggered;
        String reason = allowed ? null : (ext != null && ext.exclusionReason != null ? ext.exclusionReason : plan.fallbackReason);
        out.add(buildRecord(cam, camKey, featureKey, advertised, allowed,
                reason, currentStamp, stampMismatch, outcomes));
    }

    private static CombinationRecord buildRecord(
            CameraCapabilitySnapshot cam,
            String camKey,
            String featureKey,
            boolean advertised,
            boolean appAllowed,
            String policyReason,
            String currentStamp,
            boolean stampMismatch,
            Map<String, StoredOutcome> outcomes
    ) {
        StoredOutcome outcome = outcomes.get(recordKey(camKey, featureKey));
        VerificationState state;
        String reason = policyReason;

        if( !advertised ) {
            state = VerificationState.NOT_ADVERTISED;
            if( reason == null ) {
                reason = "not_advertised";
            }
        }
        else if( !appAllowed ) {
            state = VerificationState.BLOCKED_BY_POLICY;
        }
        else if( outcome != null ) {
            if( stampMismatch || !currentStamp.equals(outcome.stamp) ) {
                state = VerificationState.INVALIDATED;
                reason = "invalidated_firmware_or_pipeline_changed";
            }
            else {
                state = outcome.passed ? VerificationState.PASSED : VerificationState.FAILED;
                reason = outcome.detail.isEmpty() ? null : outcome.detail;
            }
        }
        else {
            state = VerificationState.PENDING;
            if( reason == null ) {
                reason = "awaiting_capture_verification";
            }
        }

        return new CombinationRecord(
                camKey,
                cam.appCameraIndex,
                cam.frameworkId,
                cam.physicalCameraId,
                featureKey,
                advertised,
                appAllowed,
                state,
                reason
        );
    }

    /** Formats a short human badge for UI & reports. */
    public static String stateBadge(VerificationState state) {
        return state != null ? state.name().toUpperCase(Locale.ROOT) : "UNKNOWN";
    }
}
