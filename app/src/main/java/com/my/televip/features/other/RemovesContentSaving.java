package com.my.televip.features.other;


import com.my.televip.Class.ClassNames;
import com.my.televip.Clients.ClientManager;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.base.BaseMethodHook;
import com.my.televip.compat.XposedHelpers;
import com.my.televip.features.messages.LocalData;
import com.my.televip.hooks.HMethod;
import com.my.televip.hooks.HookInstallation;
import com.my.televip.Class.ClassLoad;
import com.my.televip.obfuscate.ArgsResolver;
import com.my.televip.obfuscate.Obfuscate;
import com.my.televip.logging.Logger;
import com.my.televip.virtuals.messenger.MessageObject;
import com.my.televip.virtuals.tgnet.TLRPC;

public class RemovesContentSaving {

    public static volatile boolean isEnable = false;

    private static boolean enabled() {
        return ConfigManager.removesContentSaving != null && ConfigManager.removesContentSaving.isEnable();
    }

    public static synchronized void init() {
        try (HookInstallation attempt = HookInstallation.begin()) {
            if (!isEnable) {

                if (attempt.require(ClassLoad.getClass(ClassNames.MESSAGES_CONTROLLER))) {
                    HMethod.hookMethod(ClassLoad.getClass(ClassNames.MESSAGES_CONTROLLER), Obfuscate.getMethodName("MessagesController", "isChatNoForwards"), ArgsResolver.merge("isChatNoForwards", new Class[]{ClassLoad.getClass(ClassNames.TLRPC_CHAT)}, new BaseMethodHook() {
                        @Override
                        protected void beforeMethod(MethodHookParam param) {
                            if (enabled())
                                param.setResult(false);
                        }
                    }));
                }

                if (!ClientManager.is(ClientManager.Client.NagramXF) && attempt.require(ClassLoad.getClass(ClassNames.CHAT_ACTIVITY))) {
                    HMethod.hookMethod(ClassLoad.getClass(ClassNames.CHAT_ACTIVITY), Obfuscate.getMethodName("ChatActivity", "hasSelectedNoforwardsMessage"), new BaseMethodHook() {
                        @Override
                        protected void beforeMethod(MethodHookParam param) {
                            if (enabled())
                                param.setResult(false);
                        }
                    });
                }

                if (attempt.require(ClassLoad.getClass(ClassNames.MESSAGE_OBJECT))) {
                    HMethod.hookMethod(ClassLoad.getClass(ClassNames.MESSAGE_OBJECT), Obfuscate.getMethodName("MessageObject", "canForwardMessage"), new BaseMethodHook() {
                        @Override
                        protected void beforeMethod(MethodHookParam param) {
                            if (!enabled() || param.thisObject == null) return;
                            try {
                                MessageObject msg = new MessageObject(param.thisObject);
                                TLRPC.Message owner = msg.getMessageOwner();
                                if (owner == null || owner.getId() <= 0 || owner.getTtl() != 0) return;
                                long dialog = msg.getDialogId();
                                if (dialog == 0 || LocalData.isEncryptedDialog(dialog)) return;
                                Object raw = owner.get_Message();
                                if (raw == null
                                        || XposedHelpers.getIntField(raw, Obfuscate.getFieldName("TLRPC$Message", "ttl_period")) != 0
                                        || XposedHelpers.getObjectField(raw, Obfuscate.getFieldName("TLRPC$Message", "action")) != null)
                                    return;
                                Object media = XposedHelpers.getObjectField(raw, Obfuscate.getFieldName("TLRPC$Message", "media"));
                                if (media != null
                                        && XposedHelpers.getIntField(media, Obfuscate.getFieldName("TLRPC$MessageMedia", "ttl_seconds")) != 0)
                                    return;
                                param.setResult(true);
                            } catch (Throwable t) {
                                Logger.e(t);
                            }
                        }
                    });
                }
                isEnable = attempt.isComplete();
            }
        } catch (Throwable t) {
            Logger.e(t);
        }
    }

}
