package com.terence.accessibilitykeeper;

import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.os.*;
import android.provider.Settings;
import org.json.*;
import java.util.*;

final class KeeperState {
    static final String WRITE = "android.permission.WRITE_SECURE_SETTINGS";
    static final int[][] PERIODS = {{120,300},{60,180},{15,60}};
    static final long[] RETRY = {0,30000,120000};
    static final long FOREVER = Long.MAX_VALUE;
    static SharedPreferences p(Context c){return c.getSharedPreferences("keeper_v1",0);}
    static boolean allowed(Context c){return c.checkSelfPermission(WRITE)==PackageManager.PERMISSION_GRANTED;}
    static boolean globallyOn(Context c){return Settings.Secure.getInt(c.getContentResolver(),Settings.Secure.ACCESSIBILITY_ENABLED,0)==1;}
    static String canonical(String id){ComponentName n=ComponentName.unflattenFromString(id==null?"":id.trim());return n==null?"":n.flattenToString();}
    static Set<String> targets(Context c){return new TreeSet<>(p(c).getStringSet("targets",Collections.emptySet()));}
    static String identity(Context c,String id){
        try{ComponentName n=ComponentName.unflattenFromString(id);if(n==null)return "";
            PackageInfo info=c.getPackageManager().getPackageInfo(n.getPackageName(),Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES);
            Signature[] sig=Build.VERSION.SDK_INT>=28&&info.signingInfo!=null?info.signingInfo.getApkContentsSigners():info.signatures;
            if(sig==null||sig.length==0)return "";
            java.security.MessageDigest sha=java.security.MessageDigest.getInstance("SHA-256");List<String> hashes=new ArrayList<>();
            for(Signature s:sig){byte[] h=sha.digest(s.toByteArray());StringBuilder b=new StringBuilder();for(byte x:h)b.append(String.format(Locale.ROOT,"%02x",x&255));hashes.add(b.toString());}
            Collections.sort(hashes);return String.join(",",hashes);
        }catch(Exception e){return "";}
    }
    static boolean identityMatches(Context c,String id){String known=p(c).getString("identity:"+id,"");return !known.isEmpty()&&known.equals(identity(c,id));}
    static boolean selected(Context c,String id){return targets(c).contains(canonical(id));}
    static void setTargets(Context c,Set<String> s){p(c).edit().putStringSet("targets",new HashSet<>(s)).apply();}
    static boolean enabled(Context c){return p(c).getBoolean("enabled",false);}
    static long pause(Context c,String id){return p(c).getLong("pause:"+id,0);}
    static boolean paused(Context c,String id){long now=System.currentTimeMillis();return pause(c,"*")>now||pause(c,id)>now;}
    static void pause(Context c,String id,long until){p(c).edit().putLong("pause:"+id,until).apply();}
    static int attempts(Context c,String id){return p(c).getInt("attempt:"+id,0);}
    static long due(Context c,String id){return p(c).getLong("due:"+id,0);}
    static void clearFailure(Context c,String id){p(c).edit().remove("attempt:"+id).remove("due:"+id).remove("failed:"+id).apply();}
    static boolean failed(Context c,String id){return p(c).getBoolean("failed:"+id,false);}
    static void attempt(Context c,String id,int n,long next){p(c).edit().putInt("attempt:"+id,n).putLong("due:"+id,next).apply();}
    static void fail(Context c,String id){p(c).edit().putBoolean("failed:"+id,true).apply();}
    static boolean enabledService(Context c,String id){return AccessibilityUtils.isEnabled(c,id);}
    static boolean valid(Context c,String id){
        ComponentName n=ComponentName.unflattenFromString(id);if(n==null)return false;
        try {ServiceInfo s=c.getPackageManager().getServiceInfo(n,PackageManager.GET_META_DATA);
        return s.enabled&&s.applicationInfo.enabled&&android.Manifest.permission.BIND_ACCESSIBILITY_SERVICE.equals(s.permission);}
        catch(Exception e){return false;}
    }
    static int mode(Context c){return Math.max(0,Math.min(2,p(c).getInt("mode",1)));}
    static int interval(Context c){PowerManager pm=(PowerManager)c.getSystemService(Context.POWER_SERVICE);return GuardPolicy.interval(mode(c),pm!=null&&pm.isInteractive());}
    static synchronized void bump(Context c,String key){p(c).edit().putLong(key,p(c).getLong(key,0)+1).apply();}
    static long stat(Context c,String key){return p(c).getLong(key,0);}
    static synchronized void log(Context c,String level,String id,String message){try(Db db=new Db(c)){SQLiteDatabase w=db.getWritableDatabase();ContentValues v=new ContentValues();v.put("time",System.currentTimeMillis());v.put("level",level);v.put("component",id);v.put("message",message);w.insert("events",null,v);int days=p(c).getInt("days",30);if(days>0)w.delete("events","time < ?",new String[]{String.valueOf(System.currentTimeMillis()-days*86400000L)});long max=Math.max(5,Math.min(50,p(c).getInt("mb",10)))*1048576L;
        // Bound logical payload and reclaim pages when physical size exceeds the configured cap.
        long bytes=0;try(Cursor q=w.rawQuery("SELECT COALESCE(SUM(length(CAST(message AS BLOB))+length(CAST(component AS BLOB))+128),0) FROM events",null)){if(q.moveToFirst())bytes=q.getLong(0);}
        if(bytes>max*3/4||c.getDatabasePath("keeper.db").length()>max){w.execSQL("DELETE FROM events WHERE id IN (SELECT id FROM events ORDER BY id LIMIT (SELECT max(1,count(*)/4) FROM events))");w.execSQL("VACUUM");}
    }catch(Exception ignored){}}
    static JSONArray logs(Context c,String level,String id,int limit){JSONArray a=new JSONArray();try(Db db=new Db(c);Cursor q=db.getReadableDatabase().query("events",null,(level==null?"1=1":"level=?")+(id==null?"":" AND component=?"),level==null?(id==null?null:new String[]{id}):(id==null?new String[]{level}:new String[]{level,id}),null,null,"id DESC",String.valueOf(limit))){while(q.moveToNext()){JSONObject j=new JSONObject();j.put("time",q.getLong(1));j.put("level",q.getString(2));j.put("component",q.getString(3));j.put("message",q.getString(4));a.put(j);}}catch(Exception ignored){}return a;}
    static synchronized void clearLogs(Context c){try(Db db=new Db(c)){db.getWritableDatabase().delete("events",null,null);db.getWritableDatabase().execSQL("VACUUM");}}
    static class Db extends SQLiteOpenHelper{Db(Context c){super(c,"keeper.db",null,1);}public void onCreate(SQLiteDatabase d){d.execSQL("CREATE TABLE events(id INTEGER PRIMARY KEY,time INTEGER NOT NULL,level TEXT NOT NULL,component TEXT,message TEXT NOT NULL)");}public void onUpgrade(SQLiteDatabase d,int a,int b){}}
    static JSONObject backup(Context c)throws JSONException{JSONObject j=new JSONObject();j.put("schema",1);j.put("targets",new JSONArray(targets(c)));for(String k:new String[]{"mode","days","mb","theme","language","brand"}){Object v=p(c).getAll().get(k);if(v!=null)j.put(k,v);}return j;}
    static Set<String> importable(Context c,JSONObject j)throws JSONException{if(j.getInt("schema")!=1)throw new JSONException("Unsupported schema");JSONArray a=j.getJSONArray("targets");if(a.length()>1000)throw new JSONException("Too many entries");Set<String>s=new TreeSet<>();for(int i=0;i<a.length();i++){String id=canonical(a.getString(i));if(!id.isEmpty()&&valid(c,id)&&enabledService(c,id))s.add(id);}return s;}
    static void restore(Context c,JSONObject j,Set<String>s)throws JSONException{
        java.io.File f=new java.io.File(c.getFilesDir(),"pre-import.json");try(java.io.FileOutputStream o=new java.io.FileOutputStream(f)){o.write(backup(c).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}catch(java.io.IOException e){throw new JSONException("Backup failed");}
        SharedPreferences.Editor e=p(c).edit().putBoolean("enabled",false).putStringSet("targets",new HashSet<>(s)).remove("pause:*");for(String old:targets(c)){e.remove("auto:"+old).remove("identity:"+old).remove("failed:"+old).remove("attempt:"+old).remove("due:"+old).remove("pause:"+old);}for(String id:s){e.remove("failed:"+id).remove("attempt:"+id).remove("due:"+id).remove("pause:"+id).remove("auto:"+id).putString("identity:"+id,identity(c,id));}
        e.putInt("mode",Math.max(0,Math.min(2,j.optInt("mode",1))));int d=j.optInt("days",30),m=j.optInt("mb",10);e.putInt("days",d==0||d==7||d==90?d:30).putInt("mb",m==5||m==20||m==50?m:10);
        e.putInt("theme",Math.max(0,Math.min(2,j.optInt("theme",0))));e.putString("language",j.optString("language","system"));e.putString("brand",j.optString("brand","auto"));e.apply();
    }
}
