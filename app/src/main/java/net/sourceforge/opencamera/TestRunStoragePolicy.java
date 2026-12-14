package net.sourceforge.opencamera;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Pure-Java policy for isolating default personal captures and run-scoped test storage.
 *  Ensures test runs save under DCIM/OpenCameraProTest/<run-id> without altering user
 *  preferences, and prevents cleanup from deleting any URI or file outside the active run.
 */
public final class TestRunStoragePolicy {
    public static final String DEFAULT_PERSONAL_FOLDER = "OpenCameraPro";
    public static final String TEST_ROOT_FOLDER = "OpenCameraProTest";
    public static final String DCIM_BASE = "DCIM";

    private static final Pattern RUN_ID_PATTERN = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_-]{2,63}$");

    private TestRunStoragePolicy() {
    }

    /** Validates a single-segment test run identifier (no slashes, spaces, or traversal).
     */
    public static String validateRunId(String runId) {
        if( runId == null || !RUN_ID_PATTERN.matcher(runId).matches() ) {
            throw new IllegalArgumentException("Invalid test run id: " + runId);
        }
        return runId;
    }

    /** Returns the DCIM-relative save folder name for a test run: OpenCameraProTest/<run-id>.
     */
    public static String buildTestSaveFolder(String runId) {
        return TEST_ROOT_FOLDER + "/" + validateRunId(runId);
    }

    /** Returns the MediaStore RELATIVE_PATH directory for a test run: DCIM/OpenCameraProTest/<run-id>.
     */
    public static String buildTestRelativePath(String runId) {
        return DCIM_BASE + "/" + buildTestSaveFolder(runId);
    }

    /** Resolves the effective save location folder without mutating stored user preferences.
     *  An active test run overrides user and SAF locations to OpenCameraProTest/<run-id>.
     *  Otherwise user-chosen values (including "" for DCIM root) are preserved, and null
     *  falls back to OpenCameraPro.
     */
    public static String resolveSaveLocation(String storedPreference, String activeTestRunId) {
        if( activeTestRunId != null ) {
            return buildTestSaveFolder(activeTestRunId);
        }
        if( storedPreference != null ) {
            return storedPreference;
        }
        return DEFAULT_PERSONAL_FOLDER;
    }

    /** Normalizes a relative path using forward slashes and rejects traversal segments.
     *  Returns null for null inputs or paths containing "." / ".." segments.
     */
    static String normalizeRelativeDir(String rawPath) {
        if( rawPath == null ) {
            return null;
        }
        String normalized = rawPath.replace('\\', '/').trim();
        while( normalized.startsWith("/") ) {
            normalized = normalized.substring(1);
        }
        while( normalized.endsWith("/") ) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if( normalized.isEmpty() ) {
            return null;
        }
        String[] parts = normalized.split("/");
        for(String part : parts) {
            if( part.isEmpty() || ".".equals(part) || "..".equals(part) ) {
                return null;
            }
        }
        return String.join("/", parts);
    }

    /** Checks whether a MediaStore RELATIVE_PATH lies strictly inside DCIM/OpenCameraProTest/<run-id>.
     */
    public static boolean isRelativePathInRun(String relativePath, String runId) {
        String expectedDir = buildTestRelativePath(runId);
        String normalized = normalizeRelativeDir(relativePath);
        if( normalized == null ) {
            return false;
        }
        return normalized.equals(expectedDir) || normalized.startsWith(expectedDir + "/");
    }

    /** Checks whether a filesystem path lies strictly inside <dcimRoot>/OpenCameraProTest/<run-id>/.
     */
    public static boolean isFilePathInRun(String filePath, String dcimRootPath, String runId) {
        if( filePath == null || dcimRootPath == null ) {
            return false;
        }
        String validRunId = validateRunId(runId);
        String normFile = normalizeFilesystemPath(filePath);
        String normRoot = normalizeFilesystemPath(dcimRootPath);
        if( normFile == null || normRoot == null ) {
            return false;
        }
        String expectedPrefix = normRoot + "/" + TEST_ROOT_FOLDER + "/" + validRunId + "/";
        return normFile.startsWith(expectedPrefix) && normFile.length() > expectedPrefix.length();
    }

    private static String normalizeFilesystemPath(String rawPath) {
        String trimmed = rawPath.replace('\\', '/').trim();
        if( trimmed.isEmpty() ) {
            return null;
        }
        boolean absoluteUnix = trimmed.startsWith("/");
        StringBuilder out = new StringBuilder();
        if( absoluteUnix ) {
            out.append('/');
        }
        String[] segments = trimmed.split("/");
        boolean first = true;
        for(int i = 0; i < segments.length; i++) {
            String seg = segments[i];
            if( seg.isEmpty() ) {
                continue;
            }
            if( ".".equals(seg) || "..".equals(seg) ) {
                return null;
            }
            if( !first ) {
                out.append('/');
            }
            else if( i == 0 && seg.length() == 2 && seg.charAt(1) == ':' ) {
                seg = seg.toUpperCase(Locale.ROOT);
            }
            out.append(seg);
            first = false;
        }
        String res = out.toString();
        return res.isEmpty() || "/".equals(res) ? null : res;
    }

    /** Immutable representation of a candidate media row/file for run-scoped cleanup checks.
     */
    public static final class MediaEntry {
        public final String uriString;
        public final String displayName;
        public final String relativePath;
        public final String filePath;

        public MediaEntry(String uriString, String displayName, String relativePath, String filePath) {
            this.uriString = uriString;
            this.displayName = displayName;
            this.relativePath = relativePath;
            this.filePath = filePath;
        }
    }

    /** Partitioned cleanup plan distinguishing run-owned deletable entries from blocked ones.
     */
    public static final class CleanupPlan {
        public final List<MediaEntry> allowed;
        public final List<MediaEntry> blocked;

        CleanupPlan(List<MediaEntry> allowed, List<MediaEntry> blocked) {
            this.allowed = Collections.unmodifiableList(allowed);
            this.blocked = Collections.unmodifiableList(blocked);
        }
    }

    /** Tracks exact URIs created by a single test run and enforces run-boundary cleanup rules.
     */
    public static final class RunMediaTracker {
        private final String runId;
        private final Set<String> trackedUris = new LinkedHashSet<>();

        public RunMediaTracker(String runId) {
            this.runId = validateRunId(runId);
        }

        public String getRunId() {
            return runId;
        }

        public String getSaveFolder() {
            return buildTestSaveFolder(runId);
        }

        public String getRelativePath() {
            return buildTestRelativePath(runId);
        }

        public synchronized void recordCreatedUri(String uriString) {
            if( uriString == null || uriString.trim().isEmpty() ) {
                throw new IllegalArgumentException("Tracked URI must be non-empty");
            }
            trackedUris.add(uriString);
        }

        public synchronized boolean isTrackedUri(String uriString) {
            return uriString != null && trackedUris.contains(uriString);
        }

        public synchronized Set<String> getTrackedUris() {
            return Collections.unmodifiableSet(new LinkedHashSet<>(trackedUris));
        }

        /** Returns true only if the entry's URI was explicitly created by this run AND all
         *  available storage location metadata resolves inside this run's folder.
         */
        public boolean canDelete(MediaEntry entry, String dcimRootPath) {
            if( entry == null || !isTrackedUri(entry.uriString) ) {
                return false;
            }
            boolean hasRelative = entry.relativePath != null && !entry.relativePath.trim().isEmpty();
            boolean hasFile = entry.filePath != null && !entry.filePath.trim().isEmpty();
            if( !hasRelative && !hasFile ) {
                return false;
            }
            if( hasRelative && !isRelativePathInRun(entry.relativePath, runId) ) {
                return false;
            }
            if( hasFile && !isFilePathInRun(entry.filePath, dcimRootPath, runId) ) {
                return false;
            }
            return true;
        }

        /** Separates candidate entries into allowed deletions and blocked entries.
         */
        public CleanupPlan planCleanup(Collection<MediaEntry> candidates, String dcimRootPath) {
            List<MediaEntry> allowed = new ArrayList<>();
            List<MediaEntry> blocked = new ArrayList<>();
            if( candidates != null ) {
                for(MediaEntry entry : candidates) {
                    if( canDelete(entry, dcimRootPath) ) {
                        allowed.add(entry);
                    }
                    else {
                        blocked.add(entry);
                    }
                }
            }
            return new CleanupPlan(allowed, blocked);
        }
    }
}
