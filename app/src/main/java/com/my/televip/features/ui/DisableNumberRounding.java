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
    private static volatile int numberArgIdx = -1;
    private static volatile int roundedArgIdx = -1;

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
                                    if (args == null) return;
                                    int nIdx = numberArgIdx;
                                    int rIdx = roundedArgIdx;
                                    int number = 0;
                                    int[] rounded = null;
                                    if (nIdx >= 0 && nIdx < args.length && args[nIdx] instanceof Integer) {
                                        number = (Integer) args[nIdx];
                                        if (rIdx >= 0 && rIdx < args.length && args[rIdx] instanceof int[]) {
                                            rounded = (int[]) args[rIdx];
                                        }
                                    } else {
                                        for (int i = 0; i < args.length; i++) {
                                            Object arg = args[i];
                                            if (arg instanceof int[]) {
                                                rounded = (int[]) arg;
                                                rIdx = i;
                                            } else if (arg instanceof Integer) {
                                                number = (Integer) arg;
                                                nIdx = i;
                                            }
                                        }
                                        numberArgIdx = nIdx;
                                        roundedArgIdx = rIdx;
                                    }
                                    if (rounded != null && rounded.length > 0) {
                                        rounded[0] = number;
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
