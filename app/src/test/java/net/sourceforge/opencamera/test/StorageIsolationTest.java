package net.sourceforge.opencamera.test;

import net.sourceforge.opencamera.SaveLocationHandler;
import net.sourceforge.opencamera.StorageUtils;
import net.sourceforge.opencamera.TestRunStoragePolicy;
import net.sourceforge.opencamera.TestRunStoragePolicy.CleanupPlan;
import net.sourceforge.opencamera.TestRunStoragePolicy.MediaEntry;
import net.sourceforge.opencamera.TestRunStoragePolicy.RunMediaTracker;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

/** Unit tests for 01c storage isolation defaults and run-scoped cleanup protection.
 */
public class StorageIsolationTest {
    private static final String DCIM_ROOT = "/storage/emulated/0/DCIM";

    @Test
    public void testDefaultsAndUserLocationPreservation() {
        assertEquals("OpenCameraPro", StorageUtils.DEFAULT_SAVE_FOLDER);
        assertEquals("OpenCameraPro", TestRunStoragePolicy.resolveSaveLocation(null, null));
        assertEquals("CustomAlbum", TestRunStoragePolicy.resolveSaveLocation("CustomAlbum", null));
        assertEquals("Travel/2026", TestRunStoragePolicy.resolveSaveLocation("Travel/2026", null));
        assertEquals("", TestRunStoragePolicy.resolveSaveLocation("", null));

        assertEquals(
                "OpenCameraProTest/run_20261214_01",
                TestRunStoragePolicy.resolveSaveLocation("CustomAlbum", "run_20261214_01")
        );
        assertEquals(
                "DCIM/OpenCameraProTest/run_20261214_01",
                TestRunStoragePolicy.buildTestRelativePath("run_20261214_01")
        );

        assertEquals(
                new SaveLocationHandler.CheckSaveLocationResult(true, null),
                SaveLocationHandler.checkSaveLocation("OpenCameraPro")
        );
        assertEquals(
                new SaveLocationHandler.CheckSaveLocationResult(true, null),
                SaveLocationHandler.checkSaveLocation("OpenCameraProTest/run_20261214_01")
        );
        assertEquals(
                new SaveLocationHandler.CheckSaveLocationResult(false, "OpenCameraPro"),
                SaveLocationHandler.checkSaveLocation("/storage/emulated/0/DCIM/OpenCameraPro", DCIM_ROOT)
        );
    }

    @Test
    public void testInvalidRunIdsRejected() {
        String[] invalidIds = new String[]{
                null, "", "ab", "run/1", "run\\1", "../escape", "run 1", "run*1", ".hidden"
        };
        for(String bad : invalidIds) {
            try {
                TestRunStoragePolicy.validateRunId(bad);
                fail("Expected IllegalArgumentException for run id: " + bad);
            }
            catch(IllegalArgumentException expected) {
                // expected
            }
        }
    }

    @Test
    public void testCleanupBlocksUrisOutsideCurrentRunEvenWithDuplicateFilenames() {
        String runId = "run_20261214_01";
        RunMediaTracker tracker = new RunMediaTracker(runId);
        String duplicateName = "IMG_20261214_120000.jpg";

        String ownUri = "content://media/external_primary/images/media/101";
        String ownSubdirUri = "content://media/external_primary/images/media/102";
        String untrackedInRunUri = "content://media/external_primary/images/media/103";
        String personalProUri = "content://media/external_primary/images/media/104";
        String upstreamOpenCameraUri = "content://media/external_primary/images/media/105";
        String samsungCameraUri = "content://media/external_primary/images/media/106";
        String siblingRunPrefixUri = "content://media/external_primary/images/media/107";
        String traversalUri = "content://media/external_primary/images/media/108";
        String missingPathUri = "content://media/external_primary/images/media/109";

        // Even if buggy caller logic accidentally registered external URIs, gate 2 must block them.
        tracker.recordCreatedUri(ownUri);
        tracker.recordCreatedUri(ownSubdirUri);
        tracker.recordCreatedUri(personalProUri);
        tracker.recordCreatedUri(upstreamOpenCameraUri);
        tracker.recordCreatedUri(samsungCameraUri);
        tracker.recordCreatedUri(siblingRunPrefixUri);
        tracker.recordCreatedUri(traversalUri);
        tracker.recordCreatedUri(missingPathUri);

        List<MediaEntry> candidates = Arrays.asList(
                new MediaEntry(
                        ownUri,
                        duplicateName,
                        "DCIM/OpenCameraProTest/" + runId + "/",
                        DCIM_ROOT + "/OpenCameraProTest/" + runId + "/" + duplicateName
                ),
                new MediaEntry(
                        ownSubdirUri,
                        duplicateName,
                        "DCIM/OpenCameraProTest/" + runId + "/burst",
                        null
                ),
                new MediaEntry(
                        untrackedInRunUri,
                        duplicateName,
                        "DCIM/OpenCameraProTest/" + runId + "/",
                        DCIM_ROOT + "/OpenCameraProTest/" + runId + "/" + duplicateName
                ),
                new MediaEntry(
                        personalProUri,
                        duplicateName,
                        "DCIM/OpenCameraPro/",
                        DCIM_ROOT + "/OpenCameraPro/" + duplicateName
                ),
                new MediaEntry(
                        upstreamOpenCameraUri,
                        duplicateName,
                        "DCIM/OpenCamera/",
                        DCIM_ROOT + "/OpenCamera/" + duplicateName
                ),
                new MediaEntry(
                        samsungCameraUri,
                        duplicateName,
                        "DCIM/Camera/",
                        DCIM_ROOT + "/Camera/" + duplicateName
                ),
                new MediaEntry(
                        siblingRunPrefixUri,
                        duplicateName,
                        "DCIM/OpenCameraProTest/" + runId + "0/",
                        DCIM_ROOT + "/OpenCameraProTest/" + runId + "0/" + duplicateName
                ),
                new MediaEntry(
                        traversalUri,
                        duplicateName,
                        "DCIM/OpenCameraProTest/" + runId + "/../OpenCameraPro/",
                        DCIM_ROOT + "/OpenCameraProTest/" + runId + "/../OpenCameraPro/" + duplicateName
                ),
                new MediaEntry(
                        missingPathUri,
                        duplicateName,
                        null,
                        ""
                )
        );

        CleanupPlan plan = tracker.planCleanup(candidates, DCIM_ROOT);
        assertEquals(2, plan.allowed.size());
        assertEquals(ownUri, plan.allowed.get(0).uriString);
        assertEquals(ownSubdirUri, plan.allowed.get(1).uriString);

        assertEquals(7, plan.blocked.size());
        for(MediaEntry blocked : plan.blocked) {
            assertNotEquals(ownUri, blocked.uriString);
            assertNotEquals(ownSubdirUri, blocked.uriString);
        }
    }

    @Test
    public void testLegacyFilePathContainmentRejectsPrefixAndMismatch() {
        String runId = "run_alpha";
        RunMediaTracker tracker = new RunMediaTracker(runId);
        String legacyUri = "file:///storage/emulated/0/DCIM/OpenCameraProTest/run_alpha/IMG_1.jpg";
        String prefixTrickUri = "file:///storage/emulated/0/DCIM/OpenCameraProTest/run_alpha_2/IMG_1.jpg";
        String mismatchedPathUri = "content://media/external/images/media/555";

        tracker.recordCreatedUri(legacyUri);
        tracker.recordCreatedUri(prefixTrickUri);
        tracker.recordCreatedUri(mismatchedPathUri);

        assertTrue(tracker.canDelete(
                new MediaEntry(legacyUri, "IMG_1.jpg", null, DCIM_ROOT + "/OpenCameraProTest/run_alpha/IMG_1.jpg"),
                DCIM_ROOT
        ));
        assertFalse(tracker.canDelete(
                new MediaEntry(prefixTrickUri, "IMG_1.jpg", null, DCIM_ROOT + "/OpenCameraProTest/run_alpha_2/IMG_1.jpg"),
                DCIM_ROOT
        ));
        // If relativePath claims this run but actual filePath points outside, block deletion.
        assertFalse(tracker.canDelete(
                new MediaEntry(mismatchedPathUri, "IMG_1.jpg", "DCIM/OpenCameraProTest/run_alpha/", DCIM_ROOT + "/OpenCameraPro/IMG_1.jpg"),
                DCIM_ROOT
        ));
    }
}
