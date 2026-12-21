package com.terence.accessibilitykeeper;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

final class UiMotion {

    static void attachPressSpring(View v) {
        v.setOnTouchListener((view, ev) -> {
            if (!UiTheme.motionEnabled(view.getContext())) return false;
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                view.animate().cancel();
                view.animate().scaleX(0.98f).scaleY(0.98f).setDuration(85)
                        .setInterpolator(new DecelerateInterpolator(1.6f)).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                view.animate().cancel();
                view.animate().scaleX(1f).scaleY(1f).setDuration(220)
                        .setInterpolator(new OvershootInterpolator(0.8f)).start();
            }
            return false;
        });
    }

    static void animateFadeThrough(View v) {
        Context c = v.getContext();
        long dur = UiTheme.animDuration(c, 240);
        if (dur == 0) {
            v.setAlpha(1f);
            v.setTranslationY(0f);
            return;
        }
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationY(UiTheme.dp(c, 10));
        v.animate().alpha(1f).translationY(0f).setDuration(dur)
                .setInterpolator(new DecelerateInterpolator(2.0f)).start();
    }

    static void staggerChildren(ViewGroup parent) {
        Context c = parent.getContext();
        if (!UiTheme.motionEnabled(c)) return;
        int count = Math.min(parent.getChildCount(), 8);
        float shift = UiTheme.dp(c, 12);
        for (int i = 0; i < count; i++) {
            View child = parent.getChildAt(i);
            child.animate().cancel();
            child.setAlpha(0f);
            child.setTranslationY(shift);
            child.animate().alpha(1f).translationY(0f)
                    .setStartDelay(i * 26L)
                    .setDuration(220)
                    .setInterpolator(new DecelerateInterpolator(2.1f))
                    .start();
        }
    }

    static void animateSlideIn(View incoming, View underlying) {
        Context c = incoming.getContext();
        long dur = UiTheme.animDuration(c, 260);
        if (dur == 0) {
            incoming.setAlpha(1f);
            incoming.setTranslationX(0f);
            if (underlying != null) {
                underlying.setTranslationX(0f);
                underlying.setAlpha(1f);
            }
            return;
        }
        int width = incoming.getWidth();
        if (width <= 0) width = c.getResources().getDisplayMetrics().widthPixels;
        incoming.animate().cancel();
        incoming.setTranslationX(width * 0.24f);
        incoming.setAlpha(0f);
        incoming.animate().translationX(0f).alpha(1f).setDuration(dur)
                .setInterpolator(new DecelerateInterpolator(2.3f)).start();
        if (underlying != null) {
            underlying.animate().cancel();
            underlying.animate().translationX(-width * 0.08f).alpha(0.84f).setDuration(dur)
                    .setInterpolator(new DecelerateInterpolator(2.1f)).start();
        }
    }

    static void animateSlideOut(View outgoing, View underlying, Runnable onEnd) {
        Context c = outgoing.getContext();
        long dur = UiTheme.animDuration(c, 210);
        if (dur == 0) {
            if (underlying != null) {
                underlying.setTranslationX(0f);
                underlying.setAlpha(1f);
            }
            if (onEnd != null) onEnd.run();
            return;
        }
        int width = outgoing.getWidth();
        if (width <= 0) width = c.getResources().getDisplayMetrics().widthPixels;
        if (underlying != null) {
            underlying.animate().cancel();
            underlying.animate().translationX(0f).alpha(1f).setDuration(dur)
                    .setInterpolator(new DecelerateInterpolator(2.0f)).start();
        }
        outgoing.animate().cancel();
        outgoing.animate().translationX(width * 0.26f).alpha(0f).setDuration(dur)
                .setInterpolator(new DecelerateInterpolator(2.0f))
                .withEndAction(() -> {
                    if (onEnd != null) onEnd.run();
                }).start();
    }

    static Animator startPulseHalo(View haloView) {
        if (!UiTheme.motionEnabled(haloView.getContext())) {
            haloView.setVisibility(View.GONE);
            return null;
        }
        haloView.setVisibility(View.VISIBLE);
        ObjectAnimator sx = ObjectAnimator.ofFloat(haloView, View.SCALE_X, 0.92f, 1.32f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(haloView, View.SCALE_Y, 0.92f, 1.32f);
        ObjectAnimator al = ObjectAnimator.ofFloat(haloView, View.ALPHA, 0.50f, 0f);
        sx.setRepeatCount(ValueAnimator.INFINITE);
        sy.setRepeatCount(ValueAnimator.INFINITE);
        al.setRepeatCount(ValueAnimator.INFINITE);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(sx, sy, al);
        set.setDuration(2100);
        set.setInterpolator(new AccelerateDecelerateInterpolator());
        set.start();
        return set;
    }

    static void animateExpandCollapse(View target, boolean expand) {
        Context c = target.getContext();
        long dur = UiTheme.animDuration(c, 200);
        if (dur == 0) {
            target.setVisibility(expand ? View.VISIBLE : View.GONE);
            target.setAlpha(1f);
            return;
        }
        if (expand) {
            target.setVisibility(View.VISIBLE);
            target.setAlpha(0f);
            target.setTranslationY(-UiTheme.dp(c, 6));
            target.animate().alpha(1f).translationY(0f).setDuration(dur)
                    .setInterpolator(new DecelerateInterpolator(2.0f)).start();
        } else {
            target.animate().alpha(0f).translationY(-UiTheme.dp(c, 4)).setDuration(140)
                    .setListener(new AnimatorListenerAdapter() {
                        @Override public void onAnimationEnd(Animator animation) {
                            target.setVisibility(View.GONE);
                            target.setAlpha(1f);
                            target.setTranslationY(0f);
                            target.animate().setListener(null);
                        }
                    }).start();
        }
    }
}