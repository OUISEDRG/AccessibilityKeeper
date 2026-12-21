package com.terence.accessibilitykeeper;

import android.app.Application;
import android.util.Log;
import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuProvider;

public class KeeperApplication extends Application {
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        ShizukuProvider.disableAutomaticSuiInitialization();
    }
    @Override public void onCreate() {
        super.onCreate();
        Shizuku.addBinderReceivedListenerSticky(() -> Log.i("KeeperShizuku", "Binder connected"));
        Shizuku.addBinderDeadListener(() -> Log.i("KeeperShizuku", "Binder disconnected"));
    }
}