package com.my.televip.features.telegram;

import com.my.televip.Configs.ConfigManager;
import com.my.televip.base.BaseMethodHook;
import com.my.televip.hooks.HMethod;
import com.my.televip.hooks.HookInstallation;
import com.my.televip.logging.Logger;
import com.my.televip.features.other.BooleanFieldScope;
import java.lang.reflect.Field;

public final class SmsLoginCompatibility {
    private static volatile boolean installed;
    private static final ThreadLocal<Integer> feeScope = new ThreadLocal<>();
    private static final BooleanFieldScope firebase = new BooleanFieldScope();
    private SmsLoginCompatibility() {}
    public static synchronized void init() {
        if (installed) return;
        try (HookInstallation attempt = HookInstallation.begin()) {
            Field allowFirebase = Host.field("TLRPC$TL_codeSettings", "allow_firebase");
            HMethod.hookMethod(Host.method("TLRPC$TL_codeSettings", "serializeToStream", 1), new BaseMethodHook() {
                @Override protected void beforeMethod(MethodHookParam call) throws Exception {
                    firebase.enter(call);
                    if (installed && Host.enabled(ConfigManager.smsLoginCompatibility)) {
                        firebase.clear(call.thisObject, allowFirebase.getName());
                    }
                }
                @Override protected void afterMethod(MethodHookParam call) {
                    firebase.exit(call);
                }
            });
            java.lang.reflect.Method feePage = Host.method("SmsFeeView", "setParams", 2);
            if (!com.my.televip.compat.XposedBridge.deoptimize(feePage))
                throw new IllegalStateException("Cannot prepare SMS invoice caller");
            HMethod.hookMethod(feePage, new BaseMethodHook() {
                @Override protected void beforeMethod(MethodHookParam call) {
                    int depth = feeScope.get() == null ? 0 : feeScope.get();
                    feeScope.set(depth + 1);
                }
                @Override protected void afterMethod(MethodHookParam call) {
                    int depth = feeScope.get() == null ? 0 : feeScope.get();
                    if (depth <= 1) feeScope.remove(); else feeScope.set(depth - 1);
                }
            });
            HMethod.hookMethod(Host.method("BuildVars", "useInvoiceBilling", 0), new BaseMethodHook() {
                @Override protected void beforeMethod(MethodHookParam call) {
                    if (feeScope.get() != null && installed && Host.enabled(ConfigManager.smsLoginCompatibility))
                        call.setResult(true);
                }
            });
            installed = attempt.isComplete();
        } catch (Throwable error) { Logger.e(error); }
    }
}
