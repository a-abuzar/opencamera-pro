package net.sourceforge.opencamera.capabilities;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** SharedPreferences-backed Store for VerificationRegistry.
 *  Isolated in its own preference file ("opencamerapro_cap_verification") so it never
 *  mutates user camera preferences and never stores serials, GPS, paths, or media.
 */
public final class SharedPreferencesVerificationStore implements VerificationRegistry.Store {
    private static final String PREF_FILE = "opencamerapro_cap_verification";
    private static final String KEY_PIPELINE_STAMP = "pipeline_stamp";
    private static final String PREFIX_OUTCOME = "out__";

    private final SharedPreferences prefs;

    public SharedPreferencesVerificationStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE);
    }

    @Override
    public String getPipelineStamp() {
        return prefs.getString(KEY_PIPELINE_STAMP, "");
    }

    @Override
    public void setPipelineStamp(String stamp) {
        prefs.edit().putString(KEY_PIPELINE_STAMP, CapabilityModels.nonNullOrEmpty(stamp)).apply();
    }

    @Override
    public Map<String, VerificationRegistry.StoredOutcome> loadAllOutcomes() {
        Map<String, VerificationRegistry.StoredOutcome> out = new LinkedHashMap<>();
        Map<String, ?> all = prefs.getAll();
        if( all == null ) {
            return Collections.emptyMap();
        }
        for(Map.Entry<String, ?> entry : all.entrySet()) {
            String k = entry.getKey();
            if( k == null || !k.startsWith(PREFIX_OUTCOME) || !(entry.getValue() instanceof String) ) {
                continue;
            }
            String recordKey = k.substring(PREFIX_OUTCOME.length());
            VerificationRegistry.StoredOutcome parsed = decode((String)entry.getValue());
            if( parsed != null ) {
                out.put(recordKey, parsed);
            }
        }
        return Collections.unmodifiableMap(out);
    }

    @Override
    public void saveOutcome(String key, VerificationRegistry.StoredOutcome outcome) {
        if( key == null || outcome == null ) {
            return;
        }
        prefs.edit().putString(PREFIX_OUTCOME + key, encode(outcome)).apply();
    }

    @Override
    public void clearAll() {
        prefs.edit().clear().apply();
    }

    private static String encode(VerificationRegistry.StoredOutcome o) {
        return (o.passed ? "1" : "0") + "\n" + safeLine(o.stamp) + "\n" + safeLine(o.detail);
    }

    private static VerificationRegistry.StoredOutcome decode(String raw) {
        if( raw == null || raw.isEmpty() ) {
            return null;
        }
        String[] parts = raw.split("\n", 3);
        if( parts.length < 2 ) {
            return null;
        }
        boolean passed = "1".equals(parts[0]);
        String stamp = parts[1];
        String detail = parts.length >= 3 ? parts[2] : "";
        return new VerificationRegistry.StoredOutcome(passed, detail, stamp);
    }

    private static String safeLine(String s) {
        return s == null ? "" : s.replace('\n', ' ').replace('\r', ' ');
    }
}
