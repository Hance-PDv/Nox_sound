package nox.sound.pdv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import java.util.ArrayList;
import java.util.List;

public final class SkeletonLoadingHelper {

    private static final String TAG_HOST = "lumina_skeleton_host";

    private SkeletonLoadingHelper() {}

    /**
     * 1. تمويه القوائم (مثل قائمة الأغاني / البلاي ليست / المفضلة)
     */
    public static void showTrackList(ViewGroup container, int rowCount, boolean showHeaderPill) {
        if (container == null) return;
        String presetKey = "track_list_" + rowCount + "_" + showHeaderPill;
        ShimmerHostLayout host = getOrCreateHost(container, presetKey);

        if (host.getChildCount() == 0) {
            Context ctx = container.getContext();
            float d = ctx.getResources().getDisplayMetrics().density;

            LinearLayout root = new LinearLayout(ctx);
            root.setOrientation(LinearLayout.VERTICAL);

            if (showHeaderPill) {
                SkeletonShapeView headerPill = new SkeletonShapeView(ctx, host, 7f, false);
                LinearLayout.LayoutParams hpLp = new LinearLayout.LayoutParams(
                        (int) (96 * d), (int) (13 * d));
                hpLp.setMargins((int) (16 * d), (int) (6 * d), 0, (int) (18 * d));
                root.addView(headerPill, hpLp);
                host.registerShape(headerPill);
            }

            int count = Math.max(1, rowCount);
            for (int i = 0; i < count; i++) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rowLp.setMargins((int) (16 * d), 0, (int) (16 * d), (int) (18 * d));

                SkeletonShapeView circleCover = new SkeletonShapeView(ctx, host, 23f, true);
                row.addView(circleCover, new LinearLayout.LayoutParams((int) (46 * d), (int) (46 * d)));
                host.registerShape(circleCover);

                LinearLayout textCol = new LinearLayout(ctx);
                textCol.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                colLp.setMarginStart((int) (14 * d));
                colLp.setMarginEnd((int) (16 * d));

                int titleWidth = (int) ((i % 2 == 0 ? 185 : 155) * d);
                SkeletonShapeView titleBar = new SkeletonShapeView(ctx, host, 6f, false);
                textCol.addView(titleBar, new LinearLayout.LayoutParams(titleWidth, (int) (12 * d)));
                host.registerShape(titleBar);

                SkeletonShapeView subBar = new SkeletonShapeView(ctx, host, 4.5f, false);
                LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                        (int) (102 * d), (int) (9 * d));
                subLp.topMargin = (int) (7 * d);
                textCol.addView(subBar, subLp);
                host.registerShape(subBar);

                row.addView(textCol, colLp);

                SkeletonShapeView trailingDot = new SkeletonShapeView(ctx, host, 3f, false);
                row.addView(trailingDot, new LinearLayout.LayoutParams((int) (6 * d), (int) (16 * d)));
                host.registerShape(trailingDot);

                root.addView(row, rowLp);
            }

            host.addView(root, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        container.setVisibility(View.VISIBLE);
        host.startShimmer();
    }

    /**
     * 2. تمويه شاشة الهوم (صفوف Quick Picks + رفوف البطاقات المربعة)
     */
    public static void showHome(ViewGroup container) {
        if (container == null) return;
        ShimmerHostLayout host = getOrCreateHost(container, "home_shelves");

        if (host.getChildCount() == 0) {
            Context ctx = container.getContext();
            float d = ctx.getResources().getDisplayMetrics().density;

            LinearLayout root = new LinearLayout(ctx);
            root.setOrientation(LinearLayout.VERTICAL);

            SkeletonShapeView header1 = new SkeletonShapeView(ctx, host, 7f, false);
            LinearLayout.LayoutParams h1Lp = new LinearLayout.LayoutParams(
                    (int) (118 * d), (int) (14 * d));
            h1Lp.setMargins((int) (16 * d), (int) (4 * d), 0, (int) (16 * d));
            root.addView(header1, h1Lp);
            host.registerShape(header1);

            for (int r = 0; r < 4; r++) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rowLp.setMargins((int) (16 * d), 0, (int) (16 * d), (int) (16 * d));

                SkeletonShapeView cover = new SkeletonShapeView(ctx, host, 10f, false);
                row.addView(cover, new LinearLayout.LayoutParams((int) (50 * d), (int) (50 * d)));
                host.registerShape(cover);

                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                colLp.setMarginStart((int) (12 * d));
                colLp.setMarginEnd((int) (12 * d));

                SkeletonShapeView tBar = new SkeletonShapeView(ctx, host, 6f, false);
                col.addView(tBar, new LinearLayout.LayoutParams(
                        (int) ((r % 2 == 0 ? 180 : 150) * d), (int) (12 * d)));
                host.registerShape(tBar);

                SkeletonShapeView sBar = new SkeletonShapeView(ctx, host, 4.5f, false);
                LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                        (int) (105 * d), (int) (9 * d));
                sLp.topMargin = (int) (6 * d);
                col.addView(sBar, sLp);
                host.registerShape(sBar);

                row.addView(col, colLp);

                SkeletonShapeView playDot = new SkeletonShapeView(ctx, host, 3f, false);
                row.addView(playDot, new LinearLayout.LayoutParams((int) (6 * d), (int) (16 * d)));
                host.registerShape(playDot);

                root.addView(row, rowLp);
            }

            SkeletonShapeView header2 = new SkeletonShapeView(ctx, host, 7f, false);
            LinearLayout.LayoutParams h2Lp = new LinearLayout.LayoutParams(
                    (int) (136 * d), (int) (14 * d));
            h2Lp.setMargins((int) (16 * d), (int) (10 * d), 0, (int) (14 * d));
            root.addView(header2, h2Lp);
            host.registerShape(header2);

            LinearLayout shelfRow = new LinearLayout(ctx);
            shelfRow.setOrientation(LinearLayout.HORIZONTAL);
            shelfRow.setPadding((int) (16 * d), 0, 0, 0);
            int cardPx = (int) (152 * d);

            for (int c = 0; c < 3; c++) {
                LinearLayout cardCol = new LinearLayout(ctx);
                cardCol.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        cardPx, ViewGroup.LayoutParams.WRAP_CONTENT);
                cLp.setMarginEnd((int) (14 * d));

                SkeletonShapeView sqCard = new SkeletonShapeView(ctx, host, 14f, false);
                cardCol.addView(sqCard, new LinearLayout.LayoutParams(cardPx, cardPx));
                host.registerShape(sqCard);

                SkeletonShapeView cTitle = new SkeletonShapeView(ctx, host, 5f, false);
                LinearLayout.LayoutParams ctLp = new LinearLayout.LayoutParams(
                        (int) (116 * d), (int) (11 * d));
                ctLp.topMargin = (int) (8 * d);
                cardCol.addView(cTitle, ctLp);
                host.registerShape(cTitle);

                SkeletonShapeView cSub = new SkeletonShapeView(ctx, host, 4.5f, false);
                LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(
                        (int) (78 * d), (int) (9 * d));
                csLp.topMargin = (int) (5 * d);
                cardCol.addView(cSub, csLp);
                host.registerShape(cSub);

                shelfRow.addView(cardCol, cLp);
            }

            root.addView(shelfRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            host.addView(root, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        container.setVisibility(View.VISIBLE);
        host.startShimmer();
    }

    /**
     * 3. تمويه الاستكشاف والبحث (كبسولات علوية اختيارية + شبكة بطاقات متدرجة)
     */
    public static void showDiscovery(ViewGroup container, boolean showTopChips) {
        if (container == null) return;
        String presetKey = "discovery_" + showTopChips;
        ShimmerHostLayout host = getOrCreateHost(container, presetKey);

        if (host.getChildCount() == 0) {
            Context ctx = container.getContext();
            float d = ctx.getResources().getDisplayMetrics().density;

            LinearLayout root = new LinearLayout(ctx);
            root.setOrientation(LinearLayout.VERTICAL);

            if (showTopChips) {
                LinearLayout chipsRow = new LinearLayout(ctx);
                chipsRow.setOrientation(LinearLayout.HORIZONTAL);
                chipsRow.setPadding((int) (6 * d), (int) (4 * d), (int) (6 * d), (int) (12 * d));
                for (int i = 0; i < 4; i++) {
                    SkeletonShapeView chip = new SkeletonShapeView(ctx, host, 18f, false);
                    LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(
                            (int) (84 * d), (int) (34 * d));
                    chLp.setMarginEnd((int) (8 * d));
                    chipsRow.addView(chip, chLp);
                    host.registerShape(chip);
                }
                root.addView(chipsRow, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            LinearLayout twoCols = new LinearLayout(ctx);
            twoCols.setOrientation(LinearLayout.HORIZONTAL);
            twoCols.setWeightSum(2f);

            for (int col = 0; col < 2; col++) {
                LinearLayout columnLayout = new LinearLayout(ctx);
                columnLayout.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                int mg = (int) (6 * d);
                colLp.setMargins(mg, mg, mg, mg);

                for (int row = 0; row < 3; row++) {
                    int cardH = (int) (((col + row) % 2 == 0 ? 182 : 158) * d);
                    SkeletonShapeView cardBlock = new SkeletonShapeView(ctx, host, 18f, false);
                    LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, cardH);
                    cardLp.bottomMargin = (int) (8 * d);
                    columnLayout.addView(cardBlock, cardLp);
                    host.registerShape(cardBlock);

                    SkeletonShapeView titleBar = new SkeletonShapeView(ctx, host, 5f, false);
                    LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                            (int) (118 * d), (int) (11 * d));
                    tLp.bottomMargin = (int) (5 * d);
                    columnLayout.addView(titleBar, tLp);
                    host.registerShape(titleBar);

                    SkeletonShapeView subBar = new SkeletonShapeView(ctx, host, 4.5f, false);
                    LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                            (int) (76 * d), (int) (9 * d));
                    sLp.bottomMargin = (int) (14 * d);
                    columnLayout.addView(subBar, sLp);
                    host.registerShape(subBar);
                }

                twoCols.addView(columnLayout, colLp);
            }

            root.addView(twoCols, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            host.addView(root, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        container.setVisibility(View.VISIBLE);
        host.startShimmer();
    }

    /**
     * 4. تمويه شبكة مربعات متراصة (3 أعمدة مع كبسولات علوية)
     */
    public static void showTileGrid(ViewGroup container, int rows, boolean showTopChips) {
        if (container == null) return;
        String presetKey = "tile_grid_" + rows + "_" + showTopChips;
        ShimmerHostLayout host = getOrCreateHost(container, presetKey);

        if (host.getChildCount() == 0) {
            Context ctx = container.getContext();
            float d = ctx.getResources().getDisplayMetrics().density;

            LinearLayout root = new LinearLayout(ctx);
            root.setOrientation(LinearLayout.VERTICAL);

            if (showTopChips) {
                LinearLayout chipsRow = new LinearLayout(ctx);
                chipsRow.setOrientation(LinearLayout.HORIZONTAL);
                chipsRow.setPadding((int) (10 * d), (int) (6 * d), (int) (10 * d), (int) (10 * d));
                for (int i = 0; i < 4; i++) {
                    SkeletonShapeView chip = new SkeletonShapeView(ctx, host, 18f, false);
                    LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(
                            (int) (82 * d), (int) (34 * d));
                    chLp.setMarginEnd((int) (8 * d));
                    chipsRow.addView(chip, chLp);
                    host.registerShape(chip);
                }
                root.addView(chipsRow, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            int rowCount = Math.max(1, rows);
            int gap = Math.max(1, (int) (2 * d));
            for (int r = 0; r < rowCount; r++) {
                LinearLayout gridRow = new LinearLayout(ctx);
                gridRow.setOrientation(LinearLayout.HORIZONTAL);
                gridRow.setWeightSum(3f);

                for (int c = 0; c < 3; c++) {
                    SquareSkeletonTile tile = new SquareSkeletonTile(ctx, host, 2f);
                    LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    tLp.setMargins(c == 0 ? 0 : gap, 0, c == 2 ? 0 : gap, gap * 2);
                    gridRow.addView(tile, tLp);
                    host.registerShape(tile);
                }

                root.addView(gridRow, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            host.addView(root, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        container.setVisibility(View.VISIBLE);
        host.startShimmer();
    }

    /**
     * إيقاف الأنيميشن وإخفاء حاوية التمويه فور اكتمال التحميل أو انقطاع الشبكة
     */
    public static void hide(ViewGroup container) {
        if (container == null) return;
        View existing = container.findViewWithTag(TAG_HOST);
        if (existing instanceof ShimmerHostLayout) {
            ((ShimmerHostLayout) existing).stopShimmer();
        }
        container.setVisibility(View.GONE);
    }

    private static ShimmerHostLayout getOrCreateHost(ViewGroup container, String presetKey) {
        View existing = container.findViewWithTag(TAG_HOST);
        if (existing instanceof ShimmerHostLayout) {
            ShimmerHostLayout host = (ShimmerHostLayout) existing;
            if (presetKey.equals(host.presetKey)) {
                return host;
            }
        }
        container.removeAllViews();
        ShimmerHostLayout host = new ShimmerHostLayout(container.getContext(), presetKey);
        host.setTag(TAG_HOST);
        container.addView(host, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return host;
    }

    private static final class ShimmerHostLayout extends FrameLayout {
        final String presetKey;
        final int baseColor;
        final int highlightColor;
        final float sweepWidthPx;
        private final List<View> shapes = new ArrayList<>();
        private ValueAnimator animator;
        private float phase = 0f;

        ShimmerHostLayout(Context context, String presetKey) {
            super(context);
            this.presetKey = presetKey;
            float d = context.getResources().getDisplayMetrics().density;
            this.sweepWidthPx = 220f * d;

            int bgColor = 0xFF0F1115;
            try {
                bgColor = ContextCompat.getColor(context, R.color.lumina_bg);
            } catch (Exception ignored) {}

            boolean isDark = ColorUtils.calculateLuminance(bgColor) < 0.35;
            this.baseColor = isDark ? 0xFF1D2129 : 0xFFE5E9F0;
            this.highlightColor = isDark ? 0xFF2B313D : 0xFFF4F6FA;
        }

        void registerShape(View v) {
            shapes.add(v);
        }

        float getSweepStartX() {
            float totalW = Math.max(getWidth(), sweepWidthPx * 1.5f);
            return -sweepWidthPx + ((totalW + sweepWidthPx * 2f) * phase);
        }

        void startShimmer() {
            if (animator != null && animator.isRunning()) return;
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(1300L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                for (int i = 0; i < shapes.size(); i++) {
                    shapes.get(i).invalidate();
                }
            });
            animator.start();
        }

        void stopShimmer() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            stopShimmer();
            super.onDetachedFromWindow();
        }
    }

    private static class SkeletonShapeView extends View {
        protected final ShimmerHostLayout host;
        protected final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        protected final RectF rect = new RectF();
        protected final float cornerRadiusPx;
        protected final boolean isCircle;

        SkeletonShapeView(Context context, ShimmerHostLayout host, float radiusDp, boolean isCircle) {
            super(context);
            this.host = host;
            float d = context.getResources().getDisplayMetrics().density;
            this.cornerRadiusPx = radiusDp * d;
            this.isCircle = isCircle;
        }

        protected void prepareShader(int w, int h) {
            float offsetX = 0f;
            View curr = this;
            while (curr != null && curr != host) {
                offsetX += curr.getLeft();
                if (curr.getParent() instanceof View) {
                    curr = (View) curr.getParent();
                } else {
                    break;
                }
            }
            float startX = host.getSweepStartX() - offsetX;
            paint.setShader(new LinearGradient(
                    startX, 0f,
                    startX + host.sweepWidthPx, h * 0.25f,
                    new int[]{host.baseColor, host.highlightColor, host.baseColor},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP
            ));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            prepareShader(w, h);
            if (isCircle) {
                float r = Math.min(w, h) * 0.5f;
                canvas.drawCircle(w * 0.5f, h * 0.5f, r, paint);
            } else {
                rect.set(0f, 0f, w, h);
                canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, paint);
            }
        }
    }

    private static final class SquareSkeletonTile extends SkeletonShapeView {
        SquareSkeletonTile(Context context, ShimmerHostLayout host, float radiusDp) {
            super(context, host, radiusDp, false);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec);
            setMeasuredDimension(width, width);
        }
    }
}
