package com.my.televip.features.messages;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.Configuration;
import android.view.ContextThemeWrapper;
import android.widget.LinearLayout;
import com.my.televip.compat.XposedHelpers;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.my.televip.Class.ClassLoad;
import com.my.televip.Class.ClassNames;
import com.my.televip.Clients.ClientManager;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.Database.MessageDatabase;
import com.my.televip.Database.MessageDatabase.AccountSession;
import com.my.televip.base.BaseMethodHook;
import com.my.televip.calendar.ConverterCalendar;
import com.my.televip.hooks.HMethod;
import com.my.televip.language.Keys;
import com.my.televip.language.Translator;
import com.my.televip.logging.Logger;
import com.my.televip.messages.MessageStorage;
import com.my.televip.obfuscate.ArgsResolver;
import com.my.televip.obfuscate.Obfuscate;
import com.my.televip.application.AndroidUtilities;
import com.my.televip.application.ApplicationLoaderHook;
import com.my.televip.ui.ThemeColors;
import com.my.televip.utils.Utils;
import com.my.televip.virtuals.SQLite.SQLiteCursor;
import com.my.televip.virtuals.SQLite.SQLiteDatabase;
import com.my.televip.virtuals.SettingsIconResolver;
import com.my.televip.virtuals.messenger.MessageObject;
import com.my.televip.virtuals.messenger.MessagesStorage;
import com.my.televip.virtuals.messenger.UserConfig;
import com.my.televip.virtuals.tgnet.NativeByteBuffer;
import com.my.televip.virtuals.tgnet.TLRPC;
import com.my.televip.virtuals.ui.BaseFragment;
import com.my.televip.virtuals.ui.ChatActivity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SaveEditsHistory {
    private static final int HISTORY_OPTION = 8353847;
    private static MessageDatabase database;
    private static boolean cleanupHook, menuHook, clickHook, storageHook, localStorageHook;
    public static volatile boolean isEnable;

    /** Logout cleanup must remain installed even when history recording is disabled. */
    public static synchronized void initAccountCleanup() {
        if (database == null) {
            database = new MessageDatabase(ApplicationLoaderHook.getApplicationContext());
            MessageStorage.post(() -> database.getWritableDatabase());
        }
        if (!cleanupHook) {
            cleanupHook = HMethod.hookMethod(ClassLoad.getClass(ClassNames.USER_CONFIG),
                    Obfuscate.getMethodName("UserConfig", "clearConfig"), new BaseMethodHook() {
                        @Override protected void beforeMethod(MethodHookParam param) {
                            database.clearAccount(new UserConfig(param.thisObject).getClientUserId());
                        }
                    });
            if (cleanupHook) Logger.l("History logout cleanup installed");
        }
    }

    public static synchronized void init() {
        initAccountCleanup();
        boolean alreadyComplete = menuHook && clickHook && storageHook && localStorageHook && cleanupHook;
        if (!menuHook) menuHook = HMethod.hookMethod(ClassLoad.getClass(ClassNames.CHAT_ACTIVITY),
                Obfuscate.getMethodName("ChatActivity", "fillMessageMenu"),
                ArgsResolver.merge("fillMessageMenu", new Class[]{ClassLoad.getClass(ClassNames.MESSAGE_OBJECT),
                        ArrayList.class, ArrayList.class, ArrayList.class}, new BaseMethodHook() {
                    @Override protected void afterMethod(MethodHookParam param) {
                        if (!ConfigManager.saveEditsHistory.isEnable()) return;
                        ChatActivity chat = new ChatActivity(param.thisObject);
                        MessageObject selected = chat.getSelectedObject();
                        if (selected == null || selected.getMessageOwner() == null) return;
                        long dialogId = selected.getDialogId();
                        int messageId = selected.getMessageOwner().getId();
                        // Offer the action without touching SQLite on the UI thread.
                        if (dialogId == 0 || messageId <= 0) return;
                        int offset = ClientManager.is(ClientManager.Client.Telegraph) ? 1 : 0;
                        ArrayList<Integer> icons = (ArrayList<Integer>) param.args[1 + offset];
                        ArrayList<CharSequence> labels = (ArrayList<CharSequence>) param.args[2 + offset];
                        ArrayList<Integer> options = (ArrayList<Integer>) param.args[3 + offset];
                        if (options.contains(HISTORY_OPTION)) return;
                        labels.add(Translator.get(Keys.EditsHistory));
                        options.add(HISTORY_OPTION);
                        if (!ClientManager.is(ClientManager.Client.Nagram)) icons.add(SettingsIconResolver.getIconSettings());
                    }
                }));
        if (!clickHook) clickHook = HMethod.hookMethod(ClassLoad.getClass(ClassNames.CHAT_ACTIVITY),
                Obfuscate.getMethodName("ChatActivity", "processSelectedOption"),
                ArgsResolver.merge("processSelectedOption", new Class[]{int.class}, new BaseMethodHook() {
                    @Override protected void beforeMethod(MethodHookParam param) {
                        if (!ConfigManager.saveEditsHistory.isEnable() || (int) param.args[0] != HISTORY_OPTION) return;
                        ChatActivity chat = new ChatActivity(param.thisObject);
                        MessageObject selected = chat.getSelectedObject();
                        if (selected == null || selected.getMessageOwner() == null) return;
                        long dialogId = selected.getDialogId();
                        int messageId = selected.getMessageOwner().getId();
                        AccountSession session = database.session(
                                new BaseFragment(param.thisObject).getUserConfig().getClientUserId());
                        Activity activity = Utils.getCurrentActivity();
                        if (activity == null) return;
                        param.setResult(null);
                        try {
                            XposedHelpers.callMethod(param.thisObject,Obfuscate.getMethodName("ChatActivity","closeMessageMenu"),true);
                        } catch(Throwable error){Logger.e(error);}
                        MessageStorage.post(() -> {
                            List<MessageDatabase.Edit> edits = database.getHistory(session, dialogId, messageId, 50);
                            String history = formatHistory(edits);
                            AndroidUtilities.runOnUIThread(() -> {
                                try {
                                    if (!valid(activity, session) || !ConfigManager.saveEditsHistory.isEnable()
                                            || new BaseFragment(param.thisObject).getUserConfig().getClientUserId() != session.accountId) return;
                                    if (edits.isEmpty()) android.widget.Toast.makeText(activity, Translator.get("NoEditHistory"), android.widget.Toast.LENGTH_SHORT).show();
                                    else showHistory(activity, session, history);
                                } catch (Throwable error) { Logger.e(error); }
                            });
                        });
                    }
                }));
        if (!storageHook) storageHook = HMethod.hookMethod(ClassLoad.getClass(ClassNames.MESSAGES_STORAGE),
                Obfuscate.getMethodName("MessagesStorage", "putMessagesStored"),
                ArgsResolver.merge("putMessagesStored", new Class[]{ClassLoad.getClass(ClassNames.TL_MESSAGES_MESSAGES),
                        long.class, int.class, int.class, boolean.class, int.class, long.class}, new BaseMethodHook() {
                    @Override protected void beforeMethod(MethodHookParam param) {
                        if (!ConfigManager.saveEditsHistory.isEnable()) return;
                        boolean liveEdit = false;
                        Object incoming = null;
                        Class<?> batchType=ClassLoad.getClass(ClassNames.TL_MESSAGES_MESSAGES);
                        for(Object argument:param.args){
                            if(argument instanceof Integer && (int)argument==-2)liveEdit=true;
                            if(argument!=null && batchType.isInstance(argument))incoming=argument;
                        }
                        if (incoming == null) return;
                        MessagesStorage storage = new MessagesStorage(param.thisObject);
                        AccountSession session = database.session(storage.getAccountUserId());
                        if (!database.isCurrent(session)) return;
                        List<PendingEdit> pending = new ArrayList<>();
                        long capturedAt = System.currentTimeMillis();
                        for (Object item : new TLRPC.messages_Messages(incoming).getMessages()) {
                            TLRPC.Message message = new TLRPC.Message(item);
                            // History loads also carry edits made while this chat was closed/offline.
                            if (!liveEdit && (message.getFlags() & (1 << 15)) == 0) continue;
                            long dialogId = MessageObject.getDialogId(message);
                            if (message.getId() > 0 && dialogId != 0 && !isEphemeral(dialogId, message) && message.getMessage() != null)
                                pending.add(new PendingEdit(dialogId, message.getId(), message.getMessage(), capturedAt));
                        }
                        // This is the actual storage-queue body: the public enqueue wrapper can be inlined.
                        try { capturePreviousVersions(storage, session, pending); }
                        catch (Throwable error) { Logger.e(error); }
                    }
                }));
        if(!localStorageHook)localStorageHook=HMethod.hookMethod(ClassLoad.getClass(ClassNames.MESSAGES_STORAGE),
                Obfuscate.getMethodName("MessagesStorage","putLocalMessagesStored"),ArrayList.class,boolean.class,boolean.class,int.class,boolean.class,int.class,long.class,new BaseMethodHook(){
                    @Override protected void beforeMethod(MethodHookParam p){
                        if(!ConfigManager.saveEditsHistory.isEnable()||(int)p.args[5]!=0||p.args[0]==null)return;
                        MessagesStorage storage=new MessagesStorage(p.thisObject);AccountSession session=database.session(storage.getAccountUserId());
                        List<PendingEdit> pending=new ArrayList<>();long now=System.currentTimeMillis();
                        for(Object value:(ArrayList<?>)p.args[0]){
                            TLRPC.Message message=new TLRPC.Message(value);
                            int state=XposedHelpers.getIntField(value,Obfuscate.getFieldName("TLRPC$Message","send_state"));
                            if((message.getFlags()&(1<<15))==0&&state!=3)continue;
                            long dialog=MessageObject.getDialogId(message);
                            if(message.getId()>0&&dialog!=0&&!isEphemeral(dialog,message)&&message.getMessage()!=null)pending.add(new PendingEdit(dialog,message.getId(),message.getMessage(),now));
                        }
                        try{capturePreviousVersions(storage,session,pending);}catch(Throwable error){Logger.e(error);}
                    }
                });
        isEnable = menuHook && clickHook && storageHook && localStorageHook && cleanupHook;
        if (!alreadyComplete || !isEnable) {
            Logger.l("History hooks: menu=" + menuHook + ", click=" + clickHook
                    + ", storage=" + storageHook + ", local="+localStorageHook+", logout=" + cleanupHook);
        }
    }

    private static boolean isEphemeral(long dialogId, TLRPC.Message message) {
        if (LocalData.isEncryptedDialog(dialogId)) return true;
        Object raw = message == null ? null : message.get_Message();
        if (raw == null) return true;
        if (message.getTtl() != 0) return true;
        if (XposedHelpers.getIntField(raw, Obfuscate.getFieldName("TLRPC$Message", "ttl_period")) != 0) return true;
        Object media = XposedHelpers.getObjectField(raw, Obfuscate.getFieldName("TLRPC$Message", "media"));
        return media != null && XposedHelpers.getIntField(media, Obfuscate.getFieldName("TLRPC$MessageMedia", "ttl_seconds")) != 0;
    }

    private static void capturePreviousVersions(MessagesStorage storage, AccountSession session, List<PendingEdit> pending) {
        if (pending.isEmpty() || !database.isCurrent(session) || !ConfigManager.saveEditsHistory.isEnable()
                || storage.getAccountUserId() != session.accountId) return;
        SQLiteDatabase hostDb = storage.getDatabase();
        java.util.Map<Long, java.util.Map<Integer, PendingEdit>> byDialog = new java.util.LinkedHashMap<>();
        for (PendingEdit edit : pending) {
            if (LocalData.isEncryptedDialog(edit.dialogId)) continue;
            byDialog.computeIfAbsent(edit.dialogId, k -> new java.util.LinkedHashMap<>()).put(edit.messageId, edit);
        }
        List<MessageDatabase.CapturedEdit> captured = new ArrayList<>();
        for (java.util.Map.Entry<Long, java.util.Map<Integer, PendingEdit>> group : byDialog.entrySet()) {
            long dialogId = group.getKey();
            java.util.Map<Integer, PendingEdit> map = group.getValue();
            if (map.size() == 1) {
                PendingEdit edit = map.values().iterator().next();
                readRow(hostDb, session, dialogId, edit, captured);
                continue;
            }
            List<Integer> ids = new ArrayList<>(map.keySet());
            for (int offset = 0; offset < ids.size(); offset += 500) {
                int end = Math.min(ids.size(), offset + 500);
                StringBuilder in = new StringBuilder();
                for (int i = offset; i < end; i++) {
                    if (i > offset) in.append(',');
                    in.append(ids.get(i));
                }
                SQLiteCursor cursor = null;
                try {
                    cursor = hostDb.queryFinalized(String.format(Locale.US,
                            "SELECT data,mid FROM messages_v2 WHERE uid=%d AND mid IN (%s)", dialogId, in), new Object[0]);
                    while (cursor.next()) {
                        int mid = cursor.intValue(1);
                        PendingEdit edit = map.get(mid);
                        if (edit == null) continue;
                        NativeByteBuffer data = cursor.byteBufferValue(0);
                        if (data == null || data.nativeByteBuffer == null) continue;
                        try {
                            extractOldText(data, session.accountId, dialogId, edit, captured);
                        } finally { data.reuse(); }
                    }
                } catch (Throwable error) { Logger.e(error); }
                finally { if (cursor != null) cursor.dispose(); }
            }
        }
        if (!captured.isEmpty()) database.addMessages(session, captured);
    }

    private static void readRow(SQLiteDatabase hostDb, AccountSession session, long dialogId, PendingEdit edit, List<MessageDatabase.CapturedEdit> out) {
        SQLiteCursor cursor = null;
        NativeByteBuffer data = null;
        try {
            cursor = hostDb.queryFinalized(String.format(Locale.US,
                    "SELECT data FROM messages_v2 WHERE mid=%d AND uid=%d", edit.messageId, dialogId), new Object[0]);
            if (!cursor.next()) return;
            data = cursor.byteBufferValue(0);
            if (data == null || data.nativeByteBuffer == null) return;
            extractOldText(data, session.accountId, dialogId, edit, out);
        } catch (Throwable error) { Logger.e(error); }
        finally {
            try { if (data != null && data.nativeByteBuffer != null) data.reuse(); }
            finally { if (cursor != null) cursor.dispose(); }
        }
    }

    private static void extractOldText(NativeByteBuffer data, long accountId, long dialogId, PendingEdit edit, List<MessageDatabase.CapturedEdit> out) {
        TLRPC.Message previous = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
        if (previous == null || previous.get_Message() == null || isEphemeral(dialogId, previous)) return;
        previous.readAttachPath(data, accountId);
        String oldText = previous.getMessage();
        if (oldText != null && !oldText.equals(edit.newText)) {
            out.add(new MessageDatabase.CapturedEdit(dialogId, edit.messageId, oldText, edit.capturedAt));
        }
    }

    public static MessageDatabase.HistoryUsage usage(long accountId) {
        initAccountCleanup();
        return database.usage(accountId);
    }

    private static boolean selected(AccountSession session) {
        try {
            return database.isCurrent(session) && UserConfig.getUserConfig().getClientUserId() == session.accountId;
        } catch (Throwable error) {
            Logger.e(error);
            return false;
        }
    }

    private static boolean valid(Activity activity, AccountSession session) {
        return !activity.isFinishing() && !activity.isDestroyed() && selected(session);
    }

    public static void manageHistory(Activity activity) {
        initAccountCleanup();
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        long account = UserConfig.getUserConfig().getClientUserId();
        AccountSession session = database.session(account);
        boolean dark = (activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        Context ui = new ContextThemeWrapper(activity, dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
        MessageStorage.post(() -> {
            try {
                MessageDatabase.HistoryUsage stats = database.usage(account);
                AndroidUtilities.runOnUIThread(() -> {
                    if (!valid(activity, session)) return;
                    String size = String.format(Locale.US, "%.2f", stats.fileBytes / (1024.0 * 1024.0));
                    LinearLayout layout = new LinearLayout(ui);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    int pad = (int) (16 * activity.getResources().getDisplayMetrics().density + 0.5f);
                    layout.setPadding(pad, pad / 2, pad, pad / 2);
                    TextView info = new TextView(ui);
                    info.setText(Translator.get("EditHistoryUsage", stats.accountRows, stats.totalRows, stats.legacyRows, size));
                    layout.addView(info);
                    AlertDialog.Builder builder = new AlertDialog.Builder(ui)
                            .setTitle(Translator.get("EditHistoryTools"))
                            .setView(layout)
                            .setPositiveButton(android.R.string.ok, null);
                    if (stats.legacyRows > 0) {
                        builder.setNeutralButton(Translator.get("ClearLegacyHistory", stats.legacyRows),
                                (d, w) -> confirmClear(activity, ui, session, stats.legacyRows, true));
                    }
                    if (stats.accountRows > 0) {
                        builder.setNegativeButton(Translator.get("ClearAccountHistory"),
                                (d, w) -> confirmClear(activity, ui, session, stats.accountRows, false));
                    }
                    ArchiveUi.showBound(builder.create(), activity, account, () -> {});
                });
            } catch (Throwable error) { Logger.e(error); }
        });
    }

    private static void confirmClear(Activity activity, Context ui, AccountSession session, int rows, boolean legacy) {
        if (!valid(activity, session)) return;
        AlertDialog confirm = new AlertDialog.Builder(ui)
                .setTitle(Translator.get(legacy ? "EditHistoryTools" : "ClearAccountHistory"))
                .setMessage(Translator.get("ClearHistoryNotice", rows))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    // A deep link may switch accounts before the dialog watcher runs, or
                    // while the operation is queued behind another storage transaction.
                    if (!valid(activity, session)) return;
                    MessageStorage.post(() -> {
                        if (!selected(session)) return;
                        int removed = legacy ? database.clearLegacyUnattributed()
                                : database.clearAccountHistory(session.accountId);
                        AndroidUtilities.runOnUIThread(() -> {
                            if (valid(activity, session)) {
                                Toast.makeText(activity, Translator.get("HistoryCleared", removed), Toast.LENGTH_SHORT).show();
                            }
                        });
                    });
                }).create();
        ArchiveUi.showBound(confirm, activity, session.accountId, () -> {});
    }

    /** Prioritize recent edits but keep the visible history in chronological order. */
    private static String formatHistory(List<MessageDatabase.Edit> edits) {
        ArrayDeque<String> sections = new ArrayDeque<>();
        int remaining = 131072;
        String omitted = "";
        for (int i = edits.size() - 1; i >= 0; i--) {
            MessageDatabase.Edit edit = edits.get(i);
            String date = ConverterCalendar.formatDate(edit.capturedAt);
            StringBuilder section = new StringBuilder();
            section.append(Translator.get(Keys.Message)).append(edit.number).append(" ");
            if (date != null) section.append(date);
            section.append('\n');
            if (edit.text.length() > 8192) {
                int end = Character.isHighSurrogate(edit.text.charAt(8191)) ? 8191 : 8192;
                section.append(edit.text, 0, end).append('\u2026');
            } else {
                section.append(edit.text);
            }
            section.append("\n\n");
            String prefix = edit.number > 1 ? "\u2026 \u00d7 " + (edit.number - 1) + "\n\n" : "";
            if (section.length() + prefix.length() > remaining) break;
            sections.addFirst(section.toString());
            remaining -= section.length();
            omitted = prefix;
        }
        StringBuilder result = new StringBuilder(omitted);
        for (String section : sections) result.append(section);
        return result.toString();
    }

    private static void showHistory(Activity activity, AccountSession session, String history) {
        TextView text = new TextView(activity);
        text.setText(history);
        text.setPadding(32, 32, 32, 32);
        text.setTextSize(16);
        text.setTextColor(ThemeColors.getTextColor());
        text.setTextIsSelectable(true);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(text);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(Translator.get(Keys.EditsHistory))
                .setView(scroll)
                .setPositiveButton(Translator.get(Keys.Done), null).create();
        ArchiveUi.showBound(dialog, activity, session.accountId, () -> {});
    }

    private static final class PendingEdit {
        final long dialogId, capturedAt;
        final int messageId;
        final String newText;
        PendingEdit(long dialogId, int messageId, String newText, long capturedAt) {
            this.dialogId = dialogId; this.messageId = messageId;
            this.newText = newText; this.capturedAt = capturedAt;
        }
    }
}
