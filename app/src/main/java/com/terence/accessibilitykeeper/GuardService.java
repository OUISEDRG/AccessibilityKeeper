package com.terence.accessibilitykeeper;

import android.app.*;
import android.content.*;
import android.database.ContentObserver;
import android.os.*;
import android.provider.Settings;
import java.util.*;

public class GuardService extends Service {
    public static final String CHECK="keeper.CHECK", PAUSE="keeper.PAUSE";
    private static volatile boolean running;
    static boolean isRunning(){return running;}
    private HandlerThread worker;
    private Handler h;
    private ContentObserver observer;
    private long start;
    private boolean warned;
    private final Map<String,String> previous=new HashMap<>();
    private final Set<String> pending=new HashSet<>();
    private Set<String> cached=new HashSet<>();
    private final Runnable tick=()->check();
    private final BroadcastReceiver events=new BroadcastReceiver(){public void onReceive(Context c,Intent i){if(h!=null)h.post(()->{if(i.getData()!=null){if(Intent.ACTION_PACKAGE_REMOVED.equals(i.getAction())&&!i.getBooleanExtra(Intent.EXTRA_REPLACING,false)){String pkg=i.getData().getSchemeSpecificPart();for(String id:KeeperState.targets(GuardService.this)){if(id.startsWith(pkg+"/"))KeeperState.p(GuardService.this).edit().remove("identity:"+id).remove("auto:"+id).apply();}}refresh();}check();});}};
    static void request(Context c,String action){try{c.startForegroundService(new Intent(c,GuardService.class).setAction(action));}catch(RuntimeException e){KeeperState.log(c,"WARN","","Foreground start restricted");}}
    @Override public void onCreate(){super.onCreate();running=true;start=SystemClock.elapsedRealtime();channels();startForeground(1001,notification());worker=new HandlerThread("keeper");worker.start();h=new Handler(worker.getLooper());
        observer=new ContentObserver(h){public void onChange(boolean self){h.removeCallbacks(tick);h.postDelayed(tick,500);}};
        getContentResolver().registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),false,observer);
        getContentResolver().registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED),false,observer);
        IntentFilter screen=new IntentFilter();screen.addAction(Intent.ACTION_SCREEN_ON);screen.addAction(Intent.ACTION_SCREEN_OFF);
        IntentFilter apps=new IntentFilter();apps.addAction(Intent.ACTION_PACKAGE_ADDED);apps.addAction(Intent.ACTION_PACKAGE_REMOVED);apps.addAction(Intent.ACTION_PACKAGE_REPLACED);apps.addDataScheme("package");
        if(Build.VERSION.SDK_INT>=33){registerReceiver(events,screen,Context.RECEIVER_NOT_EXPORTED);registerReceiver(events,apps,Context.RECEIVER_NOT_EXPORTED);}else{registerReceiver(events,screen);registerReceiver(events,apps);}
        h.post(()->{refresh();check();});RecoveryJob.schedule(this);
    }
    void refresh(){cached.clear();for(AccessibilityUtils.ServiceEntry e:AccessibilityUtils.getInstalledServiceEntries(this))cached.add(KeeperState.canonical(e.id));}
    @Override public int onStartCommand(Intent i,int flags,int id){if(!KeeperState.enabled(this)){stopSelf();return START_NOT_STICKY;}if(i!=null&&PAUSE.equals(i.getAction())){KeeperState.pause(this,"*",KeeperState.pause(this,"*")>System.currentTimeMillis()?0:KeeperState.FOREVER);}
        if(h!=null){h.removeCallbacks(tick);h.post(tick);}return START_STICKY;}
    private void check(){if(h==null)return;h.removeCallbacks(tick);
        long nextDelay=KeeperState.interval(this)*1000L; try{if(!KeeperState.enabled(this)){stopSelf();return;}
            long elapsed=SystemClock.elapsedRealtime();KeeperState.p(this).edit().putLong("runtime_ms",KeeperState.stat(this,"runtime_ms")+Math.max(0,elapsed-start)).apply();start=elapsed;KeeperState.bump(this,"checks");KeeperState.p(this).edit().putLong("last_check",System.currentTimeMillis()).apply();
            boolean granted=KeeperState.allowed(this),global=KeeperState.globallyOn(this);
            if(!granted||!global){if(!warned&&!KeeperState.targets(this).isEmpty()){warned=true;KeeperState.log(this,"WARN","","Permission missing or accessibility globally off; repair suspended");alert("Permission / accessibility disabled. Open settings to resume.");}pending.clear();return;}
            warned=false;
            long now=System.currentTimeMillis();long next=KeeperState.interval(this)*1000L;
            AccessibilityUtils.BoundState boundState=AccessibilityUtils.getBoundState(this);
            for(String id:KeeperState.targets(this)){
                if(KeeperState.paused(this,id)){status(id,"PAUSED");continue;}
                if(KeeperState.failed(this,id)){status(id,"FAILED");continue;}
                if(!cached.contains(id)&&!KeeperState.valid(this,id)){status(id,"MISSING");continue;}
                if(!KeeperState.valid(this,id)){status(id,"MISSING");continue;}if(!KeeperState.identityMatches(this,id)){status(id,"IDENTITY_UNVERIFIED");if(pending.add(id))alert("Service identity changed; review before restoring.");continue;}
                if(KeeperState.enabledService(this,id)){
                    if(AccessibilityUtils.isBound(boundState,id)){
                        if(KeeperState.attempts(this,id)>0){
                            KeeperState.bump(this,"success");
                            KeeperState.clearFailure(this,id);
                            KeeperState.log(this,"INFO",id,"Accessibility service connection verified after restore");
                        }
                        pending.remove(id);
                        status(id,"CONNECTED");
                    }else if(boundState.reliable){
                        status(id,"ENABLED_NOT_CONNECTED");
                    }else{
                        status(id,"CONNECTION_UNREADABLE");
                    }
                    continue;
                }
                status(id,"DISABLED");
                // Intent cannot be inferred from a settings change. Only restore explicitly opted-in targets.
                if(!KeeperState.p(this).getBoolean("auto:"+id,false)){if(pending.add(id))alert("A selected service was disabled. Review in Keeper.");continue;}
                long due=KeeperState.due(this,id);if(due>now){next=Math.min(next,due-now);continue;}
                int n=KeeperState.attempts(this,id);
                if(n>=3){KeeperState.fail(this,id);status(id,"FAILED");alert("Repair failed: open Keeper to review.");continue;}
                if(!GuardPolicy.canRepair(KeeperState.enabled(this),KeeperState.paused(this,id),KeeperState.allowed(this),KeeperState.globallyOn(this),KeeperState.selected(this,id),KeeperState.valid(this,id)&&KeeperState.identityMatches(this,id),KeeperState.p(this).getBoolean("auto:"+id,false),n))continue;
                KeeperState.attempt(this,id,n+1,now+GuardPolicy.delayAfter(n+1));KeeperState.bump(this,"repairs");status(id,"REPAIRING");
                // Share the same lock as the manual UI switch. Re-check auto-restore intent
                // after acquiring it so a user's explicit OFF action cannot be overwritten.
                synchronized (AccessibilityUtils.class) {
                    boolean stillOptedIn = KeeperState.p(this).getBoolean("auto:"+id,false);
                    boolean stillDisabled = !KeeperState.enabledService(this,id);
                    boolean stillAllowed = KeeperState.enabled(this)&&!KeeperState.paused(this,id)
                            &&KeeperState.allowed(this)&&KeeperState.globallyOn(this)
                            &&KeeperState.selected(this,id)&&KeeperState.valid(this,id)
                            &&KeeperState.identityMatches(this,id);
                    if(stillOptedIn&&stillDisabled&&stillAllowed){
                        List<String> list=AccessibilityUtils.splitEnabled(AccessibilityUtils.getEnabledRaw(this));
                        if(!AccessibilityUtils.containsComponent(list,id))list.add(id);
                        boolean ok=Settings.Secure.putString(getContentResolver(),
                                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,String.join(":",list));
                        KeeperState.log(this,ok?"INFO":"WARN",id,
                                ok?"Restore requested; awaiting verification":"Restore rejected");
                    }else{
                        KeeperState.log(this,"INFO",id,"Restore skipped; manual setting or opt-in changed");
                    }
                }
                next=Math.min(next,1500);break;
            }
            nextDelay=Math.max(500,next);return;
        }catch(Exception e){KeeperState.log(this,"ERROR","","Check failed: "+e.getClass().getSimpleName());}
        finally{NotificationManager nm=getSystemService(NotificationManager.class);if(nm!=null)nm.notify(1001,notification());if(h!=null&&KeeperState.enabled(this)){h.removeCallbacks(tick);h.postDelayed(tick,nextDelay);}}
    }
    private void status(String id,String s){
        String old=previous.put(id,s);
        KeeperState.p(this).edit().putString("state:"+id,s).apply();
        if(!s.equals(old)){
            boolean warning="ENABLED_NOT_CONNECTED".equals(s)||"CONNECTION_UNREADABLE".equals(s)
                    ||"FAILED".equals(s)||"MISSING".equals(s)||"IDENTITY_UNVERIFIED".equals(s);
            KeeperState.log(this,warning?"WARN":"INFO",id,s);
        }
    }
    private void channels(){NotificationManager n=getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel("keeper","Keeper status",NotificationManager.IMPORTANCE_LOW));n.createNotificationChannel(new NotificationChannel("alerts","Keeper alerts",NotificationManager.IMPORTANCE_DEFAULT));}
    private PendingIntent open(){return PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    private PendingIntent action(String a,int n){return PendingIntent.getService(this,n,new Intent(this,GuardService.class).setAction(a),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    private Notification notification(){return new Notification.Builder(this,"keeper").setSmallIcon(R.drawable.ic_keeper).setContentTitle(getString(R.string.app_name)).setContentText(!KeeperState.allowed(this)?"Permission required":!KeeperState.globallyOn(this)?"Accessibility off":KeeperState.pause(this,"*")>System.currentTimeMillis()?"Paused":"Monitoring · "+KeeperState.targets(this).size()).setOngoing(true).setContentIntent(open()).addAction(0,"Pause / resume",action(PAUSE,1)).addAction(0,"Check",action(CHECK,2)).build();}
    private void alert(String s){NotificationManager n=getSystemService(NotificationManager.class);n.notify(1002,new Notification.Builder(this,"alerts").setSmallIcon(R.drawable.ic_keeper).setContentTitle(getString(R.string.app_name)).setContentText(s).setAutoCancel(true).setContentIntent(open()).build());}
    @Override public void onDestroy(){running=false;if(observer!=null)getContentResolver().unregisterContentObserver(observer);try{unregisterReceiver(events);}catch(Exception ignored){}if(h!=null)h.removeCallbacksAndMessages(null);if(worker!=null)worker.quitSafely();KeeperState.p(this).edit().putLong("runtime_ms",KeeperState.stat(this,"runtime_ms")+SystemClock.elapsedRealtime()-start).apply();super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}
