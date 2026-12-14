package com.my.televip.application;

import android.content.Context;

import com.my.televip.Class.ClassLoad;
import com.my.televip.Class.ClassNames;
import com.my.televip.obfuscate.Obfuscate;

import com.my.televip.compat.XposedHelpers;

public class ApplicationLoaderHook {

    private static volatile Context applicationContext;

    public static void setApplicationContext(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        applicationContext = app != null ? app : context;
    }

    public static Context getApplicationContext() {
        if (applicationContext == null) {
            Class<?> loaderClass = ClassLoad.getClass(ClassNames.APPLICATION_LOADER);
            if (loaderClass == null) return null;
            applicationContext = (Context) XposedHelpers.getStaticObjectField(
                    loaderClass,
                    Obfuscate.getFieldName("ApplicationLoader", "applicationContext")
            );
        }
        return applicationContext;
    }
}