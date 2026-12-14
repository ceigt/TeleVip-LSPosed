package com.my.televip.Configs;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import com.my.televip.application.ApplicationLoaderHook;
import com.my.televip.logging.Logger;

public class ConfigPreferences {

    private static volatile SharedPreferences sharedPreferences;


    public static void init(){
        android.content.Context context = ApplicationLoaderHook.getApplicationContext();
        if (context != null) sharedPreferences = forContext(context);
    }

    private static SharedPreferences prefs() {
        SharedPreferences current = sharedPreferences;
        if (current == null) {
            init();
            current = sharedPreferences;
        }
        return current;
    }

    public static SharedPreferences forContext(Context context) {
        return context.getSharedPreferences("TeleVip", Activity.MODE_PRIVATE);
    }

    public static boolean contains(String key) {
        SharedPreferences prefs = prefs();
        return prefs != null && prefs.contains(key);
    }

    public static boolean getBoolean(String key) {
        SharedPreferences prefs = prefs();
        if (prefs == null) return false;
        try {
            return prefs.getBoolean(key, false);
        } catch (ClassCastException e) {
            prefs.edit().remove(key).apply();
            return false;
        }
    }

    public static void putBoolean(String key, boolean b) {
        SharedPreferences prefs = prefs();
        if (prefs == null) return;
        prefs.edit().putBoolean(key, b).apply();
    }
    public static int getInt(String key) {
        SharedPreferences prefs = prefs();
        if (prefs == null) return 0;
        try {
            return prefs.getInt(key, 0);
        } catch (ClassCastException e) {
            prefs.edit().remove(key).apply();
            return 0;
        }
    }

    public static void putInt(String key, int var) {
        SharedPreferences prefs = prefs();
        if (prefs == null) return;
        prefs.edit().putInt(key, var).apply();
    }

    public static String getString(String key) {
        SharedPreferences prefs = prefs();
        if (prefs == null) return null;
        try {
            return prefs.getString(key, null);
        } catch (ClassCastException e) {
            prefs.edit().remove(key).apply();
            return null;
        }
    }

    public static void putString(String key, String v) {
        SharedPreferences prefs = prefs();
        if (prefs == null) return;
        prefs.edit().putString(key, v).apply();
    }

    public static void remove(String key){
        try {
            SharedPreferences prefs = prefs();
            if (key == null || prefs == null) return;
            prefs.edit().remove(key).apply();
        } catch (Throwable t){
            Logger.e(t);
        }
    }

}
