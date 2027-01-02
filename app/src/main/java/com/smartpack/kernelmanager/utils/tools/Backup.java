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
package com.smartpack.kernelmanager.utils.tools;

import android.util.Log;

import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.root.RootUtils;
import com.topjohnwu.superuser.io.SuFile;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Created by willi on 09.07.16.
 */
public class Backup {

    private static final String TAG = Backup.class.getSimpleName();
    private static boolean identified;

    public enum PARTITION {
        BOOT("boot"),
        DTBO("dtbo"),
        INIT_BOOT("init_boot"),
        RECOVERY("recovery"),
        SYSTEM_DLKM("system_dlkm"),
        VBMETA("vbmeta"),
        VENDOR_BOOT("vendor_boot"),
        VENDOR_DLKM("vendor_dlkm"),
        VENDOR_KERNEL_BOOT("vendor_kernel_boot"),
        FOTA("fota");

        public final String partName;

        PARTITION(String partName) {
            this.partName = partName;
        }
    }

    private static final String[] Boot = {
            "/dev/block/bootdevice/by-name/boot",
            "/dev/block/platform/omap/omap_hsmmc.0/by-name/boot",
            "/dev/block/platform/sprd-sdhci.3/by-name/KERNEL",
            "/dev/block/platform/sdhci-tegra.3/by-name/LX",
            "/dev/block/platform/sdhci-tegra.3/by-name/LNX",
            "/dev/block/platform/dw_mmc.0/by-name/BOOT",
            "/dev/block/platform/12200000.dwmmc0/by-name/BOOT",
            "/dev/block/platform/msm_sdcc.1/by-name/Kernel",
            "/dev/block/platform/msm_sdcc.1/by-name/boot",
            "/dev/block/platform/sdhci.1/by-name/KERNEL",
            "/dev/block/platform/sdhci.1/by-name/boot",
            "/dev/block/nandc",
            "/dev/bootimg",
            "/dev/boot",
            /*
             * A/B devices: Partitions has both Boot & Recovery
             * Ref: https://source.android.com/devices/bootloader/partitions-images
             */
            "/dev/block/platform/soc/7824900.sdhci/by-name/boot" + getBootSlot(),
            "/dev/block/by-name/boot" + getBootSlot()
    };

    private static final String[] Recovery = {
            "/dev/block/bootdevice/by-name/recovery",
            "/dev/block/platform/omap/omap_hsmmc.0/by-name/recovery",
            "/dev/block/platform/omap/omap_hsmmc.1/by-name/recovery",
            "/dev/block/platform/sdhci-tegra.3/by-name/recovery",
            "/dev/block/platform/sdhci-pxav3.2/by-name/RECOVERY",
            "/dev/block/platform/comip-mmc.1/by-name/recovery",
            "/dev/block/platform/msm_sdcc.1/by-name/recovery",
            "/dev/block/platform/sprd-sdhci.3/by-name/KERNEL",
            "/dev/block/platform/sdhci-tegra.3/by-name/SOS",
            "/dev/block/platform/sdhci-tegra.3/by-name/USP",
            "/dev/block/platform/dw_mmc.0/by-name/recovery",
            "/dev/block/platform/dw_mmc.0/by-name/RECOVERY",
            "/dev/block/platform/12200000.dwmmc0/by-name/RECOVERY",
            "/dev/block/platform/hi_mci.1/by-name/recovery",
            "/dev/block/platform/sdhci-tegra.3/by-name/UP",
            "/dev/block/platform/sdhci-tegra.3/by-name/SS",
            "/dev/block/platform/sdhci.1/by-name/RECOVERY",
            "/dev/block/platform/sdhci.1/by-name/recovery",
            "/dev/block/platform/dw_mmc/by-name/recovery",
            "/dev/block/platform/dw_mmc/by-name/RECOVERY",
            "/dev/block/recovery",
            "/dev/block/nandg",
            "/dev/block/acta",
            "/dev/recovery"
    };

    public static void restore(File file, PARTITION partition_type) {
        restoreWithSizeCheck(file, partition_type, getBootSlot());
    }

    /**
     * Flashes an image to the target partition after verifying it fits within the block device.
     * Returns empty string on success or an error description on validation/flash failure.
     */
    public static String restoreWithSizeCheck(File file, PARTITION partition_type, String slotSuffix) {
        if (file == null || !file.exists()) {
            return "Image file not found";
        }
        String blockDevice = getPartitionForSlot(partition_type, slotSuffix);
        if (blockDevice == null || blockDevice.isEmpty()) {
            return "Partition block device not found";
        }
        long imageSize = file.length();
        long partSize = getBlockDeviceSizeBytes(blockDevice);
        if (partSize > 0 && imageSize > partSize) {
            return "Partition " + blockDevice + " (" + (partSize / 1024L / 1024L)
                    + " MB) is smaller than image (" + (imageSize / 1024L / 1024L) + " MB)";
        }
        String command = "dd if='" + file + "' of='" + blockDevice + "' && sync";
        Log.i(TAG, "Executing: " + command);
        int rc = RootUtils.runMountMasterLive(command, null);
        return rc == 0 ? "" : "dd exited with code " + rc;
    }

    public static void backup(String name, PARTITION partition_type) {
        SuFile.open(getPath(partition_type)).mkdirs();
        String part = getPartition(partition_type);
        if (part == null) return;
        String command = "dd if='" + part + "' of='" + getPath(partition_type) + "/" + name + "' && sync";
        Log.i(TAG, "Executing: " + command);
        RootUtils.runMountMasterLive(command, null);
    }

    public static String getPartition(PARTITION partition_type) {
        return getPartitionForSlot(partition_type, getBootSlot());
    }

    public static String getPartitionForSlot(PARTITION partition_type, String slotSuffix) {
        if (partition_type == null) return null;
        String slot = slotSuffix != null ? slotSuffix.trim() : "";
        switch (partition_type) {
            case BOOT:
                if (slot.equals(getBootSlot())) {
                    return getBootPartition();
                }
                return findSlotPartition("boot", slot);
            case INIT_BOOT:
                return findSlotPartition("init_boot", slot);
            case VENDOR_BOOT:
                return findSlotPartition("vendor_boot", slot);
            case DTBO:
                return findSlotPartition("dtbo", slot);
            case VBMETA:
                return findSlotPartition("vbmeta", slot);
            case SYSTEM_DLKM:
                return findSlotPartition("system_dlkm", slot);
            case VENDOR_DLKM:
                return findSlotPartition("vendor_dlkm", slot);
            case VENDOR_KERNEL_BOOT:
                return findSlotPartition("vendor_kernel_boot", slot);
            case RECOVERY:
                if (!slot.isEmpty()) {
                    return findSlotPartition("recovery", slot);
                }
                return getRecoveryPartition();
            case FOTA:
                return getFotaPartition();
            default:
                return null;
        }
    }

    public static String getPath(PARTITION partition_type) {
        String folder = partition_type != null ? partition_type.partName : "boot";
        File file = SuFile.open(Utils.getInternalDataStorage(), "backup/" + folder);
        if (file.exists() && file.isFile()) {
            file.delete();
        }
        file.mkdirs();
        return file.toString();
    }

    public static String getBundleBackupRoot() {
        File file = SuFile.open(Utils.getInternalDataStorage(), "backup/bundles");
        if (file.exists() && file.isFile()) {
            file.delete();
        }
        file.mkdirs();
        return file.toString();
    }

    public static List<String> getItemsList(PARTITION partition_type) {
        List<String> mList = new ArrayList<>();
        String path = getPath(partition_type);
        if (Utils.existFile(path)) {
            File[] files = SuFile.open(path).listFiles();
            if (files != null) {
                for (File file : files) {
                    mList.add(file.getName());
                }
            }
        }
        return mList;
    }

    public static List<PARTITION> getAvailablePartitions() {
        List<PARTITION> list = new ArrayList<>();
        for (PARTITION p : Arrays.asList(
                PARTITION.BOOT,
                PARTITION.INIT_BOOT,
                PARTITION.VENDOR_BOOT,
                PARTITION.VENDOR_KERNEL_BOOT,
                PARTITION.DTBO,
                PARTITION.VBMETA,
                PARTITION.VENDOR_DLKM,
                PARTITION.SYSTEM_DLKM,
                PARTITION.RECOVERY,
                PARTITION.FOTA)) {
            if (getPartition(p) != null) {
                list.add(p);
            }
        }
        return list;
    }

    public static String getBootPartition() {
        identified = false;
        for (String partition : Boot) {
            if (Utils.existFile(partition)) {
                identified = true;
                return partition;
            }
        }
        if (!identified) {
            String boot = RootUtils.runAndGetOutput("find /dev/block/ -type l -iname boot" + getBootSlot()).trim().split("\\r?\\n")[0];
            if (!boot.isEmpty() && Utils.existFile(boot)) {
                return boot;
            }
        }
        return null;
    }

    /**
     * Generates prioritized by-name and dynamic mapper block candidates for A/B and legacy partitions.
     */
    public static List<String> formatSlotPartitionCandidates(String slotSuffix, String baseName) {
        List<String> candidates = new ArrayList<>();
        if (baseName == null || baseName.isEmpty()) {
            return candidates;
        }
        String suffix = slotSuffix != null ? slotSuffix.trim() : "";
        String slotted = baseName + suffix;
        candidates.add("/dev/block/bootdevice/by-name/" + slotted);
        candidates.add("/dev/block/by-name/" + slotted);
        candidates.add("/dev/block/mapper/" + slotted);
        if (!suffix.isEmpty()) {
            candidates.add("/dev/block/bootdevice/by-name/" + baseName);
            candidates.add("/dev/block/by-name/" + baseName);
        }
        return candidates;
    }

    private static String findSlotPartition(String baseName, String slot) {
        for (String candidate : formatSlotPartitionCandidates(slot, baseName)) {
            if (Utils.existFile(candidate)) {
                return candidate;
            }
        }
        String target = baseName + (slot != null ? slot.trim() : "");
        String found = RootUtils.runAndGetOutput("find /dev/block/ -type l -iname '" + target + "'").trim().split("\\r?\\n")[0];
        if (!found.isEmpty() && Utils.existFile(found)) {
            return found;
        }
        return null;
    }

    public static String getInitBootPartition() {
        return getPartition(PARTITION.INIT_BOOT);
    }

    public static String getVendorBootPartition() {
        return getPartition(PARTITION.VENDOR_BOOT);
    }

    public static String getRecoveryPartition() {
        if (!isABDevice()) {
            identified = false;
            for (String partition : Recovery) {
                if (Utils.existFile(partition)) {
                    identified = true;
                    return partition;
                }
            }
            if (!identified) {
                String recovery = RootUtils.runAndGetOutput("find /dev/block/ -type l -iname recovery").trim().split("\\r?\\n")[0];
                if (!recovery.isEmpty() && Utils.existFile(recovery)) {
                    return recovery;
                }
            }
        } else {
            return findSlotPartition("recovery", getBootSlot());
        }
        return null;
    }

    public static String getFotaPartition() {
        String fota = "/dev/block/platform/msm_sdcc.1/by-name/FOTAKernel";
        if (Utils.existFile(fota)) {
            return fota;
        }
        return null;
    }

    public static final String KERNEL_FLASHER_BACKUPS_DIR = "/sdcard/KernelFlasher/backups";

    public static String normalizeSlotSuffix(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim().toLowerCase(Locale.US);
        if ("_a".equals(trimmed) || "a".equals(trimmed) || "0".equals(trimmed)) {
            return "_a";
        }
        if ("_b".equals(trimmed) || "b".equals(trimmed) || "1".equals(trimmed)) {
            return "_b";
        }
        return "";
    }

    public static String getBootSlot() {
        String slot = normalizeSlotSuffix(RootUtils.runAndGetOutput("getprop ro.boot.slot_suffix"));
        if (!slot.isEmpty()) {
            return slot;
        }
        String abUpdate = RootUtils.runAndGetOutput("getprop ro.build.ab_update").trim();
        if ("true".equalsIgnoreCase(abUpdate)) {
            String bootctl = getBootctlPath();
            if (bootctl != null) {
                return normalizeSlotSuffix(RootUtils.runMountMasterOutput("'" + bootctl + "' get-current-slot 2>/dev/null"));
            }
        }
        return "";
    }

    public static String getInactiveSlot() {
        String active = getBootSlot();
        if ("_a".equals(active)) return "_b";
        if ("_b".equals(active)) return "_a";
        return "";
    }

    public static boolean isABDevice() {
        String slot = getBootSlot();
        if ("_a".equals(slot) || "_b".equals(slot)) {
            return true;
        }
        String boot = getBootPartition();
        return boot != null && (boot.contains("boot_a") || boot.contains("boot_b"));
    }

    public static String getBootctlPath() {
        for (String p : new String[]{"/system/bin/bootctl", "/vendor/bin/bootctl", "/data/adb/ksu/bin/bootctl"}) {
            if (Utils.existFile(p)) return p;
        }
        String found = RootUtils.runAndGetOutput("command -v bootctl 2>/dev/null").trim();
        return !found.isEmpty() ? found : null;
    }

    public static String getHalInfo() {
        String bootctl = getBootctlPath();
        if (bootctl == null) return "";
        String out = RootUtils.runAndGetOutput("'" + bootctl + "' hal-info 2>/dev/null");
        if (out.contains("HAL Version:")) {
            return out.substring(out.indexOf("HAL Version:") + "HAL Version:".length()).trim();
        }
        return out.trim();
    }

    public static String getSlotStatusSummary(String slotSuffix) {
        String bootctl = getBootctlPath();
        if (bootctl == null || slotSuffix == null || slotSuffix.isEmpty()) return "";
        int slotNum = "_b".equals(slotSuffix) ? 1 : 0;
        int bootable = RootUtils.runMountMasterLive("'" + bootctl + "' is-slot-bootable " + slotNum, null);
        int successful = RootUtils.runMountMasterLive("'" + bootctl + "' is-slot-marked-successful " + slotNum, null);
        return "bootable=" + (bootable == 0 ? "Yes" : "No")
                + ", successful=" + (successful == 0 ? "Yes" : "No");
    }

    public static boolean switchActiveSlot() {
        String bootctl = getBootctlPath();
        if (bootctl == null || !isABDevice()) return false;
        int targetSlot = "_a".equals(getBootSlot()) ? 1 : 0;
        return RootUtils.runMountMasterLive("'" + bootctl + "' set-active-boot-slot " + targetSlot, null) == 0;
    }

    public static String getSusfsVersion() {
        String v = RootUtils.runAndGetOutput("susfsd version 2>/dev/null").trim();
        if (v.isEmpty()) {
            v = RootUtils.runAndGetOutput("ksu_susfs show version 2>/dev/null").trim();
        }
        return v;
    }

    public static long getBlockDeviceSizeBytes(String blockDevice) {
        if (blockDevice == null || blockDevice.isEmpty()) return -1L;
        String out = RootUtils.runMountMasterOutput("blockdev --getsize64 '" + blockDevice + "' 2>/dev/null || wc -c < '" + blockDevice + "' 2>/dev/null");
        return Utils.strToLong(out.trim());
    }

    public static String computeSha256(File file) {
        if (file == null || !file.exists()) return "";
        try (InputStream in = new FileInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) != -1) {
                md.update(buf, 0, len);
            }
            byte[] digest = md.digest();
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(String.format(Locale.US, "%02x", b & 0xff));
            }
            return hex.toString();
        } catch (IOException | NoSuchAlgorithmException ignored) {
            return "";
        }
    }

    /**
     * Backs up all available kernel/boot partitions into a bundle directory with a KernelFlasher-
     * compatible {@code backup.json} manifest containing SHA-256 checksums.
     */
    public static String backupAllPartitions(String bundleName, String kernelVersion) {
        String root = getBundleBackupRoot();
        File bundleDir = SuFile.open(root, bundleName);
        if (!bundleDir.mkdirs() && !bundleDir.exists()) {
            return "Failed to create backup directory";
        }
        String slot = getBootSlot();
        JSONObject hashes = new JSONObject();
        int count = 0;
        for (PARTITION p : getAvailablePartitions()) {
            if (p == PARTITION.FOTA) continue;
            String block = getPartitionForSlot(p, slot);
            if (block == null) continue;
            File outImg = new File(bundleDir, p.partName + ".img");
            int rc = RootUtils.runMountMasterLive("dd if='" + block + "' of='" + outImg.getAbsolutePath() + "' && sync", null);
            if (rc == 0 && outImg.exists() && outImg.length() > 0) {
                String sha = computeSha256(outImg);
                if (!sha.isEmpty()) {
                    try {
                        hashes.put(p.partName, sha);
                    } catch (JSONException ignored) {
                    }
                }
                count++;
            }
        }
        if (count == 0) {
            bundleDir.delete();
            return "No partitions were backed up";
        }
        try {
            JSONObject manifest = new JSONObject();
            manifest.put("name", bundleName);
            manifest.put("type", "raw");
            manifest.put("kernel_version", kernelVersion != null ? kernelVersion : "");
            manifest.put("slot", slot);
            manifest.put("hash_algorithm", "SHA-256");
            manifest.put("hashes", hashes);
            File manifestFile = new File(bundleDir, "backup.json");
            try (FileOutputStream fos = new FileOutputStream(manifestFile)) {
                fos.write(manifest.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (JSONException | IOException e) {
            return "Saved images but failed to write backup.json: " + e.getMessage();
        }
        return "";
    }

    public static List<File> getBundleBackupDirs() {
        List<File> dirs = new ArrayList<>();
        List<String> seenPaths = new ArrayList<>();
        for (String rootPath : new String[]{getBundleBackupRoot(), KERNEL_FLASHER_BACKUPS_DIR}) {
            File dir = SuFile.open(rootPath);
            File[] children = dir.listFiles();
            if (children == null) continue;
            for (File child : children) {
                if (child.isDirectory() && new File(child, "backup.json").exists()) {
                    String abs = child.getAbsolutePath();
                    if (!seenPaths.contains(abs)) {
                        seenPaths.add(abs);
                        dirs.add(child);
                    }
                }
            }
        }
        Collections.sort(dirs, (a, b) -> b.getName().compareToIgnoreCase(a.getName()));
        return dirs;
    }

    public static List<String> getBundleBackups() {
        List<String> list = new ArrayList<>();
        for (File dir : getBundleBackupDirs()) {
            list.add(dir.getName());
        }
        return list;
    }

    public static String restoreBundleBackup(File bundleDir, String slotSuffix) {
        if (bundleDir == null || !bundleDir.isDirectory()) {
            return "Invalid backup directory";
        }
        File manifestFile = new File(bundleDir, "backup.json");
        if (!manifestFile.exists()) {
            return "Missing backup.json manifest";
        }
        try {
            String raw = Utils.readFile(manifestFile.getAbsolutePath());
            JSONObject manifest = new JSONObject(raw);
            JSONObject hashes = manifest.optJSONObject("hashes");
            if (hashes == null || hashes.length() == 0) {
                return "backup.json contains no partition hashes";
            }
            Map<PARTITION, File> verified = new LinkedHashMap<>();
            Iterator<String> keys = hashes.keys();
            while (keys.hasNext()) {
                String partName = keys.next();
                String expectedSha = hashes.optString(partName, "");
                PARTITION part = null;
                for (PARTITION candidate : PARTITION.values()) {
                    if (candidate.partName.equals(partName)) {
                        part = candidate;
                        break;
                    }
                }
                if (part == null) continue;
                File img = new File(bundleDir, partName + ".img");
                if (!img.exists()) {
                    return "Missing image: " + img.getName();
                }
                if (!expectedSha.isEmpty()) {
                    String actualSha = computeSha256(img);
                    if (!expectedSha.equalsIgnoreCase(actualSha)) {
                        return "SHA-256 checksum mismatch for " + img.getName();
                    }
                }
                verified.put(part, img);
            }
            for (Map.Entry<PARTITION, File> entry : verified.entrySet()) {
                String err = restoreWithSizeCheck(entry.getValue(), entry.getKey(), slotSuffix);
                if (!err.isEmpty()) {
                    return err;
                }
            }
            return "";
        } catch (JSONException e) {
            return "Malformed backup.json: " + e.getMessage();
        }
    }

    public static boolean hasBackup() {
        return !getAvailablePartitions().isEmpty();
    }

}
