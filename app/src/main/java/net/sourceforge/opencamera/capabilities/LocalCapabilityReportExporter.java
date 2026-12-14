package net.sourceforge.opencamera.capabilities;

import android.content.Context;

import net.sourceforge.opencamera.capabilities.CapabilityReportGenerator.GeneratedReport;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Writes sanitized capability reports strictly to app-private storage (external files/reports
 *  or internal files/reports) without requesting storage permissions or writing into DCIM/media.
 */
public final class LocalCapabilityReportExporter {
    public static final String REPORTS_SUBDIR = "reports";
    public static final String LATEST_JSON_FILENAME = "capabilities_report_latest.json";
    public static final String LATEST_TXT_FILENAME = "capabilities_report_latest.txt";

    private LocalCapabilityReportExporter() {
    }

    public static final class ExportResult {
        public final File jsonFile;
        public final File textFile;
        public final String displayLabel;

        public ExportResult(File jsonFile, File textFile, String displayLabel) {
            this.jsonFile = jsonFile;
            this.textFile = textFile;
            this.displayLabel = displayLabel;
        }
    }

    public static String nowUtcIso() {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return fmt.format(new Date());
    }

    public static File getReportsDirectory(Context context) {
        Context app = context.getApplicationContext();
        File base = app.getExternalFilesDir(null);
        if( base == null ) {
            base = app.getFilesDir();
        }
        File dir = new File(base, REPORTS_SUBDIR);
        if( !dir.exists() ) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static ExportResult export(Context context, GeneratedReport report) throws IOException {
        if( report == null ) {
            throw new IllegalArgumentException("report must not be null");
        }
        File dir = getReportsDirectory(context);
        if( !dir.exists() && !dir.mkdirs() ) {
            throw new IOException("Unable to create app-private reports directory");
        }
        File jsonFile = new File(dir, LATEST_JSON_FILENAME);
        File textFile = new File(dir, LATEST_TXT_FILENAME);
        writeUtf8(jsonFile, report.jsonText);
        writeUtf8(textFile, report.summaryText);
        return new ExportResult(jsonFile, textFile, LATEST_JSON_FILENAME);
    }

    private static void writeUtf8(File target, String content) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(target)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            fos.flush();
        }
    }
}
