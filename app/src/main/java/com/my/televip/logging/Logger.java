package com.my.televip.logging;

import static com.my.televip.utils.Utils.pkgName;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import com.my.televip.application.ApplicationLoaderHook;
import com.my.televip.obfuscate.struct.ResolverRegistry;

import com.my.televip.compat.XposedBridge;

public class Logger {
    private static volatile String cachedVersion;

    public static void w(String text)
    {
        XposedBridge.log(Log.WARN, "[TeleVip] [Warning] pkgName: "+ pkgName + " " + text, null);
    }

    public static void l(String text)
    {
        XposedBridge.log(Log.INFO, "[TeleVip] pkgName: "+ pkgName +" " + text, null);
    }

    public static void e(String text)
    {
        XposedBridge.log(Log.ERROR, "[TeleVip] [Error] pkgName: " + pkgName + " " + text, null);
    }

    private static String hostVersion() {
        String version = cachedVersion;
        if (version != null) return version;
        try {
            Context context = ApplicationLoaderHook.getApplicationContext();
            if (context == null) return "unknown";
            PackageManager pm = context.getPackageManager();
            PackageInfo info = pm.getPackageInfo(context.getPackageName(), 0);
            long code = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
            version = "versionName: " + info.versionName + "\nversionCode: " + code;
            cachedVersion = version;
            return version;
        } catch (Throwable e) {
            return "versionName/versionCode: error retrieving";
        }
    }

    public static void e(Throwable throwable) {
        try {
            StringBuilder log = new StringBuilder();

            log.append("[TeleVip] [Error] pkgName: ").append(pkgName).append(" ").append(throwable).append("\n");
            Class<?> resolver = ResolverRegistry.getResolverClass();
            log.append("appName = ").append(resolver == null ? pkgName : resolver.getSimpleName()).append("\n");
            log.append(hostVersion()).append("\n");

            log.append("OS Version: ").append(Build.VERSION.RELEASE).append("\n");
            log.append("SDK: ").append(Build.VERSION.SDK_INT).append("\n");
            log.append("Manufacturer: ").append(Build.MANUFACTURER).append("\n");
            log.append("Model: ").append(Build.MODEL).append("\n");

            if (throwable != null) {
                log.append(Log.getStackTraceString(throwable));
            }

            XposedBridge.log(Log.ERROR, log.toString(), null);
        } catch (Throwable ignored) {}
    }

}
