package com.smartpack.kernelmanager.fragments.tools;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.provider.Settings;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.database.tools.profiles.PerAppProfiles;
import com.smartpack.kernelmanager.database.tools.profiles.Profiles;
import com.smartpack.kernelmanager.fragments.DescriptionFragment;
import com.smartpack.kernelmanager.fragments.RecyclerViewFragment;
import com.smartpack.kernelmanager.services.profile.PerAppMonitorService;
import com.smartpack.kernelmanager.utils.Prefs;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.views.dialog.Dialog;
import com.smartpack.kernelmanager.views.recyclerview.CardView;
import com.smartpack.kernelmanager.views.recyclerview.DescriptionView;
import com.smartpack.kernelmanager.views.recyclerview.RecyclerViewItem;
import com.smartpack.kernelmanager.views.recyclerview.SelectView;
import com.smartpack.kernelmanager.views.recyclerview.SwitchView;
import com.smartpack.kernelmanager.views.recyclerview.TitleView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Lets users enable automatic Per-App Profiles and link saved profiles to installed apps.
 */
public class PerAppProfileFragment extends RecyclerViewFragment {

    private DescriptionView mUsagePermView;

    @Override
    protected void init() {
        super.init();
        addViewPagerFragment(DescriptionFragment.newInstance(
                getString(R.string.per_app_profiles),
                getString(R.string.per_app_profiles_summary)));
    }

    @Override
    protected void addItems(List<RecyclerViewItem> items) {
        Activity activity = getActivity();
        if (activity == null) return;

        List<Profiles.ProfileItem> savedProfiles = new Profiles(activity).getAllProfiles();
        List<String> profileNames = new ArrayList<>();
        profileNames.add(getString(R.string.none));
        for (Profiles.ProfileItem p : savedProfiles) {
            if (p.getName() != null && !p.getName().isEmpty()) {
                profileNames.add(p.getName());
            }
        }

        CardView settingsCard = new CardView(activity);
        settingsCard.setTitle(getString(R.string.per_app_profiles));

        SwitchView enableSwitch = new SwitchView();
        enableSwitch.setTitle(getString(R.string.per_app_enable));
        enableSwitch.setSummary(getString(R.string.per_app_enable_summary));
        enableSwitch.setChecked(Prefs.getBoolean(PerAppMonitorService.KEY_ENABLED, false, activity));
        enableSwitch.addOnSwitchListener((switchView, isChecked) -> {
            Activity current = getActivity();
            if (current == null) return;
            if (isChecked && savedProfiles.isEmpty()) {
                switchView.setChecked(false);
                Utils.snackbar(getRootView(), getString(R.string.no_profiles));
                return;
            }
            Prefs.saveBoolean(PerAppMonitorService.KEY_ENABLED, isChecked, current);
            Intent svc = new Intent(current, PerAppMonitorService.class);
            if (isChecked) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    current.startForegroundService(svc);
                } else {
                    current.startService(svc);
                }
            } else {
                current.stopService(svc);
            }
        });
        settingsCard.addItem(enableSwitch);

        SelectView defaultProfileView = new SelectView();
        defaultProfileView.setTitle(getString(R.string.per_app_default_profile));
        defaultProfileView.setSummary(getString(R.string.per_app_default_profile_summary));
        defaultProfileView.setItems(profileNames);
        String savedDefault = Prefs.getString(PerAppMonitorService.KEY_DEFAULT_PROFILE, "", activity);
        defaultProfileView.setItem(savedDefault.isEmpty() ? getString(R.string.none) : savedDefault);
        defaultProfileView.setOnItemSelected((selectView, position, item) -> {
            Activity current = getActivity();
            if (current != null) {
                Prefs.saveString(PerAppMonitorService.KEY_DEFAULT_PROFILE,
                        position == 0 ? "" : item, current);
            }
        });
        settingsCard.addItem(defaultProfileView);

        mUsagePermView = new DescriptionView();
        mUsagePermView.setTitle(getString(R.string.per_app_usage_access));
        updateUsageAccessSummary();
        mUsagePermView.setOnItemClickListener(item -> {
            Activity current = getActivity();
            if (current != null) {
                try {
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                } catch (Exception ignored) {
                }
            }
        });
        settingsCard.addItem(mUsagePermView);

        items.add(settingsCard);

        TitleView appsTitle = new TitleView();
        appsTitle.setText(getString(R.string.per_app_installed_apps));
        items.add(appsTitle);

        PackageManager pm = activity.getPackageManager();
        Intent launcherIntent = new Intent(Intent.ACTION_MAIN, null);
        launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(launcherIntent, 0);
        Collections.sort(apps, (a, b) ->
                a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));

        Map<String, String> mappings = PerAppProfiles.getMappings(activity);
        String selfPkg = activity.getPackageName();

        for (ResolveInfo info : apps) {
            if (info.activityInfo == null) continue;
            final String pkg = info.activityInfo.packageName;
            if (selfPkg.equals(pkg)) continue;

            final String appLabel = info.loadLabel(pm).toString();
            final Drawable icon = info.loadIcon(pm);
            String linked = mappings.get(pkg);

            final DescriptionView appView = new DescriptionView();
            appView.setDrawable(icon);
            appView.setTitle(appLabel);
            appView.setSummary(linked != null ? getString(R.string.per_app_linked, linked)
                    : getString(R.string.per_app_unlinked));
            appView.setOnItemClickListener(item -> {
                Activity current = getActivity();
                if (current == null) return;
                if (savedProfiles.isEmpty()) {
                    Utils.snackbar(getRootView(), getString(R.string.no_profiles));
                    return;
                }
                String[] options = profileNames.toArray(new String[0]);
                new Dialog(current)
                        .setTitle(appLabel)
                        .setItems(options, (dialogInterface, i) -> {
                            String selected = i == 0 ? null : options[i];
                            PerAppProfiles.setProfileForPackage(current, pkg, selected);
                            appView.setSummary(selected != null
                                    ? getString(R.string.per_app_linked, selected)
                                    : getString(R.string.per_app_unlinked));
                        })
                        .show();
            });
            items.add(appView);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateUsageAccessSummary();
    }

    private void updateUsageAccessSummary() {
        Activity activity = getActivity();
        if (mUsagePermView != null && activity != null) {
            boolean granted = PerAppMonitorService.hasUsageStatsPermission(activity);
            mUsagePermView.setSummary(getString(granted
                    ? R.string.per_app_usage_granted
                    : R.string.per_app_usage_needed));
        }
    }
}
