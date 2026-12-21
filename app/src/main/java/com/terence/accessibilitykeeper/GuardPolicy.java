package com.terence.accessibilitykeeper;
final class GuardPolicy {
 static int interval(int mode, boolean screenOn){int[][] values={{120,300},{60,180},{15,60}};return values[Math.max(0,Math.min(2,mode))][screenOn?0:1];}
 static long delayAfter(int completed){return completed==1?30000L:completed==2?120000L:0L;}
 static boolean canRepair(boolean guarding,boolean paused,boolean permission,boolean global,boolean selected,boolean verified,boolean optIn,int attempts){return guarding&&!paused&&permission&&global&&selected&&verified&&optIn&&attempts>=0&&attempts<3;} static final int SERVICE_MISSING=0, SERVICE_GLOBAL_OFF=1, SERVICE_DISABLED=2, SERVICE_CONNECTED=3, SERVICE_ENABLED_NOT_CONNECTED=4, SERVICE_CONNECTION_UNREADABLE=5;
 static int classifyServiceState(boolean componentAvailable,boolean globalEnabled,boolean enabledInSettings,boolean connectionReadable,boolean bound){
   if(!componentAvailable)return SERVICE_MISSING;
   if(!globalEnabled)return SERVICE_GLOBAL_OFF;
   if(!enabledInSettings)return SERVICE_DISABLED;
   if(!connectionReadable)return SERVICE_CONNECTION_UNREADABLE;
   return bound?SERVICE_CONNECTED:SERVICE_ENABLED_NOT_CONNECTED;
 }
}
