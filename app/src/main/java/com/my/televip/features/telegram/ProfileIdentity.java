package com.my.televip.features.telegram;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.compat.XposedHelpers;
import com.my.televip.language.Translator;
import com.my.televip.obfuscate.Obfuscate;
import com.my.televip.virtuals.ui.ProfileActivity;
import java.lang.reflect.Field;

public final class ProfileIdentity {
    private static volatile Field userPhoto;
    private static volatile Field photoDcId;

    private ProfileIdentity() {}
    public static int dc(Object fragment) throws ReflectiveOperationException {
        ProfileActivity profile = new ProfileActivity(fragment);
        long id = profile.getUserId();
        if (id <= 0) return 0;
        Object controller = XposedHelpers.callMethod(fragment,
                Obfuscate.getMethodName("BaseFragment", "getMessagesController"));
        if (controller == null) return 0;
        Object user = XposedHelpers.callMethod(controller,
                Obfuscate.getMethodName("MessagesController", "getUser"), Long.valueOf(id));
        if (user == null) return 0;
        Field photoField = userPhoto;
        if (photoField == null) {
            photoField = Host.field("TLRPC$User", "photo");
            userPhoto = photoField;
        }
        Object photo = photoField.get(user);
        if (photo != null) {
            Field dcField = photoDcId;
            if (dcField == null) {
                dcField = Host.field("TLRPC$UserProfilePhoto", "dc_id");
                photoDcId = dcField;
            }
            int dc = dcField.getInt(photo);
            if (dc > 0) return dc;
        }
        if (id != profile.getBaseFragment().getUserConfig().getClientUserId()) return 0;
        Object manager = XposedHelpers.callMethod(fragment,
                Obfuscate.getMethodName("BaseFragment", "getConnectionsManager"));
        if (manager == null) return 0;
        return (int) XposedHelpers.callMethod(manager,
                Obfuscate.getMethodName("ConnectionsManager", "getCurrentDatacenterId"));
    }
    public static boolean enabled() { return Host.enabled(ConfigManager.profileDc); }
    public static void copyMenu(Activity activity, String id, int dc) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String[] values = dc > 0 ? new String[]{id, String.valueOf(dc), "ID: " + id + ", DC: " + dc}
                : new String[]{id};
        String[] labels = dc > 0 ? new String[]{Translator.get("CopyUserId"),
                Translator.get("CopyDc") + " " + dc, Translator.get("CopyIdDc")}
                : new String[]{Translator.get("CopyUserId")};
        new AlertDialog.Builder(activity).setTitle("ID / DC").setItems(labels, (dialog, which) -> {
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("ID / DC", values[which]));
        }).show();
    }
}
