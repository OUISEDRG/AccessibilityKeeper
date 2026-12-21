package com.terence.accessibilitykeeper;
public class GrantWorker extends IGrant.Stub {
    public GrantWorker(){}
    @Override public boolean grant(int userId){
        int caller=android.os.Binder.getCallingUid();if(android.os.Process.myUid()!=2000||caller<10000||userId!=caller/100000||userId<0||userId>999)return false;
        try {java.lang.Process p=new ProcessBuilder("/system/bin/pm","grant","--user",String.valueOf(userId),"io.github.ouisedrg.accessibilitykeeper","android.permission.WRITE_SECURE_SETTINGS").redirectErrorStream(true).start();
            try(java.io.InputStream in=p.getInputStream()){byte[] b=new byte[256];while(in.read(b)!=-1){}}
            return p.waitFor()==0;
        }catch(Exception e){return false;}
    }
}
