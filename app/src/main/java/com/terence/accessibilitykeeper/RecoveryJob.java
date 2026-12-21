package com.terence.accessibilitykeeper;
import android.app.job.*;
import android.content.*;
public class RecoveryJob extends JobService {
 static void schedule(Context c){JobScheduler s=c.getSystemService(JobScheduler.class);if(s!=null)try{s.schedule(new JobInfo.Builder(101,new ComponentName(c,RecoveryJob.class)).setPeriodic(15*60*1000L).setPersisted(true).build());}catch(RuntimeException ignored){}}
 @Override public boolean onStartJob(JobParameters p){if(KeeperState.enabled(this)&&!GuardService.isRunning())GuardService.request(this,GuardService.CHECK);return false;}
 @Override public boolean onStopJob(JobParameters p){return false;}
}
