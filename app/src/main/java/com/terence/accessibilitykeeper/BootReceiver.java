package com.terence.accessibilitykeeper;
import android.content.*;
public class BootReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){if(KeeperState.enabled(c)){RecoveryJob.schedule(c);GuardService.request(c,GuardService.CHECK);}}
}
