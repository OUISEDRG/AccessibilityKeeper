package com.terence.accessibilitykeeper;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.Toast;

public final class SystemSettingsHelper {
    private SystemSettingsHelper() {}

    public static boolean isIgnoringBatteryOptimizations(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(context.getPackageName());
    }

    public static boolean areNotificationsEnabled(Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm == null || nm.areNotificationsEnabled();
    }

    public static void openNotificationSettings(Context context) {
        Intent intent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
        } else {
            intent = appDetailsIntent(context);
        }
        safeStart(context, intent, appDetailsIntent(context));
    }

    public static void requestIgnoreBatteryOptimizations(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return;
        Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        intent.setData(Uri.parse("package:" + context.getPackageName()));
        Intent fallback = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
        safeStart(context, intent, fallback);
    }

    private static boolean isXiaomiFamily() {
        String brand = Build.BRAND.toLowerCase(java.util.Locale.ROOT);
        String manufacturer = Build.MANUFACTURER.toLowerCase(java.util.Locale.ROOT);
        return manufacturer.contains("xiaomi") || brand.equals("xiaomi")
                || brand.equals("redmi") || brand.equals("poco");
    }

    public static void openBackgroundSettings(Context context) {
        // OEM-specific shortcuts are optional. Standard app details always work as fallback.
        if (isXiaomiFamily()) {
            Intent perApp = new Intent().setComponent(new ComponentName(
                    "com.miui.powerkeeper",
                    "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"));
            perApp.putExtra("package_name", context.getPackageName());
            perApp.putExtra("package_label", context.getApplicationInfo()
                    .loadLabel(context.getPackageManager()).toString());
            if (tryStart(context, perApp)) return;
        }
        Toast.makeText(context, "请进入应用耗电管理，允许后台运行或选择不限制。",
                Toast.LENGTH_LONG).show();
        safeStart(context, appDetailsIntent(context), new Intent(Settings.ACTION_SETTINGS));
    }

    public static void openAutoStartSettings(Context context) {
        if (isXiaomiFamily()) {
            Intent autoStart = new Intent().setComponent(new ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"));
            if (tryStart(context, autoStart)) return;
        }
        Toast.makeText(context, "如系统提供自启动管理，请允许本应用自启动；没有该选项可跳过。",
                Toast.LENGTH_LONG).show();
        safeStart(context, appDetailsIntent(context), new Intent(Settings.ACTION_SETTINGS));
    }

    public static Intent appDetailsIntent(Context context) {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:" + context.getPackageName()));
    }

    private static boolean tryStart(Context context, Intent intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void safeStart(Context context, Intent primary, Intent fallback) {
        if (tryStart(context, primary)) return;
        tryStart(context, fallback);
    }
}
