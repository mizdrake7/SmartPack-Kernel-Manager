package com.smartpack.kernelmanager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.smartpack.kernelmanager.services.overlay.PerformanceOverlayService;
import com.smartpack.kernelmanager.services.profile.PerAppMonitorService;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.kernel.allthermal.AllThermalSensors;
import com.smartpack.kernelmanager.utils.kernel.battery.Battery;
import com.smartpack.kernelmanager.utils.kernel.battery.BatteryMonitor;
import com.smartpack.kernelmanager.utils.kernel.cpu.CPUFreq;
import com.smartpack.kernelmanager.utils.kernel.cpu.Uclamp;
import com.smartpack.kernelmanager.utils.kernel.devfreq.Devfreq;
import com.smartpack.kernelmanager.utils.kernel.io.IO;
import com.smartpack.kernelmanager.utils.other.Contributors;
import com.smartpack.kernelmanager.utils.root.RootUtils;
import com.smartpack.kernelmanager.utils.tools.Backup;
import com.smartpack.kernelmanager.utils.tools.SmartPack;
import com.smartpack.kernelmanager.utils.tools.UpdateCheck;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class KernelFeaturesTest {

    @Test
    public void parsesBatchedSysfsDelimitedOutput() {
        List<String> paths = Arrays.asList(
                "/sys/class/thermal/thermal_zone0/temp",
                "/sys/class/thermal/thermal_zone1/temp",
                "/sys/class/thermal/thermal_zone2/temp");
        String raw = "___SPKM_BATCH___0\n42500\n"
                + "___SPKM_BATCH___1\n\n"
                + "___SPKM_BATCH___2\n37100\n";

        Map<String, String> parsed = Utils.parseBatchOutput(raw, paths, "___SPKM_BATCH___");
        assertEquals("42500", parsed.get(paths.get(0)));
        assertEquals("", parsed.get(paths.get(1)));
        assertEquals("37100", parsed.get(paths.get(2)));
    }

    @Test
    public void normalizesBatteryCurrentWattsAndSmartLimit() {
        assertEquals(1850, Battery.normalizeCurrentMa("1850000"));
        assertEquals(420, Battery.normalizeCurrentMa("-420000"));
        assertEquals(550, Battery.normalizeCurrentMa("-550"));
        assertEquals(7.4, Battery.computePowerWatts(4000, 1850), 0.01);

        assertTrue(Battery.shouldPauseCharging(true, 80, 80));
        assertFalse(Battery.shouldPauseCharging(true, 80, 79));
        assertTrue(Battery.shouldResumeCharging(true, 80, 5, 75));
        assertFalse(Battery.shouldResumeCharging(true, 80, 5, 76));

        assertEquals(5.0, BatteryMonitor.computeRatePerHour(5, 3_600_000L), 0.01);
        assertEquals("2h 00m", BatteryMonitor.formatEta(50, 1250, true, 5000));
    }

    @Test
    public void parsesAndFormatsUclampNodes() {
        assertEquals(100, Uclamp.parseUclampPercent("max"));
        assertEquals(0, Uclamp.parseUclampPercent("0.00"));
        assertEquals(35, Uclamp.parseUclampPercent("35.40"));
        assertEquals("max", Uclamp.formatUclampValue(100, true));
        assertEquals("100", Uclamp.formatUclampValue(100, false));
        assertEquals("40", Uclamp.formatUclampValue(40, true));
    }

    @Test
    public void filtersDevfreqBusesAndFormatsValues() {
        assertTrue(Devfreq.isShaderGpuDevfreq("5000000.qcom,kgsl-3d0"));
        assertTrue(Devfreq.isShaderGpuDevfreq("13000000.mali"));
        assertFalse(Devfreq.isShaderGpuDevfreq("mtk-dvfsrc-devfreq"));
        assertFalse(Devfreq.isShaderGpuDevfreq("soc:qcom,gpubw"));
        assertFalse(Devfreq.isShaderGpuDevfreq("soc:qcom,cpu-llcc-ddr-bw"));

        assertEquals("6881", Devfreq.formatDevfreqValue(6881));
        assertEquals("800 MHz", Devfreq.formatDevfreqValue(800_000_000L));
        assertEquals(Arrays.asList(0L, 381L, 6881L), Devfreq.parseFrequencies("6881 0 381 0"));
    }

    @Test
    public void parsesForegroundDumpsysFpsAndBackupSlots() {
        String dumpsysColon = "mResumedActivity: ActivityRecord{abc u0 com.example.game/.MainActivity t42}";
        String dumpsysEq = "topResumedActivity=ActivityRecord{xyz u0 com.example.app/.HomeActivity t9}";
        assertEquals("com.example.game", PerAppMonitorService.parseTopPackageFromDumpsys(dumpsysColon));
        assertEquals("com.example.app", PerAppMonitorService.parseTopPackageFromDumpsys(dumpsysEq));
        assertEquals(120.0, PerformanceOverlayService.parseFpsString("fps: 120.0 duration:1000"), 0.01);

        List<String> slots = Backup.formatSlotPartitionCandidates("_b", "init_boot");
        assertTrue(slots.contains("/dev/block/bootdevice/by-name/init_boot_b"));
        assertTrue(slots.contains("/dev/block/by-name/init_boot_b"));
    }

    @Test
    public void computesCpuLoadFromProcStatCounters() {
        long[] prev = CPUFreq.parseTotalCpuCounters("cpu  1000 100 500 8000 200 50 50 0 0 0");
        long[] curr = CPUFreq.parseTotalCpuCounters("cpu  1250 100 600 8650 200 50 50 0 0 0");
        // active delta = 350, idle delta = 650, total = 1000 => 35%
        assertEquals(35, CPUFreq.computeTotalCpuUsagePercent(prev, curr));
    }

    @Test
    public void parsesIoSchedulerAndComputesDiskLoad() {
        assertEquals("mq-deadline", IO.parseActiveScheduler("none [mq-deadline] kyber bfq"));
        assertEquals("none", IO.parseActiveScheduler("none"));
        assertEquals("", IO.parseActiveScheduler(""));

        String diskstats = ""
                + "   8       0 sda 1200 50 4000 800 300 20 1200 400 0 950 1200\n"
                + " 179       0 mmcblk0 100 0 200 50 40 0 100 20 0 420 70\n";
        assertEquals(950L, IO.parseDiskStatsIoMs(diskstats, "sda"));
        assertEquals(420L, IO.parseDiskStatsIoMs(diskstats, "mmcblk0"));
        assertEquals(-1L, IO.parseDiskStatsIoMs(diskstats, "nvme0n1"));

        assertEquals(45, IO.computeIoLoadPercent(950L, 1400L, 10_000L, 11_000L));
        assertEquals(100, IO.computeIoLoadPercent(950L, 2500L, 10_000L, 11_000L));
        assertEquals(-1, IO.computeIoLoadPercent(950L, 1400L, 10_000L, 10_000L));
    }

    @Test
    public void returnsDeduplicatedRecentContributors() {
        List<Contributors.Contributor> recent = Contributors.getRecentContributors();
        assertEquals(5, recent.size());
        assertEquals("mizdrake7", recent.get(0).getLogin());
        assertEquals(31, recent.get(0).getContributions());
        assertEquals("Gabriel2392", recent.get(1).getLogin());
        assertEquals(13, recent.get(1).getContributions());
        for (int i = 1; i < recent.size(); i++) {
            assertTrue(recent.get(i - 1).getContributions() >= recent.get(i).getContributions());
        }

        List<Contributors.Contributor> remote = Arrays.asList(
                new Contributors.Contributor("Grarak", "Grarak", "", 1183),
                new Contributors.Contributor("sunilpaulmathew", "sunilpaulmathew", "", 1015),
                new Contributors.Contributor("mizdrake7", "", "https://avatars.githubusercontent.com/u/1", 28)
        );
        List<Contributors.Contributor> merged = Contributors.mergeContributors(remote, recent);
        assertEquals(7, merged.size());
        assertEquals("Grarak", merged.get(0).getLogin());
        assertEquals(1183, merged.get(0).getContributions());
        assertEquals("mizdrake7", merged.get(2).getLogin());
        assertEquals("MAdMiZ", merged.get(2).getDisplayName());
        assertEquals(31, merged.get(2).getContributions());

        Contributors empty = new Contributors("");
        assertFalse(empty.readable());
        assertEquals(0, empty.length());
    }

    @Test
    public void comparesGitHubReleaseVersions() {
        assertTrue(UpdateCheck.compareVersions("v18.1", "v18.0") > 0);
        assertTrue(UpdateCheck.compareVersions("18.0.1", "v18.0") > 0);
        assertEquals(0, UpdateCheck.compareVersions("v18.0", "18.0"));
        assertTrue(UpdateCheck.compareVersions("v17.9", "v18.0") < 0);
    }

    @Test
    public void filtersNonTemperatureThermalZones() {
        assertTrue(AllThermalSensors.isTemperatureZone("cpu_big0"));
        assertTrue(AllThermalSensors.isTemperatureZone("mtktscpu"));
        assertTrue(AllThermalSensors.isTemperatureZone("battery"));
        assertFalse(AllThermalSensors.isTemperatureZone("bcl_ibat_0"));
        assertFalse(AllThermalSensors.isTemperatureZone("vbat"));
        assertFalse(AllThermalSensors.isTemperatureZone("soc"));
        assertFalse(AllThermalSensors.isTemperatureZone(""));
        assertFalse(AllThermalSensors.isTemperatureZone(null));
    }

    @Test
    public void patchesAnyKernelUpdateBinaryAndEvaluatesReturnCodes() {
        String sample = "OUTFD=$2;\n"
                + "$BB chmod -R 755 tools bin;\n"
                + "ui_print \"Done!\";\n";
        String patched = SmartPack.patchAnyKernelUpdateBinary(sample, false);
        assertTrue(patched.contains("cp -f \"$F/busybox\" \"$AKHOME/tools\";"));
        assertFalse(patched.contains("mkbootfs"));

        String patchedMkbootfs = SmartPack.patchAnyKernelUpdateBinary(sample, true);
        assertTrue(patchedMkbootfs.contains("cp -f \"$F/mkbootfs\" \"$AKHOME/tools\";"));

        List<String> okOut = Arrays.asList("ui_print AnyKernel3", "ui_print Done!", "__SPKM_RC__=0");
        assertEquals(0, SmartPack.parseFlashReturnCode(okOut, 1));
        assertTrue(SmartPack.isAnyKernelSuccess(0, okOut));

        List<String> fake127 = Arrays.asList("ui_print Patching...", "sched_setattr: not found", "ui_print Done!", "__SPKM_RC__=127");
        assertEquals(127, SmartPack.parseFlashReturnCode(fake127, 0));
        assertTrue(SmartPack.isAnyKernelSuccess(127, fake127));

        List<String> realFail = Arrays.asList("ui_print Unsupported device", "__SPKM_RC__=1");
        assertFalse(SmartPack.isAnyKernelSuccess(1, realFail));
    }

    @Test
    public void formatsFlashOutputAndRebootCommandsCleanly() {
        List<String> raw = Arrays.asList(
                "ui_print Kernel, Version 6.1",
                "progress 0.50 0.00",
                "ui_print ",
                "ui_print Done!",
                "__SPKM_RC__=0",
                "success"
        );
        String formatted = Utils.getOutput(raw);
        assertTrue(formatted.contains("Kernel, Version 6.1\nDone!\nsuccess"));
        assertFalse(formatted.contains("progress"));
        assertFalse(formatted.contains("__SPKM_RC__"));

        assertEquals("sync; /system/bin/svc power reboot || /system/bin/reboot",
                RootUtils.buildRebootCommand(""));
        assertTrue(RootUtils.buildRebootCommand("recovery").contains("keyevent 26"));
        assertTrue(RootUtils.buildRebootCommand("edl").contains("edl"));
        assertTrue(RootUtils.buildRebootCommand("download").contains("download"));
        assertTrue(RootUtils.buildRebootCommand("shutdown").contains("shutdown"));
    }

    @Test
    public void includesDynamicAndModernPartitionCandidates() {
        List<String> dtbo = Backup.formatSlotPartitionCandidates("_b", "dtbo");
        assertTrue(dtbo.contains("/dev/block/bootdevice/by-name/dtbo_b"));
        assertTrue(dtbo.contains("/dev/block/by-name/dtbo_b"));
        assertTrue(dtbo.contains("/dev/block/mapper/dtbo_b"));

        assertEquals("_a", Backup.normalizeSlotSuffix("_a"));
        assertEquals("_a", Backup.normalizeSlotSuffix("a"));
        assertEquals("_a", Backup.normalizeSlotSuffix("0"));
        assertEquals("_b", Backup.normalizeSlotSuffix(" _B "));
        assertEquals("_b", Backup.normalizeSlotSuffix("1"));
        assertEquals("", Backup.normalizeSlotSuffix(""));
        assertEquals("", Backup.normalizeSlotSuffix(null));
    }
}
