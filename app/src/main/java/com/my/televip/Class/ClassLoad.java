package com.my.televip.Class;

import com.my.televip.Clients.ClientManager;
import com.my.televip.logging.Logger;
import com.my.televip.obfuscate.Obfuscate;
import com.my.televip.obfuscate.RuntimeMappings;
import com.my.televip.utils.Utils;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import com.my.televip.diagnostics.HookHealth;

import com.my.televip.compat.XposedHelpers;

public class ClassLoad {

    private static final Object MISSING = new Object();
    private static final Map<ClassLoader, ConcurrentHashMap<String, Object>> cache = new WeakHashMap<>();
    private static volatile ClassLoader primaryLoader;
    private static volatile Object primaryMapping;
    private static final ConcurrentHashMap<String, Object> primaryCache = new ConcurrentHashMap<>();

    public static Class<?> getClass(String name) {
        return getClass(name, Utils.classLoader, true);
    }

    public static Class<?> getClass(String name, ClassLoader classLoader) {
        return getClass(name, classLoader, true);
    }

    public static Class<?> getClass(String name, ClassLoader classLoader, boolean log) {
        if (name == null || classLoader == null) return null;
        String resolved = Obfuscate.getClassName(name);
        Object currentMapping = RuntimeMappings.active();
        ConcurrentHashMap<String, Object> loaderCache;

        if (classLoader == Utils.classLoader) {
            if (primaryLoader != classLoader || primaryMapping != currentMapping) {
                synchronized (cache) {
                    if (primaryLoader != classLoader || primaryMapping != currentMapping) {
                        primaryCache.clear();
                        primaryLoader = classLoader;
                        primaryMapping = currentMapping;
                    }
                }
            }
            loaderCache = primaryCache;
        } else {
            synchronized (cache) {
                loaderCache = cache.get(classLoader);
                if (loaderCache == null) {
                    loaderCache = new ConcurrentHashMap<>();
                    cache.put(classLoader, loaderCache);
                }
            }
        }

        Object cached = loaderCache.get(resolved);
        if (cached == MISSING) {
            return null;
        }
        if (cached instanceof Class<?>) {
            return (Class<?>) cached;
        }
        if (cached instanceof WeakReference<?>) {
            Class<?> ref = ((WeakReference<Class<?>>) cached).get();
            if (ref != null) return ref;
        }

        try {
            Class<?> cls = XposedHelpers.findClassIfExists(
                    resolved,
                    classLoader
            );

            if (cls != null) {
                loaderCache.put(resolved, classLoader == Utils.classLoader ? cls : new WeakReference<>(cls));
            } else {
                if (RuntimeMappings.isReady()) {
                    Object prior = loaderCache.putIfAbsent(resolved, MISSING);
                    if (prior == MISSING) return null;
                }
                if (log) {
                    HookHealth.missingClass(name);
                    if ((ClientManager.is(ClientManager.Client.Nagram) || ClientManager.is(ClientManager.Client.Momogram) || ClientManager.is(ClientManager.Client.Nekogram)) && name.equals(ClassNames.DRAWABLE))
                        return null;

                    if (name.equals(resolved)) {
                        Logger.w("Not found " + name + " " + Utils.issue);
                    } else {
                        Logger.w("Not found " + name + ", " + resolved + " " + Utils.issue);
                    }
                }
            }

            return cls;

        } catch (Throwable e) {
            Logger.e(e);
            return null;
        }
    }

}
