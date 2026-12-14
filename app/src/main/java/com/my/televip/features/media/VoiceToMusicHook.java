package com.my.televip.features.media;


import com.my.televip.Class.ClassLoad;
import com.my.televip.Class.ClassNames;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.base.BaseMethodHook;
import com.my.televip.compat.ReflectionLookup;
import com.my.televip.hooks.HMethod;
import com.my.televip.hooks.HookInstallation;
import com.my.televip.logging.Logger;
import com.my.televip.obfuscate.ArgsResolver;
import com.my.televip.obfuscate.Obfuscate;
import java.lang.reflect.Method;
import java.util.ArrayList;

public class VoiceToMusicHook {

    public static volatile boolean isEnable = false;
    private static final ThreadLocal<Integer> menuScope = new ThreadLocal<>();

    private static boolean enabled() {
        return ConfigManager.enableVoiceMessageSaving != null && ConfigManager.enableVoiceMessageSaving.isEnable();
    }

    public static synchronized void init() {
        try (HookInstallation attempt = HookInstallation.begin()) {
            if (!isEnable) {
                Class<?> messageClass = ClassLoad.getClass(ClassNames.MESSAGE_OBJECT);
                Class<?> chatClass = ClassLoad.getClass(ClassNames.CHAT_ACTIVITY);
                if (!attempt.require(messageClass) || !attempt.require(chatClass)) return;

                Method isVoiceMethod = ReflectionLookup.exactMethod(
                        messageClass, Obfuscate.getMethodName("MessageObject", "isVoice"));
                BaseMethodHook scopeHook = new BaseMethodHook() {
                    @Override protected void beforeMethod(MethodHookParam param) {
                        if (!enabled()) return;
                        Integer depth = menuScope.get();
                        menuScope.set(depth == null ? 1 : depth + 1);
                    }
                    @Override protected void afterMethod(MethodHookParam param) {
                        Integer depth = menuScope.get();
                        if (depth == null) return;
                        if (depth <= 1) menuScope.remove();
                        else menuScope.set(depth - 1);
                    }
                };
                HMethod.hookMethod(ClassLoad.getClass(ClassNames.CHAT_ACTIVITY), Obfuscate.getMethodName("ChatActivity", "fillMessageMenu"),
                        ArgsResolver.merge("fillMessageMenu", new Class[]{ClassLoad.getClass(ClassNames.MESSAGE_OBJECT), ArrayList.class, ArrayList.class, ArrayList.class}, scopeHook));
                HMethod.hookMethod(ClassLoad.getClass(ClassNames.CHAT_ACTIVITY), Obfuscate.getMethodName("ChatActivity", "processSelectedOption"),
                        ArgsResolver.merge("processSelectedOption", new Class[]{int.class}, scopeHook));
                HMethod.hookMethod(messageClass, Obfuscate.getMethodName("MessageObject", "isMusic"), new BaseMethodHook() {
                    @Override
                    protected void beforeMethod(MethodHookParam param) {
                        if (menuScope.get() == null || !enabled()) return;
                        try {
                            if (Boolean.TRUE.equals(isVoiceMethod.invoke(param.thisObject))) {
                                param.setResult(true);
                            }
                        } catch (Throwable error) {
                            Logger.e(error);
                        }
                    }
                });
                isEnable = attempt.isComplete();
            }
        } catch (Throwable t) {
            Logger.e(t);
        }
    }

}
