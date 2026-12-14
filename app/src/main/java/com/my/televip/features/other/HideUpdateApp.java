package com.my.televip.features.other;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import com.my.televip.Class.ClassNames;
import com.my.televip.Class.ClassLoad;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.application.ApplicationLoaderHook;
import com.my.televip.hooks.HMethod;
import com.my.televip.hooks.HookInstallation;
import com.my.televip.logging.Logger;
import com.my.televip.obfuscate.ArgsResolver;
import com.my.televip.obfuscate.Obfuscate;
import com.my.televip.obfuscate.RuntimeMappings;
import com.my.televip.compat.XposedHelpers;
import com.my.televip.base.BaseMethodHook;

public class HideUpdateApp {

    public static volatile boolean isEnable = false;

    private static boolean enabled() {
        return ConfigManager.hideUpdateApp != null && ConfigManager.hideUpdateApp.isEnable();
    }

    public static synchronized void init() {
        try (HookInstallation attempt = HookInstallation.begin()) {
            if (!isEnable) {

                Context context = ApplicationLoaderHook.getApplicationContext();
                if (context != null) {
                    SharedPreferences preferences = context.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
                    preferences.edit()
                            .remove("appUpdate")
                            .remove("appUpdateCheckTime")
                            .remove("appUpdateBuild")
                            .apply();
                }

                if (attempt.require(ClassLoad.getClass(ClassNames.SHARED_CONFIG))) {
                    if (RuntimeMappings.active().resolveField("SharedConfig", "pendingAppUpdate") != null) {
                        clearPending();
                        HMethod.hookMethod(ClassLoad.getClass(ClassNames.SHARED_CONFIG),
                                Obfuscate.getMethodName("SharedConfig", "loadConfig"), new BaseMethodHook() {
                                    @Override protected void afterMethod(MethodHookParam param) {
                                        if (enabled()) clearPending();
                                    }
                                });
                    }

                    if (RuntimeMappings.active().resolveMethod("SharedConfig", "setNewAppVersionAvailable") != null) HMethod.hookMethod(
                            ClassLoad.getClass(ClassNames.SHARED_CONFIG),
                            Obfuscate.getMethodName("SharedConfig", "setNewAppVersionAvailable"),
                            ArgsResolver.merge("setNewAppVersionAvailable", new Class[]{ClassLoad.getClass(ClassNames.TL_HELP_APP_UPDATE)}, new BaseMethodHook() {
                                @Override
                                protected void beforeMethod(MethodHookParam param) {
                                    if (enabled()) param.setResult(false);
                                }
                            }));

                    if (RuntimeMappings.active().resolveMethod("SharedConfig", "isAppUpdateAvailable") != null) HMethod.hookMethod(
                            ClassLoad.getClass(ClassNames.SHARED_CONFIG),
                            Obfuscate.getMethodName("SharedConfig", "isAppUpdateAvailable"), new BaseMethodHook() {
                                @Override
                                protected void beforeMethod(MethodHookParam param) {
                                    if (enabled()) param.setResult(false);
                                }
                            });
                }
                isEnable = attempt.isComplete();
            }
        } catch (Throwable t){
            Logger.e(t);
        }
    }
    private static void clearPending() {
        XposedHelpers.setStaticObjectField(ClassLoad.getClass(ClassNames.SHARED_CONFIG),
                Obfuscate.getFieldName("SharedConfig", "pendingAppUpdate"), null);
    }
}
