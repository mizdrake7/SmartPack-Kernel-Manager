/*
 * Copyright (C) 2015-2016 Willi Ye <williye97@gmail.com>
 *
 * This file is part of Kernel Adiutor.
 *
 * Kernel Adiutor is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Kernel Adiutor is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Kernel Adiutor.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package com.smartpack.kernelmanager.fragments.statistics;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.SystemClock;
import android.view.Menu;
import android.view.MenuItem;

import androidx.core.content.ContextCompat;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.activities.LaunchFragmentActivity;
import com.smartpack.kernelmanager.activities.OverallActivity;
import com.smartpack.kernelmanager.fragments.DescriptionFragment;
import com.smartpack.kernelmanager.fragments.RecyclerViewFragment;
import com.smartpack.kernelmanager.fragments.kernel.BatteryFragment;
import com.smartpack.kernelmanager.fragments.kernel.CPUFragment;
import com.smartpack.kernelmanager.fragments.kernel.GPUFragment;
import com.smartpack.kernelmanager.fragments.kernel.IOFragment;
import com.smartpack.kernelmanager.fragments.kernel.VMFragment;
import com.smartpack.kernelmanager.utils.Common;
import com.smartpack.kernelmanager.utils.Device;
import com.smartpack.kernelmanager.utils.Prefs;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.ViewUtils;
import com.smartpack.kernelmanager.utils.kernel.battery.Battery;
import com.smartpack.kernelmanager.utils.kernel.cpu.CPUFreq;
import com.smartpack.kernelmanager.utils.kernel.gpu.GPUFreq;
import com.smartpack.kernelmanager.utils.kernel.io.IO;
import com.smartpack.kernelmanager.views.recyclerview.CardView;
import com.smartpack.kernelmanager.views.recyclerview.CircularProgressView;
import com.smartpack.kernelmanager.views.recyclerview.MultiItemsView;
import com.smartpack.kernelmanager.views.recyclerview.MultiStatsView;
import com.smartpack.kernelmanager.views.recyclerview.RecyclerViewItem;
import com.smartpack.kernelmanager.views.recyclerview.overallstatistics.OverallStatsView;
import com.smartpack.kernelmanager.views.recyclerview.overallstatistics.TemperatureView;

import java.util.List;

/**
 * Created by willi on 19.04.16.
 */
public class OverallFragment extends RecyclerViewFragment {

    private static final String KEY_SHOW_CPU_GOV = "overall_show_cpu_gov";
    private static final String KEY_SHOW_GPU_GOV = "overall_show_gpu_gov";
    private static final String KEY_SHOW_IO_STATS = "overall_show_io_stats";

    private double mBatteryRaw;

    private Device.MemInfo mMemInfo;

    private CPUFreq mCPUFreq;
    private GPUFreq mGPUFreq;
    private IO mIO;

    private Integer mGPUCurFreqMhz;
    private String mCPUCurFreqText;
    private String mCpuGovernorText, mGpuGovernorText, mIoSchedulerText;
    private int mCpuLoadPercent = -1, mGpuLoadPercent = -1, mIoLoadPercent = -1;
    private long[] mPrevCpuCounters;
    private long mPrevDiskIoMs = -1L, mPrevDiskWallMs = -1L;

    private boolean mShowCpuGov = true, mShowGpuGov = true, mShowIoStats = true;

    private MultiStatsView mUpTime, mBatteryInfo;
    private CircularProgressView mVM;

    private OverallStatsView mOverallStats;

    private String mDeviceToatlTime, mDeviceAwakeTime, mDeviceDeepsleepTime;
    private String mBatteryChargingStatus, mBatteryInfoTile;
    private int mBatteryVolt, mBatteryLevel, mMemTotal, mMemFree, mSwapTotal, mSwapFree,
            mAwakePercentage, mDeepSleepPercentage;

    private TemperatureView mTemperature;

    @Override
    protected void init() {
        super.init();

        mCPUFreq = CPUFreq.getInstance(getActivity());
        mGPUFreq = GPUFreq.getInstance();
        mIO = IO.getInstance();
        mMemInfo = Device.MemInfo.getInstance();

        Activity activity = getActivity();
        if (activity != null) {
            mShowCpuGov = Prefs.getBoolean(KEY_SHOW_CPU_GOV, true, activity);
            mShowGpuGov = Prefs.getBoolean(KEY_SHOW_GPU_GOV, true, activity);
            mShowIoStats = Prefs.getBoolean(KEY_SHOW_IO_STATS, true, activity);
        }

        addViewPagerFragment(DescriptionFragment.newInstance(getString(R.string.overall),
                getString(R.string.overall_summary)));
    }

    @Override
    protected void addItems(List<RecyclerViewItem> items) {
        statsInit(items);
    }

    @SuppressLint("UseCompatLoadingForDrawables")
    private void statsInit(List<RecyclerViewItem> items) {
        final Activity activity = getActivity();
        if (activity == null || !isAdded()) {
            return;
        }

        CardView cardView = new CardView(activity);
        cardView.setDrawable(ViewUtils.getColoredIcon(R.drawable.ic_chart, activity));
        cardView.setTitle(activity.getString(R.string.overall) + " " + activity.getString(R.string.statistics));
        cardView.setOnMenuListener((cardView1, popupMenu) -> {
            Menu menu = popupMenu.getMenu();
            menu.add(Menu.NONE, 0, Menu.NONE, activity.getString(R.string.more));
            MenuItem cpuGovItem = menu.add(Menu.NONE, 1, Menu.NONE, activity.getString(R.string.show_cpu_governor))
                    .setCheckable(true).setChecked(mShowCpuGov);
            MenuItem gpuGovItem = menu.add(Menu.NONE, 2, Menu.NONE, activity.getString(R.string.show_gpu_governor))
                    .setCheckable(true).setChecked(mShowGpuGov);
            MenuItem ioItem = menu.add(Menu.NONE, 3, Menu.NONE, activity.getString(R.string.show_io_stats))
                    .setCheckable(true).setChecked(mShowIoStats);
            popupMenu.setOnMenuItemClickListener(item -> {
                Activity current = getActivity();
                if (!isAdded() || current == null) return false;
                switch (item.getItemId()) {
                    case 0:
                        Intent intent = new Intent(current, OverallActivity.class);
                        startActivity(intent);
                        return true;
                    case 1:
                        mShowCpuGov = !mShowCpuGov;
                        cpuGovItem.setChecked(mShowCpuGov);
                        Prefs.saveBoolean(KEY_SHOW_CPU_GOV, mShowCpuGov, current);
                        if (mOverallStats != null) mOverallStats.setShowCpuGovernor(mShowCpuGov);
                        return true;
                    case 2:
                        mShowGpuGov = !mShowGpuGov;
                        gpuGovItem.setChecked(mShowGpuGov);
                        Prefs.saveBoolean(KEY_SHOW_GPU_GOV, mShowGpuGov, current);
                        if (mOverallStats != null) mOverallStats.setShowGpuGovernor(mShowGpuGov);
                        return true;
                    case 3:
                        mShowIoStats = !mShowIoStats;
                        ioItem.setChecked(mShowIoStats);
                        Prefs.saveBoolean(KEY_SHOW_IO_STATS, mShowIoStats, current);
                        if (mOverallStats != null) mOverallStats.setShowIoStats(mShowIoStats);
                        return true;
                    default:
                        return false;
                }
            });
        });
        mOverallStats = new OverallStatsView();
        boolean showGpu = mGPUFreq.hasCurFreq() || mGPUFreq.hasBusy() || mGPUFreq.hasGovernor();
        mOverallStats.setShowGpu(showGpu);
        mOverallStats.setShowCpuGovernor(mShowCpuGov);
        mOverallStats.setShowGpuGovernor(mShowGpuGov);
        mOverallStats.setShowIoStats(mShowIoStats && mIO != null && mIO.supported());
        mOverallStats.setOnCpuClickListener(v -> {
            Common.setSelectedFragment(new CPUFragment());
            switchFragment();
        });
        if (showGpu) {
            mOverallStats.setOnGpuClickListener(v -> {
                Common.setSelectedFragment(new GPUFragment());
                switchFragment();
            });
        }
        if (mIO != null && mIO.supported()) {
            mOverallStats.setOnIoClickListener(v -> {
                Common.setSelectedFragment(new IOFragment());
                switchFragment();
            });
        }
        cardView.addItem(mOverallStats);

        mTemperature = new TemperatureView();
        mTemperature.setFullSpan(true);
        cardView.addItem(mTemperature);
        items.add(cardView);

        CardView device = new CardView(activity);
        device.setDrawable(ViewUtils.getColoredIcon(R.drawable.ic_device, activity));
        device.setTitle(Device.getModel());
        device.setOnMenuListener((device1, popupMenu) -> {
            Menu menu = popupMenu.getMenu();
            menu.add(Menu.NONE, 0, Menu.NONE, activity.getString(R.string.more));

            popupMenu.setOnMenuItemClickListener(item -> {
                Common.setSelectedFragment(new DeviceFragment());
                switchFragment();
                return false;
            });
        });
        mUpTime = new MultiStatsView();
        mUpTime.setTitle(activity.getString(R.string.device) + " " + activity.getString(R.string.uptime));
        device.addItem(mUpTime);
        items.add(device);

        if (Battery.haschargingstatus() || Battery.hasBatteryVoltage()) {
            CardView battery = new CardView(activity);
            battery.setDrawable(ViewUtils.getColoredIcon(R.drawable.ic_battery, activity));
            battery.setTitle(activity.getString(R.string.battery));
            Battery batteryHelper = Battery.getInstance(activity);
            if (batteryHelper.supported()) {
                battery.setOnMenuListener((battery1, popupMenu) -> {
                    Menu menu = popupMenu.getMenu();
                    menu.add(Menu.NONE, 0, Menu.NONE, activity.getString(R.string.more));

                    popupMenu.setOnMenuItemClickListener(item -> {
                        Common.setSelectedFragment(new BatteryFragment());
                        switchFragment();
                        return false;
                    });
                });
            }

            mBatteryInfo = new MultiStatsView();
            mBatteryInfo.setTitle(("Health: ") + Battery.BatteryHealth());
            if (batteryHelper.hasCapacity()) {
                mBatteryInfo.setStatsTwo(activity.getString(R.string.capacity) + ": "
                        + batteryHelper.getCapacity() + activity.getString(R.string.mah));
            }
            if (Utils.isPackageInstalled("com.paget96.batteryguru")) {
                mBatteryInfo.setIcon(ContextCompat.getDrawable(activity, R.drawable.ic_batteryguru));
                mBatteryInfo.setOnItemClickListener(v -> {
                    Activity current = getActivity();
                    if (current != null) {
                        Intent launchIntent = current.getPackageManager()
                                .getLaunchIntentForPackage("com.paget96.batteryguru");
                        if (launchIntent != null) {
                            startActivity(launchIntent);
                        }
                    }
                });
            } else {
                mBatteryInfo.setIcon(ViewUtils.getColoredIcon(R.drawable.ic_battery, activity));
            }
            battery.addItem(mBatteryInfo);
            items.add(battery);
        }

        if (mMemInfo.getItemMb("MemTotal") != 0 || Device.MemInfo.getInstance().
                getItemMb("SwapTotal") != 0) {
            CardView memmory = new CardView(activity);
            memmory.setDrawable(ViewUtils.getColoredIcon(R.drawable.ic_cpu, activity));
            memmory.setTitle(activity.getString(R.string.memory));
            memmory.setOnMenuListener((memmory1, popupMenu) -> {
                Menu menu = popupMenu.getMenu();
                menu.add(Menu.NONE, 0, Menu.NONE, activity.getString(R.string.more));

                popupMenu.setOnMenuItemClickListener(item -> {
                    Common.setSelectedFragment(new VMFragment());
                    switchFragment();
                    return false;
                });
            });
            mVM = new CircularProgressView();
            memmory.addItem(mVM);

            items.add(memmory);
        }

        MultiItemsView mMenu = new MultiItemsView();
        mMenu.setFullSpan(true);
        items.add(mMenu);
    }

    private void switchFragment() {
        Activity activity = getActivity();
        if (activity != null && isAdded()) {
            Intent intent = new Intent(activity, LaunchFragmentActivity.class);
            startActivity(intent);
        }
    }

    private String getClusterFreqText(CPUFreq.CpuLiveSnapshot snap, List<Integer> cores) {
        int maxActive = 0;
        if (snap != null && cores != null) {
            for (int core : cores) {
                if (core >= 0 && core < snap.freqs.length && snap.online[core]
                        && snap.freqs[core] > maxActive) {
                    maxActive = snap.freqs[core];
                }
            }
        }
        return maxActive > 0 ? String.valueOf(maxActive / 1000) : "--";
    }

    @Override
    protected void refreshThread() {
        super.refreshThread();

        if (mCPUFreq != null) {
            CPUFreq.CpuLiveSnapshot cpuSnap = mCPUFreq.readLiveSnapshot(mCPUFreq.getCpuCount());
            if (mCPUFreq.isBigLITTLE()) {
                String little = getClusterFreqText(cpuSnap, mCPUFreq.getLITTLECpuRange());
                String big = getClusterFreqText(cpuSnap, mCPUFreq.getBigCpuRange());
                if (mCPUFreq.hasMidCpu()) {
                    String mid = getClusterFreqText(cpuSnap, mCPUFreq.getMidCpuRange());
                    mCPUCurFreqText = little + " / " + mid + " / " + big;
                } else {
                    mCPUCurFreqText = little + " / " + big;
                }
            } else {
                mCPUCurFreqText = getClusterFreqText(cpuSnap, mCPUFreq.getBigCpuRange());
            }

            long[] currCounters = mCPUFreq.getTotalCpuCounters();
            long currIoMs = mIO != null ? mIO.getPrimaryDiskIoMs() : -1L;
            long currWallMs = SystemClock.elapsedRealtime();

            boolean needInitialDelta = (currCounters != null && mPrevCpuCounters == null)
                    || (currIoMs >= 0 && mPrevDiskIoMs < 0);
            if (needInitialDelta) {
                if (mPrevCpuCounters == null) mPrevCpuCounters = currCounters;
                if (mPrevDiskIoMs < 0 && currIoMs >= 0) {
                    mPrevDiskIoMs = currIoMs;
                    mPrevDiskWallMs = currWallMs;
                }
                try {
                    Thread.sleep(120);
                } catch (InterruptedException ignored) {
                }
                currCounters = mCPUFreq.getTotalCpuCounters();
                currIoMs = mIO != null ? mIO.getPrimaryDiskIoMs() : -1L;
                currWallMs = SystemClock.elapsedRealtime();
            }
            if (currCounters != null && mPrevCpuCounters != null) {
                int load = CPUFreq.computeTotalCpuUsagePercent(mPrevCpuCounters, currCounters);
                if (load >= 0) {
                    mCpuLoadPercent = load;
                }
                mPrevCpuCounters = currCounters;
            }
            if (currIoMs >= 0 && mPrevDiskIoMs >= 0) {
                int ioLoad = IO.computeIoLoadPercent(mPrevDiskIoMs, currIoMs, mPrevDiskWallMs, currWallMs);
                if (ioLoad >= 0) {
                    mIoLoadPercent = ioLoad;
                }
                mPrevDiskIoMs = currIoMs;
                mPrevDiskWallMs = currWallMs;
            }
            String cpuGov = mCPUFreq.getGovernor(mCPUFreq.getBigCpu(), false);
            mCpuGovernorText = cpuGov != null ? cpuGov.trim() : "";
        }

        if (mGPUFreq.hasCurFreq()) {
            mGPUCurFreqMhz = mGPUFreq.getCurFreqMhz();
        } else {
            mGPUCurFreqMhz = null;
        }
        if (mGPUFreq.hasBusy()) {
            mGpuLoadPercent = Math.max(0, Math.min(100, mGPUFreq.getBusy()));
        } else {
            mGpuLoadPercent = -1;
        }
        mGpuGovernorText = mGPUFreq.getDisplayGovernor();

        if (mIO != null && mIO.supported()) {
            String sched = mIO.getPrimaryScheduler();
            String dev = mIO.getPrimaryBlockName();
            if (!sched.isEmpty() && !dev.isEmpty()) {
                mIoSchedulerText = dev + " • " + sched;
            } else {
                mIoSchedulerText = sched;
            }
        } else {
            mIoSchedulerText = "";
        }

        long elapsedMs = SystemClock.elapsedRealtime();
        long uptimeMs = SystemClock.uptimeMillis();
        mDeviceToatlTime = Utils.getDurationBreakdown(elapsedMs);
        mDeviceAwakeTime = Utils.getDurationBreakdown(uptimeMs);
        mAwakePercentage = elapsedMs > 0 ? Math.round((float) (uptimeMs * 100) / elapsedMs) : 0;
        mDeviceDeepsleepTime = Utils.getDurationBreakdown(Math.max(0L, elapsedMs - uptimeMs));
        mDeepSleepPercentage = elapsedMs > 0 ? Math.round((float) (Math.max(0L, elapsedMs - uptimeMs) * 100) / elapsedMs) : 0;

        mBatteryLevel = Battery.getBatteryLevel();
        mBatteryVolt = Battery.getBatteryVoltage();
        mBatteryInfoTile = Battery.ChargingInfoTitle();
        mBatteryChargingStatus = Battery.getchargingstatus();

        mMemInfo.refresh();
        mMemTotal = (int) mMemInfo.getItemMb("MemTotal");
        if (mMemTotal != 0) {
            mMemFree = Math.max(0, (int) (mMemInfo.getItemMb("MemTotal")
                    - (mMemInfo.getItemMb("Cached") + mMemInfo.getItemMb("MemFree"))));
        }
        mSwapTotal = (int) mMemInfo.getItemMb("SwapTotal");
        if (mSwapTotal != 0) {
            mSwapFree = Math.max(0, (int) (mMemInfo.getItemMb("SwapTotal") - mMemInfo.getItemMb("SwapFree")));
        }
    }

    @Override
    protected void refresh() {
        super.refresh();
        if (!isAdded() || getActivity() == null) {
            return;
        }

        if (mOverallStats != null) {
            String na = getString(R.string.not_available);
            String cpuFreqStr = mCPUCurFreqText != null ? mCPUCurFreqText + getString(R.string.mhz) : "--";
            String cpuSub = (mCpuGovernorText != null && !mCpuGovernorText.isEmpty())
                    ? mCpuGovernorText : na;
            mOverallStats.setShowCpuGovernor(mShowCpuGov);
            mOverallStats.setCpuMetrics(cpuFreqStr, mCpuLoadPercent, cpuSub);

            String gpuFreqStr = mGPUCurFreqMhz != null ? mGPUCurFreqMhz + getString(R.string.mhz) : "--";
            String gpuSub = (mGpuGovernorText != null && !mGpuGovernorText.isEmpty())
                    ? mGpuGovernorText : na;
            mOverallStats.setShowGpuGovernor(mShowGpuGov);
            mOverallStats.setGpuMetrics(gpuFreqStr, mGpuLoadPercent, gpuSub);

            mOverallStats.setShowIoStats(mShowIoStats && mIO != null && mIO.supported());
            String ioSchedStr = (mIoSchedulerText != null && !mIoSchedulerText.isEmpty())
                    ? mIoSchedulerText : na;
            mOverallStats.setIoMetrics(ioSchedStr, mIoLoadPercent);
        }
        if (mTemperature != null) {
            mTemperature.setBattery(mBatteryRaw);
        }
        if (mUpTime != null) {
            mUpTime.setStatsOne(("Total: ") + mDeviceToatlTime);
            mUpTime.setStatsTwo(("Awake: ") + mDeviceAwakeTime + " (" + mAwakePercentage + "%)");
            mUpTime.setStatsThree(("Deep Sleep: ") + mDeviceDeepsleepTime + " (" + mDeepSleepPercentage + "%)");
        }
        if (mBatteryInfo != null) {
            mBatteryInfo.setStatsOne(("Voltage: ") + mBatteryVolt + (" mV"));
            double watts = Battery.computePowerWatts(mBatteryVolt, Utils.strToInt(mBatteryChargingStatus));
            String rateText = watts > 0.0
                    ? String.format(java.util.Locale.US, "%s mA • %.2f W", mBatteryChargingStatus, watts)
                    : mBatteryChargingStatus + " mA";
            mBatteryInfo.setStatsThree(mBatteryInfoTile + (": ") + rateText);
            if (Battery.hasBatteryLevel()) {
                mBatteryInfo.setMax(100);
                mBatteryInfo.setProgress(mBatteryLevel);
                mBatteryInfo.setProgressTitle(mBatteryLevel + "%");
            }
        }
        if (mVM != null) {
            // RAM
            mVM.setTitleLeft(getString(R.string.ram));
            mVM.setMaxLeft(mMemTotal);
            mVM.setProgressLeft(mMemFree);
            mVM.setHeadingOneLeft("Total");
            mVM.setHeadingTwoLeft("Used");
            mVM.setSummaryOneLeft(mMemTotal + " MB");
            mVM.setSummaryTwoLeft(mMemFree + " MB");
            // Swap
            mVM.setTitleRight("Swap");
            mVM.setMaxRight(mSwapTotal);
            mVM.setProgressRight(mSwapFree);
            mVM.setHeadingOneRight("Total");
            mVM.setHeadingTwoRight("Used");
            mVM.setSummaryOneRight(mSwapTotal + " MB");
            mVM.setSummaryTwoRight(mSwapFree + " MB");
        }
    }

    private final BroadcastReceiver mBatteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            mBatteryRaw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10D;
        }
    };

    @Override
    public void onResume() {
        super.onResume();
        Activity activity = getActivity();
        if (activity != null) {
            Intent batteryIntent = ContextCompat.registerReceiver(activity, mBatteryReceiver,
                    new IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED);
            if (batteryIntent != null) {
                mBatteryRaw = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10D;
            }
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        Activity activity = getActivity();
        if (activity != null) {
            try {
                activity.unregisterReceiver(mBatteryReceiver);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

}