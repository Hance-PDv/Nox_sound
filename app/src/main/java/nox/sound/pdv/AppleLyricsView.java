package nox.sound.pdv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import java.util.ArrayList;
import java.util.List;

public class AppleLyricsView extends View {

    private static final long SCROLL_DURATION_MS = 700L;
    private static final long FOCUS_DURATION_MS = 320L;
    private static final long FADE_IN_DURATION_MS = 280L;
    private static final long PULSE_DURATION_MS = 1800L;
    private static final float INACTIVE_SCALE = 22f / 27f;

    public static class LyricItem {
        public long timeMs;
        public String text;
        public float preCalculatedY;
        public float layoutHeight;
        public boolean isInstrumental;
        public StaticLayout layout;

        public LyricItem(long timeMs, String text) {
            this.timeMs = timeMs;
            this.text = text;
            this.isInstrumental = isInstrumentalText(text);
        }

        private boolean isInstrumentalText(String t) {
            if (t == null) return true;
            String trimmed = t.trim();
            return trimmed.isEmpty() || trimmed.equals("♪") || trimmed.equals("...")
                    || trimmed.equals("🎵") || trimmed.toLowerCase().contains("instrumental")
                    || trimmed.toLowerCase().contains("music");
        }
    }

    private final List<LyricItem> lyrics = new ArrayList<>();
    private final PathInterpolator scrollInterpolator = new PathInterpolator(0.25f, 1.0f, 0.5f, 1.0f);
    private final FastOutSlowInInterpolator smoothInterpolator = new FastOutSlowInInterpolator();

    private int currentLineIndex = -1;
    private int previousLineIndex = -1;

    private TextPaint textPaint;
    private Paint dotPaint;
    private int currentTextColor = Color.WHITE;

    private float density;
    private float lineSpacing;
    private float activeTextSize;
    private float currentScrollY = 0f;

    private ValueAnimator scrollAnimator;
    private ValueAnimator focusAnimator;
    private float lineFocusProgress = 1f;

    private ValueAnimator pulseAnimator;
    private float pulsePhase = 0f;

    public AppleLyricsView(Context context) {
        super(context);
        init();
    }

    public AppleLyricsView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        density = getResources().getDisplayMetrics().density;
        float scaledDensity = getResources().getDisplayMetrics().scaledDensity;

        activeTextSize = 27f * scaledDensity;
        lineSpacing = 34f * density;

        textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setTextSize(activeTextSize);
        textPaint.setColor(currentTextColor);

        dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotPaint.setColor(currentTextColor);
        dotPaint.setStyle(Paint.Style.FILL);

        setVerticalFadingEdgeEnabled(true);
        setFadingEdgeLength(Math.round(56f * density));

        updateThemeColors();

        Typeface customTypeface = null;
        try {
            customTypeface = Typeface.createFromAsset(getContext().getAssets(), "fonts/bold.ttf");
        } catch (Exception e1) {
            try {
                int resId = getResources().getIdentifier("bold", "font", getContext().getPackageName());
                if (resId != 0) {
                    customTypeface = ResourcesCompat.getFont(getContext(), resId);
                }
            } catch (Exception ignored) {}
        }

        if (customTypeface != null) {
            textPaint.setTypeface(customTypeface);
        } else {
            textPaint.setFakeBoldText(true);
        }
    }

    @Override
    protected float getTopFadingEdgeStrength() {
        return lyrics.isEmpty() ? 0f : 1f;
    }

    @Override
    protected float getBottomFadingEdgeStrength() {
        return lyrics.isEmpty() ? 0f : 1f;
    }

    private void updateThemeColors() {
        int resolvedColor = 0;
        try {
            int resId = getResources().getIdentifier("lumina_text_primary", "color", getContext().getPackageName());
            if (resId != 0) {
                resolvedColor = ContextCompat.getColor(getContext(), resId);
            }
        } catch (Exception ignored) {}

        if (resolvedColor == 0) {
            int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            boolean isNight = (nightModeFlags == Configuration.UI_MODE_NIGHT_YES);
            resolvedColor = isNight ? Color.WHITE : Color.BLACK;
        }

        if (resolvedColor != currentTextColor) {
            currentTextColor = resolvedColor;
            if (textPaint != null) textPaint.setColor(currentTextColor);
            if (dotPaint != null) dotPaint.setColor(currentTextColor);
        }
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateThemeColors();
        invalidate();
    }

    private void updatePulseState() {
        boolean shouldPulse = isAttachedToWindow()
                && currentLineIndex >= 0
                && currentLineIndex < lyrics.size()
                && lyrics.get(currentLineIndex).isInstrumental;

        if (shouldPulse) {
            if (pulseAnimator == null) {
                pulseAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
                pulseAnimator.setDuration(PULSE_DURATION_MS);
                pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
                pulseAnimator.setInterpolator(new LinearInterpolator());
                pulseAnimator.addUpdateListener(animation -> {
                    pulsePhase = (float) animation.getAnimatedValue();
                    invalidate();
                });
            }
            if (!pulseAnimator.isStarted()) {
                pulseAnimator.start();
            } else if (pulseAnimator.isPaused()) {
                pulseAnimator.resume();
            }
        } else if (pulseAnimator != null && pulseAnimator.isRunning()) {
            pulseAnimator.pause();
        }
    }

    public void setLyricsFromLrc(String lrcContent) {
        cancelMotionAnimators();
        animate().cancel();

        this.lyrics.clear();
        this.currentLineIndex = -1;
        this.previousLineIndex = -1;
        this.currentScrollY = 0f;
        this.lineFocusProgress = 1f;

        if (lrcContent != null && !lrcContent.trim().isEmpty()) {
            List<LyricItem> rawList = new ArrayList<>();
            String[] lines = lrcContent.split("\n");
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.startsWith("[") && trimmed.contains("]")) {
                    int closeTag = trimmed.indexOf("]");
                    String timeStr = trimmed.substring(1, closeTag);
                    String text = trimmed.substring(closeTag + 1).trim();
                    long timeMs = parseTime(timeStr);
                    if (timeMs >= 0) {
                        rawList.add(new LyricItem(timeMs, text));
                    }
                }
            }

            if (!rawList.isEmpty()) {
                // إضافة فاصل موسيقي في بداية الأغنية إذا كان البدء بعد 1.5 ثانية
                if (rawList.get(0).timeMs > 1500) {
                    lyrics.add(new LyricItem(0, "♪"));
                }

                for (int i = 0; i < rawList.size(); i++) {
                    LyricItem current = rawList.get(i);
                    lyrics.add(current);

                    // إضافة فاصل موسيقي إذا كانت الفجوة 7 ثوانٍ أو أكثر
                    if (i < rawList.size() - 1) {
                        LyricItem next = rawList.get(i + 1);
                        if (next.timeMs - current.timeMs >= 7000) {
                            lyrics.add(new LyricItem(current.timeMs + 3000, "♪"));
                        }
                    }
                }
            }

            precalculateLayouts();
        }

        updatePulseState();
        setAlpha(0f);
        animate()
                .alpha(1f)
                .setDuration(FADE_IN_DURATION_MS)
                .setInterpolator(smoothInterpolator)
                .start();
        invalidate();
    }

    private void precalculateLayouts() {
        int width = getWidth() - getPaddingLeft() - getPaddingRight();
        if (width <= 0) width = 1080;

        float currentY = 0f;

        for (LyricItem item : lyrics) {
            item.preCalculatedY = currentY;
            if (item.isInstrumental) {
                item.layout = null;
                item.layoutHeight = 40f * density;
            } else {
                item.layout = StaticLayout.Builder
                        .obtain(item.text, 0, item.text.length(), textPaint, width)
                        .setAlignment(Layout.Alignment.ALIGN_CENTER)
                        .setLineSpacing(0f, 1.15f)
                        .setIncludePad(false)
                        .build();
                item.layoutHeight = item.layout.getHeight();
            }
            currentY += item.layoutHeight + lineSpacing;
        }
    }

    public void updateTime(long currentPosMs) {
        if (lyrics.isEmpty() || getHeight() == 0) return;

        int low = 0;
        int high = lyrics.size() - 1;
        int index = 0;

        while (low <= high) {
            int mid = (low + high) >>> 1;
            if (lyrics.get(mid).timeMs <= currentPosMs) {
                index = mid;
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }

        if (index != currentLineIndex) {
            previousLineIndex = currentLineIndex;
            currentLineIndex = index;
            updatePulseState();
            animateScrollToLine(currentLineIndex);
            animateFocusTransition();
        }
    }

    private void animateScrollToLine(int targetIndex) {
        if (targetIndex < 0 || targetIndex >= lyrics.size()) return;

        float targetY = lyrics.get(targetIndex).preCalculatedY;
        if (scrollAnimator != null) {
            scrollAnimator.cancel();
        }

        scrollAnimator = ValueAnimator.ofFloat(currentScrollY, targetY);
        scrollAnimator.setDuration(SCROLL_DURATION_MS);
        scrollAnimator.setInterpolator(scrollInterpolator);
        scrollAnimator.addUpdateListener(animation -> {
            currentScrollY = (float) animation.getAnimatedValue();
            invalidate();
        });
        scrollAnimator.start();
    }

    private void animateFocusTransition() {
        if (focusAnimator != null) {
            focusAnimator.cancel();
        }
        lineFocusProgress = 0f;
        focusAnimator = ValueAnimator.ofFloat(0f, 1f);
        focusAnimator.setDuration(FOCUS_DURATION_MS);
        focusAnimator.setInterpolator(smoothInterpolator);
        focusAnimator.addUpdateListener(animation -> {
            lineFocusProgress = (float) animation.getAnimatedValue();
            invalidate();
        });
        focusAnimator.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (!lyrics.isEmpty()) {
            precalculateLayouts();
        }
    }

    private static int alphaForDistance(int distance) {
        if (distance == 0) return 255;
        if (distance == 1) return 130;
        if (distance == 2) return 60;
        if (distance == 3) return 25;
        return 10;
    }

    private static float lerp(float start, float end, float fraction) {
        return start + (end - start) * fraction;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        updateThemeColors();

        if (lyrics.isEmpty()) {
            String emptyText = "No lyrics available";
            textPaint.setAlpha(120);
            float textWidth = textPaint.measureText(emptyText);
            float x = (getWidth() - textWidth) / 2f;
            float y = getHeight() / 2f;
            canvas.drawText(emptyText, x, y, textPaint);
            return;
        }

        int width = getWidth() - getPaddingLeft() - getPaddingRight();
        if (width <= 0) return;

        float halfHeight = getHeight() / 2f;
        float activeLineOffset = 0f;
        if (currentLineIndex >= 0 && currentLineIndex < lyrics.size()) {
            activeLineOffset = lyrics.get(currentLineIndex).layoutHeight / 2f;
        }

        float centerYOffset = halfHeight - activeLineOffset;
        float minVisibleY = currentScrollY - halfHeight - 400f;
        float maxVisibleY = currentScrollY + halfHeight + 400f;
        float pivotX = width / 2f;

        canvas.save();
        canvas.translate(getPaddingLeft(), centerYOffset - currentScrollY);

        for (int i = 0; i < lyrics.size(); i++) {
            LyricItem item = lyrics.get(i);
            float drawY = item.preCalculatedY;
            if (drawY < minVisibleY || drawY > maxVisibleY) continue;

            boolean isActive = (i == currentLineIndex);
            boolean isPrevious = (i == previousLineIndex);
            int distance = Math.abs(i - (currentLineIndex < 0 ? 0 : currentLineIndex));

            int targetAlpha = alphaForDistance(distance);
            float alpha;
            float scale;

            if (isActive) {
                alpha = lerp(130f, 255f, lineFocusProgress);
                scale = lerp(INACTIVE_SCALE, 1f, lineFocusProgress);
            } else if (isPrevious && lineFocusProgress < 1f) {
                alpha = lerp(255f, targetAlpha, lineFocusProgress);
                scale = lerp(1f, INACTIVE_SCALE, lineFocusProgress);
            } else {
                alpha = targetAlpha;
                scale = INACTIVE_SCALE;
            }

            canvas.save();
            canvas.translate(0f, drawY);

            if (item.isInstrumental) {
                drawPulsingDots(canvas, width, isActive, (int) alpha);
            } else if (item.layout != null) {
                textPaint.setAlpha(Math.max(10, Math.min(255, Math.round(alpha))));
                if (scale < 0.999f) {
                    canvas.scale(scale, scale, pivotX, item.layoutHeight / 2f);
                }
                item.layout.draw(canvas);
            }

            canvas.restore();
        }

        canvas.restore();
    }

    private void drawPulsingDots(Canvas canvas, int width, boolean isActive, int baseAlpha) {
        float centerX = width / 2f;
        float dotRadius = (isActive ? 7f : 5f) * density;
        float dotSpacing = 22f * density;

        for (int k = -1; k <= 1; k++) {
            float x = centerX + (k * dotSpacing);
            float y = 15f * density;

            int dotAlpha = baseAlpha;
            float scale = 1.0f;

            if (isActive) {
                float offset = (k + 1) * 0.8f;
                float wave = (float) Math.sin(pulsePhase - offset);
                scale = 1.0f + 0.35f * wave;
                dotAlpha = (int) (180 + 75 * wave);
            }

            dotPaint.setAlpha(Math.max(10, Math.min(255, dotAlpha)));
            canvas.drawCircle(x, y, dotRadius * scale, dotPaint);
        }
    }

    private long parseTime(String timeStr) {
        try {
            String[] parts = timeStr.split(":");
            long min = Long.parseLong(parts[0]);
            String[] secParts = parts[1].split("\\.");
            long sec = Long.parseLong(secParts[0]);
            long ms = 0;
            if (secParts.length > 1) {
                String msStr = secParts[1];
                if (msStr.length() == 1) ms = Long.parseLong(msStr) * 100;
                else if (msStr.length() == 2) ms = Long.parseLong(msStr) * 10;
                else if (msStr.length() >= 3) ms = Long.parseLong(msStr.substring(0, 3));
            }
            return min * 60000 + sec * 1000 + ms;
        } catch (Exception e) {
            return -1;
        }
    }

    private void cancelMotionAnimators() {
        if (scrollAnimator != null) {
            scrollAnimator.cancel();
            scrollAnimator = null;
        }
        if (focusAnimator != null) {
            focusAnimator.cancel();
            focusAnimator = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updatePulseState();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        animate().cancel();
        cancelMotionAnimators();
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
            pulseAnimator = null;
        }
    }
}
