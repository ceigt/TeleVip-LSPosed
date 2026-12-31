package com.my.televip;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Handler;
import android.os.Looper;
import com.my.televip.application.ApplicationLoaderHook;
import android.os.Bundle;
import com.my.televip.Clients.ClientManager;
import com.my.televip.base.BaseMethodHook;
import com.my.televip.diagnostics.HookHealth;
import com.my.televip.diagnostics.PrivacyStatus;
import com.my.televip.hooks.HMethod;
import com.my.televip.logging.Logger;
import com.my.televip.obfuscate.RuntimeMappings;
import com.my.televip.obfuscate.BootstrapRequests;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.features.ghostMode.GhostMode;
import com.my.televip.utils.Utils;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MainHook {
    private static final AtomicBoolean attached = new AtomicBoolean();
    private boolean started, queued, backgroundStarted;
    private int mappingFailures;
    private int backgroundAttempts;
    private int attempts;
    private boolean retryScheduled;
    private final Handler ui = new Handler(Looper.getMainLooper());
    public void handleLoadPackage(String packageName, ClassLoader loader) {
        handleLoadPackage(packageName, loader, null);
    }
    public void handleLoadPackage(String packageName, ClassLoader loader, ApplicationInfo appInfo) {
        if (!ClientManager.containsPackage(packageName,loader) || !attached.compareAndSet(false,true)) return;
        Utils.classLoader=loader;Utils.pkgName=packageName;
        if ("org.telegram.messenger".equals(packageName)
                && com.my.televip.compat.XposedHelpers.findClassIfExists("org.telegram.tgnet.TLMethod", loader) == null)
            com.my.televip.features.telegram.TelegramIdentity.installEarly(loader);
        BootstrapRequests.install(loader);
        BootstrapRequests.startWatchdog();
        if (appInfo != null && appInfo.sourceDir != null && appInfo.dataDir != null) {
            RuntimeMappings.prefetch(packageName, new File(appInfo.sourceDir), new File(appInfo.dataDir, "cache"));
        } else {
            RuntimeMappings.prefetch(packageName, loader);
        }
        HMethod.hookMethod(Application.class,"attach",Context.class,new BaseMethodHook() {
            @Override protected void afterMethod(MethodHookParam param) {
                Context context = (Context)param.args[0];
                if (!packageName.equals(context.getPackageName())) return;
                ApplicationLoaderHook.setApplicationContext((Application)param.thisObject);
                BootstrapRequests.startWatchdog();
                // Run after the host Application.onCreate has finished, even without an Activity.
                new Handler(Looper.getMainLooper()).post(() -> queue(context));
            }
        });
        HMethod.hookMethod(Activity.class,"onActivityResult",int.class,int.class,android.content.Intent.class,new BaseMethodHook(){
            @Override protected void beforeMethod(MethodHookParam p){
                if(!com.my.televip.features.messages.ArchiveUi.hasPendingPicker())return;
                Activity activity=(Activity)p.thisObject;
                if(packageName.equals(activity.getPackageName())&&com.my.televip.features.messages.ArchiveUi.captureEarlyResult(activity,(int)p.args[0],(int)p.args[1],(android.content.Intent)p.args[2]))p.setResult(null);
            }
        });
        HMethod.hookMethod(Activity.class,"onCreate",Bundle.class,new BaseMethodHook() {
            @Override protected void beforeMethod(MethodHookParam param) {
                Activity activity=(Activity)param.thisObject;
                if(!packageName.equals(activity.getPackageName())) return;
                Utils.setCurrentActivity(activity);queue(activity);
            }
        });
        HMethod.hookMethod(Activity.class,"onResume",new BaseMethodHook() {
            @Override protected void afterMethod(MethodHookParam param) {
                Activity activity=(Activity)param.thisObject;
                if(packageName.equals(activity.getPackageName())) {Utils.setCurrentActivity(activity);queue(activity);PrivacyStatus.notifyActivity();}
            }
        });
    }
    private void queue(Context activity) {
        if (activity == null || queued || attempts >= 3 || started && privacyReady()) return;
        if (RuntimeMappings.isReady()) {
            if (mappingFailures > 0) PrivacyStatus.clear("mapping-start");
            start();
            return;
        }
        if (mappingFailures >= 3) { start(); return; }
        Context app = activity.getApplicationContext();
        if (app == null) app = activity;
        queued = true;
        try {
            if (RuntimeMappings.whenReady(app, () -> {
                queued = false;
                PrivacyStatus.clear("mapping-start");
                start();
            })) return;
        } catch (Throwable error) {
            Logger.e(error);
        }
        queued = false;
        PrivacyStatus.report("mapping-start", "Compatibility scanner unavailable");
        if (++mappingFailures < 3) retry();
        else start(); // Same real-name fallback as a failed scan. Never use a stale mapping.
    }
    private boolean privacyReady() {
        return ConfigManager.hideSeen != null && (!ConfigManager.isGhostMode() || GhostMode.isEnable);
    }
    private void retry() {
        if (retryScheduled) return;
        retryScheduled = true;
        ui.postDelayed(() -> {
            retryScheduled = false;
            queue(ApplicationLoaderHook.getApplicationContext());
        }, 1000);
    }
    private void start() {
        if ("org.telegram.messenger".equals(Utils.pkgName) && RuntimeMappings.isReady())
            com.my.televip.features.telegram.TelegramIdentity.installEarly(Utils.classLoader);
        if (started && privacyReady() || attempts >= 3) return;
        boolean background = Utils.getCurrentActivity() == null;
        if (background) {
            if (backgroundStarted && privacyReady() || backgroundAttempts >= 3) return;
            backgroundAttempts++;
            backgroundStarted = TeleVip.startBackgroundHooks();
        } else {
            attempts++;
            started = TeleVip.startHook();
        }
        boolean readyNow = privacyReady();
        if (readyNow) PrivacyStatus.clear("privacy-init");
        else PrivacyStatus.report("privacy-init", "Privacy initialization incomplete; selective fallback active");
        int usedAttempts = background ? backgroundAttempts : attempts;
        // Release held startup requests once privacy is ready or retries are exhausted.
        if (readyNow || usedAttempts >= 3) BootstrapRequests.release();
        boolean complete = background ? backgroundStarted && readyNow : started && readyNow;
        if (complete) {
            PrivacyStatus.clear("startup-timeout");
            if (!background) PrivacyStatus.clear("settings-init");
        } else {
            if (!background && !started) PrivacyStatus.report("settings-init", "Settings initialization incomplete; retrying");
            if (usedAttempts < 3) retry();
        }
        Logger.l((background ? "Background" : "Startup") + " ready=" + complete + "; " + RuntimeMappings.summary());
        HookHealth.logReport();
    }
}
