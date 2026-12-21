package com.terence.accessibilitykeeper;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.provider.Settings;

final class UiTheme {

    static final int[] SEED_COLORS = {
        0xFF96505A, // 0: 雾玫瑰 Dusty Rose — default palette from the approved reference
        0xFF8277A8, // 1: 雾紫 Mist Violet
        0xFF758D83, // 2: 鼠尾草 Sage
        0xFFB98268, // 3: 暖陶 Warm Clay
        0xFFB47D8D, // 4: 玫瑰灰 Mauve Rose
        0xFF657B87  // 5: 石板蓝 Slate Blue
    };

    static final String[][] SEED_NAMES = {
        {"雾玫瑰", "Dusty Rose", "霧玫瑰"},
        {"雾紫", "Mist Violet", "霧紫"},
        {"鼠尾草", "Sage", "鼠尾草"},
        {"暖陶", "Warm Clay", "暖陶"},
        {"玫瑰灰", "Mauve Rose", "玫瑰灰"},
        {"石板蓝", "Slate Blue", "石板藍"}
    };

    final boolean dark;
    final boolean amoled;
    final boolean dynamicActive;
    final int seedIndex;
    final int seedColor;

    final int bg;
    final int surface;
    final int surfaceLow;
    final int surfaceHigh;
    final int surfaceHighest;
    final int navBg;
    final int outline;
    final int outlineVariant;

    final int fg;
    final int fgSecondary;
    final int muted;

    final int primary;
    final int onPrimary;
    final int primaryContainer;
    final int onPrimaryContainer;
    final int primarySoft;

    final int ok;
    final int okContainer;
    final int warn;
    final int warnContainer;
    final int error;
    final int errorContainer;
    final int scrim;
    final int ripple;

    private UiTheme(
            boolean dark, boolean amoled, boolean dynamicActive, int seedIndex, int seedColor,
            int bg, int surface, int surfaceLow, int surfaceHigh, int surfaceHighest, int navBg,
            int outline, int outlineVariant, int fg, int fgSecondary, int muted,
            int primary, int onPrimary, int primaryContainer, int onPrimaryContainer, int primarySoft,
            int ok, int okContainer, int warn, int warnContainer, int error, int errorContainer,
            int scrim, int ripple) {
        this.dark = dark;
        this.amoled = amoled;
        this.dynamicActive = dynamicActive;
        this.seedIndex = seedIndex;
        this.seedColor = seedColor;
        this.bg = bg;
        this.surface = surface;
        this.surfaceLow = surfaceLow;
        this.surfaceHigh = surfaceHigh;
        this.surfaceHighest = surfaceHighest;
        this.navBg = navBg;
        this.outline = outline;
        this.outlineVariant = outlineVariant;
        this.fg = fg;
        this.fgSecondary = fgSecondary;
        this.muted = muted;
        this.primary = primary;
        this.onPrimary = onPrimary;
        this.primaryContainer = primaryContainer;
        this.onPrimaryContainer = onPrimaryContainer;
        this.primarySoft = primarySoft;
        this.ok = ok;
        this.okContainer = okContainer;
        this.warn = warn;
        this.warnContainer = warnContainer;
        this.error = error;
        this.errorContainer = errorContainer;
        this.scrim = scrim;
        this.ripple = ripple;
    }

    static boolean supportsDynamic() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
    }

    static boolean isDarkMode(Context c) {
        int themePref = KeeperState.p(c).getInt("theme", 0);
        boolean sysDark = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        return themePref == 2 || (themePref == 0 && sysDark);
    }

    static UiTheme resolve(Context c) {
        SharedPreferences sp = KeeperState.p(c);
        boolean dark = isDarkMode(c);
        boolean amoled = dark && sp.getBoolean("amoled", false);
        boolean wantDynamic = false; // Keep the approved product palette consistent across devices.
        int seedIdx = Math.max(0, Math.min(SEED_COLORS.length - 1, sp.getInt("seed_color", 0)));
        int seed = SEED_COLORS[seedIdx];
        boolean useDynamic = wantDynamic && supportsDynamic();

        if (useDynamic) {
            try {
                return resolveDynamic(c, dark, amoled, seedIdx);
            } catch (Throwable ignored) {
                // Fallback to seed palette
            }
        }
        return resolveSeed(dark, amoled, seedIdx, seed);
    }

    private static UiTheme resolveDynamic(Context c, boolean dark, boolean amoled, int seedIdx) {
        int a1_600 = c.getColor(android.R.color.system_accent1_600);
        int a1_200 = c.getColor(android.R.color.system_accent1_200);
        int a1_100 = c.getColor(android.R.color.system_accent1_100);
        int a1_700 = c.getColor(android.R.color.system_accent1_700);
        int a1_800 = c.getColor(android.R.color.system_accent1_800);
        int a1_900 = c.getColor(android.R.color.system_accent1_900);
        int n1_10 = c.getColor(android.R.color.system_neutral1_10);
        int n1_50 = c.getColor(android.R.color.system_neutral1_50);
        int n1_100 = c.getColor(android.R.color.system_neutral1_100);
        int n1_200 = c.getColor(android.R.color.system_neutral1_200);
        int n1_700 = c.getColor(android.R.color.system_neutral1_700);
        int n1_800 = c.getColor(android.R.color.system_neutral1_800);
        int n1_900 = c.getColor(android.R.color.system_neutral1_900);
        int n2_50 = c.getColor(android.R.color.system_neutral2_50);
        int n2_200 = c.getColor(android.R.color.system_neutral2_200);
        int n2_600 = c.getColor(android.R.color.system_neutral2_600);
        int n2_700 = c.getColor(android.R.color.system_neutral2_700);
        int n2_800 = c.getColor(android.R.color.system_neutral2_800);

        int primary = dark ? a1_200 : a1_600;
        int onPrimary = dark ? a1_800 : Color.WHITE;
        int primaryContainer = dark ? a1_700 : a1_100;
        int onPrimaryContainer = dark ? a1_100 : a1_900;
        int primarySoft = withAlpha(primary, dark ? 38 : 26);

        int bg = dark ? (amoled ? 0xFF000000 : blend(n1_900, 0xFF0B0E12, 0.35f)) : blend(n1_50, n1_10, 0.55f);
        int surface = dark ? (amoled ? 0xFF101216 : blend(n1_900, n1_800, 0.55f)) : 0xFFFFFFFF;
        int surfaceLow = dark ? (amoled ? 0xFF0C0E11 : blend(n1_900, n1_800, 0.32f)) : blend(n1_50, 0xFFFFFFFF, 0.5f);
        int surfaceHigh = dark ? (amoled ? 0xFF181B21 : n1_800) : blend(n2_50, n1_100, 0.5f);
        int surfaceHighest = dark ? (amoled ? 0xFF22262E : n2_800) : n1_100;
        int navBg = dark ? (amoled ? 0xFF0A0C0F : blend(n1_900, n1_800, 0.45f)) : blend(0xFFFFFFFF, n1_50, 0.35f);

        int outline = dark ? n2_600 : n2_200;
        int outlineVariant = dark ? withAlpha(n2_700, 140) : withAlpha(n1_200, 190);

        int fg = dark ? n1_100 : n1_900;
        int fgSecondary = dark ? n2_200 : n1_700;
        int muted = dark ? blend(n2_200, n2_600, 0.45f) : n2_600;

        return new UiTheme(
                dark, amoled, true, seedIdx, primary,
                bg, surface, surfaceLow, surfaceHigh, surfaceHighest, navBg,
                outline, outlineVariant, fg, fgSecondary, muted,
                primary, onPrimary, primaryContainer, onPrimaryContainer, primarySoft,
                dark ? 0xFF4ADE80 : 0xFF15803D,
                dark ? 0xFF113522 : 0xFFDCFCE7,
                dark ? 0xFFFBBF24 : 0xFFB45309,
                dark ? 0xFF3A280A : 0xFFFEF3C7,
                dark ? 0xFFF87171 : 0xFFB91C1C,
                dark ? 0xFF3F1619 : 0xFFFEE2E2,
                0x80000000,
                withAlpha(primary, dark ? 48 : 34)
        );
    }

    private static UiTheme resolveSeed(boolean dark, boolean amoled, int seedIdx, int seed) {
        int primary = seedIdx == 0 ? (dark ? 0xFFB56C74 : 0xFF96505A) : (dark ? lighten(seed, 0.35f) : darken(seed, 0.08f));
        int onPrimary = dark ? 0xFF241B1D : Color.WHITE;
        int primaryContainer = seedIdx == 0 ? (dark ? (amoled ? 0xFF3A2B2F : 0xFF47373A) : 0xFFEEDBDD) : (dark ? blend(seed, 0xFF10141A, 0.65f) : blend(seed, 0xFFFFFFFF, 0.84f));
        int onPrimaryContainer = seedIdx == 0 ? (dark ? 0xFFF3D8DB : 0xFF85434D) : (dark ? lighten(seed, 0.72f) : darken(seed, 0.55f));
        int primarySoft = withAlpha(primary, dark ? 38 : 24);

        int bg = dark ? (amoled ? 0xFF000000 : 0xFF1E1A1C) : 0xFFF3EAEA;
        int surface = dark ? (amoled ? 0xFF141113 : 0xFF2A2527) : 0xFFFCF8F5;
        int surfaceLow = dark ? (amoled ? 0xFF100D0F : 0xFF241F21) : 0xFFF8F0EE;
        int surfaceHigh = dark ? (amoled ? 0xFF1D191B : 0xFF352D30) : 0xFFF0E5E4;
        int surfaceHighest = dark ? (amoled ? 0xFF282326 : 0xFF473A3D) : 0xFFE9DCDD;
        int navBg = dark ? (amoled ? 0xFF000000 : 0xFF2A2527) : 0xFFFCF8F5;

        int outline = dark ? 0xFF554548 : 0xFFE5D7D5;
        int outlineVariant = dark ? 0xFF3B3335 : 0xFFECE3E2;

        int fg = dark ? 0xFFF3ECEC : 0xFF241B1D;
        int fgSecondary = dark ? 0xFFD6C8C8 : 0xFF594B4C;
        int muted = dark ? 0xFFB7A8AB : 0xFF7E6E72;

        return new UiTheme(
                dark, amoled, false, seedIdx, seed,
                bg, surface, surfaceLow, surfaceHigh, surfaceHighest, navBg,
                outline, outlineVariant, fg, fgSecondary, muted,
                primary, onPrimary, primaryContainer, onPrimaryContainer, primarySoft,
                dark ? 0xFF4ADE80 : 0xFF15803D,
                dark ? 0xFF113522 : 0xFFDCFCE7,
                dark ? 0xFFFBBF24 : 0xFFB45309,
                dark ? 0xFF3A280A : 0xFFFEF3C7,
                dark ? 0xFFF87171 : 0xFFB91C1C,
                dark ? 0xFF3F1619 : 0xFFFEE2E2,
                0x80000000,
                withAlpha(primary, dark ? 48 : 34)
        );
    }

    static boolean motionEnabled(Context c) {
        try {
            float scale = Settings.Global.getFloat(
                    c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f);
            return scale > 0.01f;
        } catch (Throwable ignored) {
            return true;
        }
    }

    static long animDuration(Context c, long baseMs) {
        return motionEnabled(c) ? baseMs : 0L;
    }

    static int dp(Context c, float dp) {
        return (int) (dp * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }

    static int blend(int from, int to, float ratio) {
        float inv = 1f - ratio;
        int a = (int) (Color.alpha(from) * inv + Color.alpha(to) * ratio);
        int r = (int) (Color.red(from) * inv + Color.red(to) * ratio);
        int g = (int) (Color.green(from) * inv + Color.green(to) * ratio);
        int b = (int) (Color.blue(from) * inv + Color.blue(to) * ratio);
        return Color.argb(a, r, g, b);
    }

    static int lighten(int color, float amount) {
        return blend(color, Color.WHITE, amount);
    }

    static int darken(int color, float amount) {
        return blend(color, Color.BLACK, amount);
    }

    GradientDrawable rounded(int fillColor, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(radiusPx);
        return d;
    }

    GradientDrawable roundedStroke(int fillColor, int strokeColor, int strokePx, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(radiusPx);
        d.setStroke(strokePx, strokeColor);
        return d;
    }

    GradientDrawable topRounded(int fillColor, float topRadiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadii(new float[]{
            topRadiusPx, topRadiusPx, topRadiusPx, topRadiusPx, 0, 0, 0, 0
        });
        return d;
    }

    Drawable rippleRounded(int fillColor, int strokeColor, int strokePx, float radiusPx) {
        GradientDrawable content = strokePx > 0
                ? roundedStroke(fillColor, strokeColor, strokePx, radiusPx)
                : rounded(fillColor, radiusPx);
        GradientDrawable mask = rounded(Color.WHITE, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(ripple), content, mask);
    }

    Drawable rippleSurface(Context c, float radiusDp) {
        return rippleRounded(surface, outlineVariant, dp(c, 1), dp(c, radiusDp));
    }

    Drawable heroGradient(Context c, boolean active, boolean issue) {
        int start;
        int end;
        int stroke;
        if (issue) {
            start = dark ? blend(errorContainer, surface, 0.25f) : blend(errorContainer, 0xFFFFFFFF, 0.25f);
            end = dark ? surface : blend(errorContainer, 0xFFFFFFFF, 0.55f);
            stroke = withAlpha(error, dark ? 110 : 75);
        } else if (active) {
            start = surface;
            end = blend(surface, primaryContainer, 0.72f);
            stroke = outlineVariant;
        } else {
            start = surface;
            end = blend(surface, primaryContainer, 0.72f);
            stroke = outlineVariant;
        }
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{start, end});
        d.setCornerRadius(dp(c, 24));
        d.setStroke(dp(c, 1), stroke);
        return d;
    }
}