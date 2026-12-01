package com.my.televip.features.connections;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

public final class DownloadTuning {
    private static final int MIB = 1024 * 1024;
    static final int NATIVE_SLOTS = 2;
    static final int ROTATION_SLOTS = 4;

    private DownloadTuning() {}

    public static void writeCounter(Field field, Object operation, int value) throws IllegalAccessException {
        int flags = field.getModifiers();
        if (Modifier.isStatic(flags) || Modifier.isFinal(flags)) {
            throw new IllegalArgumentException("Download counter is not mutable");
        }
        if (field.getType() == int.class) {
            field.setInt(operation, value);
        } else if (field.getType() == byte.class && value >= 0 && value <= Byte.MAX_VALUE) {
            field.setByte(operation, (byte) value);
        } else {
            throw new IllegalArgumentException("Unsupported download counter type or value");
        }
    }

    public static boolean widenConnections(int connectionType, boolean nativeBudget, boolean forceSmall,
            boolean story, long bytes, int slots, int chunk, int requests) {
        return connectionType == -1 && nativeBudget && !forceSmall && !story && bytes >= 32L * MIB
                && slots == NATIVE_SLOTS && (chunk == MIB / 8 || chunk == MIB / 2)
                && (long) chunk * requests == 2L * MIB;
    }
}
