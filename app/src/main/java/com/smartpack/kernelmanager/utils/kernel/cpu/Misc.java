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
package com.smartpack.kernelmanager.utils.kernel.cpu;

import android.content.Context;

import com.smartpack.kernelmanager.fragments.ApplyOnBootFragment;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.root.Control;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Created by willi on 05.05.16.
 */
public class Misc {

    private static final String CPU_MC_POWER_SAVING = "/sys/devices/system/cpu/sched_mc_power_savings";
    private static final String CPU_WQ_POWER_SAVING = "/sys/module/workqueue/parameters/power_efficient";
    private static final String CPU_AVAILABLE_CFS_SCHEDULERS = "/sys/devices/system/cpu/sched_balance_policy/available_sched_balance_policy";
    private static final String CPU_CURRENT_CFS_SCHEDULER = "/sys/devices/system/cpu/sched_balance_policy/current_sched_balance_policy";
    private static final String SCHED_BORE = "/proc/sys/kernel/sched_bore";
    private static final String SCHED_AUTOGROUP = "/proc/sys/kernel/sched_autogroup_enabled";
    private static final String MTK_FPSGO_ENABLE = "/sys/kernel/fpsgo/common/fpsgo_enable";
    private static final String MTK_POWER_MODE = "/proc/cpufreq/cpufreq_power_mode";
    private static final String MTK_CCI_MODE = "/proc/cpufreq/cpufreq_cci_mode";
    private static final String MTK_EARA_ENABLE = "/sys/kernel/eara_thermal/enable";

    private static final String CPU_QUIET = "/sys/devices/system/cpu/cpuquiet";
    private static final String CPU_QUIET_ENABLE = CPU_QUIET + "/cpuquiet_driver/enabled";
    private static final String CPU_QUIET_TEGRA_ENABLE = CPU_QUIET + "/tegra_cpuquiet/enable";
    private static final String CPU_QUIET_AVAILABLE_GOVERNORS = CPU_QUIET + "/available_governors";
    private static final String CPU_QUIET_CURRENT_GOVERNOR = CPU_QUIET + "/current_governor";
    private static final String CPU_QUIET_NR_MIN_CPUS = CPU_QUIET + "/nr_min_cpus";
    private static final String CPU_QUIET_NR_MAX_CPUS = CPU_QUIET + "/nr_max_cpus";

    private static String[] sAvailableCFSSchedulers;
    private static String[] sCpuQuietAvailableGovernors;

    public static void setCpuQuietGovernor(String value, Context context) {
        run(Control.write(value, CPU_QUIET_CURRENT_GOVERNOR), CPU_QUIET_CURRENT_GOVERNOR, context);
    }

    public static String getCpuQuietCurGovernor() {
        return Utils.readFile(CPU_QUIET_CURRENT_GOVERNOR);
    }

    public static void setCpuQuietNrMinCPUs(String value, Context context) {
        run(Control.write(String.valueOf(value), CPU_QUIET_NR_MIN_CPUS), CPU_QUIET_NR_MIN_CPUS, context);
    }

    public static String getCpuQuietNrMinCPUs() {
        return Utils.readFile(CPU_QUIET_NR_MIN_CPUS);
    }

    public static boolean hasCpuQuietNrMinCPUs() {
        return Utils.existFile(CPU_QUIET_NR_MIN_CPUS);
    }

    public static void setCpuQuietNrMaxCPUs(String value, Context context) {
        run(Control.write(String.valueOf(value), CPU_QUIET_NR_MAX_CPUS), CPU_QUIET_NR_MAX_CPUS, context);
    }

    public static String getCpuQuietNrMaxCPUs() {
        return Utils.readFile(CPU_QUIET_NR_MAX_CPUS);
    }

    public static boolean hasCpuQuietNrMaxCPUs() {
        return Utils.existFile(CPU_QUIET_NR_MAX_CPUS);
    }

    public static List<String> getCpuQuietAvailableGovernors() {
        if (sCpuQuietAvailableGovernors == null) {
            sCpuQuietAvailableGovernors = Utils.readFile(CPU_QUIET_AVAILABLE_GOVERNORS).split(" ");
        }
        return new ArrayList<>(Arrays.asList(sCpuQuietAvailableGovernors));
    }

    public static boolean hasCpuQuietGovernors() {
        return Utils.existFile(CPU_QUIET_AVAILABLE_GOVERNORS) && Utils.existFile(CPU_QUIET_CURRENT_GOVERNOR)
                && !Utils.readFile(CPU_QUIET_AVAILABLE_GOVERNORS).equals("none");
    }

    public static void enableCpuQuiet(boolean enabled, Context context) {
        if (Utils.existFile(CPU_QUIET_ENABLE)) {
            run(Control.write(enabled ? "1" : "0", CPU_QUIET_ENABLE), CPU_QUIET_ENABLE, context);
        } else {
            run(Control.write(enabled ? "1" : "0", CPU_QUIET_TEGRA_ENABLE), CPU_QUIET_TEGRA_ENABLE, context);
        }
    }

    public static boolean isCpuQuietEnabled() {
        return Utils.readFile(Utils.existFile(CPU_QUIET_ENABLE) ? CPU_QUIET_ENABLE
                : CPU_QUIET_TEGRA_ENABLE).equals("1");
    }

    public static boolean hasCpuQuietEnable() {
        return Utils.existFile(CPU_QUIET_ENABLE) || Utils.existFile(CPU_QUIET_TEGRA_ENABLE);
    }

    public static boolean hasCpuQuiet() {
        return Utils.existFile(CPU_QUIET);
    }

    public static void setCFSScheduler(String value, Context context) {
        run(Control.write(value, CPU_CURRENT_CFS_SCHEDULER), CPU_CURRENT_CFS_SCHEDULER, context);
    }

    public static String getCurrentCFSScheduler() {
        return Utils.readFile(CPU_CURRENT_CFS_SCHEDULER);
    }

    public static List<String> getAvailableCFSSchedulers() {
        if (sAvailableCFSSchedulers == null) {
            sAvailableCFSSchedulers = Utils.readFile(CPU_AVAILABLE_CFS_SCHEDULERS).split(" ");
        }
        return new ArrayList<>(Arrays.asList(sAvailableCFSSchedulers));
    }

    public static boolean hasCFSScheduler() {
        return Utils.existFile(CPU_AVAILABLE_CFS_SCHEDULERS) && Utils.existFile(CPU_CURRENT_CFS_SCHEDULER);
    }

    public static void enablePowerSavingWq(boolean enabled, Context context) {
        run(Control.chmod("644", CPU_WQ_POWER_SAVING), CPU_WQ_POWER_SAVING + "chmod", context);
        run(Control.write(enabled ? "Y" : "N", CPU_WQ_POWER_SAVING), CPU_WQ_POWER_SAVING, context);
    }

    public static boolean isPowerSavingWqEnabled() {
        return Utils.readFile(CPU_WQ_POWER_SAVING).equals("Y");
    }

    public static boolean hasPowerSavingWq() {
        return Utils.existFile(CPU_WQ_POWER_SAVING);
    }

    public static void setMcPowerSaving(int value, Context context) {
        run(Control.write(String.valueOf(value), CPU_MC_POWER_SAVING), CPU_MC_POWER_SAVING, context);
    }

    public static int getCurMcPowerSaving() {
        return Utils.strToInt(Utils.readFile(CPU_MC_POWER_SAVING));
    }

    public static boolean hasMcPowerSaving() {
        return Utils.existFile(CPU_MC_POWER_SAVING);
    }

    public static boolean hasBoreScheduler() {
        return Utils.existFile(SCHED_BORE);
    }

    public static boolean isBoreSchedulerEnabled() {
        return Utils.strToInt(Utils.readFile(SCHED_BORE)) == 1;
    }

    public static void enableBoreScheduler(boolean enabled, Context context) {
        run(Control.write(enabled ? "1" : "0", SCHED_BORE), SCHED_BORE, context);
    }

    public static boolean hasSchedAutogroup() {
        return Utils.existFile(SCHED_AUTOGROUP);
    }

    public static boolean isSchedAutogroupEnabled() {
        return Utils.strToInt(Utils.readFile(SCHED_AUTOGROUP)) == 1;
    }

    public static void enableSchedAutogroup(boolean enabled, Context context) {
        run(Control.write(enabled ? "1" : "0", SCHED_AUTOGROUP), SCHED_AUTOGROUP, context);
    }

    public static boolean hasMtkFpsgo() {
        return Utils.existFile(MTK_FPSGO_ENABLE);
    }

    public static boolean isMtkFpsgoEnabled() {
        return Utils.strToInt(Utils.readFile(MTK_FPSGO_ENABLE)) == 1;
    }

    public static void enableMtkFpsgo(boolean enabled, Context context) {
        run(Control.write(enabled ? "1" : "0", MTK_FPSGO_ENABLE), MTK_FPSGO_ENABLE, context);
    }

    public static boolean hasMtkPowerMode() {
        return Utils.existFile(MTK_POWER_MODE);
    }

    public static int getMtkPowerMode() {
        int mode = Utils.strToInt(Utils.readFile(MTK_POWER_MODE));
        return Math.max(0, Math.min(3, mode));
    }

    public static void setMtkPowerMode(int mode, Context context) {
        int clamped = Math.max(0, Math.min(3, mode));
        run(Control.write(String.valueOf(clamped), MTK_POWER_MODE), MTK_POWER_MODE, context);
    }

    public static boolean hasMtkCciMode() {
        return Utils.existFile(MTK_CCI_MODE);
    }

    public static boolean isMtkCciPerformance() {
        return Utils.strToInt(Utils.readFile(MTK_CCI_MODE)) == 1;
    }

    public static void enableMtkCciPerformance(boolean enabled, Context context) {
        run(Control.write(enabled ? "1" : "0", MTK_CCI_MODE), MTK_CCI_MODE, context);
    }

    public static boolean hasMtkEaraThermal() {
        return Utils.existFile(MTK_EARA_ENABLE);
    }

    public static boolean isMtkEaraThermalEnabled() {
        return Utils.strToInt(Utils.readFile(MTK_EARA_ENABLE)) == 1;
    }

    public static void enableMtkEaraThermal(boolean enabled, Context context) {
        run(Control.write(enabled ? "1" : "0", MTK_EARA_ENABLE), MTK_EARA_ENABLE, context);
    }

    private static void run(String command, String id, Context context) {
        Control.runSetting(command, ApplyOnBootFragment.CPU, id, context);
    }

}