package com.my.televip.compat;

import android.util.Log;
import java.lang.reflect.Executable;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;
import io.github.libxposed.api.XposedModule;
import com.my.televip.hooks.HookInstallation;
import com.my.televip.diagnostics.HookHealth;
import com.my.televip.logging.Logger;

/** Adapts existing feature callbacks to the API 102 interceptor chain. */
public final class XposedBridge {
    private static volatile XposedModule module;
    private static final Object[] EMPTY_ARGS = new Object[0];

    private XposedBridge() {}

    public static void setModule(XposedModule value) { module = value; }

    public static void log(String message) {
        log(Log.INFO, message, null);
    }

    public static void log(int priority, String message, Throwable tr) {
        XposedModule m = module;
        if (m != null) m.log(priority, "TeleVip", message, tr);
        else Log.println(priority, "TeleVip", tr == null ? message : message + '\n' + Log.getStackTraceString(tr));
    }

    public static boolean deoptimize(Executable target) {
        XposedModule m = module;
        return m != null && m.deoptimize(target);
    }

    public static boolean hookMethod(Executable executable, XC_MethodHook callback) {
        XposedModule m = module;
        if (m == null) throw new IllegalStateException("API 102 module not ready");
        return HookInstallation.install(executable, callback.getClass(), () -> m.hook(executable).intercept(chain -> {
            XC_MethodHook.MethodHookParam param = new XC_MethodHook.MethodHookParam();
            param.method = chain.getExecutable();
            param.thisObject = chain.getThisObject();
            java.util.List<Object> chainArgs = chain.getArgs();
            param.args = chainArgs.isEmpty() ? EMPTY_ARGS : chainArgs.toArray();
            try { callback.beforeHookedMethod(param); }
            catch (Throwable error) { Logger.e(error); }
            if (!param.isReturnEarly()) {
                try { param.setOriginalResult(chain.proceed(param.args)); }
                catch (Throwable error) { param.setOriginalThrowable(error); }
            }
            try { callback.afterHookedMethod(param); }
            catch (Throwable error) { Logger.e(error); }
            if (param.hasThrowable()) throw param.getThrowable();
            return param.getResult();
        }));
    }

    public static Set<Executable> hookAllMethods(Class<?> type, String name, XC_MethodHook callback) {
        Set<Executable> hooked = new HashSet<>();
        if (type == null || name == null) {
            HookInstallation.failure();
            HookHealth.missingMember((type == null ? "<null>" : type.getName()) + "#" + name);
            return hooked;
        }
        for (Method method : type.getDeclaredMethods()) {
            if (method.getName().equals(name)
                    && !Modifier.isAbstract(method.getModifiers())
                    && !method.isBridge() && !method.isSynthetic()) {
                if (hookMethod(method, callback)) HookHealth.resolved();
                hooked.add(method);
            }
        }
        if (hooked.isEmpty()) { HookInstallation.failure(); HookHealth.missingMember(type.getName() + "#" + name); }
        return hooked;
    }
}
