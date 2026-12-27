package com.my.televip.features.ui;

import com.my.televip.Class.ClassLoad;
import com.my.televip.Class.ClassNames;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.base.BaseMethodHook;
import com.my.televip.hooks.HMethod;
import com.my.televip.hooks.HookInstallation;
import com.my.televip.logging.Logger;
import com.my.televip.obfuscate.ArgsResolver;
import com.my.televip.obfuscate.Obfuscate;

public class DisableNumberRounding {

    public static volatile boolean isEnable = false;

    private static boolean enabled() {
        return ConfigManager.disableNumberRounding != null && ConfigManager.disableNumberRounding.isEnable();
    }

    public static synchronized void init() {
        try (HookInstallation attempt = HookInstallation.begin()) {
            if (!isEnable) {

                if (attempt.require(ClassLoad.getClass(ClassNames.LOCALE_CONTROLLER))) {
                    HMethod.hookMethod(ClassLoad.getClass(ClassNames.LOCALE_CONTROLLER), Obfuscate.getMethodName("LocaleController", "formatShortNumber"), ArgsResolver.merge("formatShortNumber", new Class[]{int.class, int[].class},
                            new BaseMethodHook() {
                                @Override
                                protected void beforeMethod(MethodHookParam param) {
                                    if (!enabled()) return;
                                    Object[] args = param.args;
                                    if (args == null || args.length != 2) return;
                                    // R8 can swap the arguments. A null output on one call says
                                    // nothing about whether the next caller needs the output.
                                    int index = args[0] instanceof Integer ? 0 : 1;
                                    if (!(args[index] instanceof Integer)) return;
                                    int number = (Integer) args[index];
                                    Object output = args[1 - index];
                                    if (output instanceof int[] && ((int[]) output).length > 0) {
                                        ((int[]) output)[0] = number;
                                    }
                                    param.setResult(String.valueOf(number));
                                }
                            }));
                }
                isEnable = attempt.isComplete();
            }
        } catch (Throwable t) {
            Logger.e(t);
        }
    }
}
