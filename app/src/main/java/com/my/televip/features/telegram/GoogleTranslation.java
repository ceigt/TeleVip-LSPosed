package com.my.televip.features.telegram;

import com.my.televip.Class.ClassLoad;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.base.BaseMethodHook;
import com.my.televip.hooks.HMethod;
import com.my.televip.hooks.HookInstallation;
import com.my.televip.logging.Logger;
import com.my.televip.features.ghostMode.PrivacyProtection;
import com.my.televip.features.messages.LocalData;
import com.my.televip.compat.XposedHelpers;
import com.my.televip.obfuscate.Obfuscate;
import com.my.televip.virtuals.messenger.UserConfig;
import com.my.televip.virtuals.messenger.MessageObject;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class GoogleTranslation {
    private static volatile boolean installed;
    private static final AtomicInteger sequence = new AtomicInteger(-0x5e000000);
    private static final ThreadPoolExecutor workers = new ThreadPoolExecutor(3, 3, 30,
            TimeUnit.SECONDS, new ArrayBlockingQueue<>(32), task -> {
                Thread thread = new Thread(task, "TeleVip-Translate");
                thread.setDaemon(true);
                return thread;
            });
    static {
        workers.allowCoreThreadTimeOut(true);
    }
    private static final int MAX_OUTSTANDING = 35;
    private static final int MAX_SOURCES = 512;
    private static final long SOURCE_LIFETIME = 120000;
    private static final Object state = new Object();
    private static final Map<Integer, Job> jobs = new LinkedHashMap<>();
    private static final Map<String, Source> sources = new LinkedHashMap<>();
    private static final Set<Object> signingOut = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final class Source {
        final Object config;
        final String text;
        final long time = android.os.SystemClock.elapsedRealtime();
        Source(Object config, String text) { this.config = config; this.text = text; }
    }
    private static final class Job {
        final Object manager;
        final UserConfig config;
        final long account;
        volatile boolean cancelled;
        FutureTask<Void> task;

        Job(Object manager, UserConfig config, long account) {
            this.manager = manager;
            this.config = config;
            this.account = account;
        }
        boolean current() { return !cancelled && config.getClientUserId() == account; }
        void cancel() {
            cancelled = true;
            task.cancel(true);
            workers.remove(task);
        }
    }
    private GoogleTranslation() {}
    private static boolean enabled() { return installed && Host.enabled(ConfigManager.googleTranslation); }
    private static String key(long account, long dialog, int message) {
        return account + "/" + dialog + "/" + message;
    }

    public static synchronized void init() {
        if (installed) return;
        try (HookInstallation attempt = HookInstallation.begin()) {
            Field messageOwner = Host.field("MessageObject", "messageOwner");
            Field messageText = Host.field("TLRPC$Message", "message");
            Field ttl = Host.field("TLRPC$Message", "ttl");
            Field ttlPeriod = Host.field("TLRPC$Message", "ttl_period");
            Field media = Host.field("TLRPC$Message", "media");
            Field mediaTtl = Host.field("TLRPC$MessageMedia", "ttl_seconds");
            Field messageAccount = Host.field("MessageObject", "currentAccount");
            Field managerAccount = Host.field("BaseController", "currentAccount");
            Field peerField = Host.field("TLRPC$TL_messages_translateText", "peer");
            Field idsField = Host.field("TLRPC$TL_messages_translateText", "id");
            Field textsField = Host.field("TLRPC$TL_messages_translateText", "text");
            Field languageField = Host.field("TLRPC$TL_messages_translateText", "to_lang");
            Field plainText = Host.field("TLRPC$TL_textWithEntities", "text");
            Field entities = Host.field("TLRPC$TL_textWithEntities", "entities");
            Field results = Host.field("TLRPC$TL_messages_translateResult", "result");
            Field userPeer = Host.field("TLRPC$InputPeer", "user_id");
            Field chatPeer = Host.field("TLRPC$InputPeer", "chat_id");
            Field channelPeer = Host.field("TLRPC$InputPeer", "channel_id");
            Class<?> requestType = Host.type("TLRPC$TL_messages_translateText");
            Class<?> selfPeerType = ClassLoad.getClass("org.telegram.tgnet.TLRPC$TL_inputPeerSelf");
            java.lang.reflect.Constructor<?> textConstructor = Host.type("TLRPC$TL_textWithEntities").getDeclaredConstructor();
            java.lang.reflect.Constructor<?> resultConstructor = Host.type("TLRPC$TL_messages_translateResult").getDeclaredConstructor();
            Method callback = Host.method("RequestDelegate", "run", 2);
            for (String method : new String[]{"chatEnabled", "contextEnabled", "featureAvailable", "dialogFeatureAvailable"}) {
                HMethod.hookMethod(Host.method("TranslateController", method, method.equals("dialogFeatureAvailable") ? 1 : 0),
                        new BaseMethodHook() {
                            @Override protected void beforeMethod(MethodHookParam call) {
                                if (enabled()) call.setResult(true);
                            }
                        });
            }
            HMethod.hookMethod(Host.method("TranslateController", "pushToTranslate", 3), new BaseMethodHook() {
                @Override protected void beforeMethod(MethodHookParam call) throws Exception {
                    if (!enabled() || call.args[0] == null) return;
                    Object owner = messageOwner.get(call.args[0]);
                    if (owner == null) return;
                    MessageObject message = new MessageObject(call.args[0]);
                    long dialog = message.getDialogId();
                    int id = message.getMessageOwner().getId();
                    if (dialog == 0 || LocalData.isEncryptedDialog(dialog) || id <= 0) return;
                    int account = messageAccount.getInt(call.args[0]);
                    UserConfig config = UserConfig.getInstance(account);
                    long accountId = config.getClientUserId();
                    if (accountId == 0) return;
                    String text = (String) messageText.get(owner);
                    Object attachment = media.get(owner);
                    boolean cacheable = text != null && text.length() <= 5000 && ttl.getInt(owner) == 0
                            && ttlPeriod.getInt(owner) == 0 && (attachment == null || mediaTtl.getInt(attachment) == 0);
                    synchronized (state) {
                        Object instance = config.get_UserConfig();
                        if (signingOut.contains(instance) || config.getClientUserId() != accountId) return;
                        long cutoff = android.os.SystemClock.elapsedRealtime() - SOURCE_LIFETIME;
                        Iterator<Source> expired = sources.values().iterator();
                        while (expired.hasNext() && expired.next().time < cutoff) expired.remove();
                        String key = key(accountId, dialog, id);
                        sources.remove(key);
                        if (cacheable) sources.put(key, new Source(instance, text));
                        while (sources.size() > MAX_SOURCES) sources.remove(sources.keySet().iterator().next());
                    }
                }
            });
            HMethod.hookMethod(Host.method("ConnectionsManager", "sendRequest", 2), new BaseMethodHook() {
                @Override protected void beforeMethod(MethodHookParam call) throws Exception {
                    if (!enabled() || !requestType.isInstance(call.args[0]) || call.args[1] == null) return;
                    int account = managerAccount.getInt(call.thisObject);
                    UserConfig config = UserConfig.getInstance(account);
                    long accountId = config.getClientUserId();
                    if (accountId == 0) return;
                    Object delegate = call.args[1];
                    Object request = call.args[0];
                    String language = (String) languageField.get(request);
                    List<String> texts = new ArrayList<>();
                    List<?> direct = (List<?>) textsField.get(request);
                    if (direct != null && !direct.isEmpty()) {
                        if (direct.size() > 20) return;
                        for (Object text : direct) texts.add((String) plainText.get(text));
                    } else {
                        Object peer = peerField.get(request);
                        if (peer == null) return;
                        long dialog = userPeer.getLong(peer);
                        if (dialog == 0) dialog = -chatPeer.getLong(peer);
                        if (dialog == 0) dialog = -channelPeer.getLong(peer);
                        if (dialog == 0 && selfPeerType != null && selfPeerType.isInstance(peer)) dialog = accountId;
                        if (dialog == 0) return;
                        List<?> ids = (List<?>) idsField.get(request);
                        if (ids == null || ids.size() > 20) return;
                        synchronized (state) {
                            long cutoff = android.os.SystemClock.elapsedRealtime() - SOURCE_LIFETIME;
                            for (Object id : ids) {
                                Source source = sources.get(key(accountId, dialog, ((Number) id).intValue()));
                                if (source == null || source.config != config.get_UserConfig() || source.time < cutoff) return;
                                texts.add(source.text);
                            }
                        }
                    }
                    if (texts.isEmpty()) return;
                    for (String text : texts) if (!GoogleTranslateTransport.accepts(text, language)) return;
                    int token = sequence.getAndDecrement();
                    Job job = new Job(call.thisObject, config, accountId);
                    job.task = new FutureTask<>(() -> {
                        Object response = null;
                        try {
                            Object result = resultConstructor.newInstance();
                            List<Object> values = new ArrayList<>();
                            for (String text : texts) {
                                String translated = GoogleTranslateTransport.translate(text, language,
                                        () -> enabled() && job.current());
                                Object value = textConstructor.newInstance();
                                plainText.set(value, translated);
                                entities.set(value, new ArrayList<>());
                                values.add(value);
                            }
                            results.set(result, values);
                            response = result;
                        } catch (Exception failure) {
                            // Deliver a host error without logging the source text or transport details.
                        } finally {
                            Object answer = response;
                            try {
                                PrivacyProtection.post(() -> {
                                    try {
                                        if (!job.current()) return;
                                        if (answer != null && enabled()) {
                                            callback.invoke(delegate, answer, null);
                                        } else {
                                            Object error = XposedHelpers.newInstance(Host.type("TLRPC$TL_error"));
                                            XposedHelpers.setIntField(error, Obfuscate.getFieldName("TLRPC$TL_error", "code"), 500);
                                            XposedHelpers.setObjectField(error, Obfuscate.getFieldName("TLRPC$TL_error", "text"), "TRANSLATION_FAILED");
                                            callback.invoke(delegate, null, error);
                                        }
                                    } catch (Throwable callbackFailure) { Logger.e(callbackFailure); }
                                    finally { synchronized (state) { jobs.remove(token, job); } }
                                });
                            } catch (Throwable postFailure) {
                                synchronized (state) { jobs.remove(token, job); }
                                Logger.e(postFailure);
                            }
                        }
                        return null;
                    });
                    synchronized (state) {
                        if (jobs.size() >= MAX_OUTSTANDING || signingOut.contains(config.get_UserConfig())
                                || !job.current() || jobs.containsKey(token)) return;
                        jobs.put(token, job);
                        try { workers.execute(job.task); }
                        catch (RejectedExecutionException full) { jobs.remove(token); return; }
                        call.setResult(token);
                    }
                }
            });
            HMethod.hookMethod(Host.method("ConnectionsManager", "cancelRequest", 2), new BaseMethodHook() {
                @Override protected void beforeMethod(MethodHookParam call) {
                    int token = (int) call.args[0];
                    synchronized (state) {
                        Job job = jobs.get(token);
                        if (job == null || job.manager != call.thisObject) return;
                        jobs.remove(token);
                        job.cancel();
                        call.setResult(null);
                    }
                }
            });
            HMethod.hookMethod(Host.method("UserConfig", "clearConfig", 0), new BaseMethodHook() {
                @Override protected void beforeMethod(MethodHookParam call) {
                    synchronized (state) {
                        Object config = call.thisObject;
                        signingOut.add(config);
                        sources.values().removeIf(source -> source.config == config);
                        jobs.values().removeIf(job -> {
                            if (job.config.get_UserConfig() != config) return false;
                            job.cancel();
                            return true;
                        });
                    }
                }
                @Override protected void afterMethod(MethodHookParam call) {
                    synchronized (state) { signingOut.remove(call.thisObject); }
                }
            });
            installed = attempt.isComplete();
        } catch (Throwable error) { Logger.e(error); }
    }
}
