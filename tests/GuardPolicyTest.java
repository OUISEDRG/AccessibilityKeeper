package com.terence.accessibilitykeeper;
public class GuardPolicyTest {
 static void check(boolean v){if(!v)throw new AssertionError();}
 public static void main(String[] args){
   check(GuardPolicy.interval(0,true)==120);check(GuardPolicy.interval(0,false)==300);
   check(GuardPolicy.interval(1,true)==60);check(GuardPolicy.interval(1,false)==180);
   check(GuardPolicy.interval(2,true)==15);check(GuardPolicy.interval(2,false)==60);
   check(GuardPolicy.delayAfter(1)==30000);check(GuardPolicy.delayAfter(2)==120000);
   check(GuardPolicy.canRepair(true,false,true,true,true,true,true,0));
   check(!GuardPolicy.canRepair(false,false,true,true,true,true,true,0));
   check(!GuardPolicy.canRepair(true,true,true,true,true,true,true,0));
   check(!GuardPolicy.canRepair(true,false,false,true,true,true,true,0));
   check(!GuardPolicy.canRepair(true,false,true,false,true,true,true,0));
   check(!GuardPolicy.canRepair(true,false,true,true,false,true,true,0));
   check(!GuardPolicy.canRepair(true,false,true,true,true,false,true,0));
   check(!GuardPolicy.canRepair(true,false,true,true,true,true,false,0));
   check(!GuardPolicy.canRepair(true,false,true,true,true,true,true,3));
   check(GuardPolicy.classifyServiceState(false,true,true,true,true)==GuardPolicy.SERVICE_MISSING);
   check(GuardPolicy.classifyServiceState(true,false,true,true,true)==GuardPolicy.SERVICE_GLOBAL_OFF);
   check(GuardPolicy.classifyServiceState(true,true,false,true,true)==GuardPolicy.SERVICE_DISABLED);
   check(GuardPolicy.classifyServiceState(true,true,true,true,true)==GuardPolicy.SERVICE_CONNECTED);
   check(GuardPolicy.classifyServiceState(true,true,true,true,false)==GuardPolicy.SERVICE_ENABLED_NOT_CONNECTED);
   check(GuardPolicy.classifyServiceState(true,true,true,false,false)==GuardPolicy.SERVICE_CONNECTION_UNREADABLE);
   System.out.println("PASS: 23 policy assertions");
 }
}
