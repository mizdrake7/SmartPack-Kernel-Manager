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
package com.smartpack.kernelmanager.fragments.kernel;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
import android.text.InputType;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.fragments.ApplyOnBootFragment;
import com.smartpack.kernelmanager.fragments.RecyclerViewFragment;
import com.smartpack.kernelmanager.services.battery.SmartChargeService;
import com.smartpack.kernelmanager.utils.Prefs;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.kernel.battery.Battery;
import com.smartpack.kernelmanager.utils.kernel.battery.BatteryMonitor;
import com.smartpack.kernelmanager.views.recyclerview.CardView;
import com.smartpack.kernelmanager.views.recyclerview.DescriptionView;
import com.smartpack.kernelmanager.views.recyclerview.GenericSelectView;
import com.smartpack.kernelmanager.views.recyclerview.RecyclerViewItem;
import com.smartpack.kernelmanager.views.recyclerview.SeekBarView;
import com.smartpack.kernelmanager.views.recyclerview.SelectView;
import com.smartpack.kernelmanager.views.recyclerview.SwitchView;
import com.smartpack.kernelmanager.views.recyclerview.TitleView;
import com.smartpack.kernelmanager.views.recyclerview.XYGraphView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Created by willi on 26.06.16.
 */
public class BatteryFragment extends RecyclerViewFragment {

    private Battery mBattery;

    private XYGraphView mCurrentGraph;
    private DescriptionView mPowerView;
    private DescriptionView mHealthView;
    private DescriptionView mDrainView;

    private int mLiveLevel;
    private int mLiveVoltMv;
    private int mLiveCurrentMa;
    private double mLiveWatts;
    private double mLiveTempC;
    private boolean mLiveCharging;
    private String mLiveChargeTitle;
    private String mLiveHealthLine;
    private String mLiveDrainLine;

    @Override
    protected void init() {
        super.init();

        mBattery = Battery.getInstance(requireActivity());
    }

    @Override
    protected void addItems(List<RecyclerViewItem> items) {
        monitorInit(items);
        if (mBattery.hasUniversalChargingControl() || Battery.hasFastCharge()
                || Battery.haschargeLevel() || mBattery.hasBlx() || Battery.hasOPOTGSwitch()
                || Battery.hasThunderCharge()) {
            acciInit(items);
        }
    }

    private void monitorInit(List<RecyclerViewItem> items) {
        Activity activity = getActivity();
        if (activity == null) return;

        CardView monitorCard = new CardView(activity);
        monitorCard.setTitle(getString(R.string.battery_monitor));

        if (Battery.haschargingstatus()) {
            mCurrentGraph = new XYGraphView();
            mCurrentGraph.setTitle(getString(R.string.battery_live_current));
            monitorCard.addItem(mCurrentGraph);
        }

        mPowerView = new DescriptionView();
        mPowerView.setTitle(getString(R.string.battery_power_stats));
        mPowerView.setSummary("--");
        monitorCard.addItem(mPowerView);

        mHealthView = new DescriptionView();
        mHealthView.setTitle(getString(R.string.battery_health_stats));
        mHealthView.setSummary("--");
        monitorCard.addItem(mHealthView);

        mDrainView = new DescriptionView();
        mDrainView.setTitle(getString(R.string.battery_drain_stats));
        mDrainView.setSummary(BatteryMonitor.getDrainSummary(activity));
        mDrainView.setOnItemClickListener(item -> {
            Activity current = getActivity();
            if (current != null) {
                PowerManager pm = (PowerManager) current.getSystemService(Context.POWER_SERVICE);
                boolean screenOn = pm != null && pm.isInteractive();
                BatteryMonitor.reset(current, Battery.getBatteryLevel(), screenOn);
                mDrainView.setSummary(BatteryMonitor.getDrainSummary(current));
                Utils.snackbar(getRootView(), getString(R.string.battery_drain_reset));
            }
        });
        monitorCard.addItem(mDrainView);

        items.add(monitorCard);
    }

    @Override
    protected void postInit() {
        super.postInit();

        addViewPagerFragment(ApplyOnBootFragment.newInstance(this));
    }

    @SuppressLint("UseCompatLoadingForDrawables")
    private void acciInit(List<RecyclerViewItem> items) {
        CardView acci = new CardView(getActivity());
        acci.setTitle(getString(R.string.acci));

        if (mBattery.hasbatterychargelimit()) {
            SwitchView enablecharging = new SwitchView();
            enablecharging.setTitle(getString(R.string.charging_enable));
            enablecharging.setSummary(getString(R.string.charging_enable_summary));
            enablecharging.setChecked(mBattery.batterychargelimitenabled());
            enablecharging.addOnSwitchListener((switchView, isChecked) -> mBattery.enablebatterychargelimit(isChecked, getActivity()));

            acci.addItem(enablecharging);
        }

        if (mBattery.hasChargingEnable()) {
            SwitchView enablecharging = new SwitchView();
            enablecharging.setTitle(getString(R.string.charging_enable));
            enablecharging.setSummary(getString(R.string.charging_enable_summary));
            enablecharging.setChecked(mBattery.ChargingEnabled());
            enablecharging.addOnSwitchListener((switchView, isChecked) -> mBattery.enableCharging(isChecked, getActivity()));

            acci.addItem(enablecharging);
        } else if (!mBattery.hasbatterychargelimit() && mBattery.hasUniversalChargingControl()) {
            SwitchView enablecharging = new SwitchView();
            enablecharging.setTitle(getString(R.string.charging_enable));
            enablecharging.setSummary(getString(R.string.charging_enable_summary));
            enablecharging.setChecked(mBattery.isUniversalChargingEnabled());
            enablecharging.addOnSwitchListener((switchView, isChecked) -> mBattery.setUniversalChargingEnabled(isChecked, getActivity()));

            acci.addItem(enablecharging);
        }

        if (mBattery.hasUniversalChargingControl()) {
            SwitchView smartLimit = new SwitchView();
            smartLimit.setTitle(getString(R.string.smart_charge_limit));
            smartLimit.setSummary(getString(R.string.smart_charge_limit_summary));
            smartLimit.setChecked(Prefs.getBoolean(SmartChargeService.KEY_ENABLED, false, getActivity()));
            smartLimit.addOnSwitchListener((switchView, isChecked) -> {
                Activity activity = getActivity();
                if (activity == null) return;
                Prefs.saveBoolean(SmartChargeService.KEY_ENABLED, isChecked, activity);
                Intent serviceIntent = new Intent(activity, SmartChargeService.class);
                if (isChecked) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        activity.startForegroundService(serviceIntent);
                    } else {
                        activity.startService(serviceIntent);
                    }
                } else {
                    activity.stopService(serviceIntent);
                }
            });
            acci.addItem(smartLimit);

            List<String> percentages = new ArrayList<>();
            for (int pct = 50; pct <= 95; pct += 5) {
                percentages.add(pct + "%");
            }
            int currentLimit = Prefs.getInt(SmartChargeService.KEY_LIMIT, 80, getActivity());
            int selectedIdx = Math.max(0, Math.min(percentages.size() - 1, (currentLimit - 50) / 5));

            SeekBarView limitSeek = new SeekBarView();
            limitSeek.setTitle(getString(R.string.smart_charge_target));
            limitSeek.setSummary(getString(R.string.smart_charge_target_summary));
            limitSeek.setItems(percentages);
            limitSeek.setProgress(selectedIdx);
            limitSeek.setOnSeekBarListener(new SeekBarView.OnSeekBarListener() {
                @Override
                public void onMove(SeekBarView seekBarView, int position, String value) {
                }

                @Override
                public void onStop(SeekBarView seekBarView, int position, String value) {
                    Activity activity = getActivity();
                    if (activity != null) {
                        int target = 50 + (position * 5);
                        Prefs.saveInt(SmartChargeService.KEY_LIMIT, target, activity);
                        if (Prefs.getBoolean(SmartChargeService.KEY_ENABLED, false, activity)) {
                            Intent serviceIntent = new Intent(activity, SmartChargeService.class);
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                activity.startForegroundService(serviceIntent);
                            } else {
                                activity.startService(serviceIntent);
                            }
                        }
                    }
                }
            });
            acci.addItem(limitSeek);
        }

        if ((Battery.hasForceFastCharge()) && (Battery.hasFastChargeControlAC()) && (Battery.hasFastChargeControlUSB())) {
            // Initialize Advanced Charge Control Interface
            SelectView forceFastCharge = new SelectView();
            forceFastCharge.setTitle(getString(R.string.fast_charge));
            forceFastCharge.setSummary(getString(R.string.fast_charge_summary));
            forceFastCharge.setItems(Battery.enableForceFastCharge(requireActivity()));
            forceFastCharge.setItem(Battery.getForceFastCharge());
            forceFastCharge.setOnItemSelected((selectView, position, item) -> mBattery.setForceFastCharge(position, getActivity()));
            acci.addItem(forceFastCharge);

        } else {
            // Initialize (only) USB Fast Charge
            if (Battery.hasForceFastCharge() || Battery.hasUSBFastCharge()) {
                SwitchView forceFastCharge = new SwitchView();
                forceFastCharge.setTitle(getString(R.string.fast_charge));
                forceFastCharge.setSummary(getString(R.string.usb_fast_charge_summary));
                if (Battery.hasForceFastCharge()) {
                    forceFastCharge.setChecked(mBattery.isForceFastChargeEnabled());
                } else {
                    forceFastCharge.setChecked(mBattery.isUSBFastChargeEnabled());
                }
                forceFastCharge.addOnSwitchListener((switchView, isChecked) -> {
                    if (Battery.hasForceFastCharge()) {
                        mBattery.ForceFastChargeenable(isChecked, getActivity());
                    } else {
                        mBattery.USBFastChargeenable(isChecked, getActivity());
                    }
                });
                acci.addItem(forceFastCharge);
            }
        }

        if (Battery.hasFastChargeControlAC()) {
            SelectView ACLevelCard = new SelectView();
            ACLevelCard.setTitle(getString(R.string.charge_level_ac));
            ACLevelCard.setSummary(getString(R.string.charge_level_summary));
            ACLevelCard.setItems(Battery.getFastChargeControlAC());
            ACLevelCard.setItem(Battery.getFastChargeCustomAC());
            ACLevelCard.setOnItemSelected((selectView, position, item) -> {
                mBattery.setFastChargeControlAC(item, getActivity());
                getHandler().postDelayed(() -> ACLevelCard.setItem(Battery.getFastChargeCustomAC()),
                        500);
            });
            acci.addItem(ACLevelCard);

        }

        if (Battery.hasFastChargeControlUSB()) {
            SelectView USBLevelCard = new SelectView();
            USBLevelCard.setTitle(getString(R.string.charge_level_usb));
            USBLevelCard.setSummary(getString(R.string.charge_level_summary));
            USBLevelCard.setItems(Battery.getFastChargeControlUSB());
            USBLevelCard.setItem(Battery.getFastChargeCustomUSB());
            USBLevelCard.setOnItemSelected((selectView, position, item) -> {
                mBattery.setFastChargeControlUSB(item, getActivity());
                getHandler().postDelayed(() -> USBLevelCard.setItem(Battery.getFastChargeCustomUSB()),
                        500);
            });
            acci.addItem(USBLevelCard);
        }
        if (mBattery.hasFastChargeControlWIRELESS()) {
            SelectView WirelessLevelCard = new SelectView();
            WirelessLevelCard.setTitle(getString(R.string.charge_level_wireless));
            WirelessLevelCard.setSummary(getString(R.string.charge_level_summary));
            WirelessLevelCard.setItems(Battery.getFastChargeControlWIRELESS());
            WirelessLevelCard.setItem(Battery.getFastChargeCustomWIRELESS());
            WirelessLevelCard.setOnItemSelected((selectView, position, item) -> {
                mBattery.setFastChargeControlWIRELESS(item, getActivity());
                getHandler().postDelayed(() -> WirelessLevelCard.setItem(Battery.getFastChargeCustomWIRELESS()),
                        500);
            });
            acci.addItem(WirelessLevelCard);
        }

        if (mBattery.hasMtpForceFastCharge()) {
            SwitchView MtpFastCharge = new SwitchView();
            MtpFastCharge.setTitle(getString(R.string.mtp_fast_charge));
            MtpFastCharge.setSummary(getString(R.string.mtp_fast_charge_summary));
            MtpFastCharge.setChecked(mBattery.isMtpForceFastChargeEnabled());
            MtpFastCharge.addOnSwitchListener((switchView, isChecked) -> mBattery.enableMtpForceFastCharge(isChecked, getActivity()));
            acci.addItem(MtpFastCharge);
        }

        if (mBattery.hasScreenCurrentLimit()) {
            SwitchView ScreenLimit = new SwitchView();
            ScreenLimit.setTitle(getString(R.string.screen_limit));
            ScreenLimit.setSummary(getString(R.string.screen_limit_summary));
            ScreenLimit.setChecked(mBattery.isScreenCurrentLimit());
            ScreenLimit.addOnSwitchListener((switchView, isChecked) -> mBattery.enableScreenCurrentLimit(isChecked, getActivity()));
            acci.addItem(ScreenLimit);
        }

        if (Battery.haschargeLevelAC() || Battery.haschargeLevelUSB() || Battery.haschargeLevelWL()) {
            DescriptionView stockchargelogic = new DescriptionView();
            stockchargelogic.setTitle(("(") + getString(R.string.stockchargelogic) + (")"));
            acci.addItem(stockchargelogic);
        }

        if (Battery.haschargeLevelAC()) {
            SeekBarView chargeLevelAC = new SeekBarView();
            chargeLevelAC.setTitle(getString(R.string.charge_level_ac));
            chargeLevelAC.setUnit(getString(R.string.ma));
            chargeLevelAC.setMax(2000);
            chargeLevelAC.setOffset(25);
            chargeLevelAC.setProgress(Battery.getchargeLevelAC() / 25 );
            chargeLevelAC.setOnSeekBarListener(new SeekBarView.OnSeekBarListener() {
                @Override
                public void onStop(SeekBarView seekBarView, int position, String value) {
                    mBattery.setchargeLevelAC((position * 25), getActivity());
                    getHandler().postDelayed(() -> chargeLevelAC.setProgress(Battery.getchargeLevelAC() / 25 ),
                            500);
                }

                @Override
                public void onMove(SeekBarView seekBarView, int position, String value) {
                }
            });

            acci.addItem(chargeLevelAC);
        }

        if (Battery.haschargeLevelUSB()) {
            SeekBarView chargeLevelUSB = new SeekBarView();
            chargeLevelUSB.setTitle(getString(R.string.charge_level_usb));
            chargeLevelUSB.setUnit(getString(R.string.ma));
            chargeLevelUSB.setMax(1600);
            chargeLevelUSB.setOffset(25);
            chargeLevelUSB.setProgress(Battery.getchargeLevelUSB() / 25 );
            chargeLevelUSB.setOnSeekBarListener(new SeekBarView.OnSeekBarListener() {
                @Override
                public void onStop(SeekBarView seekBarView, int position, String value) {
                    mBattery.setchargeLevelUSB((position * 25), getActivity());
                    getHandler().postDelayed(() -> chargeLevelUSB.setProgress(Battery.getchargeLevelUSB() / 25 ),
                            500);
                }

                @Override
                public void onMove(SeekBarView seekBarView, int position, String value) {
                }
            });

            acci.addItem(chargeLevelUSB);
        }

        if (Battery.haschargeLevelWL()) {
            SeekBarView chargeLevelWL = new SeekBarView();
            chargeLevelWL.setTitle(getString(R.string.charge_level_wireless));
            chargeLevelWL.setUnit(getString(R.string.ma));
            chargeLevelWL.setMax(1600);
            chargeLevelWL.setOffset(25);
            chargeLevelWL.setProgress(Battery.getchargeLevelWL() / 25 );
            chargeLevelWL.setOnSeekBarListener(new SeekBarView.OnSeekBarListener() {
                @Override
                public void onStop(SeekBarView seekBarView, int position, String value) {
                    mBattery.setchargeLevelWL((position * 25), getActivity());
                    getHandler().postDelayed(() -> chargeLevelWL.setProgress(Battery.getchargeLevelWL() / 25 ),
                            500);
                }

                @Override
                public void onMove(SeekBarView seekBarView, int position, String value) {
                }
            });

            acci.addItem(chargeLevelWL);
        }

        if (mBattery.hasBlx()) {
            List<String> list = new ArrayList<>();
            list.add(getString(R.string.disabled));
            for (int i = 0; i <= 100; i++) {
                list.add(String.valueOf(i));
            }

            SeekBarView blx = new SeekBarView();
            blx.setTitle(getString(R.string.blx));
            blx.setSummary(getString(R.string.blx_summary));
            blx.setItems(list);
            blx.setProgress(mBattery.getBlx());
            blx.setOnSeekBarListener(new SeekBarView.OnSeekBarListener() {
                @Override
                public void onStop(SeekBarView seekBarView, int position, String value) {
                    mBattery.setBlx(position, getActivity());
                }

                @Override
                public void onMove(SeekBarView seekBarView, int position, String value) {
                }
            });

            acci.addItem(blx);
        }

        if (Battery.hasOPOTGSwitch()) {
            SwitchView OnePlusOTG = new SwitchView();
            OnePlusOTG.setTitle(getString(R.string.otg_enable));
            OnePlusOTG.setSummary(getString(R.string.otg_enable_summary));
            OnePlusOTG.setChecked(mBattery.isOPOTGEnabled());
            OnePlusOTG.addOnSwitchListener((switchView, isChecked) -> mBattery.OPOTGenable(isChecked, getActivity()));
            acci.addItem(OnePlusOTG);
        }

        if (Battery.hasThunderChargeEnable()) {
            SwitchView enable = new SwitchView();
            enable.setTitle(getString(R.string.thunder_charge));
            enable.setSummary(getString(R.string.thunder_charge_summary));
            enable.setChecked(mBattery.isThunderChargeEnabled());
            enable.addOnSwitchListener((switchView, isChecked) -> mBattery.enableThunderCharge(isChecked, getActivity()));

            acci.addItem(enable);
        }

        if (Battery.hasThunderChargeAC()) {
            GenericSelectView acharge = new GenericSelectView();
            acharge.setTitle(getString(R.string.charge_level_ac));
            acharge.setSummary(getString(R.string.charge_level_summary));
            acharge.setValue(Battery.getThunderChargeAC());
            acharge.setInputType(InputType.TYPE_CLASS_NUMBER);
            acharge.setOnGenericValueListener((genericSelectView, value) -> {
                mBattery.setThunderChargeAC(value, getActivity());
                genericSelectView.setValue(value);
                getHandler().postDelayed(() -> acharge.setValue(Battery.getThunderChargeAC()),
                        500);
            });

            acci.addItem(acharge);
        }

        if (Battery.hasThunderChargeUSB()) {
            GenericSelectView usbcharge = new GenericSelectView();
            usbcharge.setTitle(getString(R.string.charge_level_usb));
            usbcharge.setSummary(getString(R.string.charge_level_summary));
            usbcharge.setValue(Battery.getThunderChargeUSB());
            usbcharge.setInputType(InputType.TYPE_CLASS_NUMBER);
            usbcharge.setOnGenericValueListener((genericSelectView, value) -> {
                mBattery.setThunderChargeUSB(value, getActivity());
                genericSelectView.setValue(value);
                getHandler().postDelayed(() -> usbcharge.setValue(Battery.getThunderChargeUSB()),
                        500);
            });

            acci.addItem(usbcharge);
        }

        if (acci.size() > 0) {
            items.add(acci);
        }

        TitleView bg = new TitleView();
        bg.setText(getString(R.string.battery_guru));

        items.add(bg);

        DescriptionView battery_guru = new DescriptionView();
        battery_guru.setDrawable(getResources().getDrawable(R.drawable.ic_batteryguru));
        battery_guru.setSummary(getString(R.string.battery_guru_summary));
        battery_guru.setFullSpan(true);
        battery_guru.setOnItemClickListener(item -> {
            if (Utils.isPackageInstalled("com.paget96.batteryguru")) {
                Intent launchIntent = requireActivity().getPackageManager().getLaunchIntentForPackage("com.paget96.batteryguru");
                if (launchIntent != null) {
                    startActivity(launchIntent);
                    requireActivity().finish();
                }
            } else {
                Utils.launchUrl("https://play.google.com/store/apps/details?id=com.paget96.batteryguru", getActivity());
            }
        });
        items.add(battery_guru);
    }

    @Override
    protected void refreshThread() {
        super.refreshThread();
        Activity activity = getActivity();
        if (activity == null || mBattery == null) return;

        mLiveLevel = Battery.getBatteryLevel();
        mLiveVoltMv = Battery.getBatteryVoltage();
        mLiveCurrentMa = mBattery.getCurrentMa();
        mLiveWatts = Battery.computePowerWatts(mLiveVoltMv, mLiveCurrentMa);
        mLiveCharging = mBattery.isChargingActive();
        mLiveChargeTitle = Battery.ChargingInfoTitle();
        mLiveTempC = mBattery.hasBatteryTempSysfs() ? mBattery.getBatteryTempCelsius() : 0.0;

        PowerManager pm = (PowerManager) activity.getSystemService(Context.POWER_SERVICE);
        boolean screenOn = pm != null && pm.isInteractive();
        BatteryMonitor.recordSample(activity, mLiveLevel, screenOn, mLiveCharging);

        StringBuilder health = new StringBuilder();
        health.append(Battery.BatteryHealth());
        int fullMah = mBattery.getChargeFullMah();
        int designMah = mBattery.getChargeDesignMah();
        int estPct = mBattery.getEstimatedHealthPercent();
        if (fullMah > 0 && designMah > 0 && estPct > 0) {
            health.append(" • ").append(fullMah).append("/").append(designMah)
                    .append(" mAh (").append(estPct).append("%)");
        } else if (mBattery.hasCapacity()) {
            health.append(" • ").append(mBattery.getCapacity()).append(" mAh");
        }
        if (mBattery.hasCycleCount()) {
            health.append(" • ").append(mBattery.getCycleCount()).append(" cycles");
        }
        if (mBattery.hasTechnology()) {
            String tech = mBattery.getTechnology();
            if (!tech.isEmpty()) {
                health.append(" • ").append(tech);
            }
        }
        mLiveHealthLine = health.toString();
        String eta = BatteryMonitor.formatEta(mLiveLevel, mLiveCurrentMa, mLiveCharging, designMah);
        mLiveDrainLine = BatteryMonitor.getDrainSummary(activity)
                + (eta.isEmpty() ? "" : "\nEst. " + (mLiveCharging ? "full" : "empty") + ": " + eta)
                + "\n" + getString(R.string.tap_to_reset);
    }

    @Override
    protected void refresh() {
        super.refresh();
        if (!isAdded() || getActivity() == null) {
            return;
        }
        if (mCurrentGraph != null) {
            mCurrentGraph.setText(mLiveCurrentMa + " mA");
            int pct = Math.max(0, Math.min(100, Math.round((mLiveCurrentMa * 100f) / 4000f)));
            mCurrentGraph.addPercentage(pct);
        }
        if (mPowerView != null) {
            boolean fahrenheit = Utils.useFahrenheit(getActivity());
            double dispTemp = fahrenheit ? Utils.celsiusToFahrenheit(mLiveTempC) : mLiveTempC;
            String tempStr = mLiveTempC > 0
                    ? String.format(Locale.US, " • %.1f%s", dispTemp, fahrenheit ? "°F" : "°C")
                    : "";
            mPowerView.setSummary(String.format(Locale.US,
                    "%d%% • %s: %d mA (%.2f W) • %d mV%s",
                    mLiveLevel, mLiveChargeTitle != null ? mLiveChargeTitle : "Rate",
                    mLiveCurrentMa, mLiveWatts, mLiveVoltMv, tempStr));
        }
        if (mHealthView != null && mLiveHealthLine != null) {
            mHealthView.setSummary(mLiveHealthLine);
        }
        if (mDrainView != null && mLiveDrainLine != null) {
            mDrainView.setSummary(mLiveDrainLine);
        }
    }

}