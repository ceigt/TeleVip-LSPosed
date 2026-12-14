package com.my.televip.obfuscate;
public final class RuntimeMappings {public static boolean isReady(){return true;} public static String summary(){return "injected privacy failure";}
public static void prefetch(String s,ClassLoader l){} public static void prefetch(String s,java.io.File a,java.io.File b){} public static void whenReady(android.content.Context c,Runnable r){r.run();}
private static final RuntimeMappings active = new RuntimeMappings();
public static RuntimeMappings active(){return active;}
public String resolveField(String owner,String field){return null;}
}
