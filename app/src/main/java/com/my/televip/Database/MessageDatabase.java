package com.my.televip.Database;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import com.my.televip.logging.Logger;
import com.my.televip.messages.MessageStorage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MessageDatabase extends SQLiteOpenHelper {
    public static final int MAX_EDITS_PER_MESSAGE = 100;
    private final Object sessionLock = new Object();
    private final Object stateLock = new Object();
    private final String dbPath;
    private final Map<Long, Long> generations = new java.util.concurrent.ConcurrentHashMap<>();
    private final Set<Long> pendingCleanup = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final SharedPreferences cleanupPreferences;

    public static final class AccountSession {
        public final long accountId;
        private final long generation;
        private AccountSession(long accountId, long generation) {
            this.accountId = accountId;
            this.generation = generation;
        }
    }

    public static final class Edit {
        public final int number;
        public final String text;
        public final long capturedAt;
        Edit(int number, String text, long capturedAt) {
            this.number = number;
            this.text = text;
            this.capturedAt = capturedAt;
        }
    }

    public static final class CapturedEdit {
        public final long dialogId, capturedAt;
        public final int messageId;
        public final String text;
        public CapturedEdit(long dialogId, int messageId, String text, long capturedAt) {
            this.dialogId = dialogId; this.messageId = messageId;
            this.text = text; this.capturedAt = capturedAt;
        }
    }

    public static final class HistoryUsage {
        public final int accountRows, totalRows, legacyRows;
        public final long fileBytes;
        HistoryUsage(int accountRows, int totalRows, int legacyRows, long fileBytes) {
            this.accountRows = accountRows; this.totalRows = totalRows;
            this.legacyRows = legacyRows; this.fileBytes = fileBytes;
        }
    }

    public MessageDatabase(Context context) { this(context, getDataBasePath()); }

    /** Explicit path also permits regression tests in an isolated database. */
    public MessageDatabase(Context context, String path) {
        super(context.getApplicationContext(), path, null, 2);
        this.dbPath = path;
        setWriteAheadLoggingEnabled(true);
        cleanupPreferences = context.getApplicationContext().getSharedPreferences("TeleVipHistoryCleanup", Context.MODE_PRIVATE);
    }

    public static String getDataBasePath() {
        return new File(MessageStorage.getStorageFile(), "saveMessages.db").getAbsolutePath();
    }

    // Keep one lock order, including lazy opening and onOpen cleanup.
    @Override public SQLiteDatabase getWritableDatabase() {
        synchronized (sessionLock) { return super.getWritableDatabase(); }
    }

    @Override public SQLiteDatabase getReadableDatabase() {
        synchronized (sessionLock) { return super.getReadableDatabase(); }
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        try (Cursor cursor = db.rawQuery("PRAGMA secure_delete=ON", null)) { cursor.moveToFirst(); }
        try (Cursor cursor = db.rawQuery("PRAGMA synchronous=NORMAL", null)) { cursor.moveToFirst(); }
        try (Cursor cursor = db.rawQuery("PRAGMA busy_timeout=5000", null)) { cursor.moveToFirst(); }
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE messages (account_id INTEGER NOT NULL, dialog_id INTEGER NOT NULL,"
                + "msg_id INTEGER NOT NULL, msg_count INTEGER NOT NULL, message TEXT NOT NULL,"
                + "message_date INTEGER NOT NULL, PRIMARY KEY(account_id,dialog_id,msg_id,msg_count))");
    }

    @Override public void onOpen(SQLiteDatabase db) {
        synchronized (sessionLock) {
            // A persisted tombstone completes logout cleanup after process death.
            for (String key : cleanupPreferences.getAll().keySet()) {
                if (!key.startsWith("pending_")) continue;
                long accountId;
                try { accountId = Long.parseLong(key.substring("pending_".length())); }
                catch (NumberFormatException malformed) { cleanupPreferences.edit().remove(key).apply(); continue; }
                deleteAccountLocked(db, accountId);
            }
        }
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion == 1 && newVersion == 2) {
            // Old rows contain sender IDs, not reliable account/dialog identities.
            // Preserve them without making them visible to any logged-in account.
            db.execSQL("ALTER TABLE messages RENAME TO legacy_messages_unattributed");
            onCreate(db);
            Logger.l("Legacy edit history retained in an isolated table");
        } else {
            throw new IllegalStateException("Unsupported history migration " + oldVersion + " -> " + newVersion);
        }
    }

    public AccountSession session(long accountId) {
        return new AccountSession(accountId, generations.getOrDefault(accountId, 0L));
    }

    public boolean isCurrent(AccountSession session) {
        return currentLocked(session);
    }

    private boolean currentLocked(AccountSession session) {
        return session != null && session.accountId > 0
                && session.generation == generations.getOrDefault(session.accountId, 0L)
                && !pendingCleanup.contains(session.accountId)
                && !cleanupPreferences.contains("pending_" + session.accountId);
    }

    public void addMessage(AccountSession session, long dialogId, int messageId, String text, long capturedAt) {
        if (dialogId == 0 || messageId <= 0 || text == null) return;
        addMessages(session, java.util.Collections.singletonList(new CapturedEdit(dialogId, messageId, text, capturedAt)));
    }

    public void addMessages(AccountSession session, List<CapturedEdit> edits) {
        if (edits == null || edits.isEmpty()) return;
        List<CapturedEdit> copy = new ArrayList<>(edits);
        MessageStorage.post(() -> {
            synchronized (sessionLock) {
                if (!currentLocked(session)) return;
                SQLiteDatabase db = getWritableDatabase();
                db.beginTransaction();
                try {
                    for (CapturedEdit edit : copy) {
                        if (edit == null || edit.dialogId == 0 || edit.messageId <= 0 || edit.text == null) continue;
                        if (!currentLocked(session)) return;
                        insertEditLocked(db, session, edit.dialogId, edit.messageId, edit.text, edit.capturedAt);
                    }
                    db.setTransactionSuccessful();
                } finally { db.endTransaction(); }
            }
        });
    }

    private static void insertEditLocked(SQLiteDatabase db, AccountSession session, long dialogId, int messageId, String text, long capturedAt) {
        int number = 1;
        String[] k = key(session, dialogId, messageId);
        try (Cursor last = db.rawQuery(
                "SELECT msg_count, message FROM messages WHERE account_id=? AND dialog_id=? AND msg_id=? ORDER BY msg_count DESC LIMIT 1", k)) {
            if (last.moveToFirst()) {
                if (text.equals(last.getString(1))) return;
                number = last.getInt(0) + 1;
            }
        }
        ContentValues values = new ContentValues();
        values.put("account_id", session.accountId);
        values.put("dialog_id", dialogId);
        values.put("msg_id", messageId);
        values.put("msg_count", number);
        values.put("message", text);
        values.put("message_date", capturedAt);
        db.insertOrThrow("messages", null, values);
        if (number > MAX_EDITS_PER_MESSAGE) {
            db.delete("messages", "account_id=? AND dialog_id=? AND msg_id=? AND msg_count<=?",
                    new String[]{k[0], k[1], k[2], Integer.toString(number - MAX_EDITS_PER_MESSAGE)});
        }
    }

    public HistoryUsage usage(long accountId) {
        synchronized (sessionLock) {
            SQLiteDatabase db = getReadableDatabase();
            int accountRows = 0, totalRows = 0, legacyRows = 0;
            try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM messages", null)) {
                if (c.moveToFirst()) totalRows = c.getInt(0);
            }
            if (accountId > 0 && !pendingCleanup.contains(accountId) && !cleanupPreferences.contains("pending_" + accountId)) {
                try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM messages WHERE account_id=?", new String[]{Long.toString(accountId)})) {
                    if (c.moveToFirst()) accountRows = c.getInt(0);
                }
            }
            try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='legacy_messages_unattributed'", null)) {
                if (c.moveToFirst() && c.getInt(0) > 0) {
                    try (Cursor lc = db.rawQuery("SELECT COUNT(*) FROM legacy_messages_unattributed", null)) {
                        if (lc.moveToFirst()) legacyRows = lc.getInt(0);
                    }
                }
            }
            File file = dbPath == null ? null : new File(dbPath);
            long bytes = file != null && file.isFile() ? file.length() : 0L;
            return new HistoryUsage(accountRows, totalRows, legacyRows, bytes);
        }
    }

    public int clearAccountHistory(long accountId) {
        if (accountId <= 0) return 0;
        synchronized (sessionLock) {
            SQLiteDatabase db = getWritableDatabase();
            int deleted = db.delete("messages", "account_id=?", new String[]{Long.toString(accountId)});
            if (deleted > 0) {
                try (Cursor c = db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null)) { c.moveToFirst(); }
                catch (Throwable ignored) {}
            }
            return deleted;
        }
    }

    public int clearLegacyUnattributed() {
        synchronized (sessionLock) {
            SQLiteDatabase db = getWritableDatabase();
            int count = 0;
            try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='legacy_messages_unattributed'", null)) {
                if (!c.moveToFirst() || c.getInt(0) == 0) return 0;
            }
            try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM legacy_messages_unattributed", null)) {
                if (c.moveToFirst()) count = c.getInt(0);
            }
            db.execSQL("DROP TABLE IF EXISTS legacy_messages_unattributed");
            try (Cursor c = db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null)) { c.moveToFirst(); }
            catch (Throwable ignored) {}
            return count;
        }
    }

    public boolean hasHistory(AccountSession session, long dialogId, int messageId) {
        synchronized (sessionLock) {
            if (!currentLocked(session)) return false;
            try (Cursor cursor = getReadableDatabase().rawQuery(
                    "SELECT 1 FROM messages WHERE account_id=? AND dialog_id=? AND msg_id=? LIMIT 1",
                    key(session, dialogId, messageId))) {
                return cursor.moveToFirst();
            } catch (Throwable error) { Logger.e(error); return false; }
        }
    }

    public List<Edit> getHistory(AccountSession session, long dialogId, int messageId) {
        return getHistory(session, dialogId, messageId, MAX_EDITS_PER_MESSAGE);
    }

    /** Read only the most recent versions using the primary key, then return chronological order. */
    public List<Edit> getHistory(AccountSession session, long dialogId, int messageId, int limit) {
        List<Edit> result = new ArrayList<>();
        if (limit <= 0) return result;
        synchronized (sessionLock) {
            if (!currentLocked(session)) return result;
            try (Cursor cursor = getReadableDatabase().rawQuery(
                    "SELECT msg_count,message,message_date FROM messages"
                            + " WHERE account_id=? AND dialog_id=? AND msg_id=? ORDER BY msg_count DESC LIMIT "
                            + Math.min(limit, MAX_EDITS_PER_MESSAGE), key(session, dialogId, messageId))) {
                while (cursor.moveToNext()) result.add(new Edit(cursor.getInt(0), cursor.getString(1), cursor.getLong(2)));
            }
        }
        java.util.Collections.reverse(result);
        return result;
    }

    /** Revoke queued work immediately; delete only this account's attributed rows. */
    public void clearAccount(long accountId) {
        if (accountId <= 0) return;
        synchronized (stateLock) {
            generations.put(accountId, generations.getOrDefault(accountId, 0L) + 1);
            pendingCleanup.add(accountId);
            if (!cleanupPreferences.edit().putBoolean("pending_" + accountId, true).commit())
                Logger.w("Could not persist history logout cleanup");
        }
        MessageStorage.post(() -> {
            synchronized (sessionLock) { deleteAccountLocked(getWritableDatabase(), accountId); }
        });
    }

    private void deleteAccountLocked(SQLiteDatabase db, long accountId) {
        db.delete("messages", "account_id=?", new String[]{Long.toString(accountId)});
        synchronized (stateLock) {
            if (cleanupPreferences.edit().remove("pending_" + accountId).commit())
                pendingCleanup.remove(accountId);
            else Logger.w("History logout cleanup will be retried");
        }
    }

    private static String[] key(AccountSession session, long dialogId, int messageId) {
        return new String[]{Long.toString(session.accountId), Long.toString(dialogId), Integer.toString(messageId)};
    }
}
