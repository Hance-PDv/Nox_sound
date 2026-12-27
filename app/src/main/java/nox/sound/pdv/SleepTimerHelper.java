package nox.sound.pdv;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.graphics.ColorUtils;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.transition.AutoTransition;
import androidx.transition.TransitionManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;

public class SleepTimerHelper {

    // ======================== Constants ========================
    private static final String PREFS_NAME = "sleep_timer_prefs";
    private static final String KEY_FINISH_SONG = "finish_current_song";
    private static final String KEY_INITIAL_DURATION = "initial_timer_duration";

    private static final long[] PRESET_MINUTES = {5L, 15L, 30L, 60L};
    private static final long MAX_TIMER_MILLIS = 180L * 60L * 1000L;
    private static final long OPTIMISTIC_WINDOW_MS = 700L;

    private static final float OUTER_R = 22f;
    private static final float TILE_OUTER_R = 18f;
    private static final float INNER_R = 6f;
    private static final float HEADER_OUTER_R = 19f;

    // ======================== Core & Dock State ========================
    private final Activity activity;
    private final float density;
    private final Handler tickHandler = new Handler(Looper.getMainLooper());
    private final Handler dialogHandler = new Handler(Looper.getMainLooper());

    private View sleepContainer;
    private View sleepIconView;
    private TextView txtSleepBadge;

    private int lastSleepIconRes = -1;
    private boolean lastBadgeVisible = false;
    private boolean isDetached = false;

    // ======================== Optimistic Service Sync ========================
    private Boolean optimisticActive = null;
    private long optimisticActionTime = 0L;
    private long optimisticEndMillis = 0L;
    private long optimisticTotalMillis = 0L;

    // ======================== Theme Tokens ========================
    private Typeface fontBold = Typeface.DEFAULT_BOLD;
    private Typeface fontRegular = Typeface.DEFAULT;

    private int bgColor;
    private int textPrimary;
    private int textSecondary;
    private int primaryColor;
    private int onPrimaryColor;
    private int surfaceSegment;
    private int surfaceHairline;
    private int accentBadgeBg;
    private int neutralBadgeBg;
    private int dangerColor;
    private int dangerSoftBg;
    private int floatFill;
    private int rippleColor;
    private boolean isLightTheme;

    // ======================== Active Dialog State ========================
    private AlertDialog activeDialog;
    private DialogRefs dialogRefs;

    public SleepTimerHelper(Activity activity, FullPlayerHelper playerHelper) {
        this.activity = activity;
        this.density = activity.getResources().getDisplayMetrics().density;
    }

    // ======================== Public Lifecycle ========================
    public void attach() {
        isDetached = false;
        lastSleepIconRes = -1;
        lastBadgeVisible = false;

        sleepContainer = activity.findViewById(R.id.cardview55);
        sleepIconView = activity.findViewById(R.id.sleep);
        txtSleepBadge = activity.findViewById(R.id.text1);

        if (txtSleepBadge != null) {
            txtSleepBadge.setFontFeatureSettings("tnum");
        }

        View clickTarget = sleepContainer != null ? sleepContainer : sleepIconView;
        if (clickTarget != null) {
            attachSpringTouch(clickTarget, 0.92f);
            clickTarget.setOnClickListener(v -> showSleepBottomSheet());
        }

        tickHandler.removeCallbacks(dockTickRunnable);
        tickHandler.post(dockTickRunnable);
    }

    public void detach() {
        isDetached = true;
        tickHandler.removeCallbacksAndMessages(null);
        dialogHandler.removeCallbacksAndMessages(null);
        dismissActiveDialog();
    }

    public void showSleepBottomSheet() {
        if (isActivityInvalid()) return;
        if (activeDialog != null && activeDialog.isShowing()) return;

        loadFontsAndColors();
        final SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        int p22 = dpPx(22f);
        LinearLayout contentRoot = new LinearLayout(activity);
        contentRoot.setOrientation(LinearLayout.VERTICAL);
        contentRoot.setPadding(p22, p22, p22, p22);

        DialogRefs refs = new DialogRefs(contentRoot, prefs);

        contentRoot.addView(buildHeader(refs));
        contentRoot.addView(buildRunningCard(refs));
        contentRoot.addView(buildPresetGrid(refs));
        contentRoot.addView(buildFinishSongRow(refs));

        dialogRefs = refs;
        syncDialogUI(false);

        activeDialog = createGlassCardDialog(contentRoot, true);
        activeDialog.setOnDismissListener(d -> {
            dialogHandler.removeCallbacks(dialogTickRunnable);
            if (dialogRefs != null && dialogRefs.ringView != null) {
                dialogRefs.ringView.cancelAnimation();
            }
            dialogRefs = null;
            activeDialog = null;
        });

        dialogHandler.removeCallbacks(dialogTickRunnable);
        dialogHandler.postDelayed(dialogTickRunnable, 500L);
    }

    // ======================== Dock & Timer State Sync ========================
    private final Runnable dockTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (isActivityInvalid()) return;
            syncDockUI();
            tickHandler.postDelayed(this, 1000L);
        }
    };

    private final Runnable dialogTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (isActivityInvalid() || activeDialog == null || !activeDialog.isShowing() || dialogRefs == null) {
                return;
            }
            syncDialogUI(true);
            dialogHandler.postDelayed(this, 500L);
        }
    };

    private TimerSnapshot readTimerSnapshot(SharedPreferences prefs) {
        boolean serviceActive = MusicService.sleepManager != null && MusicService.sleepManager.isActive();
        long now = System.currentTimeMillis();

        if (optimisticActive != null) {
            long elapsed = now - optimisticActionTime;
            boolean stillWaitingForStop = !optimisticActive && serviceActive && elapsed < OPTIMISTIC_WINDOW_MS;
            boolean stillWaitingForStart = optimisticActive && elapsed < OPTIMISTIC_WINDOW_MS;

            if (stillWaitingForStart) {
                long rem = Math.max(0L, optimisticEndMillis - now);
                long total = Math.max(rem, optimisticTotalMillis);
                return new TimerSnapshot(true, rem, total);
            }
            if (stillWaitingForStop) {
                return new TimerSnapshot(false, 0L, 0L);
            }
            optimisticActive = null;
        }

        if (!serviceActive) {
            return new TimerSnapshot(false, 0L, 0L);
        }

        long rem = Math.max(0L, MusicService.sleepManager.getRemainingMillis());
        long storedTotal = prefs.getLong(KEY_INITIAL_DURATION, rem);
        long total = Math.max(rem, storedTotal);
        return new TimerSnapshot(true, rem, total);
    }

    private void syncDockUI() {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        TimerSnapshot snap = readTimerSnapshot(prefs);

        int iconRes = snap.active ? R.drawable.icon_night : R.drawable.icon_night1;
        if (sleepIconView != null && lastSleepIconRes != iconRes) {
            lastSleepIconRes = iconRes;
            if (sleepIconView instanceof ImageView) {
                ((ImageView) sleepIconView).setImageResource(iconRes);
            } else if (sleepIconView instanceof ImageButton) {
                ((ImageButton) sleepIconView).setImageResource(iconRes);
            } else {
                sleepIconView.setBackgroundResource(iconRes);
            }
        }

        if (txtSleepBadge != null) {
            if (snap.active) {
                setTextIfChanged(txtSleepBadge, formatTime(snap.remainingMillis));
                if (!lastBadgeVisible) {
                    lastBadgeVisible = true;
                    txtSleepBadge.setVisibility(View.VISIBLE);
                }
            } else if (lastBadgeVisible) {
                lastBadgeVisible = false;
                txtSleepBadge.setVisibility(View.GONE);
            }
        }
    }

    private void startTimer(long durationMillis, boolean finishCurrentSong) {
        long clamped = Math.max(1000L, Math.min(MAX_TIMER_MILLIS, durationMillis));
        SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit()
                .putLong(KEY_INITIAL_DURATION, clamped)
                .putBoolean(KEY_FINISH_SONG, finishCurrentSong)
                .apply();

        optimisticActive = Boolean.TRUE;
        optimisticActionTime = System.currentTimeMillis();
        optimisticEndMillis = optimisticActionTime + clamped;
        optimisticTotalMillis = clamped;

        try {
            Intent intent = new Intent(activity, MusicService.class);
            intent.setAction(MusicService.ACTION_START_SLEEP);
            intent.putExtra("duration", clamped);
            intent.putExtra("finish_current_song", finishCurrentSong);
            activity.startService(intent);
        } catch (Exception ignored) {}

        syncDockUI();
        syncDialogUI(true);
    }

    private void stopTimer() {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().remove(KEY_INITIAL_DURATION).apply();

        optimisticActive = Boolean.FALSE;
        optimisticActionTime = System.currentTimeMillis();
        optimisticEndMillis = 0L;
        optimisticTotalMillis = 0L;

        try {
            Intent intent = new Intent(activity, MusicService.class);
            intent.setAction(MusicService.ACTION_STOP_SLEEP);
            activity.startService(intent);
        } catch (Exception ignored) {}

        syncDockUI();
        syncDialogUI(true);
    }

    private void dismissActiveDialog() {
        try {
            if (activeDialog != null && activeDialog.isShowing()) {
                activeDialog.dismiss();
            }
        } catch (Exception ignored) {}
        dialogRefs = null;
        activeDialog = null;
    }

    // ======================== Dialog View Builders ========================
    private View buildHeader(DialogRefs refs) {
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout badge = new FrameLayout(activity);
        badge.setLayoutParams(new LinearLayout.LayoutParams(dpPx(42f), dpPx(42f)));
        badge.setBackground(makeCornerBg(accentBadgeBg, 99f, 99f, 99f, 99f, false));

        ImageView ivMoon = new ImageView(activity);
        FrameLayout.LayoutParams moonLp = new FrameLayout.LayoutParams(dpPx(20f), dpPx(20f));
        moonLp.gravity = Gravity.CENTER;
        ivMoon.setLayoutParams(moonLp);
        ivMoon.setImageResource(R.drawable.icon_night);
        ivMoon.setImageTintList(ColorStateList.valueOf(primaryColor));
        badge.addView(ivMoon);
        header.addView(badge);

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.leftMargin = dpPx(12f);
        colLp.rightMargin = dpPx(8f);
        textCol.setLayoutParams(colLp);

        TextView tvTitle = makeText("Sleep Timer", textPrimary, 17.5f, fontBold);
        tvTitle.setMaxLines(1);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(tvTitle);

        TextView tvSubtitle = makeText("Pick when playback stops", textSecondary, 12.5f, fontRegular);
        tvSubtitle.setFontFeatureSettings("tnum");
        tvSubtitle.setMaxLines(1);
        tvSubtitle.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dpPx(1.5f);
        tvSubtitle.setLayoutParams(subLp);
        textCol.addView(tvSubtitle);

        header.addView(textCol);

        FrameLayout btnClose = new FrameLayout(activity);
        btnClose.setLayoutParams(new LinearLayout.LayoutParams(dpPx(34f), dpPx(34f)));
        btnClose.setClickable(true);
        btnClose.setFocusable(true);
        applyRipple(btnClose, neutralBadgeBg, 99f, 99f, 99f, 99f, false, rippleColor);
        attachSpringTouch(btnClose, 0.90f);

        View cross = new View(activity);
        FrameLayout.LayoutParams crossLp = new FrameLayout.LayoutParams(dpPx(12f), dpPx(12f));
        crossLp.gravity = Gravity.CENTER;
        cross.setLayoutParams(crossLp);
        cross.setBackground(new CloseCrossDrawable(textPrimary));
        btnClose.addView(cross);
        btnClose.setOnClickListener(v -> dismissActiveDialog());

        header.addView(btnClose);

        refs.tvHeaderSubtitle = tvSubtitle;
        return header;
    }

    private View buildRunningCard(DialogRefs refs) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = dpPx(16f);
        card.setLayoutParams(cardLp);
        int pad = dpPx(14f);
        card.setPadding(pad, pad, pad, pad);
        card.setBackground(makeCornerBg(neutralBadgeBg, TILE_OUTER_R, TILE_OUTER_R, TILE_OUTER_R, TILE_OUTER_R, true));
        card.setVisibility(View.GONE);

        FrameLayout ringWrap = new FrameLayout(activity);
        ringWrap.setLayoutParams(new LinearLayout.LayoutParams(dpPx(68f), dpPx(68f)));

        LiveSleepRingView ringView = new LiveSleepRingView(activity);
        ringView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ringWrap.addView(ringView);

        TextView tvRingTime = makeText("00:00", textPrimary, 12.5f, fontBold);
        tvRingTime.setFontFeatureSettings("tnum");
        tvRingTime.setMaxLines(1);
        FrameLayout.LayoutParams timeLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        timeLp.gravity = Gravity.CENTER;
        tvRingTime.setLayoutParams(timeLp);
        ringWrap.addView(tvRingTime);

        card.addView(ringWrap);

        LinearLayout infoCol = new LinearLayout(activity);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        infoLp.leftMargin = dpPx(14f);
        infoCol.setLayoutParams(infoLp);

        TextView tvCaption = makeText("Stops when the timer ends", textSecondary, 12f, fontRegular);
        tvCaption.setMaxLines(1);
        tvCaption.setEllipsize(TextUtils.TruncateAt.END);
        infoCol.addView(tvCaption);

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setWeightSum(2f);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dpPx(10f);
        btnRow.setLayoutParams(rowLp);

        int halfGap = dpPx(2f);
        FrameLayout btnPlus5 = makeDialogPill(
                "+5 min",
                accentBadgeBg,
                primaryColor,
                ColorUtils.setAlphaComponent(primaryColor, 34),
                38f,
                HEADER_OUTER_R, INNER_R, INNER_R, HEADER_OUTER_R,
                0, halfGap
        );

        FrameLayout btnTurnOff = makeDialogPill(
                "Turn off",
                dangerSoftBg,
                dangerColor,
                ColorUtils.setAlphaComponent(dangerColor, 34),
                38f,
                INNER_R, HEADER_OUTER_R, HEADER_OUTER_R, INNER_R,
                halfGap, 0
        );

        btnPlus5.setOnClickListener(v -> {
            TimerSnapshot snap = readTimerSnapshot(refs.prefs);
            long base = snap.active && snap.remainingMillis > 0L ? snap.remainingMillis : 15L * 60L * 1000L;
            if (base < MAX_TIMER_MILLIS - 1000L) {
                boolean finishSong = refs.switchFinishSong != null && refs.switchFinishSong.isChecked();
                startTimer(Math.min(MAX_TIMER_MILLIS, base + 5L * 60L * 1000L), finishSong);
            }
        });
        btnTurnOff.setOnClickListener(v -> stopTimer());

        btnRow.addView(btnPlus5);
        btnRow.addView(btnTurnOff);
        infoCol.addView(btnRow);
        card.addView(infoCol);

        refs.cardRunning = card;
        refs.ringView = ringView;
        refs.tvRingTime = tvRingTime;
        refs.tvRunningCaption = tvCaption;
        refs.btnPlus5 = btnPlus5;
        return card;
    }

    private View buildPresetGrid(DialogRefs refs) {
        LinearLayout grid = new LinearLayout(activity);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gridLp.topMargin = dpPx(14f);
        grid.setLayoutParams(gridLp);

        int halfGap = dpPx(2f);
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setWeightSum(2f);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (r > 0) rowLp.topMargin = dpPx(4f);
            row.setLayoutParams(rowLp);

            for (int c = 0; c < 2; c++) {
                final int index = r * 2 + c;
                final long minutes = PRESET_MINUTES[index];

                LinearLayout tile = new LinearLayout(activity);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER);
                tile.setClickable(true);
                tile.setFocusable(true);
                LinearLayout.LayoutParams tileLp = new LinearLayout.LayoutParams(0, dpPx(66f), 1f);
                tileLp.leftMargin = c == 1 ? halfGap : 0;
                tileLp.rightMargin = c == 0 ? halfGap : 0;
                tile.setLayoutParams(tileLp);
                attachSpringTouch(tile, 0.94f);

                TextView tvNum = makeText(String.valueOf(minutes), textPrimary, 19.5f, fontBold);
                tvNum.setGravity(Gravity.CENTER);

                TextView tvUnit = makeText("min", textSecondary, 11.5f, fontRegular);
                tvUnit.setGravity(Gravity.CENTER);

                tile.addView(tvNum);
                tile.addView(tvUnit);

                tile.setOnClickListener(v -> {
                    boolean finishSong = refs.switchFinishSong != null && refs.switchFinishSong.isChecked();
                    startTimer(minutes * 60L * 1000L, finishSong);
                });

                refs.presetTiles[index] = tile;
                refs.presetNums[index] = tvNum;
                refs.presetUnits[index] = tvUnit;
                stylePresetTile(refs, index, false);
                row.addView(tile);
            }
            grid.addView(row);
        }
        return grid;
    }

    private View buildFinishSongRow(DialogRefs refs) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dpPx(10f);
        row.setLayoutParams(rowLp);
        row.setPadding(dpPx(14f), dpPx(12f), dpPx(14f), dpPx(12f));
        row.setClickable(true);
        row.setFocusable(true);
        applyRipple(row, neutralBadgeBg, TILE_OUTER_R, TILE_OUTER_R, TILE_OUTER_R, TILE_OUTER_R, true, rippleColor);

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.rightMargin = dpPx(10f);
        textCol.setLayoutParams(colLp);

        TextView tvTitle = makeText("Finish current track", textPrimary, 14f, fontBold);
        tvTitle.setMaxLines(1);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(tvTitle);

        TextView tvSub = makeText("Let the current song finish before pausing", textSecondary, 11.5f, fontRegular);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dpPx(1.5f);
        tvSub.setLayoutParams(subLp);
        textCol.addView(tvSub);

        row.addView(textCol);

        SwitchCompat sw = new SwitchCompat(activity);
        sw.setShowText(false);
        sw.setChecked(refs.prefs.getBoolean(KEY_FINISH_SONG, false));
        styleSwitchColors(sw);
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
            refs.prefs.edit().putBoolean(KEY_FINISH_SONG, isChecked).apply();
            updateRunningCaption(refs, isChecked);
        });
        row.setOnClickListener(v -> sw.toggle());
        row.addView(sw);

        refs.switchFinishSong = sw;
        return row;
    }

    private void syncDialogUI(boolean animate) {
        DialogRefs refs = dialogRefs;
        if (refs == null) return;

        TimerSnapshot snap = readTimerSnapshot(refs.prefs);

        if (snap.active) {
            if (refs.cardRunning.getVisibility() != View.VISIBLE) {
                if (animate) {
                    TransitionManager.beginDelayedTransition(
                            refs.contentRoot,
                            new AutoTransition().setDuration(190L).setInterpolator(new FastOutSlowInInterpolator())
                    );
                }
                refs.cardRunning.setVisibility(View.VISIBLE);
            }

            float ratio = snap.totalMillis > 0L
                    ? Math.max(0f, Math.min(1f, (float) snap.remainingMillis / (float) snap.totalMillis))
                    : 0f;
            if (animate) {
                refs.ringView.animateTo(ratio, 320L);
            } else {
                refs.ringView.setProgressImmediate(ratio);
            }

            String formatted = formatTime(snap.remainingMillis);
            setTextIfChanged(refs.tvRingTime, formatted);
            setTextIfChanged(refs.tvHeaderSubtitle, "Stops in " + formatted);
            updateRunningCaption(refs, refs.switchFinishSong != null && refs.switchFinishSong.isChecked());

            boolean canExtend = snap.remainingMillis < (MAX_TIMER_MILLIS - 1000L);
            setControlEnabled(refs.btnPlus5, canExtend, 0.42f);
        } else {
            if (refs.cardRunning.getVisibility() == View.VISIBLE) {
                if (animate) {
                    TransitionManager.beginDelayedTransition(
                            refs.contentRoot,
                            new AutoTransition().setDuration(180L).setInterpolator(new FastOutSlowInInterpolator())
                    );
                }
                refs.cardRunning.setVisibility(View.GONE);
                refs.ringView.setProgressImmediate(0f);
            }
            setTextIfChanged(refs.tvHeaderSubtitle, "Pick when playback stops");
        }

        int activePresetIdx = -1;
        if (snap.active) {
            for (int i = 0; i < PRESET_MINUTES.length; i++) {
                if (Math.abs(snap.totalMillis - (PRESET_MINUTES[i] * 60L * 1000L)) < 500L) {
                    activePresetIdx = i;
                    break;
                }
            }
        }
        if (activePresetIdx != refs.lastActivePresetIdx) {
            refs.lastActivePresetIdx = activePresetIdx;
            for (int i = 0; i < PRESET_MINUTES.length; i++) {
                stylePresetTile(refs, i, i == activePresetIdx);
            }
        }
    }

    private void updateRunningCaption(DialogRefs refs, boolean finishCurrentTrack) {
        if (refs.tvRunningCaption == null) return;
        setTextIfChanged(
                refs.tvRunningCaption,
                finishCurrentTrack ? "Stops after the current track" : "Stops when the timer ends"
        );
    }

    private void stylePresetTile(DialogRefs refs, int index, boolean selected) {
        LinearLayout tile = refs.presetTiles[index];
        TextView tvNum = refs.presetNums[index];
        TextView tvUnit = refs.presetUnits[index];
        if (tile == null || tvNum == null || tvUnit == null) return;

        float tl = index == 0 ? TILE_OUTER_R : INNER_R;
        float tr = index == 1 ? TILE_OUTER_R : INNER_R;
        float br = index == 3 ? TILE_OUTER_R : INNER_R;
        float bl = index == 2 ? TILE_OUTER_R : INNER_R;

        if (selected) {
            int selRipple = ColorUtils.setAlphaComponent(onPrimaryColor, 46);
            applyRipple(tile, primaryColor, tl, tr, br, bl, false, selRipple);
            tvNum.setTextColor(onPrimaryColor);
            tvUnit.setTextColor(ColorUtils.setAlphaComponent(onPrimaryColor, 215));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                tile.setElevation(dp(2.5f));
                int shadow = ColorUtils.setAlphaComponent(primaryColor, isLightTheme ? 68 : 110);
                tile.setOutlineAmbientShadowColor(shadow);
                tile.setOutlineSpotShadowColor(shadow);
            }
        } else {
            applyRipple(tile, neutralBadgeBg, tl, tr, br, bl, true, rippleColor);
            tvNum.setTextColor(textPrimary);
            tvUnit.setTextColor(textSecondary);
            tile.setElevation(0f);
        }
    }

    // ======================== Glass Dialog & Pill Builders ========================
    private AlertDialog createGlassCardDialog(LinearLayout contentBox, boolean cancelable) {
        FrameLayout card = new FrameLayout(activity);
        card.setBackground(makeCornerBg(floatFill, OUTER_R, OUTER_R, OUTER_R, OUTER_R, true));
        card.addView(contentBox);
        card.setAlpha(0f);
        card.setScaleX(0.93f);
        card.setScaleY(0.93f);

        AlertDialog dlg = new MaterialAlertDialogBuilder(activity).setView(card).create();
        dlg.setCancelable(cancelable);
        dlg.setCanceledOnTouchOutside(cancelable);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setDimAmount(0.48f);
        }
        dlg.show();
        if (dlg.getWindow() != null) {
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            int widthPx = Math.min((int) (screenW * 0.88), dpPx(400f));
            dlg.getWindow().setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200L)
                .setInterpolator(new FastOutSlowInInterpolator()).start();
        return dlg;
    }

    private FrameLayout makeDialogPill(String label, int fillColor, int txtColor, int customRipple,
                                       float heightDp, float tlDp, float trDp, float brDp, float blDp,
                                       int marginLeft, int marginRight) {
        FrameLayout btn = new FrameLayout(activity);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dpPx(heightDp), 1f);
        lp.leftMargin = marginLeft;
        lp.rightMargin = marginRight;
        btn.setLayoutParams(lp);
        btn.setClickable(true);
        btn.setFocusable(true);
        applyRipple(btn, fillColor, tlDp, trDp, brDp, blDp, false, customRipple);
        attachSpringTouch(btn, 0.94f);

        TextView tv = makeText(label, txtColor, 12.5f, fontBold);
        tv.setGravity(Gravity.CENTER);
        tv.setMaxLines(1);
        btn.addView(tv);
        return btn;
    }

    // ======================== Theme & Surface Helpers ========================
    private int resolveThemeColor(int attrId, int fallbackColorRes) {
        TypedValue tv = new TypedValue();
        if (activity.getTheme().resolveAttribute(attrId, tv, true)) {
            if (tv.resourceId != 0) return activity.getColor(tv.resourceId);
            if (tv.data != 0) return tv.data;
        }
        return activity.getColor(fallbackColorRes);
    }

    private boolean isLightThemeActive() {
        try {
            return ColorUtils.calculateLuminance(activity.getColor(R.color.lumina_bg)) > 0.5;
        } catch (Exception ignored) {}
        int mode = AppCompatDelegate.getDefaultNightMode();
        if (mode == AppCompatDelegate.MODE_NIGHT_NO) return true;
        if (mode == AppCompatDelegate.MODE_NIGHT_YES) return false;
        return (activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                != Configuration.UI_MODE_NIGHT_YES;
    }

    private void loadFontsAndColors() {
        try { fontBold = Typeface.createFromAsset(activity.getAssets(), "fonts/bold.ttf"); } catch (Exception ignored) {}
        try { fontRegular = Typeface.createFromAsset(activity.getAssets(), "fonts/regular.ttf"); } catch (Exception ignored) {}

        bgColor = activity.getColor(R.color.lumina_bg);
        primaryColor = resolveThemeColor(com.google.android.material.R.attr.colorPrimary, R.color.lumina_primary);
        onPrimaryColor = resolveThemeColor(com.google.android.material.R.attr.colorOnPrimary, R.color.lumina_on_primary);
        textPrimary = activity.getColor(R.color.lumina_text_primary);
        textSecondary = activity.getColor(R.color.lumina_text_secondary);

        try {
            View decor = activity.getWindow() != null ? activity.getWindow().getDecorView() : null;
            isLightTheme = MiniPlayerController.isLightTheme(activity, decor);
        } catch (Throwable ignored) {
            isLightTheme = isLightThemeActive();
        }

        if (isLightTheme) {
            double lum = ColorUtils.calculateLuminance(bgColor);
            surfaceSegment = lum > 0.94
                    ? ColorUtils.blendARGB(bgColor, 0xFF000000, 0.042f)
                    : ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.80f);
            surfaceHairline = ColorUtils.setAlphaComponent(0xFF000000, 20);
            accentBadgeBg = ColorUtils.setAlphaComponent(primaryColor, 28);
            neutralBadgeBg = ColorUtils.setAlphaComponent(textPrimary, 16);
            dangerColor = 0xFFC62828;
            dangerSoftBg = ColorUtils.blendARGB(surfaceSegment, dangerColor, 0.09f);
            floatFill = ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.92f);
            rippleColor = ColorUtils.setAlphaComponent(textPrimary, 24);
        } else {
            surfaceSegment = ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.068f);
            surfaceHairline = ColorUtils.setAlphaComponent(0xFFFFFFFF, 22);
            accentBadgeBg = ColorUtils.setAlphaComponent(primaryColor, 38);
            neutralBadgeBg = ColorUtils.setAlphaComponent(textPrimary, 20);
            dangerColor = 0xFFFF6464;
            dangerSoftBg = ColorUtils.blendARGB(surfaceSegment, dangerColor, 0.13f);
            floatFill = ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.11f);
            rippleColor = ColorUtils.setAlphaComponent(textPrimary, 30);
        }
    }

    private float[] buildCornerRadii(float tlDp, float trDp, float brDp, float blDp) {
        float tl = dp(tlDp), tr = dp(trDp), br = dp(brDp), bl = dp(blDp);
        return new float[]{tl, tl, tr, tr, br, br, bl, bl};
    }

    private GradientDrawable makeCornerBg(int fill, float tlDp, float trDp, float brDp, float blDp, boolean withStroke) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadii(buildCornerRadii(tlDp, trDp, brDp, blDp));
        if (withStroke) gd.setStroke(Math.max(1, dpPx(0.9f)), surfaceHairline);
        return gd;
    }

    private void applyRipple(View target, int fill, float tlDp, float trDp, float brDp, float blDp,
                             boolean withStroke, int customRipple) {
        if (target == null) return;
        GradientDrawable content = makeCornerBg(fill, tlDp, trDp, brDp, blDp, withStroke);
        GradientDrawable mask = makeCornerBg(0xFEFFFFFF, tlDp, trDp, brDp, blDp, false);
        target.setBackground(new RippleDrawable(ColorStateList.valueOf(customRipple), content, mask));
    }

    private void styleSwitchColors(SwitchCompat sw) {
        int[][] states = {
                {-android.R.attr.state_checked},
                {android.R.attr.state_checked}
        };
        int[] thumbColors = {
                isLightTheme ? 0xFF94A3B8 : 0xFF8A93A2,
                primaryColor
        };
        int[] trackColors = {
                ColorUtils.setAlphaComponent(textPrimary, isLightTheme ? 38 : 48),
                ColorUtils.setAlphaComponent(primaryColor, 95)
        };
        sw.setThumbTintList(new ColorStateList(states, thumbColors));
        sw.setTrackTintList(new ColorStateList(states, trackColors));
    }

    // ======================== Small Utilities ========================
    private float dp(float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, activity.getResources().getDisplayMetrics());
    }

    private int dpPx(float value) {
        return Math.round(dp(value));
    }

    private boolean isActivityInvalid() {
        return isDetached || activity.isFinishing() || activity.isDestroyed();
    }

    private TextView makeText(String text, int color, float sizeSp, Typeface typeface) {
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setTypeface(typeface);
        return tv;
    }

    private static void setTextIfChanged(TextView tv, String value) {
        if (tv != null && value != null && !value.contentEquals(tv.getText())) {
            tv.setText(value);
        }
    }

    private static void setControlEnabled(View view, boolean enabled, float disabledAlpha) {
        if (view != null) {
            view.setEnabled(enabled);
            view.setAlpha(enabled ? 1.0f : disabledAlpha);
        }
    }

    private static String formatTime(long millis) {
        long totalSec = (Math.max(0L, millis) + 999L) / 1000L;
        long min = totalSec / 60L;
        long sec = totalSec % 60L;
        return String.format(Locale.US, "%02d:%02d", min, sec);
    }

    private void attachSpringTouch(View target, float pressedScale) {
        if (target == null) return;
        target.setOnTouchListener((v, event) -> {
            if (!v.isEnabled()) return false;
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().cancel();
                v.animate().scaleX(pressedScale).scaleY(pressedScale)
                        .setDuration(90L).setInterpolator(new DecelerateInterpolator()).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().cancel();
                v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(220L).setInterpolator(new OvershootInterpolator(1.6f)).start();
            }
            return false;
        });
    }

    // ======================== Internal State Holders ========================
    private static class TimerSnapshot {
        final boolean active;
        final long remainingMillis;
        final long totalMillis;

        TimerSnapshot(boolean active, long remainingMillis, long totalMillis) {
            this.active = active;
            this.remainingMillis = remainingMillis;
            this.totalMillis = totalMillis;
        }
    }

    private static class DialogRefs {
        final LinearLayout contentRoot;
        final SharedPreferences prefs;
        final LinearLayout[] presetTiles = new LinearLayout[PRESET_MINUTES.length];
        final TextView[] presetNums = new TextView[PRESET_MINUTES.length];
        final TextView[] presetUnits = new TextView[PRESET_MINUTES.length];

        TextView tvHeaderSubtitle;
        LinearLayout cardRunning;
        LiveSleepRingView ringView;
        TextView tvRingTime;
        TextView tvRunningCaption;
        FrameLayout btnPlus5;
        SwitchCompat switchFinishSong;
        int lastActivePresetIdx = -2;

        DialogRefs(LinearLayout contentRoot, SharedPreferences prefs) {
            this.contentRoot = contentRoot;
            this.prefs = prefs;
        }
    }

    // ======================== Custom Views & Drawables ========================
    private class CloseCrossDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        CloseCrossDrawable(int color) {
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.9f * density);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float pad = 1.5f * density;
            canvas.drawLine(b.left + pad, b.top + pad, b.right - pad, b.bottom - pad, paint);
            canvas.drawLine(b.right - pad, b.top + pad, b.left + pad, b.bottom - pad, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter colorFilter) { paint.setColorFilter(colorFilter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private class LiveSleepRingView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arcRect = new RectF();
        private float progress = 0f;
        private ValueAnimator ringAnim;

        LiveSleepRingView(Context context) {
            super(context);
            float strokePx = dp(5f);
            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(strokePx);
            trackPaint.setColor(ColorUtils.setAlphaComponent(textPrimary, isLightTheme ? 24 : 32));

            arcPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStrokeWidth(strokePx);
            arcPaint.setStrokeCap(Paint.Cap.ROUND);
        }

        void setProgressImmediate(float ratio) {
            cancelAnimation();
            progress = Math.max(0f, Math.min(1f, ratio));
            invalidate();
        }

        void animateTo(float ratio, long duration) {
            float clamped = Math.max(0f, Math.min(1f, ratio));
            if (Math.abs(progress - clamped) < 0.002f) {
                progress = clamped;
                invalidate();
                return;
            }
            cancelAnimation();
            ringAnim = ValueAnimator.ofFloat(progress, clamped);
            ringAnim.setDuration(duration);
            ringAnim.setInterpolator(new FastOutSlowInInterpolator());
            ringAnim.addUpdateListener(a -> {
                progress = (Float) a.getAnimatedValue();
                invalidate();
            });
            ringAnim.start();
        }

        void cancelAnimation() {
            if (ringAnim != null) {
                ringAnim.cancel();
                ringAnim = null;
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            float pad = dp(4.5f);
            arcRect.set(pad, pad, w - pad, h - pad);
            if (w > 0 && h > 0) {
                int endAccent = ColorUtils.blendARGB(primaryColor, 0xFF3B82F6, 0.45f);
                arcPaint.setShader(new SweepGradient(
                        w / 2f,
                        h / 2f,
                        new int[]{primaryColor, endAccent, primaryColor},
                        new float[]{0f, 0.5f, 1f}
                ));
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (getWidth() <= 0 || getHeight() <= 0) return;
            canvas.drawArc(arcRect, 0f, 360f, false, trackPaint);
            if (progress > 0.004f) {
                canvas.drawArc(arcRect, -90f, 360f * progress, false, arcPaint);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            cancelAnimation();
            super.onDetachedFromWindow();
        }
    }
}
