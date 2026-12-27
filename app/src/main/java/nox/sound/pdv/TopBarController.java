package nox.sound.pdv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.ColorUtils;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;

public class TopBarController {

    private static final long SLIDE_CHANGE_INTERVAL_MS = 60_000L;
    private static final long REWRITE_MIDPOINT_MS = 28_000L;

    private static final int SLIDE_BRAND = 0;
    private static final int SLIDE_NOW_LISTENING = 1;
    private static final int SLIDE_VIBE_1 = 2;
    private static final int SLIDE_VIBE_2 = 3;
    private static final int SLIDE_VIBE_3 = 4;

    private static final int[] SLIDE_SEQUENCE = {
            SLIDE_BRAND,
            SLIDE_NOW_LISTENING,
            SLIDE_VIBE_1,
            SLIDE_VIBE_2,
            SLIDE_NOW_LISTENING,
            SLIDE_VIBE_3
    };

    private static final int EMOJI_HEADPHONES = 0;
    private static final int EMOJI_VINYL = 1;
    private static final int EMOJI_EQUALIZER = 2;

    private final WeakReference<AppCompatActivity> activityRef;
    private final Context appContext;
    private final float density;
    private final Typeface boldTypeface;

    private final FrameLayout canvasHost;
    private final View cardSetting;
    private final ImageView btnSetting;
    private final View miniPlayerView;
    private final TextView miniSongTextView;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final boolean isLightTheme;

    private NoxTopBarCanvasView canvasView;

    private int currentSlideSeqIdx = 0;
    private int currentTransitionIdx = 0;
    private boolean isMidMinuteState = false;
    private boolean isDestroyed = false;
    private boolean isReceiverRegistered = false;

    private volatile boolean isAudioPlaying = false;
    private volatile boolean isAudioBuffering = false;
    private String lastAnnouncedTrackTitle = "";

    private final Runnable midMinuteRewriteRunnable = () -> {
        if (isAlive()) renderSlideState(currentSlideSeqIdx, true);
    };

    private final Runnable minuteSlideCycleRunnable = () -> {
        if (isAlive()) advanceToNextSlide();
    };

    private final BroadcastReceiver playerStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!isAlive() || intent == null || !"MFLOW_UPDATE_PLAYER_UI".equals(intent.getAction())) return;
            boolean playing = intent.getBooleanExtra("is_playing", MusicService.isPlayerPlaying());
            boolean buffering = intent.getBooleanExtra("is_buffering", MusicService.isBuffering);
            String title = intent.getStringExtra("title");
            onPlaybackStateUpdated(playing, buffering, (title == null || title.trim().isEmpty()) ? resolveActiveTrackName() : title.trim());
        }
    };

    public TopBarController(
            @NonNull AppCompatActivity activity,
            ViewGroup rootLayout,
            FrameLayout canvasHost,
            View cardSetting,
            ImageView btnSetting,
            View miniPlayerView,
            TextView miniSongTextView,
            Typeface boldTypeface
    ) {
        this.activityRef = new WeakReference<>(activity);
        this.appContext = activity.getApplicationContext();
        this.density = activity.getResources().getDisplayMetrics().density;
        this.canvasHost = canvasHost;
        this.cardSetting = cardSetting;
        this.btnSetting = btnSetting;
        this.miniPlayerView = miniPlayerView;
        this.miniSongTextView = miniSongTextView;
        this.boldTypeface = boldTypeface != null ? boldTypeface : Typeface.DEFAULT_BOLD;

        this.isLightTheme = detectLightTheme(activity, rootLayout);

        setupSettingsButton();
        setupCanvasHost();
        registerReceivers();

        this.isAudioPlaying = MusicService.isPlayerPlaying();
        this.isAudioBuffering = MusicService.isBuffering;
        String initialTrack = resolveActiveTrackName();
        if (!initialTrack.isEmpty()) this.lastAnnouncedTrackTitle = initialTrack;

        renderSlideState(0, false);
        scheduleSlideTimers();
    }

    private boolean isAlive() {
        if (isDestroyed) return false;
        AppCompatActivity act = activityRef.get();
        return act != null && !act.isFinishing() && !act.isDestroyed();
    }

    private static boolean detectLightTheme(Context context, ViewGroup root) {
        if (root != null && root.getBackground() instanceof ColorDrawable) {
            int bgColor = ((ColorDrawable) root.getBackground()).getColor();
            if (Color.alpha(bgColor) > 0) return Color.luminance(bgColor) > 0.5f;
        }
        int defaultNight = AppCompatDelegate.getDefaultNightMode();
        if (defaultNight == AppCompatDelegate.MODE_NIGHT_NO) return true;
        if (defaultNight == AppCompatDelegate.MODE_NIGHT_YES) return false;
        return (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                != Configuration.UI_MODE_NIGHT_YES;
    }

    private void setupSettingsButton() {
        View.OnClickListener openSettingsAction = v -> {
            if (!isAlive()) return;
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            openActivity(SettingActivity.class);
        };

        if (cardSetting != null) {
            attachBounceTouch(cardSetting);
            cardSetting.setOnClickListener(openSettingsAction);
            if (btnSetting != null) {
                btnSetting.setClickable(false);
                btnSetting.setFocusable(false);
            }
        } else if (btnSetting != null) {
            btnSetting.setOnClickListener(openSettingsAction);
        }
    }

    private void setupCanvasHost() {
        if (canvasHost == null) return;
        canvasView = new NoxTopBarCanvasView(appContext);
        canvasHost.removeAllViews();
        canvasHost.addView(canvasView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private static void attachBounceTouch(View target) {
        if (target == null) return;
        target.setOnTouchListener((v, ev) -> {
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().cancel();
                v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(80L).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().cancel();
                v.animate().scaleX(1f).scaleY(1f).setDuration(180L).setInterpolator(new OvershootInterpolator(1.4f)).start();
            }
            return false;
        });
    }

    private void registerReceivers() {
        if (isReceiverRegistered) return;
        try {
            IntentFilter filter = new IntentFilter("MFLOW_UPDATE_PLAYER_UI");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(playerStateReceiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                appContext.registerReceiver(playerStateReceiver, filter);
            }
            isReceiverRegistered = true;
        } catch (Throwable ignored) {}
    }

    private void unregisterReceivers() {
        if (!isReceiverRegistered) return;
        try {
            appContext.unregisterReceiver(playerStateReceiver);
        } catch (Throwable ignored) {}
        isReceiverRegistered = false;
    }

    private void scheduleSlideTimers() {
        handler.removeCallbacks(midMinuteRewriteRunnable);
        handler.removeCallbacks(minuteSlideCycleRunnable);
        if (!isAlive()) return;
        handler.postDelayed(midMinuteRewriteRunnable, REWRITE_MIDPOINT_MS);
        handler.postDelayed(minuteSlideCycleRunnable, SLIDE_CHANGE_INTERVAL_MS);
    }

    private void stopSlideTimers() {
        handler.removeCallbacks(midMinuteRewriteRunnable);
        handler.removeCallbacks(minuteSlideCycleRunnable);
    }

    public void onHostResume() {
        if (!isAlive()) return;
        renderSlideState(currentSlideSeqIdx, isMidMinuteState);
        scheduleSlideTimers();
    }

    public void onHostPause() {
        stopSlideTimers();
    }

    private void onPlaybackStateUpdated(boolean playing, boolean buffering, String trackTitle) {
        this.isAudioPlaying = playing;
        this.isAudioBuffering = buffering;

        String cleanTitle = trackTitle != null ? trackTitle.trim() : "";
        boolean isValidTrack = !cleanTitle.isEmpty()
                && !"null".equalsIgnoreCase(cleanTitle)
                && !"Music Name".equalsIgnoreCase(cleanTitle);

        int currentType = SLIDE_SEQUENCE[currentSlideSeqIdx];

        if (isValidTrack && playing && !cleanTitle.equals(lastAnnouncedTrackTitle)) {
            lastAnnouncedTrackTitle = cleanTitle;
            currentSlideSeqIdx = findSlideIndexByType(SLIDE_NOW_LISTENING);
            renderSlideState(currentSlideSeqIdx, false);
            scheduleSlideTimers();
            return;
        }

        if (!isValidTrack) {
            lastAnnouncedTrackTitle = "";
            if (currentType == SLIDE_NOW_LISTENING) {
                currentSlideSeqIdx = 0;
                renderSlideState(0, false);
                scheduleSlideTimers();
            }
        } else if (currentType == SLIDE_NOW_LISTENING) {
            renderSlideState(currentSlideSeqIdx, isMidMinuteState);
        }
    }

    private int findSlideIndexByType(int targetType) {
        for (int i = 0; i < SLIDE_SEQUENCE.length; i++) {
            if (SLIDE_SEQUENCE[i] == targetType) return i;
        }
        return 0;
    }

    private int pickNextAvailableSlide(int fromSeqIdx) {
        int total = SLIDE_SEQUENCE.length;
        for (int step = 1; step <= total; step++) {
            int idx = (fromSeqIdx + step) % total;
            int type = SLIDE_SEQUENCE[idx];
            if (type == SLIDE_NOW_LISTENING && resolveActiveTrackName().isEmpty()) continue;
            return idx;
        }
        return 0;
    }

    private void advanceToNextSlide() {
        currentSlideSeqIdx = pickNextAvailableSlide(currentSlideSeqIdx);
        renderSlideState(currentSlideSeqIdx, false);
        scheduleSlideTimers();
    }

    private void renderSlideState(int seqIdx, boolean midMinuteRewrite) {
        if (canvasView == null) return;
        this.isMidMinuteState = midMinuteRewrite;

        int type = SLIDE_SEQUENCE[seqIdx];
        int trans = currentTransitionIdx % 4;
        if (!midMinuteRewrite) currentTransitionIdx = (currentTransitionIdx + 1) % 4;

        String text;
        int emoji;
        int palette;

        if (type == SLIDE_NOW_LISTENING) {
            String track = resolveActiveTrackName();
            if (!track.isEmpty()) {
                text = midMinuteRewrite ? "Now playing • " + track : "I'm listening to " + track;
                emoji = EMOJI_VINYL;
                palette = -1;
            } else {
                text = midMinuteRewrite ? "Welcome to Nox • Pure Sound" : "Welcome to Nox";
                emoji = EMOJI_HEADPHONES;
                palette = 0;
            }
        } else if (type == SLIDE_VIBE_1) {
            text = midMinuteRewrite ? "Let every note move you" : "Feel the rhythm in Nox";
            emoji = EMOJI_VINYL;
            palette = -1;
        } else if (type == SLIDE_VIBE_2) {
            text = midMinuteRewrite ? "Crafted for true music lovers" : "Pure sound, zero noise";
            emoji = EMOJI_EQUALIZER;
            palette = -1;
        } else if (type == SLIDE_VIBE_3) {
            text = midMinuteRewrite ? "Your vibe, your soundtrack" : "Lost in the music";
            emoji = EMOJI_HEADPHONES;
            palette = -1;
        } else {
            text = midMinuteRewrite ? "Welcome to Nox • Pure Sound" : "Welcome to Nox";
            emoji = EMOJI_HEADPHONES;
            palette = 0;
        }

        canvasView.setContent(text, emoji, trans, palette);
    }

    private String resolveActiveTrackName() {
        try {
            int idx = MusicService.currentIndex;
            ArrayList<HashMap<String, Object>> list = MusicService.songList;
            if (list == null || list.isEmpty()) list = MusicCache.getSongs(appContext);
            if (list != null && idx >= 0 && idx < list.size()) {
                Object t = list.get(idx).get("title");
                if (t != null) {
                    String clean = t.toString().trim();
                    if (!clean.isEmpty() && !"null".equalsIgnoreCase(clean)) return clean;
                }
            }
            if (miniPlayerView != null && miniPlayerView.getVisibility() == View.VISIBLE && miniSongTextView != null && miniSongTextView.getText() != null) {
                String fallback = miniSongTextView.getText().toString().trim();
                if (!fallback.isEmpty() && !"Music Name".equalsIgnoreCase(fallback)) return fallback;
            }
        } catch (Throwable ignored) {}
        return "";
    }

    private void openActivity(Class<?> targetClass) {
        AppCompatActivity act = activityRef.get();
        if (act == null || act.isFinishing() || act.isDestroyed()) return;
        try {
            act.startActivity(new Intent(appContext, targetClass).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        } catch (Exception ignored) {}
    }

    public void destroy() {
        if (isDestroyed) return;
        isDestroyed = true;
        stopSlideTimers();
        handler.removeCallbacksAndMessages(null);
        unregisterReceivers();
        if (canvasView != null) canvasView.stopRendering();
    }

    // ==================== Interactive 60/120Hz TopBar Canvas View ====================

    private class NoxTopBarCanvasView extends View {
        private static final int MAX_CHARS = 96;
        private static final int MAX_FLOATING_NOTES = 10;

        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint emojiFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint emojiStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint noteFloatPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fadeEdgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF tempRect = new RectF();

        private final char[] chars = new char[MAX_CHARS];
        private final float[] charWidths = new float[MAX_CHARS];
        private final float[] charBaseX = new float[MAX_CHARS];
        private final float[] charPushX = new float[MAX_CHARS];
        private final float[] charOffsetY = new float[MAX_CHARS];
        private final float[] charVelY = new float[MAX_CHARS];
        private final float[] charScale = new float[MAX_CHARS];
        private final float[] charAlpha = new float[MAX_CHARS];
        private int charCount = 0;
        private float totalTextWidth = 0f;

        private final float[] noteX = new float[MAX_FLOATING_NOTES];
        private final float[] noteY = new float[MAX_FLOATING_NOTES];
        private final float[] noteVy = new float[MAX_FLOATING_NOTES];
        private final float[] noteVx = new float[MAX_FLOATING_NOTES];
        private final float[] noteLife = new float[MAX_FLOATING_NOTES];
        private final boolean[] noteDouble = new boolean[MAX_FLOATING_NOTES];

        private final int[][] lightPalettes = {
                {0xFF16325C, 0xFF2563EB, 0xFF3B82F6},
                {0xFF312E81, 0xFF7C3AED, 0xFF9333EA},
                {0xFF0F4C5C, 0xFF0284C7, 0xFF06B6D4},
                {0xFF064E3B, 0xFF059669, 0xFF10B981}
        };
        private final int[][] darkPalettes = {
                {0xFFDCEBFF, 0xFF60A5FA, 0xFF93C5FD},
                {0xFFEDE9FE, 0xFFA78BFA, 0xFFC4B5FD},
                {0xFFE0F2FE, 0xFF38BDF8, 0xFF7DD3FC},
                {0xFFD1FAE5, 0xFF34D399, 0xFF6EE7B7}
        };

        private int curColorStart, curColorMid, curColorEnd;
        private int startColorStart, startColorMid, startColorEnd;
        private int targetColorStart, targetColorMid, targetColorEnd;
        private float colorLerp = 1f;
        private int paletteIndex = 0;

        private int emojiType = EMOJI_HEADPHONES;
        private int transitionStyle = 0;

        private long animStartMs = 0L;
        private long lastFrameMs = 0L;
        private float continuousPhase = 0f;
        private float emojiBounceBoost = 0f;
        private float emojiSpinAngle = 0f;
        private float audioActivityFactor = 0.25f;
        private float bufferingSmooth = 0f;
        private float bufferingSpinAngle = 0f;

        private float marqueeOffset = 0f;
        private long marqueeHoldStartMs = 0L;

        private int cachedShaderW = -1;
        private int cachedC1 = 0, cachedC2 = 0, cachedC3 = 0;
        private boolean isRenderActive = true;

        private final GestureDetector gestureDetector;

        NoxTopBarCanvasView(Context context) {
            super(context);
            textPaint.setTypeface(boldTypeface);
            textPaint.setTextSize(20.5f * density);
            textPaint.setSubpixelText(true);

            emojiStrokePaint.setStyle(Paint.Style.STROKE);
            emojiStrokePaint.setStrokeCap(Paint.Cap.ROUND);
            emojiStrokePaint.setStrokeJoin(Paint.Join.ROUND);

            noteFloatPaint.setStyle(Paint.Style.FILL);
            fadeEdgePaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));

            int[][] pals = isLightTheme ? lightPalettes : darkPalettes;
            curColorStart = startColorStart = targetColorStart = pals[0][0];
            curColorMid = startColorMid = targetColorMid = pals[0][1];
            curColorEnd = startColorEnd = targetColorEnd = pals[0][2];

            gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onDown(@NonNull MotionEvent e) {
                    return true;
                }

                @Override
                public boolean onSingleTapUp(@NonNull MotionEvent e) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    emojiBounceBoost = 0.44f;
                    spawnTouchNotes(e.getX(), e.getY());
                    shiftColorPalette(-1);
                    return true;
                }
            });
            gestureDetector.setIsLongpressEnabled(false);

            setClickable(true);
            setFocusable(true);
        }

        void stopRendering() {
            isRenderActive = false;
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            isRenderActive = (visibility == VISIBLE && !isDestroyed);
            if (isRenderActive) {
                lastFrameMs = SystemClock.uptimeMillis();
                postInvalidateOnAnimation();
            }
        }

        void shiftColorPalette(int forcedPaletteIdx) {
            int[][] pals = isLightTheme ? lightPalettes : darkPalettes;
            paletteIndex = (forcedPaletteIdx >= 0 && forcedPaletteIdx < pals.length)
                    ? forcedPaletteIdx : (paletteIndex + 1) % pals.length;
            startColorStart = curColorStart;
            startColorMid = curColorMid;
            startColorEnd = curColorEnd;
            targetColorStart = pals[paletteIndex][0];
            targetColorMid = pals[paletteIndex][1];
            targetColorEnd = pals[paletteIndex][2];
            colorLerp = 0f;
            if (isRenderActive) postInvalidateOnAnimation();
        }

        void setContent(String text, int nextEmojiType, int nextTransitionStyle, int forcedPalette) {
            if (text == null) text = "";
            int len = Math.min(text.length(), MAX_CHARS);
            charCount = len;
            textPaint.setTextSize(20.5f * density);

            float accumX = 0f;
            for (int i = 0; i < len; i++) {
                chars[i] = text.charAt(i);
                float w = textPaint.measureText(chars, i, 1);
                charWidths[i] = w;
                charBaseX[i] = accumX;
                accumX += w;

                charPushX[i] = 0f;
                charOffsetY[i] = 0f;
                charVelY[i] = 0f;
                charScale[i] = 0.01f;
                charAlpha[i] = 0f;
            }
            totalTextWidth = accumX;

            this.emojiType = nextEmojiType;
            this.transitionStyle = nextTransitionStyle;
            this.animStartMs = this.lastFrameMs = this.marqueeHoldStartMs = SystemClock.uptimeMillis();
            this.marqueeOffset = 0f;
            this.emojiBounceBoost = 0.28f;

            shiftColorPalette(forcedPalette);
            if (isRenderActive) postInvalidateOnAnimation();
        }

        private void spawnTouchNotes(float x, float y) {
            int spawned = 0;
            for (int i = 0; i < MAX_FLOATING_NOTES && spawned < 3; i++) {
                if (noteLife[i] <= 0f) {
                    noteLife[i] = 1.0f;
                    noteX[i] = x + (spawned - 1) * 10f * density;
                    noteY[i] = y - 4f * density;
                    noteVx[i] = (spawned - 1) * 18f * density;
                    noteVy[i] = -(28f + spawned * 7f) * density;
                    noteDouble[i] = (spawned % 2 == 1);
                    spawned++;
                }
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            gestureDetector.onTouchEvent(event);
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                float tx = event.getX();
                float emojiAreaW = 36f * density;
                float radius = 64f * density;
                for (int i = 0; i < charCount; i++) {
                    float cx = emojiAreaW + charBaseX[i] - marqueeOffset + charWidths[i] * 0.5f;
                    float dist = cx - tx;
                    float absDist = Math.abs(dist);
                    if (absDist < radius) {
                        float factor = 1f - (absDist / radius);
                        charVelY[i] = -170f * density * factor;
                        charPushX[i] += (dist >= 0f ? 1f : -1f) * 8.0f * density * factor;
                    }
                }
                if (isRenderActive) postInvalidateOnAnimation();
            }
            return true;
        }

        private void drawInteractiveEmoji(Canvas canvas, float cx, float cy, float radius) {
            float breathAmp = 0.025f + 0.035f * audioActivityFactor;
            float scale = 1.0f + emojiBounceBoost + breathAmp * (float) Math.sin(continuousPhase * 2.0f);

            canvas.save();
            canvas.translate(cx, cy);

            if (bufferingSmooth > 0.01f) {
                emojiStrokePaint.setColor(ColorUtils.setAlphaComponent(curColorMid, Math.round(210 * bufferingSmooth)));
                emojiStrokePaint.setStrokeWidth(1.9f * density);
                float ringR = radius * 1.06f;
                tempRect.set(-ringR, -ringR, ringR, ringR);
                canvas.drawArc(tempRect, bufferingSpinAngle, 130f, false, emojiStrokePaint);
            }

            canvas.scale(scale, scale);

            if (emojiType == EMOJI_HEADPHONES) {
                float headR = radius * 0.72f;
                emojiFillPaint.setStyle(Paint.Style.FILL);
                emojiFillPaint.setColor(ColorUtils.setAlphaComponent(curColorMid, 42));
                canvas.drawCircle(0f, 0f, radius * 0.98f, emojiFillPaint);

                emojiFillPaint.setColor(curColorMid);
                canvas.drawCircle(0f, 1.2f * density, headR, emojiFillPaint);

                emojiStrokePaint.setColor(curColorStart);
                emojiStrokePaint.setStrokeWidth(2.4f * density);
                tempRect.set(-headR * 1.12f, -headR * 1.05f, headR * 1.12f, headR * 0.95f);
                canvas.drawArc(tempRect, 185f, 170f, false, emojiStrokePaint);

                emojiFillPaint.setColor(curColorStart);
                tempRect.set(-headR * 1.28f, -headR * 0.25f, -headR * 0.86f, headR * 0.45f);
                canvas.drawRoundRect(tempRect, 3f * density, 3f * density, emojiFillPaint);
                tempRect.set(headR * 0.86f, -headR * 0.25f, headR * 1.28f, headR * 0.45f);
                canvas.drawRoundRect(tempRect, 3f * density, 3f * density, emojiFillPaint);

                int eyeColor = isLightTheme ? 0xFFFFFFFF : 0xFF0E121B;
                emojiFillPaint.setColor(eyeColor);
                emojiStrokePaint.setColor(eyeColor);
                emojiStrokePaint.setStrokeWidth(1.6f * density);

                float eyeY = -headR * 0.06f;
                float eyeDx = headR * 0.32f;
                canvas.drawCircle(-eyeDx, eyeY, 1.55f * density, emojiFillPaint);
                if (emojiBounceBoost > 0.12f) {
                    canvas.drawLine(eyeDx - 2f * density, eyeY, eyeDx + 2f * density, eyeY, emojiStrokePaint);
                } else {
                    canvas.drawCircle(eyeDx, eyeY, 1.55f * density, emojiFillPaint);
                }

                tempRect.set(-headR * 0.34f, headR * 0.05f, headR * 0.34f, headR * 0.46f);
                canvas.drawArc(tempRect, 18f, 144f, false, emojiStrokePaint);

            } else if (emojiType == EMOJI_VINYL) {
                canvas.save();
                canvas.rotate(emojiSpinAngle);
                float discR = radius * 0.84f;
                emojiFillPaint.setStyle(Paint.Style.FILL);
                emojiFillPaint.setColor(curColorStart);
                canvas.drawCircle(0f, 0f, discR, emojiFillPaint);

                emojiStrokePaint.setColor(ColorUtils.setAlphaComponent(curColorEnd, 140));
                emojiStrokePaint.setStrokeWidth(1.1f * density);
                canvas.drawCircle(0f, 0f, discR * 0.68f, emojiStrokePaint);

                emojiFillPaint.setColor(curColorMid);
                canvas.drawCircle(0f, 0f, discR * 0.36f, emojiFillPaint);

                emojiFillPaint.setColor(isLightTheme ? 0xFFFFFFFF : 0xFF0E121B);
                canvas.drawCircle(0f, 0f, discR * 0.13f, emojiFillPaint);
                canvas.restore();

                float noteBob = (0.4f + 0.6f * audioActivityFactor) * 2.2f * density;
                float ny = -radius * 0.68f + (float) Math.sin(continuousPhase * 3.0f) * noteBob;
                float nx = radius * 0.62f;
                emojiFillPaint.setColor(curColorMid);
                canvas.drawCircle(nx, ny, 2.3f * density, emojiFillPaint);
                emojiStrokePaint.setColor(curColorMid);
                emojiStrokePaint.setStrokeWidth(1.5f * density);
                canvas.drawLine(nx + 1.8f * density, ny, nx + 1.8f * density, ny - 7.5f * density, emojiStrokePaint);
                canvas.drawLine(nx + 1.8f * density, ny - 7.5f * density, nx + 5.2f * density, ny - 5.5f * density, emojiStrokePaint);

            } else {
                emojiFillPaint.setStyle(Paint.Style.FILL);
                emojiFillPaint.setColor(ColorUtils.setAlphaComponent(curColorMid, 38));
                canvas.drawCircle(0f, 0f, radius * 0.92f, emojiFillPaint);

                emojiStrokePaint.setColor(curColorMid);
                emojiStrokePaint.setStrokeWidth(2.6f * density);
                float[] phases = {0f, 1.4f, 2.8f, 4.1f};
                float startX = -6.6f * density;
                float dynamicAmp = 1.6f + 3.6f * audioActivityFactor;
                for (int b = 0; b < 4; b++) {
                    float bx = startX + b * 4.4f * density;
                    float halfH = (2.4f + dynamicAmp * Math.abs((float) Math.sin(continuousPhase * 2.6f + phases[b]))) * density;
                    canvas.drawLine(bx, -halfH, bx, halfH, emojiStrokePaint);
                }
            }

            canvas.restore();
        }

        private void drawFloatingNotes(Canvas canvas, float dt) {
            for (int i = 0; i < MAX_FLOATING_NOTES; i++) {
                if (noteLife[i] <= 0f) continue;
                noteLife[i] -= dt * 1.15f;
                if (noteLife[i] <= 0f) {
                    noteLife[i] = 0f;
                    continue;
                }
                noteX[i] += noteVx[i] * dt;
                noteY[i] += noteVy[i] * dt;

                int alpha = Math.round(255 * Math.min(1f, noteLife[i] * 1.4f));
                noteFloatPaint.setColor(ColorUtils.setAlphaComponent(curColorMid, alpha));
                float r = 2.6f * density;
                canvas.drawCircle(noteX[i], noteY[i], r, noteFloatPaint);
                canvas.drawRect(noteX[i] + r * 0.5f, noteY[i] - 9f * density, noteX[i] + r * 1.1f, noteY[i], noteFloatPaint);
                if (noteDouble[i]) {
                    canvas.drawCircle(noteX[i] + 5.5f * density, noteY[i] - 1.2f * density, r, noteFloatPaint);
                    canvas.drawRect(noteX[i] + 5.5f * density + r * 0.5f, noteY[i] - 10.2f * density,
                            noteX[i] + 5.5f * density + r * 1.1f, noteY[i] - 1.2f * density, noteFloatPaint);
                    canvas.drawRect(noteX[i] + r * 0.5f, noteY[i] - 10.2f * density,
                            noteX[i] + 5.5f * density + r * 1.1f, noteY[i] - 8.4f * density, noteFloatPaint);
                }
            }
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            long now = SystemClock.uptimeMillis();
            float dt = (lastFrameMs == 0L) ? 0.016f : Math.min(0.05f, Math.max(0.005f, (now - lastFrameMs) / 1000f));
            lastFrameMs = now;
            long elapsed = now - animStartMs;

            audioActivityFactor += ((isAudioPlaying ? 1.0f : 0.18f) - audioActivityFactor) * Math.min(1f, dt * 4.5f);
            bufferingSmooth += ((isAudioBuffering ? 1.0f : 0.0f) - bufferingSmooth) * Math.min(1f, dt * 7.5f);
            if (bufferingSmooth > 0.01f) bufferingSpinAngle = (bufferingSpinAngle + dt * 320f) % 360f;

            continuousPhase += dt * (0.85f + 1.15f * audioActivityFactor);
            emojiSpinAngle = (emojiSpinAngle + dt * (12f + 68f * audioActivityFactor)) % 360f;
            if (emojiBounceBoost > 0f) emojiBounceBoost = Math.max(0f, emojiBounceBoost - dt * 1.15f);

            if (colorLerp < 1f) {
                colorLerp = Math.min(1f, colorLerp + dt * 2.2f);
                curColorStart = ColorUtils.blendARGB(startColorStart, targetColorStart, colorLerp);
                curColorMid = ColorUtils.blendARGB(startColorMid, targetColorMid, colorLerp);
                curColorEnd = ColorUtils.blendARGB(startColorEnd, targetColorEnd, colorLerp);
            }

            drawInteractiveEmoji(canvas, 16f * density, h * 0.5f, 14.5f * density);

            float textViewportLeft = 36f * density;
            float textViewportRight = w - 2f * density;
            float viewportWidth = Math.max(20f, textViewportRight - textViewportLeft);

            if (charCount > 0) {
                float[] dynamicPush = new float[MAX_CHARS];
                int midIdx = charCount / 2;

                for (int i = 0; i < charCount; i++) {
                    float delayMs = (transitionStyle == 3) ? Math.abs(i - midIdx) * 26f : i * (transitionStyle == 2 ? 32f : 22f);
                    float localT = Math.max(0f, Math.min(1f, (elapsed - delayMs) / 350f));
                    if (localT < 1f) {
                        float tInv = localT - 1f;
                        charScale[i] = Math.max(0.01f, 1f + 2.2f * tInv * tInv * tInv + 1.2f * tInv * tInv);
                        charAlpha[i] = Math.min(1f, localT * 1.6f);
                        charOffsetY[i] = (transitionStyle == 1)
                                ? (float) Math.sin((1f - localT) * Math.PI) * -8.5f * density
                                : (transitionStyle == 0 ? (1f - localT) * 6.5f * density : 0f);

                        float expansionPush = Math.max(0f, charScale[i] - 0.85f) * charWidths[i] * 0.55f;
                        if (transitionStyle == 3 && i < midIdx) {
                            for (int j = 0; j < i; j++) dynamicPush[j] -= expansionPush * 0.45f;
                        } else {
                            float factor = (transitionStyle == 3) ? 0.45f : 0.38f;
                            for (int j = i + 1; j < charCount; j++) dynamicPush[j] += expansionPush * factor;
                        }
                    } else {
                        charScale[i] = 1f;
                        charAlpha[i] = 1f;
                    }

                    charPushX[i] *= (float) Math.pow(0.04, dt);
                    if (Math.abs(charPushX[i]) < 0.05f) charPushX[i] = 0f;

                    charOffsetY[i] += charVelY[i] * dt;
                    charVelY[i] += 920f * density * dt;
                    if (charOffsetY[i] >= 0f && localT >= 1f) {
                        charOffsetY[i] = 0f;
                        charVelY[i] = 0f;
                    }
                }

                boolean needsMarquee = totalTextWidth > viewportWidth;
                float loopSpan = totalTextWidth + 44f * density;
                if (needsMarquee) {
                    if (now - marqueeHoldStartMs > 1800L) {
                        marqueeOffset = (marqueeOffset + 34f * density * dt) % loopSpan;
                    }
                } else {
                    marqueeOffset = 0f;
                }

                float shimmerShift = (float) Math.sin(continuousPhase * 0.85f) * (viewportWidth * 0.25f);
                if (cachedShaderW != w || cachedC1 != curColorStart || cachedC2 != curColorMid || cachedC3 != curColorEnd || Math.abs(shimmerShift) > 0.1f) {
                    cachedShaderW = w;
                    cachedC1 = curColorStart;
                    cachedC2 = curColorMid;
                    cachedC3 = curColorEnd;
                    textPaint.setShader(new LinearGradient(
                            textViewportLeft + shimmerShift, 0f, textViewportRight + shimmerShift, 0f,
                            new int[]{curColorStart, curColorMid, curColorEnd},
                            new float[]{0f, 0.55f, 1f}, Shader.TileMode.MIRROR));
                }

                Paint.FontMetrics fm = textPaint.getFontMetrics();
                float baselineY = (h * 0.5f) - ((fm.ascent + fm.descent) * 0.5f);
                int layerCount = canvas.saveLayer(textViewportLeft - 2f * density, 0f, textViewportRight + 2f * density, h, null);

                int copies = needsMarquee ? 2 : 1;
                for (int copy = 0; copy < copies; copy++) {
                    float copyShift = copy * loopSpan;
                    for (int i = 0; i < charCount; i++) {
                        float drawX = textViewportLeft + charBaseX[i] + dynamicPush[i] + charPushX[i] - marqueeOffset + copyShift;
                        float cw = charWidths[i];
                        if (drawX + cw < textViewportLeft - 8f * density || drawX > textViewportRight + 8f * density) continue;

                        int al = Math.round(255 * charAlpha[i]);
                        if (al <= 2) continue;

                        textPaint.setAlpha(al);
                        float sc = charScale[i];
                        float cy = baselineY + charOffsetY[i];

                        canvas.save();
                        canvas.scale(sc, sc, drawX + cw * 0.5f, cy - (fm.descent - fm.ascent) * 0.25f);
                        canvas.drawText(chars, i, 1, drawX, cy, textPaint);
                        canvas.restore();
                    }
                }

                if (needsMarquee) {
                    float fadeW = 14f * density;
                    fadeEdgePaint.setShader(new LinearGradient(textViewportLeft, 0f, textViewportLeft + fadeW, 0f, 0x00000000, 0xFF000000, Shader.TileMode.CLAMP));
                    canvas.drawRect(textViewportLeft - 2f * density, 0f, textViewportLeft + fadeW, h, fadeEdgePaint);

                    fadeEdgePaint.setShader(new LinearGradient(textViewportRight - fadeW, 0f, textViewportRight, 0f, 0xFF000000, 0x00000000, Shader.TileMode.CLAMP));
                    canvas.drawRect(textViewportRight - fadeW, 0f, textViewportRight + 2f * density, h, fadeEdgePaint);
                }

                canvas.restoreToCount(layerCount);
            }

            drawFloatingNotes(canvas, dt);
            if (isRenderActive && !isDestroyed) postInvalidateOnAnimation();
        }
    }
}
