package com.terence.accessibilitykeeper;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.widget.Toast;
import rikka.shizuku.Shizuku;
final class ShizukuGrant{
 static String status(){
  try{
   if(!Shizuku.pingBinder())return "Shizuku: 尚未连接";
   if(Shizuku.getUid()!=2000)return "Shizuku: 非 ADB 模式";
   return Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED?"Shizuku: 已连接，已授权":"Shizuku: 已连接，待授权";
  }catch(Exception e){return "Shizuku: 连接不可用";}
 }
 static void request(Activity a){
  try{if(!Shizuku.pingBinder()){Toast.makeText(a,"尚未连接 Shizuku，请确认其运行后重试 / Binder not connected",1).show();return;}
  if(Shizuku.getUid()!=2000){Toast.makeText(a,"Only ADB-mode Shizuku is supported",1).show();return;}
  new AlertDialog.Builder(a).setTitle("Shizuku").setMessage("Grant WRITE_SECURE_SETTINGS to Accessibility Keeper only? / 仅向本应用授予守护权限？").setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,(d,w)->authorize(a)).show();
  }catch(Exception e){Toast.makeText(a,"Shizuku unavailable",1).show();}
 }
 private static void authorize(Activity a){try{if(Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED){bind(a);return;}
  Shizuku.OnRequestPermissionResultListener listener=new Shizuku.OnRequestPermissionResultListener(){public void onRequestPermissionResult(int code,int result){if(code!=127)return;Shizuku.removeRequestPermissionResultListener(this);if(result==PackageManager.PERMISSION_GRANTED)bind(a);}};Shizuku.addRequestPermissionResultListener(listener);Shizuku.requestPermission(127);
 }catch(Exception e){Toast.makeText(a,"Shizuku authorization failed",1).show();}}
 private static void bind(Activity a){try{Shizuku.UserServiceArgs args=new Shizuku.UserServiceArgs(new ComponentName(a,GrantWorker.class)).daemon(false).processNameSuffix("grant").version(1);
 ServiceConnection conn=new ServiceConnection(){public void onServiceConnected(ComponentName n,IBinder b){new Thread(()->{boolean ok=false;try{ok=IGrant.Stub.asInterface(b).grant(android.os.Process.myUid()/100000);}catch(Exception ignored){}finally{try{Shizuku.unbindUserService(args,this,true);}catch(Exception ignored){}}final boolean result=ok;a.runOnUiThread(()->Toast.makeText(a,result&&KeeperState.allowed(a)?"Permission granted / 已授权":"Grant failed; use ADB / 授权失败",1).show());}).start();}public void onServiceDisconnected(ComponentName n){}};
 Shizuku.bindUserService(args,conn);}catch(Exception e){Toast.makeText(a,"Shizuku service unavailable",1).show();}}
}
