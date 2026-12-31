package com.my.televip.features.ghostMode;

import com.my.televip.compat.XposedHelpers;
import com.my.televip.features.ui.AdResponseFilter;

/** Only for the primitive read receipts and requests whose constructors R8 stripped. */
public final class ProtocolObjects {
    private ProtocolObjects() {}
    private static final java.util.Map<Class<?>, AdResponseFilter.EmptyResponse> factories =
            new java.util.concurrent.ConcurrentHashMap<>();

    public static Object create(Class<?> type) {
        if (!type.isEnum() && type.getDeclaredConstructors().length != 0)
            return XposedHelpers.newInstance(type);
        try {
            if (type.isEnum()) {
                for (Object value : type.getEnumConstants()) {
                    if ("boolTrue".equals(((Enum<?>) value).name())
                            && XposedHelpers.getIntField(value, "constructor") == 0x997275b5) {
                        Class<?> wrapper = Class.forName("org.telegram.tgnet.TLEnumObject", false, type.getClassLoader());
                        return XposedHelpers.newInstance(wrapper, value);
                    }
                }
                throw new IllegalStateException("Boolean true enum not found");
            }
            AdResponseFilter.EmptyResponse factory = factories.get(type);
            if (factory == null) {
                factory = AdResponseFilter.emptyResponse(type);
                factories.put(type, factory);
            }
            return factory.create();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Protocol object unavailable", e);
        }
    }
}
