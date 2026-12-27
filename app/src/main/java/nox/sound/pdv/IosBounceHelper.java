package nox.sound.pdv;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;

public class IosBounceHelper {

    private static final int TAG_KEY = 0x7f0b9999;

    public static void attach(final ViewGroup scrollView) {
        if (scrollView == null || scrollView.getChildCount() == 0) return;
        if (Boolean.TRUE.equals(scrollView.getTag(TAG_KEY))) return;
        scrollView.setTag(TAG_KEY, Boolean.TRUE);

        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        new BounceController(scrollView, scrollView.getChildAt(0));
    }

    private static final class BounceController implements View.OnTouchListener, View.OnAttachStateChangeListener {
        private static final float PULL_FACTOR = 0.42f;
        private static final long SPRING_DURATION = 420L;
        private static final TimeInterpolator SPRING_INTERPOLATOR = new AppleSpringInterpolator();

        private final ViewGroup scrollView;
        private final View content;
        private ValueAnimator springAnimator;
        private VelocityTracker velocityTracker;

        private float lastRawY = -1f;
        private float currentOffset = 0f;
        private float flingVelocityY = 0f;

        BounceController(final ViewGroup scrollView, final View content) {
            this.scrollView = scrollView;
            this.content = content;

            scrollView.setOnTouchListener(this);
            scrollView.addOnAttachStateChangeListener(this);
            scrollView.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
                if (Math.abs(flingVelocityY) > 400f && currentOffset == 0f) {
                    if (scrollY <= 0 && oldScrollY > 0 && flingVelocityY > 0f) {
                        float impulse = Math.min(flingVelocityY * 0.014f, 48f);
                        flingVelocityY = 0f;
                        triggerEdgeImpulse(impulse);
                    } else if (!scrollView.canScrollVertically(1) && scrollY > oldScrollY && flingVelocityY < 0f) {
                        float impulse = Math.max(flingVelocityY * 0.014f, -48f);
                        flingVelocityY = 0f;
                        triggerEdgeImpulse(impulse);
                    }
                }
            });
        }

        @Override
        public boolean onTouch(View v, MotionEvent event) {
            if (velocityTracker == null) {
                velocityTracker = VelocityTracker.obtain();
            }
            velocityTracker.addMovement(event);

            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    cancelSpring();
                    flingVelocityY = 0f;
                    lastRawY = event.getRawY();
                    break;

                case MotionEvent.ACTION_MOVE:
                    float rawY = event.getRawY();
                    if (lastRawY < 0f) {
                        lastRawY = rawY;
                        return false;
                    }
                    float dy = rawY - lastRawY;
                    lastRawY = rawY;

                    if (Math.abs(dy) > 160f) {
                        return currentOffset != 0f;
                    }

                    int viewHeight = Math.max(scrollView.getHeight(), 1);
                    float resistance = 1f / (1f + (Math.abs(currentOffset) / (viewHeight * PULL_FACTOR)));

                    if (currentOffset > 0f) {
                        if (dy > 0f) {
                            currentOffset += dy * resistance;
                        } else {
                            currentOffset += dy;
                            if (currentOffset <= 0f) {
                                currentOffset = 0f;
                                content.setTranslationY(0f);
                                return false;
                            }
                        }
                        content.setTranslationY(currentOffset);
                        return true;
                    }

                    if (currentOffset < 0f) {
                        if (dy < 0f) {
                            currentOffset += dy * resistance;
                        } else {
                            currentOffset += dy;
                            if (currentOffset >= 0f) {
                                currentOffset = 0f;
                                content.setTranslationY(0f);
                                return false;
                            }
                        }
                        content.setTranslationY(currentOffset);
                        return true;
                    }

                    if (dy > 0f && !scrollView.canScrollVertically(-1)) {
                        cancelSpring();
                        currentOffset = dy * resistance;
                        content.setTranslationY(currentOffset);
                        return true;
                    } else if (dy < 0f && !scrollView.canScrollVertically(1)) {
                        cancelSpring();
                        currentOffset = dy * resistance;
                        content.setTranslationY(currentOffset);
                        return true;
                    }
                    break;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    lastRawY = -1f;
                    if (velocityTracker != null) {
                        velocityTracker.computeCurrentVelocity(1000);
                        flingVelocityY = velocityTracker.getYVelocity();
                        recycleVelocityTracker();
                    }
                    if (currentOffset != 0f) {
                        flingVelocityY = 0f;
                        animateToZero();
                    }
                    break;
            }
            return false;
        }

        private void triggerEdgeImpulse(float impulse) {
            ValueAnimator animator = ValueAnimator.ofFloat(0f, impulse, 0f);
            animator.setDuration(320L);
            startSpring(animator);
        }

        private void animateToZero() {
            ValueAnimator animator = ValueAnimator.ofFloat(currentOffset, 0f);
            animator.setDuration(SPRING_DURATION);
            startSpring(animator);
        }

        private void startSpring(ValueAnimator animator) {
            cancelSpring();
            springAnimator = animator;
            springAnimator.setInterpolator(SPRING_INTERPOLATOR);
            springAnimator.addUpdateListener(animation -> {
                currentOffset = (Float) animation.getAnimatedValue();
                content.setTranslationY(currentOffset);
            });
            springAnimator.start();
        }

        private void cancelSpring() {
            if (springAnimator != null && springAnimator.isRunning()) {
                springAnimator.cancel();
            }
        }

        private void recycleVelocityTracker() {
            if (velocityTracker != null) {
                velocityTracker.recycle();
                velocityTracker = null;
            }
        }

        @Override
        public void onViewAttachedToWindow(View v) {}

        @Override
        public void onViewDetachedFromWindow(View v) {
            cancelSpring();
            recycleVelocityTracker();
            flingVelocityY = 0f;
            lastRawY = -1f;
            if (currentOffset != 0f) {
                currentOffset = 0f;
                content.setTranslationY(0f);
            }
        }
    }

    private static final class AppleSpringInterpolator implements TimeInterpolator {
        private static final double DECAY_RATE = 6.5;
        private static final double NORM = 1.0 - Math.exp(-DECAY_RATE) * 3.5;

        @Override
        public float getInterpolation(float t) {
            if (t <= 0f) return 0f;
            if (t >= 1f) return 1f;
            double decay = Math.exp(-DECAY_RATE * t);
            return (float) ((1.0 - decay * (1.0 + 2.5 * t)) / NORM);
        }
    }
}
