package com.my.televip.features.messages;

import android.util.SparseArray;

import com.my.televip.Class.ClassLoad;
import com.my.televip.Class.ClassNames;
import com.my.televip.Clients.ClientManager;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.base.BaseMethodHook;
import com.my.televip.hooks.HMethod;
import com.my.televip.logging.Logger;
import com.my.televip.messages.MessageStorage;
import com.my.televip.obfuscate.ArgsResolver;
import com.my.televip.obfuscate.Obfuscate;
import com.my.televip.virtuals.androidx.LongSparseArray;
import com.my.televip.virtuals.messenger.MessageObject;
import com.my.televip.virtuals.messenger.MessagesController;
import com.my.televip.virtuals.messenger.MessagesStorage;
import com.my.televip.virtuals.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.HashSet;

public class ShowDeletedMessages {

    public static final int FLAG_DELETED = 1 << 31;

    public static volatile boolean isEnable = false;

    public static void markMessagesDeletedForController(MessagesStorage messagesStorage, long dialogId, ArrayList<Integer> delMsg) {
        MessageStorage.markMessagesDeleted(messagesStorage, dialogId, delMsg);
    }

    private static void processDeletedMessage(MessagesController messagesController, Object item, boolean updateDeleteChannelMessages, boolean updateDeleteMessages) {

        if (updateDeleteChannelMessages) {
            TLRPC.TL_updateDeleteChannelMessages channelMessages = new TLRPC.TL_updateDeleteChannelMessages(item);

            LongSparseArray dialogMessage = messagesController.getDialogMessage();

            ArrayList<Object> dialogMessages = dialogMessage.get(-channelMessages.getChannelID());
            ArrayList<Integer> msgIds = channelMessages.getMessages();
            if (dialogMessages != null && msgIds != null && !msgIds.isEmpty()) {
                HashSet<Integer> idSet = new HashSet<>(msgIds);
                for (final Object msgObj : dialogMessages) {
                    if (msgObj == null) continue;
                    TLRPC.Message owner = new MessageObject(msgObj).getMessageOwner();
                    if (owner != null && idSet.contains(owner.getId())) {
                        owner.setFlags(owner.getFlags() | FLAG_DELETED);
                    }
                }
            }

            if (msgIds != null && !msgIds.isEmpty()) {
                markMessagesDeletedForController(messagesController.getMessagesStorage(), -channelMessages.getChannelID(), msgIds);
            }
        }

        if (updateDeleteMessages) {
            ArrayList<Integer> messages = new TLRPC.TL_updateDeleteMessages(item).getMessages();
            if (messages == null || messages.isEmpty()) return;
            SparseArray<Object> dialogMessages = messagesController.getDialogMessagesByIds();
            if (dialogMessages != null) {
                for (int id : messages) {
                    Object msgObj = dialogMessages.get(id);
                    if (msgObj == null) {
                        continue;
                    } else {
                        TLRPC.Message owner = new MessageObject(msgObj).getMessageOwner();
                        if (owner != null) {
                            owner.setFlags(owner.getFlags() | FLAG_DELETED);
                        }
                    }
                }
            }
            markMessagesDeletedForController(messagesController.getMessagesStorage(), 0, messages);
        }
    }

    private static boolean reconcileHook;
    private static boolean initProcessUpdateArray() {
        try {
            return HMethod.hookMethod(
                    ClassLoad.getClass(ClassNames.MESSAGES_CONTROLLER),
                    Obfuscate.getMethodName("MessagesController", "processUpdateArray"),
                    ArgsResolver.merge("processUpdateArray", new Class[]{ArrayList.class, ArrayList.class, ArrayList.class, boolean.class, int.class},
                            new BaseMethodHook() {
                                @Override
                                protected void beforeMethod(MethodHookParam param) {

                                    try {
                                        if (!ConfigManager.showDeletedMessages.isEnable()) return;
                                        ArrayList<Object> updates = (ArrayList<Object>) param.args[0];
                                        MessagesController messagesController = new MessagesController(param.thisObject);
                                        if (updates == null || updates.isEmpty()) {
                                            return;
                                        }

                                        ArrayList<Object> result = new ArrayList<>();

                                        for (Object update : updates) {
                                            if (update == null) continue;

                                            String name = update.getClass().getName();

                                            boolean updateDeleteChannelMessages;
                                            boolean updateDeleteMessages;

                                            if (!ClientManager.isTgnetObfuscated()) {
                                                updateDeleteChannelMessages = name.contains("TL_updateDeleteChannelMessages");
                                                updateDeleteMessages = name.contains("TL_updateDeleteMessages");
                                            } else {
                                                updateDeleteChannelMessages = update.getClass().equals(ClassLoad.getClass(ClassNames.TL_UPDATE_DELETE_CHANNEL_MESSAGES));
                                                updateDeleteMessages = update.getClass().equals(ClassLoad.getClass(ClassNames.TL_UPDATE_DELETE_MESSAGES));
                                            }

                                            if (updateDeleteChannelMessages || updateDeleteMessages) {
                                                processDeletedMessage(messagesController, update,
                                                        updateDeleteChannelMessages, updateDeleteMessages);
                                                continue;
                                            }

                                            result.add(update);
                                        }

                                        param.args[0] = result;

                                    } catch (Throwable e) {
                                        Logger.e(e);
                                    }
                                }
                            }));
        } catch (Throwable e) {
            Logger.e(e);
            return false;
        }
    }

    public static synchronized void init() {
        ServerPushDeletes.init();
        if (!reconcileHook) reconcileHook = HMethod.hookMethod(ClassLoad.getClass(ClassNames.CHAT_ACTIVITY),
                Obfuscate.getMethodName("ChatActivity", "onFragmentCreate"), new BaseMethodHook() {
                    @Override protected void afterMethod(MethodHookParam p) {
                        if (!ConfigManager.showDeletedMessages.isEnable() || !Boolean.TRUE.equals(p.getResult())) return;
                        try {
                            android.os.Bundle args = (android.os.Bundle) com.my.televip.compat.XposedHelpers.getObjectField(p.thisObject,
                                    Obfuscate.getFieldName("BaseFragment", "arguments"));
                            if (args == null || args.getInt("enc_id", 0) != 0) return;
                            long dialog = args.getLong("user_id", 0);
                            if (dialog == 0) dialog = -args.getLong("chat_id", 0);
                            int account = com.my.televip.compat.XposedHelpers.getIntField(p.thisObject,
                                    Obfuscate.getFieldName("BaseFragment", "currentAccount"));
                            MessageStorage.reconcileDeletedPins(MessagesStorage.getInstance(account), dialog);
                        } catch (Throwable error) { Logger.e(error); }
                    }
                });
        if (!isEnable) {
            // Only server update objects are intercepted. User-initiated deletion,
            // logout and cache cleanup continue through Telegram's native flow.
            isEnable = initProcessUpdateArray();
            if (isEnable) Logger.l("Server deletion hook installed");
        }
        if (ConfigManager.showDeletedMessages.isEnable() && !MessageTimeModifier.loaded)
            MessageTimeModifier.init();
    }
}
