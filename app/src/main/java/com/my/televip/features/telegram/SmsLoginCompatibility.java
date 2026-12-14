package com.my.televip.features.telegram;

import android.os.Bundle;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.base.BaseMethodHook;
import com.my.televip.hooks.HMethod;
import com.my.televip.hooks.HookInstallation;
import com.my.televip.logging.Logger;
import com.my.televip.features.other.BooleanFieldScope;
import java.lang.reflect.Field;
import java.util.ArrayDeque;

public final class SmsLoginCompatibility {
    private static volatile boolean installed;
    private static final ThreadLocal<ArrayDeque<Boolean>> feeScope = new ThreadLocal<>();
    private static final BooleanFieldScope firebase = new BooleanFieldScope();
    private SmsLoginCompatibility() {}

    private static boolean hasFeeParams(Object[] args) {
        if (args == null || args.length < 1 || !(args[0] instanceof Bundle)) return false;
        Bundle bundle = (Bundle) args[0];
        String currency = bundle.getString("currency");
        if (currency == null || currency.isEmpty()) return false;
        Object amount = bundle.get("amount");
        return amount instanceof Number && ((Number) amount).longValue() > 0L;
    }

    public static synchronized void init() {
        if (installed) return;
        try (HookInstallation attempt = HookInstallation.begin()) {
            Field allowFirebase = Host.field("TLRPC$TL_codeSettings", "allow_firebase");
            java.lang.reflect.Method feePage = Host.method("SmsFeeView", "setParams", 2);
            if (!com.my.televip.compat.XposedBridge.deoptimize(feePage))
                throw new IllegalStateException("Cannot prepare SMS invoice caller");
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
            HMethod.hookMethod(feePage, new BaseMethodHook() {
                @Override protected void beforeMethod(MethodHookParam call) {
                    ArrayDeque<Boolean> stack = feeScope.get();
                    if (stack == null) {
                        stack = new ArrayDeque<>(2);
                        feeScope.set(stack);
                    }
                    stack.push(hasFeeParams(call.args));
                }
                @Override protected void afterMethod(MethodHookParam call) {
                    ArrayDeque<Boolean> stack = feeScope.get();
                    if (stack == null || stack.isEmpty()) {
                        feeScope.remove();
                        return;
                    }
                    stack.pop();
                    if (stack.isEmpty()) feeScope.remove();
                }
            });
            HMethod.hookMethod(Host.method("BuildVars", "useInvoiceBilling", 0), new BaseMethodHook() {
                @Override protected void beforeMethod(MethodHookParam call) {
                    ArrayDeque<Boolean> stack = feeScope.get();
                    if (stack != null && Boolean.TRUE.equals(stack.peek())
                            && installed && Host.enabled(ConfigManager.smsLoginCompatibility))
                        call.setResult(true);
                }
            });
            installed = attempt.isComplete();
        } catch (Throwable error) { Logger.e(error); }
    }
}
