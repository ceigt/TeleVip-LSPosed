package com.my.televip.features.telegram;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Map;

public final class ApiIdentity {
    public static final String ENABLED = "CustomApiIdentity";
    public static final String ID = "TelegramApiId";
    public static final String HASH = "TelegramApiHash";

    public final int id;
    private final String hash;

    private ApiIdentity(int id, String hash) {
        this.id = id;
        this.hash = hash;
    }

    public static ApiIdentity configured(Map<String, ?> values) {
        if (!Boolean.TRUE.equals(values.get(ENABLED))) return null;
        Object id = values.get(ID), hash = values.get(HASH);
        if (!(id instanceof String) || !(hash instanceof String) || !valid((String) id, (String) hash)) return null;
        return new ApiIdentity(Integer.parseInt((String) id), (String) hash);
    }

    public static boolean valid(String id, String hash) {
        try {
            return id != null && id.matches("[0-9]{1,10}") && Integer.parseInt(id) > 0
                    && hash != null && hash.matches("[0-9a-fA-F]{32}");
        } catch (NumberFormatException invalid) { return false; }
    }
    static void requireRequestFields(Field idField, Field hashField) {
        if (idField.getType() != int.class || hashField.getType() != String.class
                || Modifier.isStatic(idField.getModifiers()) || Modifier.isStatic(hashField.getModifiers())
                || Modifier.isFinal(idField.getModifiers()) || Modifier.isFinal(hashField.getModifiers())) {
            throw new IllegalArgumentException("Unexpected API identity fields");
        }
    }

    public void apply(Object target, Field idField, Field hashField) throws IllegalAccessException {
        requireRequestFields(idField, hashField);
        int originalId = idField.getInt(target);
        hashField.get(target);
        idField.setInt(target, id);
        try {
            hashField.set(target, hash);
        } catch (IllegalAccessException | RuntimeException failure) {
            try { idField.setInt(target, originalId); }
            catch (IllegalAccessException | RuntimeException rollback) { failure.addSuppressed(rollback); }
            throw failure;
        }
    }

}
