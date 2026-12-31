package com.my.televip.features.telegram;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import com.my.televip.Configs.ConfigPreferences;
import com.my.televip.application.ApplicationLoaderHook;
import com.my.televip.base.BaseMethodHook;
import com.my.televip.hooks.HMethod;
import com.my.televip.hooks.HookInstallation;
import com.my.televip.language.Translator;
import com.my.televip.logging.Logger;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public final class TelegramIdentity {
    private static volatile boolean earlyInstalled;
    private static volatile boolean identityLoaded;
    private static ApiIdentity identity;
    private TelegramIdentity() {}

    public static synchronized void installEarly(ClassLoader loader) {
        if (earlyInstalled) return;
        try (HookInstallation attempt = HookInstallation.begin()) {
            Class<?> manager = Class.forName("org.telegram.tgnet.ConnectionsManager", false, loader);
            Method nativeInit = manager.getDeclaredMethod("native_init",
                    int.class, int.class, int.class, int.class, String.class,
                    String.class, String.class, String.class, String.class, String.class, String.class,
                    String.class, String.class, String.class, String.class, int.class, long.class,
                    boolean.class, boolean.class, boolean.class, int.class, int.class);
            if (nativeInit.getReturnType() != void.class || !Modifier.isStatic(nativeInit.getModifiers())) {
                throw new NoSuchMethodException("Unexpected native_init");
            }
            Class<?> stream = Class.forName("org.telegram.tgnet.OutputSerializedData", false, loader);
            com.my.televip.obfuscate.resolve.Mapping mapping = com.my.televip.obfuscate.RuntimeMappings.active();
            hookSerializer(loader, stream, mapped(mapping, "org.telegram.tgnet.TLRPC$TL_auth_sendCode"));
            hookSerializer(loader, stream, mapped(mapping, "org.telegram.tgnet.tl.TL_account$initPasskeyLogin"));
            HMethod.hookMethod(nativeInit, new BaseMethodHook() {
                @Override protected void beforeMethod(MethodHookParam call) {
                    ApiIdentity configured = currentIdentity();
                    if (configured != null) call.args[3] = configured.id;
                }
            });
            earlyInstalled = attempt.isComplete();
        } catch (Throwable error) { Logger.e(error); }
    }

    private static String mapped(com.my.televip.obfuscate.resolve.Mapping mapping, String source) {
        String name = mapping.resolveClass(source);
        return name == null ? source : name;
    }

    private static void hookSerializer(ClassLoader loader, Class<?> stream, String name)
            throws ReflectiveOperationException {
        Class<?> request = Class.forName(name, false, loader);
        Field id = request.getDeclaredField("api_id");
        Field hash = request.getDeclaredField("api_hash");
        ApiIdentity.requireRequestFields(id, hash);
        id.setAccessible(true);
        hash.setAccessible(true);
        Method serialize = request.getDeclaredMethod("serializeToStream", stream);
        if (serialize.getReturnType() != void.class || Modifier.isStatic(serialize.getModifiers())) {
            throw new NoSuchMethodException("Unexpected auth serializer");
        }
        HMethod.hookMethod(serialize, new BaseMethodHook() {
            @Override protected void beforeMethod(MethodHookParam call) throws IllegalAccessException {
                ApiIdentity configured = currentIdentity();
                if (configured != null) configured.apply(call.thisObject, id, hash);
            }
        });
    }

    private static ApiIdentity currentIdentity() {
        if (!earlyInstalled) return null;
        if (!identityLoaded) loadIdentity();
        return identity;
    }

    private static synchronized void loadIdentity() {
        if (identityLoaded) return;
        Context context = ApplicationLoaderHook.getApplicationContext();
        if (context == null) return;
        // Both native initialization and auth serialization use the same restart-scoped snapshot.
        identity = ApiIdentity.configured(ConfigPreferences.forContext(context).getAll());
        identityLoaded = true;
    }
    public static void configure(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        LinearLayout view = new LinearLayout(activity);
        view.setOrientation(LinearLayout.VERTICAL);
        EditText id = new EditText(activity), hash = new EditText(activity);
        id.setHint("API ID");
        id.setInputType(InputType.TYPE_CLASS_NUMBER);
        id.setSingleLine(true);
        hash.setHint("API Hash");
        hash.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        hash.setSingleLine(true);
        hash.setSaveEnabled(false);
        hash.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        id.setText(ConfigPreferences.getString(ApiIdentity.ID));
        hash.setText(ConfigPreferences.getString(ApiIdentity.HASH));
        view.addView(id); view.addView(hash);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(Translator.get("ConfigureApiIdentity")).setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String apiId = id.getText().toString().trim(), apiHash = hash.getText().toString().trim();
            if (!ApiIdentity.valid(apiId, apiHash)) {
                id.setError(Translator.get("InvalidApiIdentity"));
                return;
            }
            ConfigPreferences.forContext(activity).edit().putString(ApiIdentity.ID, apiId)
                    .putString(ApiIdentity.HASH, apiHash).apply();
            Toast.makeText(activity, Translator.get("RestartForIdentity"), Toast.LENGTH_LONG).show();
            dialog.dismiss();
        }));
        dialog.show();
    }
}
