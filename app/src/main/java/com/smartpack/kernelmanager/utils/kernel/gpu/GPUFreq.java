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
package com.smartpack.kernelmanager.utils.kernel.gpu;

import android.content.Context;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.fragments.ApplyOnBootFragment;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.root.Control;
import com.topjohnwu.superuser.io.SuFile;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Created by willi on 12.05.16.
 */
public class GPUFreq {

    private static GPUFreq sIOInstance;

    public static GPUFreq getInstance() {
        if (sIOInstance == null) {
            sIOInstance = new GPUFreq();
        }
        return sIOInstance;
    }

    private static final String GENERIC_GOVERNORS = "performance powersave ondemand simple conservative";

    private static final String CUR_KGSL2D0_QCOM_FREQ = "/sys/devices/platform/kgsl-2d0.0/kgsl/kgsl-2d0/gpuclk";
    private static final String MAX_KGSL2D0_QCOM_FREQ = "/sys/devices/platform/kgsl-2d0.0/kgsl/kgsl-2d0/max_gpuclk";
    private static final String AVAILABLE_KGSL2D0_QCOM_FREQS = "/sys/devices/platform/kgsl-2d0.0/kgsl/kgsl-2d0/gpu_available_frequencies";
    private static final String SCALING_KGSL2D0_QCOM_GOVERNOR = "/sys/devices/platform/kgsl-2d0.0/kgsl/kgsl-2d0/pwrscale/trustzone/governor";

    private static final String KGSL3D0_GPUBUSY = "/sys/devices/platform/kgsl-3d0.0/kgsl/kgsl-3d0/gpubusy";
    private static final String CUR_KGSL3D0_FREQ = "/sys/devices/platform/kgsl-3d0.0/kgsl/kgsl-3d0/gpuclk";
    private static final String MAX_KGSL3D0_FREQ = "/sys/devices/platform/kgsl-3d0.0/kgsl/kgsl-3d0/max_gpuclk";
    private static final String AVAILABLE_KGSL3D0_FREQS = "/sys/devices/platform/kgsl-3d0.0/kgsl/kgsl-3d0/gpu_available_frequencies";
    private static final String SCALING_KGSL3D0_GOVERNOR = "/sys/class/kgsl/kgsl-3d0/pwrscale/trustzone/governor";

    private static final String KGSL3D0_DEVFREQ_GPUBUSY = "/sys/class/kgsl/kgsl-3d0/gpubusy";
    private static final String KGSL3D0_GPU_BUSY_PERCENTAGE = "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage";
    private static final String KGSL3D0_GPU_MODEL = "/sys/class/kgsl/kgsl-3d0/gpu_model";
    private static final String CUR_KGSL3D0_DEVFREQ_FREQ = "/sys/class/kgsl/kgsl-3d0/gpuclk";
    private static final String CUR_KGSL3D0_DEVFREQ_CUR_FREQ = "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq";
    private static final String MAX_KGSL3D0_DEVFREQ_FREQ = "/sys/class/kgsl/kgsl-3d0/max_gpuclk";
    private static final String MAX_KGSL3D0_DEVFREQ_MAX_FREQ = "/sys/class/kgsl/kgsl-3d0/devfreq/max_freq";
    private static final String MAX_CLOCK_MHZ_KGSL3D0 = "/sys/class/kgsl/kgsl-3d0/max_clock_mhz";
    private static final String MIN_KGSL3D0_DEVFREQ_FREQ = "/sys/class/kgsl/kgsl-3d0/devfreq/min_freq";
    private static final String MIN_CLOCK_MHZK_GSL3D0_DEVFREQ_FREQ = "/sys/class/kgsl/kgsl-3d0/min_clock_mhz";
    private static final String AVAILABLE_KGSL3D0_DEVFREQ_FREQS = "/sys/class/kgsl/kgsl-3d0/gpu_available_frequencies";
    private static final String AVAILABLE_KGSL3D0_DEVFREQ_DEV_FREQS = "/sys/class/kgsl/kgsl-3d0/devfreq/available_frequencies";
    private static final String SCALING_KGSL3D0_DEVFREQ_GOVERNOR = "/sys/class/kgsl/kgsl-3d0/devfreq/governor";
    private static final String AVAILABLE_KGSL3D0_DEVFREQ_GOVERNORS = "/sys/class/kgsl/kgsl-3d0/devfreq/available_governors";
    private static final String KGSL3D0_DEVFREQ_TRANS_STAT = "/sys/class/kgsl/kgsl-3d0/devfreq/trans_stat";

    private static final String CUR_OMAP_FREQ = "/sys/devices/platform/omap/pvrsrvkm.0/sgxfreq/frequency";
    private static final String MAX_OMAP_FREQ = "/sys/devices/platform/omap/pvrsrvkm.0/sgxfreq/frequency_limit";
    private static final String AVAILABLE_OMAP_FREQS = "/sys/devices/platform/omap/pvrsrvkm.0/sgxfreq/frequency_list";
    private static final String SCALING_OMAP_GOVERNOR = "/sys/devices/platform/omap/pvrsrvkm.0/sgxfreq/governor";
    private static final String AVAILABLE_OMAP_GOVERNORS = "/sys/devices/platform/omap/pvrsrvkm.0/sgxfreq/governor_list";
    private static final String TUNABLES_OMAP = "/sys/devices/platform/omap/pvrsrvkm.0/sgxfreq/%s";

    private static final String CUR_TEGRA_FREQ = "/sys/kernel/tegra_gpu/gpu_rate";
    private static final String MAX_TEGRA_FREQ = "/sys/kernel/tegra_gpu/gpu_cap_rate";
    private static final String MIN_TEGRA_FREQ = "/sys/kernel/tegra_gpu/gpu_floor_rate";
    private static final String AVAILABLE_TEGRA_FREQS = "/sys/kernel/tegra_gpu/gpu_available_rates";

    private static final String CUR_POWERVR_FREQ = "/sys/devices/platform/dfrgx/devfreq/dfrgx/cur_freq";
    private static final String MAX_POWERVR_FREQ = "/sys/devices/platform/dfrgx/devfreq/dfrgx/max_freq";
    private static final String MIN_POWERVR_FREQ = "/sys/devices/platform/dfrgx/devfreq/dfrgx/min_freq";
    private static final String AVAILABLE_POWERVR_FREQS = "/sys/devices/platform/dfrgx/devfreq/dfrgx/available_frequencies";
    private static final String SCALING_POWERVR_GOVERNOR = "/sys/devices/platform/dfrgx/devfreq/dfrgx/governor";
    private static final String AVAILABLE_POWERVR_GOVERNORS = "/sys/devices/platform/dfrgx/devfreq/dfrgx/available_governors";

    private static final String MAX_EXYNOS_FREQ = "/sys/kernel/gpu/gpu_max_clock";
    private static final String MIN_EXYNOS_FREQ = "/sys/kernel/gpu/gpu_min_clock";
    private static final String CUR_EXYNOS_FREQ = "/sys/kernel/gpu/gpu_clock";
    private static final String AVAILABLE_EXYNOS_FREQS = "/sys/kernel/gpu/gpu_freq_table";
    private static final String SCALING_EXYNOS_GOVERNOR = "/sys/kernel/gpu/gpu_governor";
    private static final String AVAILABLE_EXYNOS_GOVERNORS = "/sys/kernel/gpu/gpu_available_governor";
    private static final String EXYNOS_GPUBUSY = "/sys/kernel/gpu/gpu_busy";

    // MediaTek / Mali GED & procfs paths
    private static final String MTK_GED_UTILIZATION = "/sys/kernel/ged/hal/gpu_utilization";
    private static final String MTK_GED_CUR_FREQ = "/sys/kernel/ged/hal/current_freqency";
    private static final String MTK_GED_GPU_LOADING = "/sys/module/ged/parameters/gpu_loading";
    private static final String MTK_MALI_UTILIZATION = "/proc/mali/utilization";
    private static final String MTK_MALI0_UTILIZATION = "/sys/class/misc/mali0/device/utilization";
    private static final String MTK_MALI0_GPUINFO = "/sys/class/misc/mali0/device/gpuinfo";
    private static final String MTK_GPUFREQV2_STATUS = "/proc/gpufreqv2/gpufreq_status";
    private static final String MTK_GPUFREQV2_OPP_TABLE = "/proc/gpufreqv2/gpu_working_opp_table";
    private static final String MTK_GPUFREQ_OPP_DUMP = "/proc/gpufreq/gpufreq_opp_dump";
    private static final String MTK_GPUFREQ_VAR_DUMP = "/proc/gpufreq/gpufreq_var_dump";

    private final List<String> mGpuBusys = new ArrayList<>();
    private final LinkedHashMap<String, Integer> mCurrentFreqs = new LinkedHashMap<>();
    private final LinkedHashMap<String, Integer> mMaxFreqs = new LinkedHashMap<>();
    private final LinkedHashMap<String, Integer> mMinFreqs = new LinkedHashMap<>();
    private final LinkedHashMap<String, Integer> mAvailableFreqs = new LinkedHashMap<>();
    private final List<String> mScalingGovernors = new ArrayList<>();
    private final List<String> mAvailableGovernors = new ArrayList<>();
    private final List<String> mTunables = new ArrayList<>();

    private final String DEVFREQ_DIR;
    private String TRANS_STAT;
    private String BUSY;
    private String CUR_FREQ;
    private int CUR_FREQ_OFFSET;
    private List<Integer> AVAILABLE_FREQS;
    private int AVAILABLE_FREQS_OFFSET;
    private String MAX_FREQ;
    private int MAX_FREQ_OFFSET;
    private String MIN_FREQ;
    private int MIN_FREQ_OFFSET;
    private String GOVERNOR;
    private String[] AVAILABLE_GOVERNORS;
    private String TUNABLES;
    private boolean mUseMtkCurFreq;
    private boolean mUseProcGpufreqV2CurFreq;
    private boolean mUseProcGpufreqCurFreq;

    private Integer[] AVAILABLE_2D_FREQS;

    private GPUFreq() {
        DEVFREQ_DIR = findDevfreqGpuDir();

        mGpuBusys.add(KGSL3D0_GPU_BUSY_PERCENTAGE);
        mGpuBusys.add(KGSL3D0_GPUBUSY);
        mGpuBusys.add(KGSL3D0_DEVFREQ_GPUBUSY);
        mGpuBusys.add(EXYNOS_GPUBUSY);
        mGpuBusys.add(MTK_GED_UTILIZATION);
        mGpuBusys.add(MTK_GED_GPU_LOADING);
        mGpuBusys.add(MTK_MALI_UTILIZATION);
        mGpuBusys.add(MTK_MALI0_UTILIZATION);

        mCurrentFreqs.put(CUR_KGSL3D0_FREQ, 1000000);
        mCurrentFreqs.put(CUR_KGSL3D0_DEVFREQ_FREQ, 1000000);
        mCurrentFreqs.put(CUR_KGSL3D0_DEVFREQ_CUR_FREQ, 1000000);
        mCurrentFreqs.put(CUR_OMAP_FREQ, 1000000);
        mCurrentFreqs.put(CUR_TEGRA_FREQ, 1000000);
        mCurrentFreqs.put(CUR_POWERVR_FREQ, 1000);
        mCurrentFreqs.put(CUR_EXYNOS_FREQ, 1000);

        mMaxFreqs.put(MAX_KGSL3D0_FREQ, 1000000);
        mMaxFreqs.put(MAX_KGSL3D0_DEVFREQ_FREQ, 1000000);
        mMaxFreqs.put(MAX_KGSL3D0_DEVFREQ_MAX_FREQ, 1000000);
        mMaxFreqs.put(MAX_CLOCK_MHZ_KGSL3D0, 1);
        mMaxFreqs.put(MAX_OMAP_FREQ, 1000000);
        mMaxFreqs.put(MAX_TEGRA_FREQ, 1000000);
        mMaxFreqs.put(MAX_POWERVR_FREQ, 1000);
        mMaxFreqs.put(MAX_EXYNOS_FREQ, 1000);

        if (hasGPUMinClockMHZ()) {
            mMinFreqs.put(MIN_CLOCK_MHZK_GSL3D0_DEVFREQ_FREQ, 1);
        } else {
            mMinFreqs.put(MIN_KGSL3D0_DEVFREQ_FREQ, 1000000);
        }
        mMinFreqs.put(MIN_TEGRA_FREQ, 1000000);
        mMinFreqs.put(MIN_POWERVR_FREQ, 1000);
        mMinFreqs.put(MIN_EXYNOS_FREQ, 1000);

        mAvailableFreqs.put(AVAILABLE_KGSL3D0_FREQS, 1000000);
        mAvailableFreqs.put(AVAILABLE_KGSL3D0_DEVFREQ_FREQS, 1000000);
        mAvailableFreqs.put(AVAILABLE_KGSL3D0_DEVFREQ_DEV_FREQS, 1000000);
        mAvailableFreqs.put(AVAILABLE_OMAP_FREQS, 1000000);
        mAvailableFreqs.put(AVAILABLE_TEGRA_FREQS, 1000000);
        mAvailableFreqs.put(AVAILABLE_POWERVR_FREQS, 1000);
        mAvailableFreqs.put(AVAILABLE_EXYNOS_FREQS, 1000);

        mScalingGovernors.add(SCALING_KGSL3D0_GOVERNOR);
        mScalingGovernors.add(SCALING_KGSL3D0_DEVFREQ_GOVERNOR);
        mScalingGovernors.add(SCALING_OMAP_GOVERNOR);
        mScalingGovernors.add(SCALING_POWERVR_GOVERNOR);
        mScalingGovernors.add(SCALING_EXYNOS_GOVERNOR);

        mAvailableGovernors.add(AVAILABLE_KGSL3D0_DEVFREQ_GOVERNORS);
        mAvailableGovernors.add(AVAILABLE_OMAP_GOVERNORS);
        mAvailableGovernors.add(AVAILABLE_POWERVR_GOVERNORS);
        mAvailableGovernors.add(AVAILABLE_EXYNOS_GOVERNORS);

        mTunables.add(TUNABLES_OMAP);

        if (DEVFREQ_DIR != null) {
            mCurrentFreqs.put(DEVFREQ_DIR + "/cur_freq", 1000000);
            mMaxFreqs.put(DEVFREQ_DIR + "/max_freq", 1000000);
            mMinFreqs.put(DEVFREQ_DIR + "/min_freq", 1000000);
            mAvailableFreqs.put(DEVFREQ_DIR + "/available_frequencies", 1000000);
            mScalingGovernors.add(DEVFREQ_DIR + "/governor");
            mAvailableGovernors.add(DEVFREQ_DIR + "/available_governors");
            mTunables.add(DEVFREQ_DIR + "/%s");
        }
        mCurrentFreqs.put(MTK_GED_CUR_FREQ, 1000);

        for (String file : mGpuBusys) {
            if (Utils.existFile(file)) {
                BUSY = file;
                break;
            }
        }

        for (String file : mScalingGovernors) {
            if (Utils.existFile(file)) {
                GOVERNOR = file;
                break;
            }
        }

        boolean isDummyDevfreq = GOVERNOR != null && "dummy".equals(Utils.readFile(GOVERNOR).trim());
        mUseProcGpufreqV2CurFreq = Utils.existFile(MTK_GPUFREQV2_STATUS);
        mUseProcGpufreqCurFreq = Utils.existFile(MTK_GPUFREQ_VAR_DUMP);
        mUseMtkCurFreq = isDummyDevfreq || Utils.existFile(MTK_GED_CUR_FREQ)
                || mUseProcGpufreqV2CurFreq || mUseProcGpufreqCurFreq;

        if (!mUseMtkCurFreq) {
            for (String file : mCurrentFreqs.keySet()) {
                if (Utils.existFile(file)) {
                    CUR_FREQ = file;
                    CUR_FREQ_OFFSET = mCurrentFreqs.get(file);
                    break;
                }
            }
        } else {
            if (Utils.existFile(MTK_GED_CUR_FREQ)) {
                CUR_FREQ = MTK_GED_CUR_FREQ;
                CUR_FREQ_OFFSET = 1000;
            } else if (!mUseProcGpufreqV2CurFreq && !mUseProcGpufreqCurFreq && DEVFREQ_DIR != null
                    && Utils.existFile(DEVFREQ_DIR + "/cur_freq")) {
                CUR_FREQ = DEVFREQ_DIR + "/cur_freq";
                CUR_FREQ_OFFSET = 1000000;
            } else {
                CUR_FREQ_OFFSET = 1000;
            }
        }

        for (String file : mAvailableFreqs.keySet()) {
            if (Utils.existFile(file)) {
                String content = Utils.readFile(file).trim();
                if (!content.isEmpty()) {
                    String[] freqs = content.split("\\s+");
                    AVAILABLE_FREQS = new ArrayList<>();
                    for (String freq : freqs) {
                        int val = Utils.strToInt(freq);
                        if (val > 0 && !AVAILABLE_FREQS.contains(val)) {
                            AVAILABLE_FREQS.add(val);
                        }
                    }
                    if (!AVAILABLE_FREQS.isEmpty()) {
                        AVAILABLE_FREQS_OFFSET = mAvailableFreqs.get(file);
                        Collections.sort(AVAILABLE_FREQS);
                        break;
                    } else {
                        AVAILABLE_FREQS = null;
                    }
                }
            }
        }
        if (AVAILABLE_FREQS == null) {
            loadProcOppFreqs();
        }

        for (String file : mMaxFreqs.keySet()) {
            if (Utils.existFile(file)) {
                MAX_FREQ = file;
                MAX_FREQ_OFFSET = mMaxFreqs.get(file);
                break;
            }
        }

        for (String file : mMinFreqs.keySet()) {
            if (Utils.existFile(file)) {
                MIN_FREQ = file;
                MIN_FREQ_OFFSET = mMinFreqs.get(file);
                break;
            }
        }

        for (String file : mAvailableGovernors) {
            if (Utils.existFile(file)) {
                String content = Utils.readFile(file).trim();
                if (!content.isEmpty()) {
                    AVAILABLE_GOVERNORS = content.split("\\s+");
                    break;
                }
            }
        }
        if (AVAILABLE_GOVERNORS == null) {
            AVAILABLE_GOVERNORS = GENERIC_GOVERNORS.split(" ");
        }

        for (String tunables : mTunables) {
            if (Utils.existFile(Utils.strFormat(tunables, ""))) {
                TUNABLES = tunables;
                break;
            }
        }

        if (Utils.existFile(KGSL3D0_DEVFREQ_TRANS_STAT)) {
            TRANS_STAT = KGSL3D0_DEVFREQ_TRANS_STAT;
        } else if (DEVFREQ_DIR != null && Utils.existFile(DEVFREQ_DIR + "/trans_stat")) {
            TRANS_STAT = DEVFREQ_DIR + "/trans_stat";
        }
    }

    private String findDevfreqGpuDir() {
        String kgslDevfreq = "/sys/class/kgsl/kgsl-3d0/devfreq";
        if (Utils.existFile(kgslDevfreq)) {
            return kgslDevfreq;
        }
        String devfreqBase = "/sys/class/devfreq";
        if (Utils.existFile(devfreqBase)) {
            File[] entries = SuFile.open(devfreqBase).listFiles();
            if (entries != null) {
                for (File entry : entries) {
                    String name = entry.getName().toLowerCase(Locale.ROOT);
                    if ((name.contains("mali") || name.contains("kgsl-3d0") || name.contains("gpu")
                            || name.contains("adreno") || name.contains("pvr") || name.contains("sgx"))
                            && !name.contains("gpubw") && !name.contains("busmon")
                            && !name.contains("dvfsrc") && !name.contains("ddr")
                            && !name.contains("dram") && !name.contains("bus")
                            && !name.contains("lat") && !name.contains("bw")) {
                        String path = entry.getAbsolutePath();
                        if (Utils.existFile(path + "/cur_freq") || Utils.existFile(path + "/available_frequencies")) {
                            return path;
                        }
                    }
                }
            }
        }
        String maliDevfreqBase = "/sys/class/misc/mali0/device/devfreq";
        if (Utils.existFile(maliDevfreqBase)) {
            File[] entries = SuFile.open(maliDevfreqBase).listFiles();
            if (entries != null && entries.length > 0) {
                String path = entries[0].getAbsolutePath();
                if (Utils.existFile(path + "/cur_freq") || Utils.existFile(path + "/available_frequencies")) {
                    return path;
                }
            }
        }
        return null;
    }

    private void loadProcOppFreqs() {
        if (Utils.existFile(MTK_GPUFREQV2_OPP_TABLE)) {
            List<Integer> freqs = parseFreqsFromTable(Utils.readFile(MTK_GPUFREQV2_OPP_TABLE),
                    Pattern.compile("freq:\\s*(\\d+)"));
            if (!freqs.isEmpty()) {
                AVAILABLE_FREQS = freqs;
                AVAILABLE_FREQS_OFFSET = 1000;
                return;
            }
        }
        if (Utils.existFile(MTK_GPUFREQ_OPP_DUMP)) {
            List<Integer> freqs = parseFreqsFromTable(Utils.readFile(MTK_GPUFREQ_OPP_DUMP),
                    Pattern.compile("freq\\s*=\\s*(\\d+)"));
            if (!freqs.isEmpty()) {
                AVAILABLE_FREQS = freqs;
                AVAILABLE_FREQS_OFFSET = 1000;
            }
        }
    }

    private List<Integer> parseFreqsFromTable(String content, Pattern pattern) {
        List<Integer> freqs = new ArrayList<>();
        if (content == null || content.isEmpty()) {
            return freqs;
        }
        Matcher matcher = pattern.matcher(content);
        while (matcher.find()) {
            int freq = Utils.strToInt(matcher.group(1));
            if (freq > 0 && !freqs.contains(freq)) {
                freqs.add(freq);
            }
        }
        Collections.sort(freqs);
        return freqs;
    }

    public String getModel() {
        if (Utils.existFile(KGSL3D0_GPU_MODEL)) {
            String model = Utils.readFile(KGSL3D0_GPU_MODEL).trim();
            if (!model.isEmpty()) {
                return model;
            }
        }
        if (Utils.existFile(MTK_MALI0_GPUINFO)) {
            String info = Utils.readFile(MTK_MALI0_GPUINFO).trim();
            if (!info.isEmpty()) {
                return info.split("\\r?\\n")[0].trim();
            }
        }
        if (DEVFREQ_DIR != null && Utils.existFile(DEVFREQ_DIR + "/name")) {
            String name = Utils.readFile(DEVFREQ_DIR + "/name").trim();
            if (!name.isEmpty()) {
                return name;
            }
        }
        return "";
    }

    public String getTunables(String governor) {
        if (TUNABLES == null || governor == null) {
            return "";
        }
        String path = Utils.strFormat(TUNABLES, governor);
        if (Utils.existFile(path)) {
            return path;
        }
        if (DEVFREQ_DIR != null && Utils.existFile(DEVFREQ_DIR)) {
            return DEVFREQ_DIR;
        }
        if (Utils.existFile("/sys/class/kgsl/kgsl-3d0/devfreq")) {
            return "/sys/class/kgsl/kgsl-3d0/devfreq";
        }
        return path;
    }

    public boolean hasTunables(String governor) {
        if (TUNABLES == null || governor == null) {
            return false;
        }
        String path = Utils.strFormat(TUNABLES, governor);
        return Utils.existFile(path);
    }

    public void set2dGovernor(String value, Context context) {
        run(Control.write(value, SCALING_KGSL2D0_QCOM_GOVERNOR), SCALING_KGSL2D0_QCOM_GOVERNOR, context);
    }

    public String get2dGovernor() {
        return has2dGovernor() ? Utils.readFile(SCALING_KGSL2D0_QCOM_GOVERNOR) : "";
    }

    public List<String> get2dAvailableGovernors() {
        return Arrays.asList(GENERIC_GOVERNORS.split(" "));
    }

    public boolean has2dGovernor() {
        return Utils.existFile(SCALING_KGSL2D0_QCOM_GOVERNOR);
    }

    public void set2dMaxFreq(int value, Context context) {
        run(Control.write(String.valueOf(value), MAX_KGSL2D0_QCOM_FREQ), MAX_KGSL2D0_QCOM_FREQ, context);
    }

    public int get2dMaxFreq() {
        return has2dMaxFreq() ? Utils.strToInt(Utils.readFile(MAX_KGSL2D0_QCOM_FREQ)) : 0;
    }

    public boolean has2dMaxFreq() {
        return Utils.existFile(MAX_KGSL2D0_QCOM_FREQ);
    }

    public List<String> get2dAdjustedFreqs(Context context) {
        List<String> list = new ArrayList<>();
        for (int freq : get2dAvailableFreqs()) {
            list.add((freq / 1000000) + context.getString(R.string.mhz));
        }
        return list;
    }

    public List<Integer> get2dAvailableFreqs() {
        if (AVAILABLE_2D_FREQS == null) {
            if (Utils.existFile(AVAILABLE_KGSL2D0_QCOM_FREQS)) {
                String[] freqs = Utils.readFile(AVAILABLE_KGSL2D0_QCOM_FREQS).split(" ");
                AVAILABLE_2D_FREQS = new Integer[freqs.length];
                for (int i = 0; i < freqs.length; i++) {
                    AVAILABLE_2D_FREQS[i] = Utils.strToInt(freqs[i]);
                }
            }
        }
        if (AVAILABLE_2D_FREQS == null) return null;
        List<Integer> list = Arrays.asList(AVAILABLE_2D_FREQS);
        Collections.sort(list);
        return list;
    }

    public int get2dCurFreq() {
        return has2dCurFreq() ? Utils.strToInt(Utils.readFile(CUR_KGSL2D0_QCOM_FREQ)) : 0;
    }

    public boolean has2dCurFreq() {
        return Utils.existFile(CUR_KGSL2D0_QCOM_FREQ);
    }

    public void setGovernor(String value, Context context) {
        if (hasGovernor()) {
            run(Control.write(value, GOVERNOR), GOVERNOR, context);
        }
    }

    public List<String> getAvailableGovernors() {
        return Arrays.asList(AVAILABLE_GOVERNORS);
    }

    public String getGovernor() {
        return getGovernor(true);
    }

    public String getGovernor(boolean root) {
        return hasGovernor() ? Utils.readFile(GOVERNOR, root).trim() : "";
    }

    /**
     * Resolves a human-readable active GPU governor label across Adreno/Mali/MediaTek/Exynos nodes,
     * falling back gracefully when governor selection is delegated to MediaTek GED DVFS.
     */
    public String getDisplayGovernor() {
        String gov = hasGovernor() ? getGovernor(true) : "";
        if (!gov.isEmpty()) {
            if ("dummy".equalsIgnoreCase(gov) && GPUMisc.hasGpuDvfsEnable() && GPUMisc.isGpuDvfsEnabled()) {
                return "ged_dvfs (dummy)";
            }
            return gov;
        }
        if (GPUMisc.hasGpuDvfsEnable() && GPUMisc.isGpuDvfsEnabled()) {
            return "ged_dvfs";
        }
        return "";
    }

    public boolean hasGovernor() {
        return GOVERNOR != null;
    }

    public void setMinFreq(int value, Context context) {
        if (hasMinFreq()) {
            int converted = convertFreq(value, AVAILABLE_FREQS_OFFSET, MIN_FREQ_OFFSET);
            run(Control.write(String.valueOf(converted), MIN_FREQ), MIN_FREQ, context);
        }
    }

    public int getMinFreqOffset() {
        return MIN_FREQ_OFFSET;
    }

    public int getMinFreq() {
        return hasMinFreq() ? Utils.strToInt(Utils.readFile(MIN_FREQ).trim()) : 0;
    }

    public boolean hasMinFreq() {
        return MIN_FREQ != null;
    }

    public void setMaxFreq(int value, Context context) {
        if (hasMaxFreq()) {
            int converted = convertFreq(value, AVAILABLE_FREQS_OFFSET, MAX_FREQ_OFFSET);
            run(Control.write(String.valueOf(converted), MAX_FREQ), MAX_FREQ, context);
        }
    }

    public int getMaxFreqOffset() {
        return MAX_FREQ_OFFSET;
    }

    public int getMaxFreq() {
        return hasMaxFreq() ? Utils.strToInt(Utils.readFile(MAX_FREQ).trim()) : 0;
    }

    public boolean hasMaxFreq() {
        return MAX_FREQ != null;
    }

    private int convertFreq(int value, int fromOffset, int toOffset) {
        if (fromOffset <= 0 || toOffset <= 0 || fromOffset == toOffset) {
            return value;
        }
        return (int) ((long) value * toOffset / fromOffset);
    }

    public List<String> getAdjustedFreqs(Context context) {
        List<String> list = new ArrayList<>();
        if (AVAILABLE_FREQS == null || AVAILABLE_FREQS_OFFSET == 0) {
            return list;
        }
        for (int freq : getAvailableFreqs()) {
            list.add((freq / AVAILABLE_FREQS_OFFSET) + context.getString(R.string.mhz));
        }
        return list;
    }

    public List<Integer> getAvailableFreqs() {
        return AVAILABLE_FREQS;
    }

    public int getAvailableFreqsOffset() {
        return AVAILABLE_FREQS_OFFSET;
    }

    public int getCurFreqOffset() {
        return CUR_FREQ_OFFSET;
    }

    public static int toMhz(long raw) {
        if (raw <= 0) {
            return 0;
        }
        if (raw >= 10_000_000L) {
            return (int) (raw / 1_000_000L);
        }
        if (raw >= 10_000L) {
            return (int) (raw / 1_000L);
        }
        return (int) raw;
    }

    public int getCurFreqMhz() {
        if (mUseMtkCurFreq) {
            if (Utils.existFile(MTK_GED_CUR_FREQ)) {
                int gedVal = Utils.strToInt(Utils.readFile(MTK_GED_CUR_FREQ).trim());
                if (gedVal > 0) {
                    return toMhz(gedVal);
                }
            }
            if (mUseProcGpufreqV2CurFreq) {
                String status = Utils.readFile(MTK_GPUFREQV2_STATUS);
                Matcher powerM = Pattern.compile("PowerCount:\\s*(\\d+)").matcher(status);
                boolean hasPowerCount = powerM.find();
                int powerCount = hasPowerCount ? Utils.strToInt(powerM.group(1)) : 1;
                if (hasPowerCount && powerCount == 0) {
                    return 0;
                }
                Matcher m = Pattern.compile("Freq:\\s*(\\d+)").matcher(status);
                if (m.find()) {
                    return toMhz(Utils.strToInt(m.group(1)));
                }
            }
            if (mUseProcGpufreqCurFreq) {
                Matcher m = Pattern.compile("g_cur_opp_freq\\s*=\\s*(\\d+)").matcher(Utils.readFile(MTK_GPUFREQ_VAR_DUMP));
                if (m.find()) {
                    return toMhz(Utils.strToInt(m.group(1)));
                }
            }
        }
        int raw = getCurFreq();
        if (raw <= 0) {
            return 0;
        }
        if (CUR_FREQ_OFFSET > 0 && raw >= CUR_FREQ_OFFSET) {
            int val = raw / CUR_FREQ_OFFSET;
            if (val <= 10_000) {
                return val;
            }
        }
        return toMhz(raw);
    }

    public int getCurFreq() {
        if (CUR_FREQ != null) {
            int val = Utils.strToInt(Utils.readFile(CUR_FREQ).trim());
            if (val > 0) {
                return val;
            }
        }
        if (mUseProcGpufreqV2CurFreq) {
            Matcher m = Pattern.compile("Freq:\\s*(\\d+)").matcher(Utils.readFile(MTK_GPUFREQV2_STATUS));
            if (m.find()) {
                return Utils.strToInt(m.group(1));
            }
        }
        if (mUseProcGpufreqCurFreq) {
            Matcher m = Pattern.compile("g_cur_opp_freq\\s*=\\s*(\\d+)").matcher(Utils.readFile(MTK_GPUFREQ_VAR_DUMP));
            if (m.find()) {
                return Utils.strToInt(m.group(1));
            }
        }
        return 0;
    }

    public boolean hasGPUMinClockMHZ() {
        return Utils.existFile(MIN_CLOCK_MHZK_GSL3D0_DEVFREQ_FREQ);
    }

    public boolean hasCurFreq() {
        return CUR_FREQ != null || mUseProcGpufreqV2CurFreq || mUseProcGpufreqCurFreq;
    }

    public int getBusy() {
        if (!hasBusy()) {
            return 0;
        }
        String value = Utils.readFile(BUSY).trim();
        if (value.isEmpty()) {
            return 0;
        }
        if (BUSY.equals(EXYNOS_GPUBUSY) || BUSY.equals(KGSL3D0_GPU_BUSY_PERCENTAGE)) {
            return Utils.strToInt(value.replace("%", "").trim());
        }
        if (BUSY.equals(MTK_GED_UTILIZATION)) {
            String[] parts = value.split("\\s+");
            return parts.length > 0 ? Utils.strToInt(parts[0]) : 0;
        }
        if (BUSY.equals(MTK_GED_GPU_LOADING) || BUSY.equals(MTK_MALI_UTILIZATION) || BUSY.equals(MTK_MALI0_UTILIZATION)) {
            return Utils.strToInt(value.replace("%", "").trim().split("\\s+")[0]);
        }
        String[] values = value.split("\\s+");
        if (values.length < 2) {
            return 0;
        }
        float arg1 = Utils.strToFloat(values[0]);
        float arg2 = Utils.strToFloat(values[1]);
        return arg2 == 0 ? 0 : Math.round(arg1 / arg2 * 100f);
    }

    public boolean hasBusy() {
        return BUSY != null;
    }

    public boolean hasTransStat() {
        return TRANS_STAT != null && !getTransStatRows().isEmpty();
    }

    public static class TransStatRow {
        public final int freqMhz;
        public final long timeMs;

        TransStatRow(int freqMhz, long timeMs) {
            this.freqMhz = freqMhz;
            this.timeMs = timeMs;
        }
    }

    public List<TransStatRow> getTransStatRows() {
        if (TRANS_STAT == null) {
            return new ArrayList<>();
        }
        return parseTransStatRows(Utils.readFile(TRANS_STAT));
    }

    public static List<TransStatRow> parseTransStatRows(String content) {
        List<TransStatRow> rows = new ArrayList<>();
        if (content == null || content.isEmpty()) {
            return rows;
        }
        Pattern rowPattern = Pattern.compile("^\\*?\\s*(\\d+)\\s*:\\s*.*\\s+(\\d+)\\s*$");
        for (String line : content.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("From") || trimmed.startsWith("Total")) {
                continue;
            }
            Matcher matcher = rowPattern.matcher(trimmed);
            if (matcher.matches()) {
                long freqRaw = 0;
                long timeMs = 0;
                try {
                    freqRaw = Long.parseLong(matcher.group(1));
                    timeMs = Long.parseLong(matcher.group(2));
                } catch (NumberFormatException ignored) {
                }
                if (freqRaw > 0) {
                    int freqMhz = toMhz(freqRaw);
                    rows.add(new TransStatRow(freqMhz, timeMs));
                }
            }
        }
        return rows;
    }

    public boolean supported() {
        return hasCurFreq()
                || (hasMaxFreq() && getAvailableFreqs() != null)
                || (hasMinFreq() && getAvailableFreqs() != null)
                || hasGovernor()
                || has2dCurFreq()
                || (has2dMaxFreq() && get2dAvailableFreqs() != null)
                || has2dGovernor();
    }

    private void run(String command, String id, Context context) {
        Control.runSetting(command, ApplyOnBootFragment.GPU, id, context);
    }

}
