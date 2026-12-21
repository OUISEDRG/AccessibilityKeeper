package com.terence.accessibilitykeeper;

import android.animation.Animator;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.IntConsumer;

final class UiWidgets {

    static TextView label(Context c, String text, float sp, int color, boolean bold) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    static TextView sectionLabel(Context c, UiTheme th, String text) {
        TextView tv = label(c, text, 12.5f, th.muted, true);
        tv.setLetterSpacing(0.01f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(UiTheme.dp(c, 6), UiTheme.dp(c, 12), UiTheme.dp(c, 6), UiTheme.dp(c, 7));
        tv.setLayoutParams(lp);
        return tv;
    }

    static LinearLayout groupedCard(Context c, UiTheme th) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(th.roundedStroke(th.surface, th.outlineVariant, UiTheme.dp(c, 1), UiTheme.dp(c, 16)));
        box.setClipToOutline(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, UiTheme.dp(c, 12));
        box.setLayoutParams(lp);
        return box;
    }

    static View insetDivider(Context c, UiTheme th, int leftDp) {
        View v = new View(c);
        v.setBackgroundColor(th.outlineVariant);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, UiTheme.dp(c, 0.7f)));
        lp.setMargins(UiTheme.dp(c, leftDp), 0, UiTheme.dp(c, 16), 0);
        v.setLayoutParams(lp);
        return v;
    }

    static LinearLayout statusBadge(Context c, UiTheme th, int iconType, String text, int fg, int bg) {
        LinearLayout pill = new LinearLayout(c);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(UiTheme.dp(c, 9), UiTheme.dp(c, 4), UiTheme.dp(c, 10), UiTheme.dp(c, 4));
        pill.setBackground(th.rounded(bg, UiTheme.dp(c, 99)));
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(UiIcons.get(c, iconType, fg, 14));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(UiTheme.dp(c, 14), UiTheme.dp(c, 14));
        ilp.rightMargin = UiTheme.dp(c, 5);
        pill.addView(iv, ilp);
        TextView tv = label(c, text, 12f, fg, true);
        tv.setSingleLine(true);
        pill.addView(tv);
        return pill;
    }

    static LinearLayout pillButton(
            Context c, UiTheme th, int iconType, String text,
            int fillColor, int textColor, int strokeColor, Runnable onClick) {
        LinearLayout btn = new LinearLayout(c);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(UiTheme.dp(c, 44));
        btn.setPadding(UiTheme.dp(c, 14), UiTheme.dp(c, 10), UiTheme.dp(c, 16), UiTheme.dp(c, 10));
        btn.setBackground(th.rippleRounded(
                fillColor, strokeColor, strokeColor == 0 ? 0 : UiTheme.dp(c, 1), UiTheme.dp(c, 14)));
        if (iconType > 0) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(UiIcons.get(c, iconType, textColor, 17));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(UiTheme.dp(c, 17), UiTheme.dp(c, 17));
            ilp.rightMargin = UiTheme.dp(c, 6);
            btn.addView(iv, ilp);
        }
        TextView tv = label(c, text, 13.5f, textColor, true);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        btn.addView(tv);
        btn.setClickable(true);
        btn.setFocusable(true);
        UiMotion.attachPressSpring(btn);
        if (onClick != null) btn.setOnClickListener(v -> onClick.run());
        return btn;
    }

    static FrameLayout iconButton(Context c, UiTheme th, int iconType, int iconColor, int bgColor, String desc, Runnable onClick) {
        FrameLayout f = new FrameLayout(c);
        int sz = UiTheme.dp(c, 44);
        f.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        f.setBackground(th.rippleRounded(bgColor, 0, 0, UiTheme.dp(c, 14)));
        f.setContentDescription(desc);
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(UiIcons.get(c, iconType, iconColor, 20));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(UiTheme.dp(c, 20), UiTheme.dp(c, 20), Gravity.CENTER);
        f.addView(iv, lp);
        f.setClickable(true);
        f.setFocusable(true);
        UiMotion.attachPressSpring(f);
        if (onClick != null) f.setOnClickListener(v -> onClick.run());
        return f;
    }

    static LinearLayout settingRow(
            Context c, UiTheme th, int iconType, int iconTint, int iconBg,
            String title, String subtitle, String trailingValue, View trailingCustom, Runnable onClick) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(UiTheme.dp(c, 50));
        row.setPadding(UiTheme.dp(c, 12), UiTheme.dp(c, 8), UiTheme.dp(c, 12), UiTheme.dp(c, 8));
        if (onClick != null) {
            row.setBackground(th.rippleRounded(Color.TRANSPARENT, 0, 0, UiTheme.dp(c, 14)));
            row.setClickable(true);
            row.setFocusable(true);
            UiMotion.attachPressSpring(row);
            row.setOnClickListener(v -> onClick.run());
        }

        if (iconType > 0) {
            FrameLayout badge = new FrameLayout(c);
            int bsz = UiTheme.dp(c, 28);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(bsz, bsz);
            blp.rightMargin = UiTheme.dp(c, 12);
            badge.setBackground(th.rounded(Color.TRANSPARENT, UiTheme.dp(c, 8)));
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(UiIcons.get(c, iconType, iconTint, 20));
            badge.addView(iv, new FrameLayout.LayoutParams(UiTheme.dp(c, 20), UiTheme.dp(c, 20), Gravity.CENTER));
            row.addView(badge, blp);
        }

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView tView = label(c, title, 14.5f, th.fg, false);
        tView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        texts.addView(tView);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sView = label(c, subtitle, 12.5f, th.muted, false);
            sView.setPadding(0, UiTheme.dp(c, 2), 0, 0);
            texts.addView(sView);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));

        if (trailingValue != null && !trailingValue.isEmpty()) {
            TextView val = label(c, trailingValue, 12.5f, th.fgSecondary, true);
            val.setPadding(UiTheme.dp(c, 3), UiTheme.dp(c, 4), UiTheme.dp(c, 3), UiTheme.dp(c, 4));
            val.setBackground(null);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-2, -2);
            vlp.leftMargin = UiTheme.dp(c, 8);
            row.addView(val, vlp);
        }

        if (trailingCustom != null) {
            ViewGroup.LayoutParams existing = trailingCustom.getLayoutParams();
            int width = existing != null && existing.width > 0 ? existing.width : -2;
            int height = existing != null && existing.height > 0 ? existing.height : -2;
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(width, height);
            clp.leftMargin = UiTheme.dp(c, 8);
            row.addView(trailingCustom, clp);
        } else if (onClick != null) {
            ImageView chev = new ImageView(c);
            chev.setImageDrawable(UiIcons.get(c, UiIcons.CHEVRON_RIGHT, th.muted, 18));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(UiTheme.dp(c, 18), UiTheme.dp(c, 18));
            clp.leftMargin = UiTheme.dp(c, 6);
            row.addView(chev, clp);
        }
        return row;
    }

    // ---- FlClash Smooth Sliding Segmented Control ----
    static final class SegmentedControl extends FrameLayout {
        private final UiTheme th;
        private final String[] labels;
        private final TextView[] cells;
        private final View thumb;
        private int selected;
        private float thumbPos;
        private ValueAnimator anim;
        private IntConsumer listener;

        SegmentedControl(Context c, UiTheme th, String[] labels, int initial, IntConsumer onSelect) {
            super(c);
            this.th = th;
            this.labels = labels;
            this.selected = Math.max(0, Math.min(labels.length - 1, initial));
            this.thumbPos = this.selected;
            this.listener = onSelect;
            this.cells = new TextView[labels.length];

            int pad = UiTheme.dp(c, 4);
            setPadding(pad, pad, pad, pad);
            setBackground(th.roundedStroke(th.surfaceHigh, th.outlineVariant, UiTheme.dp(c, 1), UiTheme.dp(c, 16)));
            setMinimumHeight(UiTheme.dp(c, 44));

            thumb = new View(c);
            thumb.setBackground(th.roundedStroke(
                    th.primary, Color.TRANSPARENT, 0, UiTheme.dp(c, 12)));
            thumb.setElevation(0f);
            addView(thumb, new FrameLayout.LayoutParams(0, -1));

            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < labels.length; i++) {
                final int idx = i;
                TextView tv = label(c, labels[i], 13f, i == selected ? activeColor() : th.muted, i == selected);
                tv.setGravity(Gravity.CENTER);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setPadding(UiTheme.dp(c, 6), UiTheme.dp(c, 8), UiTheme.dp(c, 6), UiTheme.dp(c, 8));
                tv.setClickable(true);
                tv.setFocusable(true);
                tv.setOnClickListener(v -> select(idx, true));
                cells[i] = tv;
                row.addView(tv, new LinearLayout.LayoutParams(0, -1, 1f));
            }
            addView(row, new FrameLayout.LayoutParams(-1, -1));
        }

        private int activeColor() {
            return th.onPrimary;
        }

        void updateLabel(int idx, String text) {
            if (idx >= 0 && idx < cells.length) cells[idx].setText(text);
        }

        void select(int index, boolean notify) {
            if (index < 0 || index >= labels.length) return;
            boolean changed = index != selected;
            selected = index;
            for (int i = 0; i < cells.length; i++) {
                cells[i].setTextColor(i == selected ? activeColor() : th.muted);
                cells[i].setTypeface(null, i == selected ? Typeface.BOLD : Typeface.NORMAL);
            }
            long dur = UiTheme.animDuration(getContext(), 230);
            if (anim != null) anim.cancel();
            if (dur == 0) {
                thumbPos = selected;
                positionThumb();
            } else {
                anim = ValueAnimator.ofFloat(thumbPos, selected);
                anim.setDuration(dur);
                anim.setInterpolator(new DecelerateInterpolator(2.2f));
                anim.addUpdateListener(a -> {
                    thumbPos = (Float) a.getAnimatedValue();
                    positionThumb();
                });
                anim.start();
            }
            if (notify && changed && listener != null) listener.accept(selected);
        }

        private void positionThumb() {
            int innerW = getWidth() - getPaddingLeft() - getPaddingRight();
            if (innerW <= 0 || labels.length == 0) return;
            float cellW = innerW / (float) labels.length;
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) thumb.getLayoutParams();
            int targetW = Math.max(1, (int) cellW);
            if (lp.width != targetW) {
                lp.width = targetW;
                thumb.setLayoutParams(lp);
            }
            thumb.setTranslationX(thumbPos * cellW);
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            super.onLayout(changed, left, top, right, bottom);
            positionThumb();
        }
    }

    // ---- Custom Animated Material 3 Switch ----
    static final class FlSwitch extends View {
        private final UiTheme th;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private boolean checked;
        private float progress;
        private ValueAnimator anim;

        FlSwitch(Context c, UiTheme th, boolean initial) {
            super(c);
            this.th = th;
            this.checked = initial;
            this.progress = initial ? 1f : 0f;
            int w = UiTheme.dp(c, 50);
            int h = UiTheme.dp(c, 30);
            setLayoutParams(new LinearLayout.LayoutParams(w, h));
        }

        boolean isChecked() { return checked; }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension(resolveSize(UiTheme.dp(getContext(), 50), widthSpec),
                    resolveSize(UiTheme.dp(getContext(), 30), heightSpec));
        }

        void setChecked(boolean value, boolean animate) {
            checked = value;
            if (anim != null) anim.cancel();
            long dur = animate ? UiTheme.animDuration(getContext(), 210) : 0;
            if (dur == 0) {
                progress = value ? 1f : 0f;
                invalidate();
                return;
            }
            anim = ValueAnimator.ofFloat(progress, value ? 1f : 0f);
            anim.setDuration(dur);
            anim.setInterpolator(new DecelerateInterpolator(2.0f));
            anim.addUpdateListener(a -> {
                progress = (Float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float r = h * 0.5f;
            rect.set(0, 0, w, h);

            int trackColor = UiTheme.blend(th.surfaceHighest, th.primary, progress);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(trackColor);
            canvas.drawRoundRect(rect, r, r, paint);

            if (progress < 0.99f) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(UiTheme.dp(getContext(), 1.2f));
                paint.setColor(UiTheme.withAlpha(th.outline, (int) ((1f - progress) * 200)));
                float inset = UiTheme.dp(getContext(), 0.8f);
                rect.set(inset, inset, w - inset, h - inset);
                canvas.drawRoundRect(rect, r, r, paint);
            }

            float minR = h * 0.30f;
            float maxR = h * 0.38f;
            float thumbR = minR + (maxR - minR) * progress;
            float cx = r + (w - h) * progress;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(UiTheme.blend(th.muted, th.onPrimary, progress));
            canvas.drawCircle(cx, r, thumbR, paint);
        }
    }

    // ---- FlClash Material 3 Pill Bottom Navigation Bar ----
    static final class FlBottomNav extends LinearLayout {
        private final UiTheme th;
        private final String[] titles;
        private final int[] outlineIcons = {UiIcons.HOME, UiIcons.SHIELD, UiIcons.LOGS, UiIcons.SETTINGS};
        private final int[] filledIcons = {UiIcons.HOME_FILLED, UiIcons.SHIELD_FILLED, UiIcons.LOGS_FILLED, UiIcons.SETTINGS_FILLED};
        private final FrameLayout[] pills = new FrameLayout[4];
        private final LinearLayout[] navItems = new LinearLayout[4];
        private final ImageView[] icons = new ImageView[4];
        private final TextView[] labels = new TextView[4];
        private int activeIndex;

        FlBottomNav(Context c, UiTheme th, String[] titles, int initial, boolean floating, IntConsumer onSelect) {
            super(c);
            this.th = th;
            this.titles = titles;
            this.activeIndex = initial;
            setOrientation(VERTICAL);
            setBackgroundColor(floating ? Color.TRANSPARENT : th.navBg);

            View topLine = new View(c);
            topLine.setBackgroundColor(th.outlineVariant);
            if (floating) topLine.setVisibility(GONE);
            addView(topLine, new LayoutParams(-1, Math.max(1, UiTheme.dp(c, 0.8f))));

            LinearLayout bar = new LinearLayout(c);
            bar.setOrientation(HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setBackground(floating
                    ? th.roundedStroke(th.surface, th.outlineVariant, UiTheme.dp(c, 1), UiTheme.dp(c, 22))
                    : null);
            bar.setElevation(floating ? UiTheme.dp(c, 2) : 0f);
            bar.setPadding(UiTheme.dp(c, 4), UiTheme.dp(c, 4), UiTheme.dp(c, 4), UiTheme.dp(c, 4));
            for (int i = 0; i < 4; i++) {
                final int idx = i;
                LinearLayout item = new LinearLayout(c);
                item.setOrientation(VERTICAL);
                item.setGravity(Gravity.CENTER);
                item.setMinimumHeight(UiTheme.dp(c, 52));
                navItems[i] = item;
                item.setClickable(true);
                item.setFocusable(true);

                FrameLayout pill = new FrameLayout(c);
                int pw = UiTheme.dp(c, 48);
                int ph = UiTheme.dp(c, 29);
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(pw, ph);
                plp.bottomMargin = UiTheme.dp(c, 3);
                ImageView iv = new ImageView(c);
                pill.addView(iv, new FrameLayout.LayoutParams(UiTheme.dp(c, 21), UiTheme.dp(c, 21), Gravity.CENTER));
                item.addView(pill, plp);

                TextView tv = label(c, titles[i], 11.5f, th.muted, false);
                tv.setSingleLine(true);
                tv.setGravity(Gravity.CENTER);
                item.addView(tv, new LinearLayout.LayoutParams(-1, -2));

                pills[i] = pill;
                icons[i] = iv;
                labels[i] = tv;

                UiMotion.attachPressSpring(item);
                item.setOnClickListener(v -> {
                    setActive(idx, true);
                    if (onSelect != null) onSelect.accept(idx);
                });
                bar.addView(item, new LayoutParams(0, -2, 1f));
            }
            addView(bar, new LayoutParams(-1, -2));
            setActive(initial, false);
        }

        void setActive(int idx, boolean animate) {
            activeIndex = idx;
            Context c = getContext();
            long dur = animate ? UiTheme.animDuration(c, 210) : 0;
            for (int i = 0; i < 4; i++) {
                boolean active = (i == idx);
                icons[i].setImageDrawable(UiIcons.get(
                        c, outlineIcons[i],
                        active ? th.primary : th.muted, 21));
                labels[i].setTextColor(active ? th.primary : th.muted);
                labels[i].setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
                if (active) {
                    navItems[i].setBackground(th.rounded(th.primaryContainer, UiTheme.dp(c, 24)));
                    if (dur > 0) {
                        pills[i].setScaleX(0.75f);
                        pills[i].animate().scaleX(1f).setDuration(dur)
                                .setInterpolator(new OvershootInterpolator(0.7f)).start();
                    }
                } else {
                    navItems[i].setBackground(null);
                    pills[i].setScaleX(1f);
                }
            }
        }
    }

    // ---- FlClash Floating Hero Start/Stop FAB ----
    static final class FlFab extends FrameLayout {
        private final UiTheme th;
        private final View halo;
        private final FrameLayout core;
        private final ImageView icon;
        private boolean running;
        private int currentBg;
        private Animator pulse;

        FlFab(Context c, UiTheme th, boolean initialRunning, Runnable onClick) {
            super(c);
            this.th = th;
            this.running = initialRunning;
            int outer = UiTheme.dp(c, 74);
            int inner = UiTheme.dp(c, 60);
            setLayoutParams(new FrameLayout.LayoutParams(outer, outer));
            setClipChildren(false);
            setClipToPadding(false);

            halo = new View(c);
            halo.setBackground(th.rounded(th.primary, UiTheme.dp(c, 24)));
            halo.setAlpha(0f);
            addView(halo, new FrameLayout.LayoutParams(inner, inner, Gravity.CENTER));

            core = new FrameLayout(c);
            core.setElevation(UiTheme.dp(c, 6));
            core.setClickable(true);
            core.setFocusable(true);
            UiMotion.attachPressSpring(core);
            if (onClick != null) core.setOnClickListener(v -> onClick.run());

            icon = new ImageView(c);
            core.addView(icon, new FrameLayout.LayoutParams(UiTheme.dp(c, 26), UiTheme.dp(c, 26), Gravity.CENTER));
            addView(core, new FrameLayout.LayoutParams(inner, inner, Gravity.CENTER));

            currentBg = targetBg(initialRunning);
            applyState(initialRunning, false);
        }

        private int targetBg(boolean active) {
            return active ? th.error : th.primary;
        }

        private int targetFg(boolean active) {
            return active ? Color.WHITE : th.onPrimary;
        }

        void applyState(boolean active, boolean animate) {
            boolean changed = (active != running);
            running = active;
            Context c = getContext();
            int nextBg = targetBg(active);
            int nextFg = targetFg(active);
            core.setContentDescription(active ? "Stop protection" : "Start protection");

            long dur = (animate && changed) ? UiTheme.animDuration(c, 260) : 0;
            if (dur == 0) {
                currentBg = nextBg;
                core.setBackground(th.rippleRounded(currentBg, 0, 0, UiTheme.dp(c, 20)));
                icon.setImageDrawable(UiIcons.get(c, active ? UiIcons.STOP : UiIcons.PLAY, nextFg, 26));
            } else {
                ValueAnimator colorAnim = ValueAnimator.ofObject(new ArgbEvaluator(), currentBg, nextBg);
                colorAnim.setDuration(dur);
                colorAnim.addUpdateListener(a -> {
                    currentBg = (Integer) a.getAnimatedValue();
                    core.setBackground(th.rippleRounded(currentBg, 0, 0, UiTheme.dp(c, 20)));
                });
                colorAnim.start();
                icon.animate().rotation(active ? 90f : -90f).scaleX(0.4f).scaleY(0.4f).alpha(0f).setDuration(120)
                        .withEndAction(() -> {
                            icon.setImageDrawable(UiIcons.get(c, active ? UiIcons.STOP : UiIcons.PLAY, nextFg, 26));
                            icon.setRotation(0f);
                            icon.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180)
                                    .setInterpolator(new OvershootInterpolator(1.6f)).start();
                        }).start();
            }

            if (pulse != null) {
                pulse.cancel();
                pulse = null;
            }
            if (active) {
                halo.setBackground(th.rounded(th.error, UiTheme.dp(c, 24)));
                pulse = UiMotion.startPulseHalo(halo);
            } else {
                halo.setVisibility(View.GONE);
            }
        }

        void stopAnimations() {
            if (pulse != null) {
                pulse.cancel();
                pulse = null;
            }
        }
    }

    // ---- Edge-swipe back container for every second-level page ----
    static final class SwipeBackLayout extends LinearLayout {
        private final Runnable onBack;
        private float downX;
        private float downY;
        private boolean tracking;
        private boolean intercepting;

        SwipeBackLayout(Context c, Runnable onBack) {
            super(c);
            this.onBack = onBack;
            setOrientation(VERTICAL);
            setClickable(true);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                downX = event.getX();
                downY = event.getY();
                tracking = android.os.Build.VERSION.SDK_INT < 33 && downX <= UiTheme.dp(getContext(), 24);
                intercepting = false;
                return false;
            }
            if (action == MotionEvent.ACTION_MOVE && tracking) {
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                if (dx > UiTheme.dp(getContext(), 68) && Math.abs(dy) < UiTheme.dp(getContext(), 64)) {
                    intercepting = true;
                    return true;
                }
                if (dx < 0 || Math.abs(dy) > UiTheme.dp(getContext(), 84)) tracking = false;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                tracking = false;
            }
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (!intercepting) return super.onTouchEvent(event);
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_MOVE) {
                float dx = Math.max(0, event.getX() - downX);
                setTranslationX(dx);
                return true;
            }
            if (action == MotionEvent.ACTION_UP) {
                float dx = Math.max(0, event.getX() - downX);
                intercepting = false;
                tracking = false;
                if (dx >= UiTheme.dp(getContext(), 112)) {
                    setTranslationX(0f);
                    if (onBack != null) onBack.run();
                } else {
                    animate().translationX(0f).setDuration(UiTheme.animDuration(getContext(), 180)).start();
                }
                return true;
            }
            if (action == MotionEvent.ACTION_CANCEL) {
                intercepting = false;
                tracking = false;
                animate().translationX(0f).setDuration(UiTheme.animDuration(getContext(), 180)).start();
                return true;
            }
            return true;
        }
    }

    // ---- FlClash Draggable Rounded Bottom Sheet ----
    static final class FlBottomSheet {
        private final FrameLayout host;
        private final UiTheme th;
        private final FrameLayout overlay;
        private final LinearLayout sheet;
        private final Runnable onDismiss;
        private boolean dismissed;
        private final boolean centered;

        private FlBottomSheet(Context c, FrameLayout host, UiTheme th, String title, String subtitle,
                              View content, int bottomInsetPx, boolean centered, Runnable onDismiss) {
            this.centered = centered;
            this.host = host;
            this.th = th;
            this.onDismiss = onDismiss;

            overlay = new FrameLayout(c);
            overlay.setBackgroundColor(th.scrim);
            overlay.setClickable(true);
            overlay.setOnClickListener(v -> dismiss());

            sheet = new LinearLayout(c);
            sheet.setOrientation(LinearLayout.VERTICAL);
            sheet.setBackground(centered ? th.rounded(th.surface, UiTheme.dp(c, 24)) : th.topRounded(th.surface, UiTheme.dp(c, 24)));
            sheet.setElevation(UiTheme.dp(c, 16));
            sheet.setClickable(true);
            sheet.setPadding(UiTheme.dp(c, 20), UiTheme.dp(c, centered ? 20 : 10), UiTheme.dp(c, 20), UiTheme.dp(c, 20) + (centered ? 0 : bottomInsetPx));

            // Drag handle
            FrameLayout handleWrap = new FrameLayout(c);
            handleWrap.setPadding(0, UiTheme.dp(c, 2), 0, UiTheme.dp(c, 14));
            View handle = new View(c);
            handle.setBackground(th.rounded(th.outline, UiTheme.dp(c, 3)));
            handleWrap.addView(handle, new FrameLayout.LayoutParams(UiTheme.dp(c, 40), UiTheme.dp(c, 4.5f), Gravity.CENTER));
            if (!centered) {
                sheet.addView(handleWrap, new LinearLayout.LayoutParams(-1, -2));
                attachDrag(handleWrap);
            }

            if (title != null && !title.isEmpty()) {
                TextView tv = label(c, title, 19f, th.fg, true);
                sheet.addView(tv);
            }
            if (subtitle != null && !subtitle.isEmpty()) {
                TextView sv = label(c, subtitle, 13f, th.muted, false);
                sv.setPadding(0, UiTheme.dp(c, 4), 0, UiTheme.dp(c, 12));
                sheet.addView(sv);
            } else {
                View spacer = new View(c);
                sheet.addView(spacer, new LinearLayout.LayoutParams(-1, UiTheme.dp(c, 10)));
            }

            ScrollView sc = new ScrollView(c);
            sc.setOverScrollMode(View.OVER_SCROLL_NEVER);
            sc.addView(content, new FrameLayout.LayoutParams(-1, -2));
            int maxH = (int) (c.getResources().getDisplayMetrics().heightPixels * 0.72f);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
            sc.setLayoutParams(slp);
            sheet.addView(sc);

            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(-1, -2, centered ? Gravity.CENTER : Gravity.BOTTOM);
            if (centered) { flp.leftMargin = UiTheme.dp(c, 24); flp.rightMargin = UiTheme.dp(c, 24); }
            overlay.addView(sheet, flp);

            // Clamp sheet max height after measure
            sheet.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (b - t > maxH) {
                    ViewGroup.LayoutParams lp = sc.getLayoutParams();
                    lp.height = maxH - UiTheme.dp(c, 100);
                    sc.setLayoutParams(lp);
                }
            });

            host.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
            animateIn(c);
        }

        private void attachDrag(View dragArea) {
            final float[] startY = {0f};
            dragArea.setOnTouchListener((v, ev) -> {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startY[0] = ev.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dy = Math.max(0f, ev.getRawY() - startY[0]);
                        sheet.setTranslationY(dy);
                        overlay.setAlpha(Math.max(0.25f, 1f - dy / UiTheme.dp(v.getContext(), 280)));
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (sheet.getTranslationY() > UiTheme.dp(v.getContext(), 90)) {
                            dismiss();
                        } else {
                            sheet.animate().translationY(0f).setDuration(200)
                                    .setInterpolator(new OvershootInterpolator(1.2f)).start();
                            overlay.animate().alpha(1f).setDuration(180).start();
                        }
                        return true;
                }
                return false;
            });
        }

        private void animateIn(Context c) {
            long dur = UiTheme.animDuration(c, 260);
            if (dur == 0) return;
            overlay.setAlpha(0f);
            sheet.setTranslationY(UiTheme.dp(c, centered ? 12 : 280));
            overlay.animate().alpha(1f).setDuration(200).start();
            sheet.animate().translationY(0f).setDuration(dur)
                    .setInterpolator(new DecelerateInterpolator(2.3f)).start();
        }

        void dismiss() {
            if (dismissed) return;
            dismissed = true;
            long dur = UiTheme.animDuration(sheet.getContext(), 190);
            if (dur == 0) {
                host.removeView(overlay);
                if (onDismiss != null) onDismiss.run();
                return;
            }
            overlay.animate().alpha(0f).setDuration(dur).start();
            sheet.animate().translationY(centered ? UiTheme.dp(sheet.getContext(), 12) : (sheet.getHeight() > 0 ? sheet.getHeight() : UiTheme.dp(sheet.getContext(), 320)))
                    .setDuration(dur)
                    .setInterpolator(new DecelerateInterpolator(2.0f))
                    .withEndAction(() -> {
                        host.removeView(overlay);
                        if (onDismiss != null) onDismiss.run();
                    }).start();
        }

        static FlBottomSheet show(Context c, FrameLayout host, UiTheme th, String title, String subtitle,
                                  View content, int bottomInsetPx, Runnable onDismiss) {
            return new FlBottomSheet(c, host, th, title, subtitle, content, bottomInsetPx, false, onDismiss);
        }

        static FlBottomSheet showCentered(Context c, FrameLayout host, UiTheme th, String title,
                                         View content, Runnable onDismiss) {
            return new FlBottomSheet(c, host, th, title, null, content, 0, true, onDismiss);
        }
    }
}