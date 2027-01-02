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
package com.smartpack.kernelmanager.fragments.tools;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.os.Environment;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.fragments.DescriptionFragment;
import com.smartpack.kernelmanager.fragments.RecyclerViewFragment;
import com.smartpack.kernelmanager.utils.Device;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.ViewUtils;
import com.smartpack.kernelmanager.utils.root.RootUtils;
import com.smartpack.kernelmanager.utils.tools.Backup;
import com.smartpack.kernelmanager.views.dialog.Dialog;
import com.smartpack.kernelmanager.views.recyclerview.DescriptionView;
import com.smartpack.kernelmanager.views.recyclerview.RecyclerViewItem;
import com.smartpack.kernelmanager.views.recyclerview.TitleView;
import com.topjohnwu.superuser.io.SuFile;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import in.sunilpaulmathew.rootfilepicker.utils.FilePicker;
import in.sunilpaulmathew.sCommon.CommonUtils.sExecutor;

/**
 * Created by willi on 09.07.16.
 */
public class BackupFragment extends RecyclerViewFragment {

    private Dialog mOptionsDialog;
    private Dialog mBackupFlashingDialog;
    private Backup.PARTITION mBackupPartition;
    private Dialog mItemOptionsDialog;
    private Dialog mDeleteDialog;
    private Dialog mRestoreDialog;

    @Override
    protected boolean showTopFab() {
        return true;
    }

    @Override
    protected Drawable getTopFabDrawable() {
        return ViewUtils.getWhiteColoredIcon(R.drawable.ic_add, requireActivity());
    }

    @Override
    public int getSpanCount() {
        int span = Utils.isTablet(requireActivity()) ? Utils.getOrientation(getActivity()) ==
                Configuration.ORIENTATION_LANDSCAPE ? 4 : 3 : Utils.getOrientation(getActivity()) ==
                Configuration.ORIENTATION_LANDSCAPE ? 3 : 2;
        if (itemsSize() != 0 && span > itemsSize()) {
            span = itemsSize();
        }
        return span;
    }

    private String getPartitionTitle(Backup.PARTITION p) {
        switch (p) {
            case BOOT: return getString(R.string.boot_partition);
            case DTBO: return getString(R.string.dtbo_partition);
            case INIT_BOOT: return getString(R.string.init_boot_partition);
            case VENDOR_BOOT: return getString(R.string.vendor_boot_partition);
            case VENDOR_KERNEL_BOOT: return getString(R.string.vendor_kernel_boot_partition);
            case SYSTEM_DLKM: return getString(R.string.system_dlkm_partition);
            case VENDOR_DLKM: return getString(R.string.vendor_dlkm_partition);
            case VBMETA: return getString(R.string.vbmeta_partition);
            case RECOVERY: return getString(R.string.recovery_partition);
            case FOTA: return getString(R.string.fota_partition);
            default: return p.partName;
        }
    }

    @Override
    protected void init() {
        super.init();

        if (Backup.isABDevice()) {
            String slot = Backup.getBootSlot();
            String status = Backup.getSlotStatusSummary(slot);
            addViewPagerFragment(DescriptionFragment.newInstance(getString(R.string.active_slot_title),
                    status.isEmpty() ? slot : (slot + " (" + status + ")")));
        }

        for (Backup.PARTITION partition : Backup.getAvailablePartitions()) {
            String path = Backup.getPartition(partition);
            if (path != null) {
                addViewPagerFragment(DescriptionFragment.newInstance(getPartitionTitle(partition), path));
            }
        }

        if (mOptionsDialog != null) {
            mOptionsDialog.show();
        }
        if (mBackupFlashingDialog != null) {
            mBackupFlashingDialog.show();
        }
        if (mBackupPartition != null) {
            backup(mBackupPartition);
        }
        if (mItemOptionsDialog != null) {
            mItemOptionsDialog.show();
        }
        if (mDeleteDialog != null) {
            mDeleteDialog.show();
        }
        if (mRestoreDialog != null) {
            mRestoreDialog.show();
        }
    }

    @Override
    protected void addItems(List<RecyclerViewItem> items) {
        reload();
    }

    private void reload() {
        getHandler().postDelayed(() -> {
            clearItems();
            new sExecutor() {
                private List<RecyclerViewItem> items;

                @Override
                public void onPreExecute() {
                    showProgress();
                    items = new ArrayList<>();
                }

                @Override
                public void doInBackground() {
                    load(items);
                }

                @Override
                public void onPostExecute() {
                    for (RecyclerViewItem item : items) {
                        addItem(item);
                    }
                    hideProgress();
                }
            }.execute();
        }, 250);
    }

    private void load(List<RecyclerViewItem> items) {
        if (Backup.isABDevice() && Backup.getBootctlPath() != null) {
            DescriptionView slotSwitch = new DescriptionView();
            slotSwitch.setDrawable(ViewUtils.getColoredIcon(R.drawable.ic_flash, requireContext()));
            slotSwitch.setTitle(getString(R.string.switch_active_slot));
            String active = Backup.getBootSlot();
            String inactive = Backup.getInactiveSlot();
            slotSwitch.setSummary(active + " → " + inactive);
            slotSwitch.setOnItemClickListener(item -> new Dialog(requireActivity())
                    .setTitle(getString(R.string.switch_active_slot))
                    .setMessage(getString(R.string.switch_active_slot_confirm, active, inactive))
                    .setNegativeButton(getString(R.string.cancel), (d, w) -> {})
                    .setPositiveButton(getString(R.string.ok), (d, w) -> new sExecutor() {
                        private boolean switched;
                        @Override
                        public void onPreExecute() {
                            showProgressMessage(getString(R.string.executing) + "...");
                        }
                        @Override
                        public void doInBackground() {
                            switched = Backup.switchActiveSlot();
                        }
                        @Override
                        public void onPostExecute() {
                            hideProgressMessage();
                            Utils.snackbar(getRootView(), switched
                                    ? getString(R.string.switch_active_slot_success, inactive)
                                    : getString(R.string.switch_active_slot_failed));
                        }
                    }.execute())
                    .show());
            items.add(slotSwitch);
        }

        List<File> bundles = Backup.getBundleBackupDirs();
        if (!bundles.isEmpty()) {
            TitleView bundleTitle = new TitleView();
            bundleTitle.setText(getString(R.string.full_backup_title));
            items.add(bundleTitle);
            for (final File bundleDir : bundles) {
                DescriptionView view = new DescriptionView();
                view.setDrawable(ViewUtils.getColoredIcon(R.drawable.ic_file, requireContext()));
                view.setTitle(bundleDir.getName());
                File[] imgs = bundleDir.listFiles();
                long totalBytes = 0;
                int imgCount = 0;
                if (imgs != null) {
                    for (File f : imgs) {
                        if (f.isFile() && f.getName().endsWith(".img")) {
                            totalBytes += f.length();
                            imgCount++;
                        }
                    }
                }
                String sourceTag = bundleDir.getAbsolutePath().contains("KernelFlasher") ? " • KernelFlasher" : "";
                view.setSummary(imgCount + " partitions • " + (totalBytes / 1024L / 1024L) + getString(R.string.mb) + sourceTag);
                view.setOnItemClickListener(item -> {
                    mItemOptionsDialog = new Dialog(requireActivity())
                            .setItems(getResources().getStringArray(R.array.backup_item_options),
                                    (dialogInterface, i) -> {
                                        if (i == 0) {
                                            restoreBundle(bundleDir);
                                        } else if (i == 1) {
                                            deleteRecursive(bundleDir);
                                            reload();
                                        }
                                    })
                            .setOnDismissListener(dialogInterface -> mItemOptionsDialog = null);
                    mItemOptionsDialog.show();
                });
                items.add(view);
            }
        }

        for (Backup.PARTITION partition : Backup.getAvailablePartitions()) {
            List<RecyclerViewItem> partitionItems = new ArrayList<>();
            itemInit(partitionItems, partition);
            if (!partitionItems.isEmpty()) {
                TitleView titleView = new TitleView();
                titleView.setText(getPartitionTitle(partition));
                items.add(titleView);
                items.addAll(partitionItems);
            }
        }
    }

    private void deleteRecursive(File target) {
        if (target == null || !target.exists()) return;
        if (target.isDirectory()) {
            File[] children = target.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        target.delete();
    }

    private void itemInit(List<RecyclerViewItem> items, final Backup.PARTITION partition) {
        if (SuFile.open(Backup.getPath(partition)).exists() && SuFile.open(Backup.getPath(partition)).length() > 0
                && !Backup.getItemsList(partition).isEmpty()) {
            for (final String backup : Backup.getItemsList(partition)) {
                final File image = SuFile.open(Backup.getPath(partition) + "/" + backup);
                if (image.isFile()) {
                    DescriptionView descriptionView = new DescriptionView();
                    descriptionView.setDrawable(ViewUtils.getColoredIcon(R.drawable.ic_file, requireContext()));
                    descriptionView.setTitle(image.getName().replace(".img", ""));
                    descriptionView.setSummary((image.length() / 1024L / 1024L) + getString(R.string.mb));
                    descriptionView.setOnItemClickListener(item -> {
                        mItemOptionsDialog = new Dialog(requireActivity())
                                .setItems(getResources().getStringArray(R.array.backup_item_options),
                                        (dialogInterface, i) -> {
                                            switch (i) {
                                                case 0:
                                                    restore(partition, image, false);
                                                    break;
                                                case 1:
                                                    delete(image);
                                                    break;
                                            }
                                        })
                                .setOnDismissListener(dialogInterface -> mItemOptionsDialog = null);
                        mItemOptionsDialog.show();
                    });

                    items.add(descriptionView);
                }
            }
        }
    }

    @Override
    protected void onTopFabClick() {
        super.onTopFabClick();

        String[] options = new String[]{
                getString(R.string.backup),
                getString(R.string.full_backup_create),
                getString(R.string.flash) + " (" + getString(R.string.flash_picker_saf) + ")",
                getString(R.string.flash) + " (" + getString(R.string.flash_picker_root) + ")"
        };
        mOptionsDialog = new Dialog(requireActivity()).setItems(options, (dialogInterface, i) -> {
                    switch (i) {
                        case 0:
                            showBackupFlashingDialog(null);
                            break;
                        case 1:
                            backupBundle();
                            break;
                        case 2:
                            pickSafImage.launch(new String[]{"*/*"});
                            break;
                        case 3:
                            FilePicker filePicker = new FilePicker(flashImage, requireActivity());
                            filePicker.setExtension("img");
                            filePicker.setPath(Environment.getExternalStorageDirectory().toString());
                            filePicker.setAccentColor(ViewUtils.getThemeAccentColor(requireContext()));
                            filePicker.launch();
                            break;
                    }
                }).setOnDismissListener(dialogInterface -> mOptionsDialog = null);
        mOptionsDialog.show();
    }

    private void showBackupFlashingDialog(final File file) {
        final LinkedHashMap<String, Backup.PARTITION> menu = getPartitionMenu();
        mBackupFlashingDialog = new Dialog(requireActivity()).setItems(menu.keySet().toArray(
                new String[0]), (dialogInterface, i) -> {
                    Backup.PARTITION partition = menu.values().toArray(new Backup.PARTITION[0])[i];
                    if (file != null) {
                        restore(partition, file, true);
                    } else {
                        backup(partition);
                    }
                }).setOnDismissListener(dialogInterface -> mBackupFlashingDialog = null);
        mBackupFlashingDialog.show();
    }

    private void restoreBundle(final File bundleDir) {
        Dialog dlg = new Dialog(requireActivity());
        dlg.setIcon(R.mipmap.ic_launcher);
        dlg.setTitle(getString(R.string.restore));
        dlg.setMessage(getString(R.string.restore_bundle_confirm, bundleDir.getName()));
        dlg.setNegativeButton(getString(R.string.cancel), (d, i) -> {});
        if (Backup.isABDevice()) {
            String active = Backup.getBootSlot();
            String inactive = Backup.getInactiveSlot();
            dlg.setNeutralButton(getString(R.string.flash_slot_inactive, inactive),
                    (d, i) -> executeBundleRestore(bundleDir, inactive));
            dlg.setPositiveButton(getString(R.string.flash_slot_active, active),
                    (d, i) -> executeBundleRestore(bundleDir, active));
        } else {
            dlg.setPositiveButton(getString(R.string.ok),
                    (d, i) -> executeBundleRestore(bundleDir, Backup.getBootSlot()));
        }
        dlg.setOnDismissListener(d -> mRestoreDialog = null);
        mRestoreDialog = dlg;
        dlg.show();
    }

    private void executeBundleRestore(final File bundleDir, final String targetSlot) {
        new sExecutor() {
            private String err;
            @Override
            public void onPreExecute() {
                showProgressMessage(getString(R.string.restoring));
            }
            @Override
            public void doInBackground() {
                err = Backup.restoreBundleBackup(bundleDir, targetSlot);
            }
            @Override
            public void onPostExecute() {
                hideProgressMessage();
                if (!err.isEmpty()) {
                    Utils.snackbar(getRootView(), err);
                    return;
                }
                showRebootAfterRestoreDialog(false);
            }
        }.execute();
    }

    private void restore(final Backup.PARTITION partition, final File file, final boolean flashing) {
        Dialog dlg = new Dialog(requireActivity());
        dlg.setIcon(R.mipmap.ic_launcher);
        dlg.setTitle(getString(flashing ? R.string.flash : R.string.restore));
        dlg.setMessage(flashing ? getString(R.string.sure_message, file.getName())
                : getString(R.string.restore_sure_message, file.getName()));
        dlg.setNegativeButton(getString(R.string.cancel), (dialogInterface, i) -> {});
        if (Backup.isABDevice() && partition != Backup.PARTITION.FOTA) {
            String active = Backup.getBootSlot();
            String inactive = Backup.getInactiveSlot();
            dlg.setNeutralButton(getString(R.string.flash_slot_inactive, inactive),
                    (d, i) -> executePartitionRestore(partition, file, flashing, inactive));
            dlg.setPositiveButton(getString(R.string.flash_slot_active, active),
                    (d, i) -> executePartitionRestore(partition, file, flashing, active));
        } else {
            dlg.setPositiveButton(getString(R.string.ok),
                    (d, i) -> executePartitionRestore(partition, file, flashing, Backup.getBootSlot()));
        }
        dlg.setOnDismissListener(dialogInterface -> mRestoreDialog = null);
        mRestoreDialog = dlg;
        dlg.show();
    }

    private void executePartitionRestore(final Backup.PARTITION partition, final File file,
                                         final boolean flashing, final String targetSlot) {
        new sExecutor() {
            private String err;

            @Override
            public void onPreExecute() {
                showProgressMessage(getString(flashing ? R.string.flashing : R.string.restoring));
            }

            @Override
            public void doInBackground() {
                err = Backup.restoreWithSizeCheck(file, partition, targetSlot);
            }

            @Override
            public void onPostExecute() {
                hideProgressMessage();
                if (!err.isEmpty()) {
                    Utils.snackbar(getRootView(), err);
                    return;
                }
                showRebootAfterRestoreDialog(flashing);
            }
        }.execute();
    }

    private void showRebootAfterRestoreDialog(boolean flashing) {
        Activity activity = getActivity();
        if (activity == null) return;
        Dialog dialog = new Dialog(activity);
        dialog.setIcon(R.mipmap.ic_launcher);
        dialog.setMessage(getString(R.string.reboot_dialog, getString(flashing ?
                R.string.flashing : R.string.restoring)));
        dialog.setCancelable(false);
        dialog.setNegativeButton(getString(R.string.cancel), (dialog1, id1) -> {
        });
        dialog.setPositiveButton(getString(R.string.reboot), (dialog1, id1) -> {
            Utils.snackbar(getRootView(), getString(R.string.rebooting_message));
            new sExecutor() {
                @Override
                public void onPreExecute() {
                    showProgressMessage(getString(R.string.executing) + "...");
                }
                @Override
                public void doInBackground() {
                    RootUtils.runCommand(Utils.prepareReboot());
                }
                @Override
                public void onPostExecute() {
                    hideProgressMessage();
                }
            }.execute();
        });
        dialog.show();
    }

    private void delete(final File file) {
        mDeleteDialog = ViewUtils.dialogBuilder(getString(R.string.sure_question),
                (dialogInterface, i) -> {
                }, (dialogInterface, i) -> {
                    file.delete();
                    reload();
                }, dialogInterface -> mDeleteDialog = null, getActivity());
        mDeleteDialog.show();
    }

    private void backupBundle() {
        String defaultName = Utils.getTimeStamp() + Backup.getBootSlot();
        ViewUtils.dialogEditText(defaultName, (d, i) -> {}, text -> {
            if (text.isEmpty()) {
                Utils.snackbar(getRootView(), getString(R.string.name_empty));
                return;
            }
            String safe = text.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
            new sExecutor() {
                private String err;
                @Override
                public void onPreExecute() {
                    showProgressMessage(getString(R.string.backing_up));
                }
                @Override
                public void doInBackground() {
                    err = Backup.backupAllPartitions(safe, Device.getKernelVersion(false));
                }
                @Override
                public void onPostExecute() {
                    hideProgressMessage();
                    if (!err.isEmpty()) {
                        Utils.snackbar(getRootView(), err);
                    }
                    reload();
                }
            }.execute();
        }, getActivity()).show();
    }

    private void backup(final Backup.PARTITION partition) {
        mBackupPartition = partition;
        ViewUtils.dialogEditText(partition == Backup.PARTITION.BOOT ? Device.getKernelVersion(false) : null,
                (dialogInterface, i) -> {
                }, text -> {
                    if (text.isEmpty()) {
                        Utils.snackbar(getRootView(), getString(R.string.name_empty));
                        return;
                    }

                    if (!text.endsWith(".img")) {
                        text += ".img";
                    }

                    if (text.contains(" ")) {
                        text = text.replace(" ", "_");
                    }

                    if (Utils.existFile(Backup.getPath(partition) + "/" + text)) {
                        Utils.snackbar(getRootView(), getString(R.string.already_exists, text));
                        return;
                    }

                    final String path = text;
                    new sExecutor(){

                        @Override
                        public void onPreExecute() {
                            showProgressMessage(getString(R.string.backing_up));
                        }

                        @Override
                        public void doInBackground() {
                            Backup.backup(path, partition);
                        }

                        @Override
                        public void onPostExecute() {
                            hideProgressMessage();
                            reload();
                        }
                    }.execute();
                }, getActivity()).setOnDismissListener(dialogInterface -> mBackupPartition = null).show();
    }

    private LinkedHashMap<String, Backup.PARTITION> getPartitionMenu() {
        LinkedHashMap<String, Backup.PARTITION> partitions = new LinkedHashMap<>();
        for (Backup.PARTITION p : Backup.getAvailablePartitions()) {
            partitions.put(getPartitionTitle(p), p);
        }
        return partitions;
    }

    ActivityResultLauncher<String[]> pickSafImage = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri == null || getActivity() == null) return;
                String name = Utils.getDisplayName(requireActivity(), uri);
                if (!name.toLowerCase(java.util.Locale.ROOT).endsWith(".img")) {
                    Utils.snackbar(getRootView(), getString(R.string.wrong_extension, ".img"));
                    return;
                }
                File staged = new File(requireActivity().getCacheDir(), "staged_" + name);
                new sExecutor() {
                    private boolean copied;
                    @Override
                    public void onPreExecute() {
                        showProgressMessage(getString(R.string.executing) + "...");
                    }
                    @Override
                    public void doInBackground() {
                        copied = Utils.copyUriToFile(requireActivity(), uri, staged);
                    }
                    @Override
                    public void onPostExecute() {
                        hideProgressMessage();
                        if (copied) {
                            showBackupFlashingDialog(staged);
                        } else {
                            Utils.snackbar(getRootView(), getString(R.string.wrong_extension, ".img"));
                        }
                    }
                }.execute();
            }
    );

    ActivityResultLauncher<Intent> flashImage = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && FilePicker.getSelectedFile().exists()) {
                    File mSelectedFile = FilePicker.getSelectedFile();
                    if (!Utils.getExtension(mSelectedFile.getAbsolutePath()).equals("img")) {
                        Utils.snackbar(getRootView(), getString(R.string.wrong_extension, ".img"));
                        return;
                    }
                    showBackupFlashingDialog(mSelectedFile);
                }
            }
    );

}