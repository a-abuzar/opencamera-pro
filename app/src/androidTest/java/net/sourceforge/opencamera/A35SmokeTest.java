package net.sourceforge.opencamera;

import android.Manifest;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.XmlResourceParser;
import android.database.Cursor;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.exifinterface.media.ExifInterface;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import net.sourceforge.opencamera.cameracontroller.CameraController;
import net.sourceforge.opencamera.capabilities.CameraCapabilitySnapshot;
import net.sourceforge.opencamera.capabilities.CapabilityModels;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RawOutputMode;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RequestedCaptureSettings;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.RequestedMode;
import net.sourceforge.opencamera.capabilities.CapabilityPolicyModels.ResolvedCapturePlan;
import net.sourceforge.opencamera.capabilities.CapabilityReportGenerator;
import net.sourceforge.opencamera.capabilities.CapabilityReportGenerator.GeneratedReport;
import net.sourceforge.opencamera.capabilities.DeviceCapabilitySnapshot;
import net.sourceforge.opencamera.capabilities.LocalCapabilityReportExporter.ExportResult;
import net.sourceforge.opencamera.capabilities.SharedPreferencesVerificationStore;
import net.sourceforge.opencamera.preview.Preview;

import org.json.JSONObject;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;
import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

/** Standalone, non-destructive smoke and isolation verification suite for the Galaxy A35 5G.
 *  Never calls TestUtils.initTest, never clears SharedPreferences, and isolates every test
 *  capture inside DCIM/OpenCameraProTest/<run-id> using run-owned URI tracking.
 */
@RunWith(AndroidJUnit4.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class A35SmokeTest {
    private static final String TAG = "A35SmokeTest";
    private static final String EXPECTED_TARGET_PACKAGE = "com.aabuzar.opencamerapro.debug";
    private static final String EXPECTED_TEST_PACKAGE = "com.aabuzar.opencamerapro.debug.test";
    private static final String EXPECTED_DEBUG_LABEL = "Pro Test";
    private static final long TIMEOUT_MS = 20000L;

    @Test
    public void test01_PackageIdentityAndComponentTargets() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context targetContext = instrumentation.getTargetContext();
        Context testContext = instrumentation.getContext();

        assertEquals(EXPECTED_TARGET_PACKAGE, targetContext.getPackageName());
        assertEquals(EXPECTED_TEST_PACKAGE, testContext.getPackageName());
        assertEquals(EXPECTED_TARGET_PACKAGE, BuildConfig.APPLICATION_ID);
        assertNotEquals("net.sourceforge.opencamera", targetContext.getPackageName());
        assertEquals("net.sourceforge.opencamera.MainActivity", MainActivity.class.getName());

        PackageManager pm = targetContext.getPackageManager();
        CharSequence label = pm.getApplicationLabel(targetContext.getApplicationInfo());
        assertEquals(EXPECTED_DEBUG_LABEL, label.toString());

        // Verify compiled XML targets in shortcuts.xml and preferences_sub_remote_ctrl.xml
        List<String> shortcutTargets = readTargetPackagesFromXml(targetContext, R.xml.shortcuts);
        assertEquals(5, shortcutTargets.size());
        for(String pkg : shortcutTargets) {
            assertEquals(EXPECTED_TARGET_PACKAGE, pkg);
        }

        List<String> remoteTargets = readTargetPackagesFromXml(targetContext, R.xml.preferences_sub_remote_ctrl);
        assertEquals(1, remoteTargets.size());
        assertEquals(EXPECTED_TARGET_PACKAGE, remoteTargets.get(0));

        // Verify shortcut intents, capture intents, widget, tiles, and remote scanner resolve to this package
        String[] shortcutActions = new String[]{
                "net.sourceforge.opencamera.SHORTCUT_CAMERA",
                "net.sourceforge.opencamera.SHORTCUT_VIDEO",
                "net.sourceforge.opencamera.SHORTCUT_SELFIE",
                "net.sourceforge.opencamera.SHORTCUT_GALLERY",
                "net.sourceforge.opencamera.SHORTCUT_SETTINGS"
        };
        for(String action : shortcutActions) {
            Intent shortcutIntent = new Intent(action)
                    .setClassName(EXPECTED_TARGET_PACKAGE, MainActivity.class.getName());
            ResolveInfo info = pm.resolveActivity(shortcutIntent, 0);
            assertNotNull("Shortcut did not resolve: " + action, info);
            assertEquals(EXPECTED_TARGET_PACKAGE, info.activityInfo.packageName);
            assertEquals(MainActivity.class.getName(), info.activityInfo.name);
        }

        Intent captureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                .setPackage(EXPECTED_TARGET_PACKAGE);
        ResolveInfo captureInfo = pm.resolveActivity(captureIntent, 0);
        assertNotNull("ACTION_IMAGE_CAPTURE did not resolve", captureInfo);
        assertEquals(MainActivity.class.getName(), captureInfo.activityInfo.name);

        Intent remoteIntent = new Intent()
                .setClassName(EXPECTED_TARGET_PACKAGE, "net.sourceforge.opencamera.remotecontrol.DeviceScanner");
        ResolveInfo remoteInfo = pm.resolveActivity(remoteIntent, 0);
        assertNotNull("DeviceScanner did not resolve", remoteInfo);
        assertEquals(EXPECTED_TARGET_PACKAGE, remoteInfo.activityInfo.packageName);

        assertNotNull(pm.getActivityInfo(new ComponentName(EXPECTED_TARGET_PACKAGE, TakePhoto.class.getName()), 0));
        assertNotNull(pm.getReceiverInfo(new ComponentName(EXPECTED_TARGET_PACKAGE, MyWidgetProviderTakePhoto.class.getName()), 0));

        if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.N ) {
            String[] tileClasses = new String[]{
                    MyTileService.class.getName(),
                    MyTileServiceVideo.class.getName(),
                    MyTileServiceFrontCamera.class.getName()
            };
            for(String tileClass : tileClasses) {
                assertNotNull(pm.getServiceInfo(new ComponentName(EXPECTED_TARGET_PACKAGE, tileClass), 0));
            }
        }

        assertEquals(
                "Grant CAMERA permission to Pro Test before running A35SmokeTest",
                PackageManager.PERMISSION_GRANTED,
                ContextCompat.checkSelfPermission(targetContext, Manifest.permission.CAMERA)
        );

        // Exercise tile, shortcut, and capture intent launches without mutating user video/save settings
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(targetContext);
        boolean hadVideoPref = prefs.contains(PreferenceKeys.IsVideoPreferenceKey);
        boolean origVideoPref = prefs.getBoolean(PreferenceKeys.IsVideoPreferenceKey, false);
        String runId = newRunId("intents");

        try {
            Intent tileVideo = new Intent(MyTileServiceVideo.TILE_ID)
                    .setClassName(EXPECTED_TARGET_PACKAGE, MainActivity.class.getName())
                    .putExtra(MainActivity.EXTRA_TEST_RUN_ID, runId);
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(tileVideo)) {
                assertTrue(getActivityValue(scenario, activity -> activity.getApplicationInterface().isVideoPref()));
            }

            Intent tileCamera = new Intent(MyTileService.TILE_ID)
                    .setClassName(EXPECTED_TARGET_PACKAGE, MainActivity.class.getName())
                    .putExtra(MainActivity.EXTRA_TEST_RUN_ID, runId);
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(tileCamera)) {
                assertFalse(getActivityValue(scenario, activity -> activity.getApplicationInterface().isVideoPref()));
            }

            Intent tileFront = new Intent(MyTileServiceFrontCamera.TILE_ID)
                    .setClassName(EXPECTED_TARGET_PACKAGE, MainActivity.class.getName())
                    .putExtra(MainActivity.EXTRA_TEST_RUN_ID, runId);
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(tileFront)) {
                assertTrue(getActivityValue(scenario, activity -> activity.getApplicationInterface().hasSetCameraId()));
            }

            Intent shortcutVideo = new Intent("net.sourceforge.opencamera.SHORTCUT_VIDEO")
                    .setClassName(EXPECTED_TARGET_PACKAGE, MainActivity.class.getName())
                    .putExtra(MainActivity.EXTRA_TEST_RUN_ID, runId);
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(shortcutVideo)) {
                assertTrue(getActivityValue(scenario, activity -> activity.getApplicationInterface().isVideoPref()));
            }

            Intent shortcutSettings = new Intent("net.sourceforge.opencamera.SHORTCUT_SETTINGS")
                    .setClassName(EXPECTED_TARGET_PACKAGE, MainActivity.class.getName())
                    .putExtra(MainActivity.EXTRA_TEST_RUN_ID, runId);
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(shortcutSettings)) {
                assertTrue(getActivityValue(scenario, activity -> activity.getPreferenceFragment() != null));
            }

            Intent imageCapture = new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                    .setClassName(EXPECTED_TARGET_PACKAGE, MainActivity.class.getName())
                    .putExtra(MainActivity.EXTRA_TEST_RUN_ID, runId);
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(imageCapture)) {
                assertFalse(getActivityValue(scenario, activity -> activity.getApplicationInterface().isVideoPref()));
            }
        }
        finally {
            SharedPreferences.Editor editor = prefs.edit();
            if( hadVideoPref ) {
                editor.putBoolean(PreferenceKeys.IsVideoPreferenceKey, origVideoPref);
            }
            else {
                editor.remove(PreferenceKeys.IsVideoPreferenceKey);
            }
            editor.apply();
        }
    }

    @Test
    public void test02_NormalLaunchSaveReopenOrientationAndMeasure() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context targetContext = instrumentation.getTargetContext();

        assertEquals(
                "Grant CAMERA permission to Pro Test before running A35SmokeTest",
                PackageManager.PERMISSION_GRANTED,
                ContextCompat.checkSelfPermission(targetContext, Manifest.permission.CAMERA)
        );
        assertEquals("OpenCameraPro", StorageUtils.DEFAULT_SAVE_FOLDER);

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(targetContext);
        boolean hadSavePref = prefs.contains(PreferenceKeys.SaveLocationPreferenceKey);
        String origSavePref = prefs.getString(PreferenceKeys.SaveLocationPreferenceKey, null);
        boolean origUsingSaf = prefs.getBoolean(PreferenceKeys.UsingSAFPreferenceKey, false);

        String runId = newRunId("smoke");
        TestRunStoragePolicy.RunMediaTracker tracker = new TestRunStoragePolicy.RunMediaTracker(runId);
        Intent launchIntent = new Intent(Intent.ACTION_MAIN)
                .setClassName(EXPECTED_TARGET_PACKAGE, MainActivity.class.getName())
                .putExtra(MainActivity.EXTRA_TEST_RUN_ID, runId);
        // Explicitly keep normal production launch (no "test_project" extra).

        long launchStartMs = SystemClock.elapsedRealtime();
        long launchToPreviewMs;
        long shutterToSaveMs;
        long shutterToReadyMs;
        Uri refUri;
        String picSizeStr;
        String previewSizeStr;
        int decodedW;
        int decodedH;
        long savedBytes = -1L;
        String exifIso = "unavailable";
        String exifExposure = "unavailable";

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(launchIntent)) {
            waitUntilPreviewReady(scenario);
            launchToPreviewMs = SystemClock.elapsedRealtime() - launchStartMs;

            // Verify storage isolation and Camera2 production path
            String[] storageDetails = getActivityValue(scenario, activity -> {
                StorageUtils su = activity.getStorageUtils();
                Preview preview = activity.getPreview();
                CameraController cc = preview.getCameraController();
                assertNotNull("CameraController failed to open", cc);
                assertTrue("Expected Camera2 API on A35", preview.usingCamera2API());
                assertTrue(su.hasTestRunOverride());
                assertFalse(su.isUsingSAF());
                assertFalse(activity.is_test);
                assertEquals(TestRunStoragePolicy.buildTestRelativePath(runId), su.getSaveRelativeFolder());
                CameraController.Size picSize = preview.getCurrentPictureSize();
                CameraController.Size prevSize = preview.getCurrentPreviewSize();
                return new String[]{
                        String.valueOf(preview.getCameraId()),
                        picSize == null ? "null" : (picSize.width + "x" + picSize.height),
                        prevSize == null ? "null" : (prevSize.width + "x" + prevSize.height)
                };
            });
            String cameraId = storageDetails[0];
            picSizeStr = storageDetails[1];
            previewSizeStr = storageDetails[2];

            // Capture photo 1 (kept inside DCIM/OpenCameraProTest/<run-id> as 01d reference)
            Uri prevSavedUri = getActivityValue(scenario, activity -> activity.test_last_saved_imageuri);
            long shutterStartMs = SystemClock.elapsedRealtime();
            scenario.onActivity(activity -> {
                View shutter = activity.findViewById(R.id.take_photo);
                assertNotNull(shutter);
                assertTrue(shutter.performClick());
            });
            refUri = waitUntilNewSavedUri(scenario, prevSavedUri);
            shutterToSaveMs = SystemClock.elapsedRealtime() - shutterStartMs;
            waitUntilCaptureIdle(scenario);
            shutterToReadyMs = SystemClock.elapsedRealtime() - shutterStartMs;

            assertNotNull("Saved URI should be populated under scoped storage", refUri);

            // Verify saved photo metadata, path containment, decodable bitmap, and EXIF
            ContentResolver resolver = targetContext.getContentResolver();
            String[] queryInfo = queryUriDetails(resolver, refUri);
            assertNotNull("Saved URI missing from MediaStore", queryInfo);
            String displayName = queryInfo[0];
            String relativePath = queryInfo[1];
            if( queryInfo[2] != null ) {
                savedBytes = Long.parseLong(queryInfo[2]);
            }
            if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ) {
                assertTrue("Saved photo outside run folder: " + relativePath,
                        TestRunStoragePolicy.isRelativePathInRun(relativePath, runId));
            }

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = resolver.openInputStream(refUri)) {
                assertNotNull(is);
                BitmapFactory.decodeStream(is, null, bounds);
            }
            decodedW = bounds.outWidth;
            decodedH = bounds.outHeight;
            assertTrue("Decoded photo dimensions invalid: " + decodedW + "x" + decodedH, decodedW > 0 && decodedH > 0);

            try (InputStream exifStream = resolver.openInputStream(refUri)) {
                if( exifStream != null ) {
                    ExifInterface exif = new ExifInterface(exifStream);
                    String iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY);
                    String exp = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME);
                    if( iso != null ) exifIso = iso;
                    if( exp != null ) exifExposure = exp;
                }
            }

            // Capture photo 2 and verify run-scoped cleanup deletes ONLY tracked URI
            long secondStartMs = SystemClock.elapsedRealtime();
            scenario.onActivity(activity -> {
                View shutter = activity.findViewById(R.id.take_photo);
                assertTrue(shutter.performClick());
            });
            Uri tempUri = waitUntilNewSavedUri(scenario, refUri);
            waitUntilCaptureIdle(scenario);
            assertNotNull(tempUri);
            assertNotEquals(refUri, tempUri);

            tracker.recordCreatedUri(tempUri.toString());
            boolean deletedUntracked = getActivityValue(scenario,
                    activity -> activity.getStorageUtils().deleteRunScopedMediaUri(refUri, tracker));
            assertFalse("Cleanup must refuse untracked URI even in same run", deletedUntracked);
            assertNotNull("Untracked reference URI must remain readable", queryUriDetails(resolver, refUri));

            boolean deletedTracked = getActivityValue(scenario,
                    activity -> activity.getStorageUtils().deleteRunScopedMediaUri(tempUri, tracker));
            assertTrue("Cleanup should delete tracked run URI", deletedTracked);
            assertNull("Tracked URI should be removed after cleanup", queryUriDetails(resolver, tempUri));

            // Orientation check while camera is active
            scenario.onActivity(activity -> activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));
            instrumentation.waitForIdleSync();
            waitUntilPreviewReady(scenario);

            scenario.onActivity(activity -> activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
            instrumentation.waitForIdleSync();
            waitUntilPreviewReady(scenario);

            scenario.onActivity(activity -> activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED));
            instrumentation.waitForIdleSync();

            String summary = String.format(
                    Locale.US,
                    "runId=%s cameraId=%s launchMs=%d saveMs=%d readyMs=%d picSize=%s prevSize=%s decoded=%dx%d bytes=%d iso=%s exp=%s displayName=%s relPath=%s secondCaptureMs=%d",
                    runId, cameraId, launchToPreviewMs, shutterToSaveMs, shutterToReadyMs,
                    picSizeStr, previewSizeStr, decodedW, decodedH, savedBytes,
                    exifIso, exifExposure, displayName, relativePath,
                    (SystemClock.elapsedRealtime() - secondStartMs)
            );
            Log.i(TAG, "A35_SMOKE_METRICS: " + summary);

            Bundle metrics = new Bundle();
            metrics.putString("a35_smoke_metrics", summary);
            metrics.putLong("launch_to_preview_ms", launchToPreviewMs);
            metrics.putLong("shutter_to_save_ms", shutterToSaveMs);
            metrics.putLong("shutter_to_ready_ms", shutterToReadyMs);
            metrics.putString("reference_uri", refUri.toString());
            instrumentation.sendStatus(0, metrics);
        }

        // Reopen check: launch fresh ActivityScenario and verify Camera2 preview recovers cleanly
        try (ActivityScenario<MainActivity> reopened = ActivityScenario.launch(launchIntent)) {
            waitUntilPreviewReady(reopened);
            getActivityValue(reopened, activity -> {
                assertNotNull(activity.getPreview().getCameraController());
                assertTrue(activity.getPreview().usingCamera2API());
                return null;
            });
        }

        // Confirm user storage preferences were untouched by isolated test run
        assertEquals(origUsingSaf, prefs.getBoolean(PreferenceKeys.UsingSAFPreferenceKey, false));
        if( hadSavePref ) {
            assertEquals(origSavePref, prefs.getString(PreferenceKeys.SaveLocationPreferenceKey, null));
        }
        else {
            assertFalse(prefs.contains(PreferenceKeys.SaveLocationPreferenceKey));
        }
    }

    @Test
    public void test03_CapabilityDiscoveryResolverAndLocalReportExport() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context targetContext = instrumentation.getTargetContext();

        assertEquals(
                "Grant CAMERA permission to Pro Test before running A35SmokeTest",
                PackageManager.PERMISSION_GRANTED,
                ContextCompat.checkSelfPermission(targetContext, Manifest.permission.CAMERA)
        );

        String runId = newRunId("capreport");
        Intent launchIntent = new Intent(Intent.ACTION_MAIN)
                .setClassName(EXPECTED_TARGET_PACKAGE, MainActivity.class.getName())
                .putExtra(MainActivity.EXTRA_TEST_RUN_ID, runId);

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(launchIntent)) {
            waitUntilPreviewReady(scenario);

            DeviceCapabilitySnapshot snapshot = getActivityValue(scenario, MainActivity::refreshCapabilitySnapshotSync);
            assertNotNull(snapshot);
            assertTrue(snapshot.cameraPermissionGranted);
            assertTrue(
                    "Expected usable discovery status, got: " + snapshot.discoveryStatus + " / " + snapshot.discoveryError,
                    CapabilityModels.STATUS_OK.equals(snapshot.discoveryStatus)
                            || CapabilityModels.STATUS_PARTIAL.equals(snapshot.discoveryStatus)
                            || CapabilityModels.STATUS_LIMITED.equals(snapshot.discoveryStatus)
            );
            assertFalse("Expected at least one discovered camera", snapshot.cameras.isEmpty());
            assertFalse("Expected at least one discovered encoder profile", snapshot.encoderProfiles.isEmpty());
            assertFalse("Expected at least one motion sensor", snapshot.motionSensors.isEmpty());

            // Verify vendor HDR extension stays excluded on-device and safe Auto returns conservative defaults
            ResolvedCapturePlan hdrExtPlan = getActivityValue(scenario, activity ->
                    activity.resolveCapturePlan(RequestedMode.EXTENSION_HDR, RequestedCaptureSettings.safeAutoDefaults()));
            assertTrue(hdrExtPlan.fallbackTriggered);
            assertEquals("blocked_vendor_hdr_extension", hdrExtPlan.fallbackReason);

            ResolvedCapturePlan safeAutoPlan = getActivityValue(scenario, MainActivity::returnToSafeAutoPlan);
            assertFalse(safeAutoPlan.fallbackTriggered);
            assertEquals(RequestedMode.NATURAL, safeAutoPlan.effectiveMode);
            assertEquals(RawOutputMode.NONE, safeAutoPlan.resolvedSettings.rawMode);
            assertFalse(safeAutoPlan.resolvedSettings.jpegRRequested);
            assertFalse(safeAutoPlan.resolvedSettings.manualExposureRequested);
            assertNotNull(safeAutoPlan.selectedStillSize);

            // Ensure at least one capture verification outcome is recorded even if test03 is executed standalone
            SharedPreferencesVerificationStore store = new SharedPreferencesVerificationStore(targetContext);
            if( store.loadAllOutcomes().isEmpty() ) {
                Uri prevUri = getActivityValue(scenario, activity -> activity.test_last_saved_imageuri);
                scenario.onActivity(activity -> {
                    View shutter = activity.findViewById(R.id.take_photo);
                    assertNotNull(shutter);
                    assertTrue(shutter.performClick());
                });
                Uri shotUri = waitUntilNewSavedUri(scenario, prevUri);
                waitUntilCaptureIdle(scenario);
                TestRunStoragePolicy.RunMediaTracker tracker = new TestRunStoragePolicy.RunMediaTracker(runId);
                tracker.recordCreatedUri(shotUri.toString());
                assertTrue(getActivityValue(scenario,
                        activity -> activity.getStorageUtils().deleteRunScopedMediaUri(shotUri, tracker)));
            }
            long outcomeDeadline = SystemClock.elapsedRealtime() + TIMEOUT_MS;
            while( store.loadAllOutcomes().isEmpty() && SystemClock.elapsedRealtime() < outcomeDeadline ) {
                Thread.sleep(50);
            }
            assertFalse("Expected at least 1 recorded capture outcome", store.loadAllOutcomes().isEmpty());
        }

        // Launch read-only CapabilityReportActivity, inspect matrix & export local app-private JSON/TXT
        Intent reportIntent = new Intent()
                .setClassName(EXPECTED_TARGET_PACKAGE, CapabilityReportActivity.class.getName())
                .putExtra(CapabilityReportActivity.EXTRA_USE_CAMERA2, true);
        try (ActivityScenario<CapabilityReportActivity> reportScenario = ActivityScenario.launch(reportIntent)) {
            long deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS;
            GeneratedReport report = null;
            while( SystemClock.elapsedRealtime() < deadline ) {
                AtomicReference<GeneratedReport> ref = new AtomicReference<>();
                reportScenario.onActivity(activity -> ref.set(activity.getCurrentReport()));
                if( ref.get() != null ) {
                    report = ref.get();
                    break;
                }
                Thread.sleep(100);
            }
            assertNotNull("Timed out waiting for CapabilityReportActivity report", report);
            assertTrue("Expected at least 1 PASSED combination from test02", report.passedCount >= 1);
            assertTrue("Expected pending combinations to remain visible", report.pendingCount >= 1);
            assertFalse(CapabilityReportGenerator.containsSensitiveLeak(report.summaryText));
            assertFalse(CapabilityReportGenerator.containsSensitiveLeak(report.jsonText));

            // Confirm JSON parses cleanly
            JSONObject json = new JSONObject(report.jsonText);
            assertEquals(1, json.getInt("schemaVersion"));
            assertTrue(json.getJSONArray("cameras").length() >= 1);
            assertTrue(json.getJSONArray("matrix").length() >= 1);

            reportScenario.onActivity(activity -> {
                View exportBtn = activity.findViewById(R.id.btn_export_report);
                assertNotNull(exportBtn);
                assertTrue(exportBtn.isEnabled());
                assertTrue(exportBtn.performClick());
            });

            deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS;
            ExportResult exportResult = null;
            while( SystemClock.elapsedRealtime() < deadline ) {
                AtomicReference<ExportResult> ref = new AtomicReference<>();
                reportScenario.onActivity(activity -> ref.set(activity.getLastExportResult()));
                if( ref.get() != null ) {
                    exportResult = ref.get();
                    break;
                }
                Thread.sleep(50);
            }
            assertNotNull("Timed out waiting for local report export", exportResult);
            assertTrue(exportResult.jsonFile.exists() && exportResult.jsonFile.length() > 100);
            assertTrue(exportResult.textFile.exists() && exportResult.textFile.length() > 100);

            Bundle metrics = new Bundle();
            metrics.putString("conservative_default_profile", report.conservativeDefaultSummary);
            metrics.putInt("verification_passed", report.passedCount);
            metrics.putInt("verification_failed", report.failedCount);
            metrics.putInt("verification_pending", report.pendingCount);
            metrics.putInt("verification_blocked", report.blockedCount);
            metrics.putString("exported_json_name", exportResult.jsonFile.getName());
            instrumentation.sendStatus(0, metrics);
        }
    }

    private static String newRunId(String prefix) {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        return prefix + "_" + ts;
    }

    private static List<String> readTargetPackagesFromXml(Context context, int xmlResId) throws Exception {
        List<String> targets = new ArrayList<>();
        try (XmlResourceParser parser = context.getResources().getXml(xmlResId)) {
            int event = parser.getEventType();
            while( event != XmlPullParser.END_DOCUMENT ) {
                if( event == XmlPullParser.START_TAG && "intent".equals(parser.getName()) ) {
                    String pkg = parser.getAttributeValue("http://schemas.android.com/apk/res/android", "targetPackage");
                    if( pkg != null ) {
                        targets.add(pkg);
                    }
                }
                event = parser.next();
            }
        }
        return targets;
    }

    private static String[] queryUriDetails(ContentResolver resolver, Uri uri) {
        String[] projection = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? new String[]{MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.SIZE}
                : new String[]{MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.SIZE};
        try (Cursor cursor = resolver.query(uri, projection, null, null, null)) {
            if( cursor == null || !cursor.moveToFirst() ) {
                return null;
            }
            String name = cursor.getString(0);
            String path = cursor.getString(1);
            String size = cursor.isNull(2) ? null : String.valueOf(cursor.getLong(2));
            return new String[]{name, path, size};
        }
    }

    private static void waitUntilPreviewReady(ActivityScenario<MainActivity> scenario) throws InterruptedException {
        long deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS;
        while( SystemClock.elapsedRealtime() < deadline ) {
            boolean ready = Boolean.TRUE.equals(getActivityValue(scenario, activity -> {
                Preview preview = activity.getPreview();
                return preview != null
                        && preview.openCameraAttempted()
                        && preview.getCameraController() != null
                        && preview.isPreviewStarted();
            }));
            if( ready ) {
                Thread.sleep(150);
                return;
            }
            Thread.sleep(100);
        }
        fail("Timed out waiting for camera preview to start");
    }

    private static Uri waitUntilNewSavedUri(ActivityScenario<MainActivity> scenario, Uri previousUri) throws InterruptedException {
        long deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS;
        while( SystemClock.elapsedRealtime() < deadline ) {
            Uri current = getActivityValue(scenario, activity -> activity.test_last_saved_imageuri);
            if( current != null && !current.equals(previousUri) ) {
                return current;
            }
            Thread.sleep(50);
        }
        fail("Timed out waiting for saved image URI");
        return null;
    }

    private static void waitUntilCaptureIdle(ActivityScenario<MainActivity> scenario) throws InterruptedException {
        long deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS;
        while( SystemClock.elapsedRealtime() < deadline ) {
            boolean idle = Boolean.TRUE.equals(getActivityValue(scenario, activity -> {
                Preview preview = activity.getPreview();
                return preview != null && !preview.isTakingPhotoOrOnTimer();
            }));
            if( idle ) {
                return;
            }
            Thread.sleep(50);
        }
        fail("Timed out waiting for capture to return to ready state");
    }

    private interface ActivityReader<T> {
        T read(MainActivity activity);
    }

    private static <T> T getActivityValue(ActivityScenario<MainActivity> scenario, ActivityReader<T> reader) {
        AtomicReference<T> ref = new AtomicReference<>();
        scenario.onActivity(activity -> ref.set(reader.read(activity)));
        return ref.get();
    }
}
