// SPDX-License-Identifier: Apache-2.0

package com.android.pluskey;

import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.PreferenceDataStore;

import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import java.util.List;

public class PlusKeyFragment extends SettingsBasePreferenceFragment {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        ContentResolver cr = requireContext().getContentResolver();
        getPreferenceManager().setPreferenceDataStore(new PreferenceDataStore() {
            @Override
            public void putString(String key, String value) {
                Settings.Secure.putString(cr, key, value);
            }

            @Override
            public String getString(String key, String defValue) {
                String value = Settings.Secure.getString(cr, key);
                return value != null ? value : defValue;
            }
        });
        setPreferencesFromResource(R.xml.pluskey_settings, rootKey);

        PackageManager pm = requireContext().getPackageManager();
        List<ResolveInfo> apps = pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        apps.sort(new ResolveInfo.DisplayNameComparator(pm));
        ListPreference app = findPreference(KeyHandler.KEY_APP);
        app.setEntries(apps.stream().map(r -> r.loadLabel(pm)).toArray(CharSequence[]::new));
        app.setEntryValues(apps.stream().map(r -> r.activityInfo.packageName)
                .toArray(CharSequence[]::new));

        ListPreference action = findPreference(KeyHandler.KEY_ACTION);
        app.setVisible(KeyHandler.ACTION_APP.equals(action.getValue()));
        action.setOnPreferenceChangeListener((p, v) -> {
            app.setVisible(KeyHandler.ACTION_APP.equals(v));
            return true;
        });
    }
}
