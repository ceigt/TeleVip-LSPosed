package com.my.televip.application;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.my.televip.logging.Logger;

public class AndroidUtilities {

    public static volatile float density = 1;

    public static volatile Handler applicationHandler;

    public static void runOnUIThread(Runnable runnable) {
        if (runnable == null) return;
        Handler handler = applicationHandler;
        if (handler == null) {
            handler = new Handler(Looper.getMainLooper());
            applicationHandler = handler;
        }
        handler.post(runnable);
    }

    public static void init() {
        try {
            Context context = ApplicationLoaderHook.getApplicationContext();
            if (applicationHandler == null) {
                applicationHandler = new Handler(context != null ? context.getMainLooper() : Looper.getMainLooper());
            }
            if (context != null) {
                density = context.getResources().getDisplayMetrics().density;
            }
        } catch (Throwable e) {
            Logger.e(e);
        }
    }

    public static int dp(float value) {
        if (value == 0) {
            return 0;
        }
        return (int) Math.ceil(density * value);
    }

}
