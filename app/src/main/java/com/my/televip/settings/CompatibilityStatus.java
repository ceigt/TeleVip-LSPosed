package com.my.televip.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.res.Configuration;
import android.view.ContextThemeWrapper;
import com.my.televip.Database.LocalStateStore;
import com.my.televip.Database.MessageDatabase;
import com.my.televip.application.AndroidUtilities;
import com.my.televip.diagnostics.HookHealth;
import com.my.televip.diagnostics.PrivacyStatus;
import com.my.televip.features.messages.LocalData;
import com.my.televip.features.messages.SaveEditsHistory;
import com.my.televip.language.Translator;
import com.my.televip.obfuscate.RuntimeMappings;
import com.my.televip.virtuals.messenger.UserConfig;
import java.io.FileInputStream;
import java.security.MessageDigest;
import java.util.Locale;

/** Local evidence only. No upload, network request or claim of server-side testing. */
public final class CompatibilityStatus {
    private CompatibilityStatus() {}
    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        boolean dark = (activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        Context ui = new ContextThemeWrapper(activity, dark
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
        AlertDialog dialog = new AlertDialog.Builder(ui)
                .setTitle(Translator.get("CompatibilityStatus"))
                .setMessage(Translator.get("CheckingCompatibility"))
                .setPositiveButton(android.R.string.ok, null).show();
        String hooks = HookHealth.report();
        String privacy = PrivacyStatus.hasIssues() ? PrivacyStatus.warning() : Translator.get("NoPrivacyHookIssue");
        Thread worker = new Thread(() -> {
            String text;
            try {
                PackageInfo host = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
                String digestHex = RuntimeMappings.apkDigest();
                if (digestHex == null || digestHex.isEmpty()) {
                    MessageDigest digest = MessageDigest.getInstance("SHA-256");
                    try (FileInputStream in = new FileInputStream(activity.getApplicationInfo().sourceDir)) {
                        byte[] buffer = new byte[65536]; int n;
                        while ((n = in.read(buffer)) != -1) digest.update(buffer, 0, n);
                    }
                    StringBuilder hash = new StringBuilder(64);
                    for (byte b : digest.digest()) hash.append(String.format(Locale.ROOT, "%02x", b & 255));
                    digestHex = hash.toString();
                }
                String expected = com.my.televip.BuildConfig.VERIFIED_PLAY_SHA256;
                boolean verified = "org.telegram.messenger".equals(activity.getPackageName())
                        && expected != null && !expected.isEmpty()
                        && expected.equalsIgnoreCase(digestHex);
                StringBuilder storageSummary = new StringBuilder();
                try {
                    long account = UserConfig.getUserConfig().getClientUserId();
                    LocalStateStore.Usage archive = LocalData.store().usage(account);
                    storageSummary.append("\n\n").append(Translator.get("ArchiveUsage",
                            archive.accountEntries,
                            String.format(Locale.US, "%.2f", archive.accountBytes / (1024.0 * 1024.0)),
                            archive.totalEntries,
                            archive.maxEntries,
                            String.format(Locale.US, "%.2f", archive.totalBytes / (1024.0 * 1024.0)),
                            String.format(Locale.US, "%.2f", archive.maxBytes / (1024.0 * 1024.0))));
                    MessageDatabase.HistoryUsage history = SaveEditsHistory.usage(account);
                    storageSummary.append("\n").append(Translator.get("EditHistoryUsage",
                            history.accountRows,
                            history.totalRows,
                            history.legacyRows,
                            String.format(Locale.US, "%.2f", history.fileBytes / (1024.0 * 1024.0))));
                } catch (Throwable ignored) {}
                text = "Telegram " + host.versionName + " (" + (android.os.Build.VERSION.SDK_INT >= 28 ? host.getLongVersionCode() : host.versionCode) + ")\nTeleVip " + com.my.televip.BuildConfig.VERSION_NAME
                        + "\n\n" + Translator.get(verified ? "VerifiedApkChecks" : "UnknownApkChecks")
                        + "\n\n" + hooks + "\n\n" + privacy
                        + (LocalData.lastIssue == null ? "" : "\n\n" + Translator.get(LocalData.lastIssue))
                        + storageSummary
                        + "\n\n" + Translator.get("CompatibilityLimits");
            } catch (Exception error) { text = Translator.get("UnknownApkChecks") + "\n\n" + hooks; }
            String result = text;
            AndroidUtilities.runOnUIThread(() -> {
                if (!activity.isFinishing() && !activity.isDestroyed() && dialog.isShowing()) dialog.setMessage(result);
            });
        }, "TeleVip-CompatCheck");
        worker.setDaemon(true);
        worker.start();
    }
}
