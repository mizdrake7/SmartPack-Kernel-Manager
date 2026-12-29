package com.smartpack.kernelmanager.views.recyclerview.overallstatistics;

import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textview.MaterialTextView;
import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.utils.ViewUtils;
import com.smartpack.kernelmanager.views.recyclerview.RecyclerViewItem;

/**
 * Material 3 Expressive statistics view displaying CPU frequency/load/governor, GPU
 * frequency/load/governor, and storage I/O scheduler/load metrics with tabular numeric alignment.
 */
public class OverallStatsView extends RecyclerViewItem {

    private View mCpuPanel, mGpuPanel, mDivider, mIoSection, mIoPanel;
    private MaterialTextView mCpuFreq, mCpuLoadBadge, mCpuSubLabel;
    private MaterialTextView mGpuFreq, mGpuLoadBadge, mGpuSubLabel;
    private MaterialTextView mIoSchedValue, mIoLoadBadge;
    private LinearProgressIndicator mCpuBar, mGpuBar, mIoBar;

    private CharSequence mCpuFreqText, mCpuSubText;
    private CharSequence mGpuFreqText, mGpuSubText;
    private CharSequence mIoSchedText;
    private int mCpuLoad = -1;
    private int mGpuLoad = -1;
    private int mIoLoad = -1;
    private boolean mShowGpu = true;
    private boolean mShowCpuGov = true;
    private boolean mShowGpuGov = true;
    private boolean mShowIo = true;

    private View.OnClickListener mCpuClickListener;
    private View.OnClickListener mGpuClickListener;
    private View.OnClickListener mIoClickListener;

    @Override
    public int getLayoutRes() {
        return R.layout.rv_overall_stats_view;
    }

    @Override
    public void onCreateView(View view) {
        mCpuPanel = view.findViewById(R.id.cpu_stats_panel);
        mGpuPanel = view.findViewById(R.id.gpu_stats_panel);
        mDivider = view.findViewById(R.id.stats_divider);
        mIoSection = view.findViewById(R.id.io_section);
        mIoPanel = view.findViewById(R.id.io_stats_panel);

        mCpuFreq = view.findViewById(R.id.cpu_freq_value);
        mCpuLoadBadge = view.findViewById(R.id.cpu_load_badge);
        mCpuBar = view.findViewById(R.id.cpu_load_bar);
        mCpuSubLabel = view.findViewById(R.id.cpu_sub_label);

        mGpuFreq = view.findViewById(R.id.gpu_freq_value);
        mGpuLoadBadge = view.findViewById(R.id.gpu_load_badge);
        mGpuBar = view.findViewById(R.id.gpu_load_bar);
        mGpuSubLabel = view.findViewById(R.id.gpu_sub_label);

        mIoSchedValue = view.findViewById(R.id.io_sched_value);
        mIoLoadBadge = view.findViewById(R.id.io_load_badge);
        mIoBar = view.findViewById(R.id.io_load_bar);

        int accent = ViewUtils.getThemeAccentColor(view.getContext());
        int pillBg = (accent & 0x00FFFFFF) | 0x24000000;
        int padH = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 8,
                view.getResources().getDisplayMetrics()));
        int padV = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 2,
                view.getResources().getDisplayMetrics()));
        float radius = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 999,
                view.getResources().getDisplayMetrics());

        styleBadgeAndBar(mCpuLoadBadge, mCpuBar, accent, pillBg, padH, padV, radius);
        styleBadgeAndBar(mGpuLoadBadge, mGpuBar, accent, pillBg, padH, padV, radius);
        styleBadgeAndBar(mIoLoadBadge, mIoBar, accent, pillBg, padH, padV, radius);

        super.onCreateView(view);
    }

    private static void styleBadgeAndBar(MaterialTextView badge, LinearProgressIndicator bar,
                                         int accent, int pillBg, int padH, int padV, float radius) {
        if (badge != null) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(pillBg);
            bg.setCornerRadius(radius);
            badge.setBackground(bg);
            badge.setPadding(padH, padV, padH, padV);
            badge.setTextColor(accent);
        }
        if (bar != null) {
            bar.setIndicatorColor(accent);
        }
    }

    public void setShowGpu(boolean showGpu) {
        mShowGpu = showGpu;
        refresh();
    }

    public void setShowCpuGovernor(boolean showCpuGov) {
        mShowCpuGov = showCpuGov;
        refresh();
    }

    public void setShowGpuGovernor(boolean showGpuGov) {
        mShowGpuGov = showGpuGov;
        refresh();
    }

    public void setShowIoStats(boolean showIo) {
        mShowIo = showIo;
        refresh();
    }

    public void setCpuMetrics(CharSequence freqText, int loadPercent, CharSequence subLabel) {
        mCpuFreqText = freqText;
        mCpuLoad = loadPercent;
        mCpuSubText = subLabel;
        refresh();
    }

    public void setGpuMetrics(CharSequence freqText, int loadPercent, CharSequence subLabel) {
        mGpuFreqText = freqText;
        mGpuLoad = loadPercent;
        mGpuSubText = subLabel;
        refresh();
    }

    public void setIoMetrics(CharSequence schedulerLabel, int loadPercent) {
        mIoSchedText = schedulerLabel;
        mIoLoad = loadPercent;
        refresh();
    }

    public void setOnCpuClickListener(View.OnClickListener listener) {
        mCpuClickListener = listener;
        refresh();
    }

    public void setOnGpuClickListener(View.OnClickListener listener) {
        mGpuClickListener = listener;
        refresh();
    }

    public void setOnIoClickListener(View.OnClickListener listener) {
        mIoClickListener = listener;
        refresh();
    }

    @Override
    protected void refresh() {
        super.refresh();

        if (mCpuPanel != null && mCpuClickListener != null) {
            mCpuPanel.setOnClickListener(mCpuClickListener);
        }
        if (mGpuPanel != null && mGpuClickListener != null) {
            mGpuPanel.setOnClickListener(mGpuClickListener);
        }
        if (mIoPanel != null && mIoClickListener != null) {
            mIoPanel.setOnClickListener(mIoClickListener);
        }

        if (mGpuPanel != null && mDivider != null) {
            int vis = mShowGpu ? View.VISIBLE : View.GONE;
            mGpuPanel.setVisibility(vis);
            mDivider.setVisibility(vis);
        }
        if (mIoSection != null) {
            mIoSection.setVisibility(mShowIo ? View.VISIBLE : View.GONE);
        }

        if (mCpuFreq != null && mCpuFreqText != null) {
            mCpuFreq.setText(mCpuFreqText);
        }
        if (mCpuSubLabel != null) {
            mCpuSubLabel.setVisibility(mShowCpuGov ? View.VISIBLE : View.GONE);
            if (mCpuSubText != null) {
                mCpuSubLabel.setText(mCpuSubText);
            }
        }
        applyLoadIndicator(mCpuLoadBadge, mCpuBar, mCpuLoad);

        if (mGpuFreq != null && mGpuFreqText != null) {
            mGpuFreq.setText(mGpuFreqText);
        }
        if (mGpuSubLabel != null) {
            mGpuSubLabel.setVisibility(mShowGpuGov ? View.VISIBLE : View.GONE);
            if (mGpuSubText != null) {
                mGpuSubLabel.setText(mGpuSubText);
            }
        }
        applyLoadIndicator(mGpuLoadBadge, mGpuBar, mGpuLoad);

        if (mIoSchedValue != null && mIoSchedText != null) {
            mIoSchedValue.setText(mIoSchedText);
        }
        applyLoadIndicator(mIoLoadBadge, mIoBar, mIoLoad);
    }

    private static void applyLoadIndicator(MaterialTextView badge, LinearProgressIndicator bar,
                                           int loadPercent) {
        if (badge == null || bar == null) return;
        if (loadPercent >= 0) {
            int clamped = Math.max(0, Math.min(100, loadPercent));
            badge.setText(badge.getResources().getString(R.string.percent_format, clamped));
            badge.setVisibility(View.VISIBLE);
            bar.setVisibility(View.VISIBLE);
            bar.setProgressCompat(clamped, true);
        } else {
            badge.setVisibility(View.GONE);
            bar.setVisibility(View.GONE);
        }
    }
}
