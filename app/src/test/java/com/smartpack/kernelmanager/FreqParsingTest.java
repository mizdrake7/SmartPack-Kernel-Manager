package com.smartpack.kernelmanager;

import com.smartpack.kernelmanager.utils.kernel.cpu.CPUFreq;
import com.smartpack.kernelmanager.utils.kernel.gpu.GPUFreq;
import com.smartpack.kernelmanager.utils.kernel.gpu.GPUMisc;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class FreqParsingTest {

    @Test
    public void parseCpuList_handlesSpaceAndRanges() {
        assertEquals(Arrays.asList(0, 1, 2, 3, 4, 5), CPUFreq.parseCpuList("0 1 2 3 4 5 "));
        assertEquals(Arrays.asList(6, 7), CPUFreq.parseCpuList("6 7"));
        assertEquals(Arrays.asList(0, 1, 2, 3), CPUFreq.parseCpuList("0-3"));
        assertEquals(Arrays.asList(4, 5, 6, 7), CPUFreq.parseCpuList("4-6 7"));
        assertEquals(Collections.emptyList(), CPUFreq.parseCpuList(""));
        assertEquals(Collections.emptyList(), CPUFreq.parseCpuList(null));
    }

    @Test
    public void parseAvailableFreqs_sortsDescendingMtkAndFiltersInvalid() {
        String mtkAvail = "2200000 2100000 2000000 1900000 1800000 700000 ";
        List<Integer> parsed = CPUFreq.parseAvailableFreqs(mtkAvail);
        assertEquals(Arrays.asList(700000, 1800000, 1900000, 2000000, 2100000, 2200000), parsed);
    }

    @Test
    public void parseAvailableFreqs_deduplicatesAndIgnoresZero() {
        String raw = "0 650000 1000000 650000 bad 1800000";
        assertEquals(Arrays.asList(650000, 1000000, 1800000), CPUFreq.parseAvailableFreqs(raw));
    }

    @Test
    public void selectCurFreq_prefersScalingWithCpuinfoFallback() {
        assertEquals(650000, CPUFreq.selectCurFreq(650000, 1600000));
        assertEquals(1800000, CPUFreq.selectCurFreq(1800000, 1900000));
        assertEquals(1900000, CPUFreq.selectCurFreq(0, 1900000));
        assertEquals(0, CPUFreq.selectCurFreq(0, 0));
    }

    @Test
    public void gpuToMhz_normalizesHzKhzAndMhz() {
        assertEquals(1072, GPUFreq.toMhz(1072000000L));
        assertEquals(990, GPUFreq.toMhz(990000L));
        assertEquals(990, GPUFreq.toMhz(990L));
        assertEquals(0, GPUFreq.toMhz(0L));
        assertEquals(0, GPUFreq.toMhz(-5L));
    }

    @Test
    public void gpuTransStat_parsesQcomAndMtkRows() {
        String sample = "     From  :   To\n"
                + "           :  585000000  400000000   time(ms)\n"
                + "* 585000000:          0          5     12000\n"
                + "  400000000:          5          0     48000\n"
                + "Total transition : 10\n";
        List<GPUFreq.TransStatRow> rows = GPUFreq.parseTransStatRows(sample);
        assertEquals(2, rows.size());
        assertEquals(585, rows.get(0).freqMhz);
        assertEquals(12000L, rows.get(0).timeMs);
        assertEquals(400, rows.get(1).freqMhz);
        assertEquals(48000L, rows.get(1).timeMs);
    }

    @Test
    public void mtkOppTableAndStatus_parsesV2AndLegacy() {
        String v2Table = "[00] freq: 1072000, volt: 78750, vsram: 78750, posdiv: 1, margin: 10000, power: 832\n"
                + "[06] freq: 990000, volt: 75000, vsram: 75000, posdiv: 1, margin: 10000, power: 710\n";
        List<GPUMisc.MtkOppEntry> v2 = GPUMisc.parseMtkOppTable(v2Table, true);
        assertEquals(2, v2.size());
        assertEquals(0, v2.get(0).index);
        assertEquals(1072000, v2.get(0).freqKhz);
        assertEquals(832, v2.get(0).power);
        assertEquals(6, v2.get(1).index);
        assertEquals(990000, v2.get(1).freqKhz);

        String v1Table = "[0] freq = 800000, volt = 85000, gpufreq_power = 500\n";
        List<GPUMisc.MtkOppEntry> v1 = GPUMisc.parseMtkOppTable(v1Table, false);
        assertEquals(1, v1.size());
        assertEquals(800000, v1.get(0).freqKhz);

        String status = "[GPU   OPP]      Index:  6, Freq:  990000, Volt:  75000, Vsram:  75000\n"
                + "[MFGSYS Config]  Temperature: 49'C, GPUTemperComp: 0/0\n";
        assertEquals("OPP 6 • 990 MHz • 750.0 mV • 49°C", GPUMisc.parseMtkGpufreqStatusSummary(status));
    }
}
