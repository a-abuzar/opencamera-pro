package net.sourceforge.opencamera;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import net.sourceforge.opencamera.capabilities.AndroidCapabilityDiscoverySource;
import net.sourceforge.opencamera.capabilities.CapabilityEnumerator;
import net.sourceforge.opencamera.capabilities.CapabilityReportGenerator;
import net.sourceforge.opencamera.capabilities.CapabilityReportGenerator.GeneratedReport;
import net.sourceforge.opencamera.capabilities.DeviceCapabilitySnapshot;
import net.sourceforge.opencamera.capabilities.LocalCapabilityReportExporter;
import net.sourceforge.opencamera.capabilities.LocalCapabilityReportExporter.ExportResult;
import net.sourceforge.opencamera.capabilities.SharedPreferencesVerificationStore;
import net.sourceforge.opencamera.capabilities.VerificationRegistry;
import net.sourceforge.opencamera.capabilities.VerificationRegistry.CombinationRecord;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Read-only screen presenting discovered hardware capabilities, conservative default profile,
 *  capture verification matrix, and explicit local report export into app-private storage.
 */
public class CapabilityReportActivity extends AppCompatActivity {
    public static final String EXTRA_USE_CAMERA2 = "capability_use_camera2";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextView statusView;
    private TextView bodyView;
    private Button exportButton;
    private Button copyButton;

    private volatile DeviceCapabilitySnapshot currentSnapshot;
    private volatile GeneratedReport currentReport;
    private volatile ExportResult lastExportResult;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        setContentView(R.layout.activity_capability_report);

        View root = findViewById(R.id.capability_report_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int padPx = Math.round(16 * getResources().getDisplayMetrics().density);
            v.setPadding(insets.left + padPx, insets.top + padPx, insets.right + padPx, insets.bottom + padPx);
            return WindowInsetsCompat.CONSUMED;
        });

        statusView = findViewById(R.id.capability_report_status);
        bodyView = findViewById(R.id.capability_report_body);
        exportButton = findViewById(R.id.btn_export_report);
        copyButton = findViewById(R.id.btn_copy_report);
        Button closeButton = findViewById(R.id.btn_close_report);

        exportButton.setEnabled(false);
        copyButton.setEnabled(false);

        closeButton.setOnClickListener(v -> finish());
        exportButton.setOnClickListener(v -> triggerExport());
        copyButton.setOnClickListener(v -> copySummaryToClipboard());

        loadCapabilitiesAsync();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void loadCapabilitiesAsync() {
        final boolean useCamera2 = resolveUsingCamera2Pref();
        executor.submit(() -> {
            AndroidCapabilityDiscoverySource source = new AndroidCapabilityDiscoverySource(this, useCamera2, null);
            DeviceCapabilitySnapshot snapshot = CapabilityEnumerator.enumerate(source);
            VerificationRegistry registry = new VerificationRegistry(new SharedPreferencesVerificationStore(this));
            List<CombinationRecord> matrix = registry.buildMatrix(snapshot);
            GeneratedReport report = CapabilityReportGenerator.generate(
                    snapshot, matrix, LocalCapabilityReportExporter.nowUtcIso());
            runOnUiThread(() -> {
                if( isDestroyed() || isFinishing() ) {
                    return;
                }
                currentSnapshot = snapshot;
                currentReport = report;
                bodyView.setText(report.summaryText);
                statusView.setText(getString(
                        R.string.capability_report_ready_fmt,
                        snapshot.discoveryStatus,
                        report.passedCount,
                        report.failedCount,
                        report.pendingCount,
                        report.blockedCount));
                exportButton.setEnabled(true);
                copyButton.setEnabled(true);
            });
        });
    }

    private boolean resolveUsingCamera2Pref() {
        if( getIntent() != null && getIntent().hasExtra(EXTRA_USE_CAMERA2) ) {
            return getIntent().getBooleanExtra(EXTRA_USE_CAMERA2, true);
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        String api = prefs.getString(PreferenceKeys.CameraAPIPreferenceKey, "preference_camera_api_camera2");
        return "preference_camera_api_camera2".equals(api);
    }

    private void triggerExport() {
        final GeneratedReport report = currentReport;
        if( report == null ) {
            return;
        }
        exportButton.setEnabled(false);
        executor.submit(() -> {
            try {
                ExportResult result = LocalCapabilityReportExporter.export(this, report);
                lastExportResult = result;
                runOnUiThread(() -> {
                    if( isDestroyed() || isFinishing() ) {
                        return;
                    }
                    exportButton.setEnabled(true);
                    statusView.setText(getString(R.string.capability_report_exported_fmt, result.displayLabel));
                });
            }
            catch(Exception e) {
                runOnUiThread(() -> {
                    if( isDestroyed() || isFinishing() ) {
                        return;
                    }
                    exportButton.setEnabled(true);
                    statusView.setText(R.string.capability_report_export_failed);
                });
            }
        });
    }

    private void copySummaryToClipboard() {
        GeneratedReport report = currentReport;
        if( report == null ) {
            return;
        }
        ClipboardManager clipboard = (ClipboardManager)getSystemService(Activity.CLIPBOARD_SERVICE);
        if( clipboard != null ) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Open Camera Pro Capabilities", report.summaryText));
            statusView.setText(R.string.capability_report_copied);
        }
    }

    public DeviceCapabilitySnapshot getCurrentSnapshot() {
        return currentSnapshot;
    }

    public GeneratedReport getCurrentReport() {
        return currentReport;
    }

    public ExportResult getLastExportResult() {
        return lastExportResult;
    }
}
