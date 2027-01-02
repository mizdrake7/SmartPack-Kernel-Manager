/*
 * Copyright (C) 2020-2021 sunilpaulmathew <sunil.kde@gmail.com>
 *
 * This file is part of SmartPack Kernel Manager, which is a heavily modified version of Kernel Adiutor,
 * originally developed by Willi Ye <williye97@gmail.com>
 *
 * Both SmartPack Kernel Manager & Kernel Adiutor are free softwares: you can redistribute it 
 * and/or modify it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * SmartPack Kernel Manager is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with SmartPack Kernel Manager.  If not, see <http://www.gnu.org/licenses/>.
 *
 */

package com.smartpack.kernelmanager.utils.tools;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;

import com.smartpack.kernelmanager.activities.FlashingActivity;
import com.smartpack.kernelmanager.utils.Common;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.root.RootUtils;
import com.topjohnwu.superuser.io.SuFile;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import in.sunilpaulmathew.sCommon.CommonUtils.sExecutor;

/**
 * Created by sunilpaulmathew <sunil.kde@gmail.com> on November 29, 2018
 */

public class SmartPack {

    private static final Pattern BB_CHMOD_PATTERN = Pattern.compile("(\\$[Bb][Bb]\\s+chmod\\s+-R\\s+755\\s+tools\\s+bin;)");
    private static final Pattern RC_PATTERN = Pattern.compile("^__SPKM_RC__=(-?\\d+)$");

    public static String getLogFolderPath() {
        return SuFile.open(Environment.getExternalStorageDirectory(), "SP/logs").getAbsolutePath();
    }

    public static void prepareFolder(String path) {
        File file = SuFile.open(path);
        if (file.exists() && file.isFile()) {
            file.delete();
        }
        file.mkdirs();
    }

    public static long fileSize(File file) {
        return file != null ? file.length() : 0L;
    }

    /**
     * Patches AnyKernel3 {@code update-binary} cleanly (matching KernelFlasher {@code flash_ak3})
     * so working {@code busybox} (and optional {@code mkbootfs}) are copied into {@code $AKHOME/tools}
     * before permissions are applied inside tmpfs.
     */
    public static String patchAnyKernelUpdateBinary(String scriptContent, boolean hasMkbootfs) {
        if (scriptContent == null || scriptContent.isEmpty()) {
            return "";
        }
        StringBuilder inject = new StringBuilder();
        if (hasMkbootfs) {
            inject.append("cp -f \"$F/mkbootfs\" \"$AKHOME/tools\";\n");
        }
        inject.append("cp -f \"$F/busybox\" \"$AKHOME/tools\";\n");
        Matcher matcher = BB_CHMOD_PATTERN.matcher(scriptContent);
        if (matcher.find()) {
            return matcher.replaceFirst(Matcher.quoteReplacement(inject + matcher.group(1)));
        }
        return scriptContent;
    }

    /**
     * Extracts {@code __SPKM_RC__=<code>} from live flash output, falling back to shell return code.
     */
    public static int parseFlashReturnCode(List<String> output, int fallbackCode) {
        if (output != null) {
            for (int i = output.size() - 1; i >= 0; i--) {
                String line = output.get(i);
                if (line == null) continue;
                Matcher m = RC_PATTERN.matcher(line.trim());
                if (m.matches()) {
                    try {
                        return Integer.parseInt(m.group(1));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return fallbackCode;
    }

    /**
     * Evaluates AnyKernel3 flash success, including KernelFlasher's {@code sched_setattr}
     * exit-127 workaround when AnyKernel3 itself printed {@code Done!}.
     */
    public static boolean isAnyKernelSuccess(int exitCode, List<String> output) {
        if (exitCode == 0) {
            return true;
        }
        if (exitCode == 127 && output != null && !output.isEmpty()) {
            int start = Math.max(0, output.size() - 8);
            StringBuilder tail = new StringBuilder();
            for (int i = start; i < output.size(); i++) {
                String line = output.get(i);
                if (line != null) {
                    tail.append(line).append('\n');
                }
            }
            String tailStr = tail.toString();
            return tailStr.contains("sched_setattr: not found") && tailStr.contains("Done!");
        }
        return false;
    }

    public static void flashingTask(File file, Context context) {
        flashingTask(file, null, context);
    }

    public static void flashingTask(File file, String targetSlotSuffix, Context context) {
        if (file == null || context == null) return;
        startFlashExecutor(file.getName(), file, null, targetSlotSuffix, context);
    }

    public static void flashingUriTask(Uri uri, String targetSlotSuffix, Context context) {
        if (uri == null || context == null) return;
        String displayName = Utils.getDisplayName(context, uri);
        startFlashExecutor(displayName, null, uri, targetSlotSuffix, context);
    }

    private static void startFlashExecutor(String zipName, File sourceFile, Uri sourceUri,
                                           String targetSlotSuffix, Context context) {
        new sExecutor() {
            @Override
            public void onPreExecute() {
                Common.isFlashing(true);
                Common.setZipName(zipName);
                Common.getFlashingResult().setLength(0);
                Common.getFlashingOutput().clear();
                Intent flashingIntent = new Intent(context, FlashingActivity.class);
                context.startActivity(flashingIntent);
            }

            @Override
            public void doInBackground() {
                File workDir = new File(context.getFilesDir(), "ak3");
                cleanupWorkDir(workDir);
                if (!workDir.exists() && !workDir.mkdirs()) {
                    Common.getFlashingOutput().add("Failed to create flash working directory: " + workDir);
                    return;
                }
                File stagedZip = new File(workDir, "flash.zip");
                Common.getFlashingResult().append("** Preparing to flash ").append(zipName).append("...\n\n");
                boolean copied;
                if (sourceUri != null) {
                    copied = Utils.copyUriToFile(context, sourceUri, stagedZip);
                } else {
                    copied = copyLocalOrRoot(sourceFile, stagedZip);
                }
                if (!copied || !stagedZip.exists() || stagedZip.length() == 0) {
                    String err = "Failed to copy " + zipName + " to " + stagedZip.getAbsolutePath();
                    Common.getFlashingResult().append(err).append("\n");
                    Common.getFlashingOutput().add(err);
                    cleanupWorkDir(workDir);
                    return;
                }
                flashStagedZip(workDir, stagedZip, targetSlotSuffix);
                cleanupWorkDir(workDir);
            }

            @Override
            public void onPostExecute() {
                Common.isFlashing(false);
            }
        }.execute();
    }

    private static boolean copyLocalOrRoot(File source, File dest) {
        if (source == null) return false;
        try (InputStream in = new FileInputStream(source);
             FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
            out.flush();
            return dest.exists() && dest.length() > 0;
        } catch (IOException ignored) {
        }
        String quotedSrc = shellQuote(source.getAbsolutePath());
        String quotedDst = shellQuote(dest.getAbsolutePath());
        RootUtils.runMountMasterLive("cp -f " + quotedSrc + " " + quotedDst + " && chmod 644 " + quotedDst, null);
        return dest.exists() && dest.length() > 0;
    }

    private static void flashStagedZip(File workDir, File stagedZip, String targetSlotSuffix) {
        File updateBinary = new File(workDir, "update-binary");
        File akBusybox = new File(workDir, "busybox_ak");
        File akMkbootfs = new File(workDir, "mkbootfs");
        boolean isAnyKernel = false;
        boolean isMagiskModule = false;
        boolean hasUpdateBinary = false;
        boolean hasMkbootfs = false;

        try (ZipFile zip = new ZipFile(stagedZip)) {
            ZipEntry ubEntry = zip.getEntry("META-INF/com/google/android/update-binary");
            if (ubEntry != null) {
                hasUpdateBinary = extractZipEntry(zip, ubEntry, updateBinary);
            }
            isAnyKernel = zip.getEntry("anykernel.sh") != null;
            ZipEntry usEntry = zip.getEntry("META-INF/com/google/android/updater-script");
            if (usEntry != null) {
                String usText = readZipEntryText(zip, usEntry);
                isMagiskModule = usText.trim().equals("#MAGISK");
            }
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (name == null || entry.isDirectory()) continue;
                String lower = name.toLowerCase(Locale.ROOT);
                if (lower.startsWith("tools") && lower.endsWith("/busybox") && !akBusybox.exists()) {
                    extractZipEntry(zip, entry, akBusybox);
                } else if (lower.startsWith("tools") && lower.endsWith("/mkbootfs") && !akMkbootfs.exists()) {
                    hasMkbootfs = extractZipEntry(zip, entry, akMkbootfs);
                }
            }
        } catch (IOException e) {
            String msg = "Invalid ZIP archive: " + e.getMessage();
            Common.getFlashingResult().append(msg).append("\n");
            Common.getFlashingOutput().add(msg);
            return;
        }

        if (!hasUpdateBinary) {
            String msg = "Invalid recovery ZIP: missing META-INF/com/google/android/update-binary";
            Common.getFlashingResult().append(msg).append("\n");
            Common.getFlashingOutput().add(msg);
            return;
        }

        if (isMagiskModule) {
            flashModuleZip(stagedZip, updateBinary);
            return;
        }

        if (isAnyKernel) {
            try {
                String original = readFileText(updateBinary);
                String patched = patchAnyKernelUpdateBinary(original, hasMkbootfs);
                try (FileOutputStream fos = new FileOutputStream(updateBinary)) {
                    fos.write(patched.getBytes(StandardCharsets.UTF_8));
                }
            } catch (IOException e) {
                String msg = "Failed to prepare AnyKernel3 script: " + e.getMessage();
                Common.getFlashingResult().append(msg).append("\n");
                Common.getFlashingOutput().add(msg);
                return;
            }
        }

        String originalSlot = null;
        boolean spoofedSlot = false;
        String activeSlot = Backup.getBootSlot();
        if (targetSlotSuffix != null && !targetSlotSuffix.isEmpty()
                && activeSlot != null && !activeSlot.isEmpty()
                && !targetSlotSuffix.equals(activeSlot)) {
            originalSlot = activeSlot;
            Common.getFlashingOutput().add("ui_print Switching target slot context to " + targetSlotSuffix + "...");
            RootUtils.runMountMasterLive("resetprop -n ro.boot.slot_suffix " + shellQuote(targetSlotSuffix), null);
            spoofedSlot = true;
        }

        try {
            String workPath = workDir.getCanonicalPath();
            String zipPath = stagedZip.getCanonicalPath();
            String script = buildAnyKernelFlashScript(workPath, zipPath, isAnyKernel);
            int shellCode = RootUtils.runMountMasterLive(script, Common.getFlashingOutput());
            int rc = parseFlashReturnCode(Common.getFlashingOutput(), shellCode);
            if (isAnyKernelSuccess(rc, Common.getFlashingOutput())) {
                Common.getFlashingOutput().add("success");
            } else {
                Common.getFlashingOutput().add("Flash exited with error code " + rc);
            }
        } catch (IOException e) {
            Common.getFlashingOutput().add("Failed to resolve working paths: " + e.getMessage());
        } finally {
            if (spoofedSlot) {
                RootUtils.runMountMasterLive("resetprop -n ro.boot.slot_suffix " + shellQuote(originalSlot), null);
            }
        }
    }

    private static String buildAnyKernelFlashScript(String workPath, String zipPath, boolean isAnyKernel) {
        String fQuoted = shellQuote(workPath);
        String zQuoted = shellQuote(zipPath);
        return "export F=" + fQuoted + "\n"
                + "Z=" + zQuoted + "\n"
                + "BB=\"\"\n"
                + "if [ -f \"$F/busybox_ak\" ]; then\n"
                + "  chmod 755 \"$F/busybox_ak\" 2>/dev/null\n"
                + "  if \"$F/busybox_ak\" >/dev/null 2>&1; then\n"
                + "    cp -f \"$F/busybox_ak\" \"$F/busybox\"\n"
                + "    BB=\"$F/busybox\"\n"
                + "  fi\n"
                + "fi\n"
                + "if [ -z \"$BB\" ]; then\n"
                + "  for CAND in /data/adb/magisk/busybox /data/adb/ksu/bin/busybox /data/adb/ap/bin/busybox /system/xbin/busybox /system/bin/busybox $(command -v busybox 2>/dev/null); do\n"
                + "    if [ -x \"$CAND\" ] && \"$CAND\" >/dev/null 2>&1; then\n"
                + "      cp -f \"$CAND\" \"$F/busybox\"\n"
                + "      BB=\"$F/busybox\"\n"
                + "      break\n"
                + "    fi\n"
                + "  done\n"
                + "fi\n"
                + "chmod 755 \"$F/update-binary\" 2>/dev/null\n"
                + "chown root:root \"$F/update-binary\" 2>/dev/null\n"
                + "if [ -n \"$BB\" ]; then\n"
                + "  chmod 755 \"$BB\" 2>/dev/null\n"
                + "  chown root:root \"$BB\" 2>/dev/null\n"
                + "  [ -f \"$F/mkbootfs\" ] && chmod 755 \"$F/mkbootfs\" 2>/dev/null\n"
                + "  TMP=\"$F/tmp\"\n"
                + "  \"$BB\" umount \"$TMP\" 2>/dev/null || umount \"$TMP\" 2>/dev/null || true\n"
                + "  \"$BB\" rm -rf \"$TMP\" 2>/dev/null || rm -rf \"$TMP\" 2>/dev/null\n"
                + "  \"$BB\" mkdir -p \"$TMP/anykernel\"\n"
                + "  \"$BB\" mount -t tmpfs -o noatime tmpfs \"$TMP\" 2>/dev/null || mount -t tmpfs -o noatime tmpfs \"$TMP\"\n"
                + "  \"$BB\" mkdir -p \"$TMP/anykernel\"\n"
                + "  " + (isAnyKernel ? "AKHOME=\"$TMP/anykernel\" " : "") + "BOOTMODE=true \"$BB\" ash \"$F/update-binary\" 3 1 \"$Z\" 2>&1\n"
                + "  RC=$?\n"
                + "  \"$BB\" umount \"$TMP\" 2>/dev/null || umount \"$TMP\" 2>/dev/null || true\n"
                + "  \"$BB\" rm -rf \"$TMP\" 2>/dev/null || rm -rf \"$TMP\" 2>/dev/null\n"
                + "else\n"
                + "  TMP=\"$F/tmp\"\n"
                + "  umount \"$TMP\" 2>/dev/null || true\n"
                + "  rm -rf \"$TMP\" 2>/dev/null\n"
                + "  mkdir -p \"$TMP/anykernel\"\n"
                + "  mount -t tmpfs -o noatime tmpfs \"$TMP\" 2>/dev/null || true\n"
                + "  " + (isAnyKernel ? "AKHOME=\"$TMP/anykernel\" " : "") + "BOOTMODE=true sh \"$F/update-binary\" 3 1 \"$Z\" 2>&1\n"
                + "  RC=$?\n"
                + "  umount \"$TMP\" 2>/dev/null || true\n"
                + "  rm -rf \"$TMP\" 2>/dev/null\n"
                + "fi\n"
                + "echo \"__SPKM_RC__=$RC\"\n";
    }

    private static void flashModuleZip(File stagedZip, File updateBinary) {
        Common.isMagiskModule(true);
        try {
            String zQuoted = shellQuote(stagedZip.getCanonicalPath());
            String ubQuoted = shellQuote(updateBinary.getCanonicalPath());
            String cmd = "if command -v magisk >/dev/null 2>&1; then\n"
                    + "  magisk --install-module " + zQuoted + " 2>&1; RC=$?\n"
                    + "elif [ -x /data/adb/ksu/bin/ksud ]; then\n"
                    + "  /data/adb/ksu/bin/ksud module install " + zQuoted + " 2>&1; RC=$?\n"
                    + "elif [ -x /data/adb/ap/bin/apd ]; then\n"
                    + "  /data/adb/ap/bin/apd module install " + zQuoted + " 2>&1; RC=$?\n"
                    + "else\n"
                    + "  chmod 755 " + ubQuoted + "; BOOTMODE=true sh " + ubQuoted + " 3 1 " + zQuoted + " 2>&1; RC=$?\n"
                    + "fi\n"
                    + "echo \"__SPKM_RC__=$RC\"\n";
            int shellCode = RootUtils.runMountMasterLive(cmd, Common.getFlashingOutput());
            int rc = parseFlashReturnCode(Common.getFlashingOutput(), shellCode);
            if (rc == 0) {
                Common.getFlashingOutput().add("success");
            } else {
                Common.getFlashingOutput().add("Module installation failed with code " + rc);
            }
        } catch (IOException e) {
            Common.getFlashingOutput().add("Module install failed: " + e.getMessage());
        } finally {
            Common.isMagiskModule(false);
        }
    }

    private static void cleanupWorkDir(File workDir) {
        if (workDir == null) return;
        try {
            String tmp = new File(workDir, "tmp").getCanonicalPath();
            RootUtils.runMountMasterLive("umount " + shellQuote(tmp) + " 2>/dev/null; rm -rf " + shellQuote(workDir.getCanonicalPath()), null);
        } catch (IOException ignored) {
            RootUtils.runCommand("rm -rf " + shellQuote(workDir.getAbsolutePath()));
        }
    }

    private static boolean extractZipEntry(ZipFile zip, ZipEntry entry, File dest) throws IOException {
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (InputStream in = zip.getInputStream(entry);
             FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
            out.flush();
        }
        return dest.exists() && dest.length() > 0;
    }

    private static String readZipEntryText(ZipFile zip, ZipEntry entry) throws IOException {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        }
    }

    private static String readFileText(File file) throws IOException {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        }
    }

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\"'\"'") + "'";
    }

}