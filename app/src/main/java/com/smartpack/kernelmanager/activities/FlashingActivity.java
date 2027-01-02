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

package com.smartpack.kernelmanager.activities;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textview.MaterialTextView;
import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.utils.Common;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.root.RootUtils;
import com.smartpack.kernelmanager.views.dialog.Dialog;

import java.lang.ref.WeakReference;

/**
 * Created by sunilpaulmathew <sunil.kde@gmail.com> on April 23, 2020
 */

public class FlashingActivity extends BaseActivity {

    private AppCompatImageButton mSaveButton;
    private MaterialTextView mFlashingHeading, mFlashingResult;
    private MaterialCardView mCancelButton, mRebootButton;
    private LinearLayout mProgressLayout;
    private NestedScrollView mScrollView;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_flashing);

        mCancelButton = findViewById(R.id.cancel_button);
        mFlashingHeading = findViewById(R.id.flashing_title);
        mFlashingResult = findViewById(R.id.output_text);
        MaterialTextView mProgressMessage = findViewById(R.id.progress_message);
        mSaveButton = findViewById(R.id.save_button);
        mRebootButton = findViewById(R.id.reboot_button);
        mProgressLayout = findViewById(R.id.progress_layout);
        mScrollView = findViewById(R.id.scroll_view);
        mProgressMessage.setText(getString(R.string.flashing));
        mProgressMessage.setVisibility(View.VISIBLE);
        mSaveButton.setOnClickListener(v -> {
            String zipName = Common.getZipName() != null ? Common.getZipName().replace(".zip", "") : "flash";
            String body = Utils.getOutput(Common.getFlashingOutput());
            if (body.isEmpty()) {
                body = Common.getFlashingResult().toString();
            }
            String outPath = Utils.getInternalDataStorage() + "/flasher_log-" + zipName + ".log";
            Utils.create("## Flasher log created by SmartPack-Kernel Manager\n\n" + body, outPath);
            Utils.snackbar(findViewById(android.R.id.content), getString(R.string.flash_log_summary, outPath));
        });
        mCancelButton.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        mRebootButton.setOnClickListener(v -> showRebootChooser());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (Common.isFlashing()) return;
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });

        Thread mRefreshThread = new RefreshThread(this);
        mRefreshThread.start();
    }

    private void showRebootChooser() {
        String[] destinations = {"", "recovery", "bootloader", "download", "edl"};
        new Dialog(this)
                .setTitle(getString(R.string.reboot_options))
                .setItems(new String[]{
                        getString(R.string.reboot_normal),
                        getString(R.string.reboot_recovery),
                        getString(R.string.reboot_bootloader),
                        getString(R.string.reboot_download),
                        getString(R.string.reboot_edl)
                }, (dialog, which) -> {
                    String target = destinations[which];
                    Utils.snackbar(findViewById(android.R.id.content), getString(R.string.rebooting) + "...");
                    RootUtils.rebootDevice(target);
                })
                .show();
    }

    private class RefreshThread extends Thread {
        WeakReference<FlashingActivity> mInstallerActivityRef;
        RefreshThread(FlashingActivity activity) {
            mInstallerActivityRef = new WeakReference<>(activity);
        }
        @Override
        public void run() {
            try {
                while (!isInterrupted()) {
                    Thread.sleep(250);
                    final FlashingActivity activity = mInstallerActivityRef.get();
                    if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
                        break;
                    }
                    activity.runOnUiThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed()) {
                            return;
                        }
                        String formatted = Utils.getOutput(Common.getFlashingOutput());
                        boolean success = formatted.endsWith("\nsuccess") || formatted.equals("success");
                        if (Common.isFlashing()) {
                            mScrollView.fullScroll(NestedScrollView.FOCUS_DOWN);
                        } else {
                            mProgressLayout.setVisibility(View.GONE);
                            mSaveButton.setVisibility(View.VISIBLE);
                            mRebootButton.setVisibility(success ? View.VISIBLE : View.GONE);
                            mCancelButton.setVisibility(View.VISIBLE);
                        }
                        mFlashingHeading.setText(Common.isFlashing() ? getString(R.string.flashing) : success ?
                                getString(R.string.flashing_finished) : getString(R.string.flashing_failed));
                        String display = formatted.replaceFirst("(?s)\\nsuccess$", "").replaceFirst("^success$", "");
                        mFlashingResult.setText(!display.isEmpty() ? display
                                : Common.isFlashing() ? "" : Common.getFlashingResult().toString());
                    });
                }
            } catch (InterruptedException ignored) {}
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && Common.isFlashing()) {
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

}