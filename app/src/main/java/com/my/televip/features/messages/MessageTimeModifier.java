package com.my.televip.features.messages;

import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ForegroundColorSpan;

import com.my.televip.Class.ClassLoad;
import com.my.televip.Class.ClassNames;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.base.BaseMethodHook;
import com.my.televip.hooks.HMethod;
import com.my.televip.language.Keys;
import com.my.televip.language.Translator;
import com.my.televip.logging.Logger;
import com.my.televip.obfuscate.ArgsResolver;
import com.my.televip.obfuscate.Obfuscate;
import com.my.televip.virtuals.ActionBar.Theme;
import com.my.televip.virtuals.messenger.MessageObject;
import com.my.televip.virtuals.tgnet.TLRPC;
import com.my.televip.virtuals.ui.Cells.ChatMessageCell;
import com.my.televip.compat.XposedHelpers;

public class MessageTimeModifier {

    public static volatile boolean loaded;
    private static final ThreadLocal<java.util.ArrayDeque<Integer>> widths = new ThreadLocal<>();

    private static boolean anyEnabled() {
        return (ConfigManager.showMessageId != null && ConfigManager.showMessageId.isEnable())
                || (ConfigManager.showDeletedMessages != null && ConfigManager.showDeletedMessages.isEnable());
    }

    public static synchronized void init() {

        if (loaded)
            return;

        try {
            Class<?> pollMedia = ClassLoad.getClass("org.telegram.tgnet.TLRPC$TL_messageMediaPoll");
            String availableTimeField = com.my.televip.obfuscate.RuntimeMappings.active().resolveField("ChatMessageCell", "availableTimeWidth");
            String bgWidthField = Obfuscate.getFieldName("ChatMessageCell", "backgroundWidth");
            String mediaField = Obfuscate.getFieldName("TLRPC$Message", "media");
            loaded = HMethod.hookMethod(
                    ClassLoad.getClass(ClassNames.CHAT_MESSAGE_CELL),
                    Obfuscate.getMethodName("ChatMessageCell", "measureTime"),
                    ArgsResolver.merge("measureTime", new Class[]{ClassLoad.getClass(ClassNames.MESSAGE_OBJECT)},
                            new BaseMethodHook() {
                                @Override protected void beforeMethod(MethodHookParam param) {
                                    if (!anyEnabled() || availableTimeField == null) return;
                                    java.util.ArrayDeque<Integer> stack = widths.get();
                                    if (stack == null) { stack = new java.util.ArrayDeque<>(2); widths.set(stack); }
                                    stack.push(Integer.MIN_VALUE);
                                    try {
                                        int previous = XposedHelpers.getIntField(param.thisObject, availableTimeField);
                                        stack.pop();
                                        stack.push(previous);
                                        MessageObject wrapper = new MessageObject(param.args[0]);
                                        TLRPC.Message message = wrapper.getMessageOwner();
                                        if (message == null || message.get_Message() == null) return;
                                        String prefix = prefix(message);
                                        if (prefix == null) return;
                                        Object media = XposedHelpers.getObjectField(message.get_Message(), mediaField);
                                        boolean poll = media != null && pollMedia != null && pollMedia.isInstance(media);
                                        float density = ((android.view.View) param.thisObject).getResources().getDisplayMetrics().density;
                                        int available = previous > 0 ? previous : poll ? XposedHelpers.getIntField(param.thisObject, bgWidthField) - (int) Math.ceil(31 * density) : 0;
                                        TextPaint paint = Theme.getTextPaint();
                                        if (available > 0 && paint != null) XposedHelpers.setIntField(param.thisObject, availableTimeField, Math.max(1, available - (int) Math.ceil(paint.measureText(prefix + " "))));
                                    } catch (Throwable error) { Logger.e(error); }
                                }
                                @Override
                                protected void afterMethod(MethodHookParam param) {
                                    try {
                                        java.util.ArrayDeque<Integer> stack = widths.get();
                                        if (stack != null && !stack.isEmpty()) {
                                            int old = stack.pop();
                                            try { if (old != Integer.MIN_VALUE && availableTimeField != null) XposedHelpers.setIntField(param.thisObject, availableTimeField, old); }
                                            finally { if (stack.isEmpty()) widths.remove(); }
                                        }
                                        if (!param.hasThrowable()) apply(param.thisObject, param.args[0]);
                                    } catch (Throwable e) {
                                        Logger.e(e);
                                    }

                                }
                            }));
        } catch (Throwable e) {
            Logger.e(e);
        }

    }

    private static String prefix(TLRPC.Message message) {
        if (message == null || message.get_Message() == null) return null;
        boolean showDel = ConfigManager.showDeletedMessages != null && ConfigManager.showDeletedMessages.isEnable()
                && (message.getFlags() & ShowDeletedMessages.FLAG_DELETED) != 0;
        boolean showId = ConfigManager.showMessageId != null && ConfigManager.showMessageId.isEnable() && message.getId() != 0;
        if (showDel && showId) return Translator.get(Keys.Deleted) + " ID " + message.getId();
        if (showDel) return Translator.get(Keys.Deleted);
        return showId ? "ID " + message.getId() : null;
    }

    private static void apply(Object cellObject, Object messageObject)
    {
        boolean id =
                ConfigManager.showMessageId != null &&
                        ConfigManager.showMessageId.isEnable();

        boolean deleted =
                ConfigManager.showDeletedMessages != null &&
                        ConfigManager.showDeletedMessages.isEnable();

        if (!id && !deleted)
            return;

        try {
            MessageObject msg = new MessageObject(messageObject);

            TLRPC.Message message = msg.getMessageOwner();

            if (message == null || message.get_Message() == null)
                return;

            boolean isDeleted = deleted && (message.getFlags() & ShowDeletedMessages.FLAG_DELETED) != 0;
            boolean hasId = id && message.getId() != 0;
            if (!isDeleted && !hasId) return;

            if (isDeleted && hasId) {
                prependTime(cellObject, Translator.get(Keys.Deleted), true, "ID " + message.getId());
            } else if (isDeleted) {
                prependTime(cellObject, Translator.get(Keys.Deleted), true, null);
            } else {
                prependTime(cellObject, "ID " + message.getId(), false, null);
            }

        } catch (Throwable e) {
            Logger.e(e);
        }

    }

    public static SpannableStringBuilder convertToStringBuilder(CharSequence charSequence) {
        if (charSequence != null)
            return charSequence instanceof SpannableStringBuilder ? (SpannableStringBuilder) charSequence : new SpannableStringBuilder(charSequence);
        else
            return null;
    }

    private static void prependTime(Object object, String value, boolean red, String suffix) {
        ChatMessageCell cell = new ChatMessageCell(object);
        SpannableStringBuilder time = convertToStringBuilder(cell.getCurrentTimeString());

        if (time == null)
            return;

        SpannableStringBuilder spannableStringBuilder = new SpannableStringBuilder(value);

        if (red)
            spannableStringBuilder.setSpan(new ForegroundColorSpan(Color.rgb(255, 0, 0)), 0, spannableStringBuilder.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (suffix != null) {
            spannableStringBuilder.append(" ").append(suffix);
        }
        spannableStringBuilder.append(" ");

        time.insert(0, spannableStringBuilder);

        cell.setCurrentTimeString(time);
        TextPaint paint = Theme.getTextPaint();

        if (paint != null) {
            int ceil = (int) Math.ceil(paint.measureText(spannableStringBuilder, 0, spannableStringBuilder.length()));
            cell.setTimeTextWidth(ceil + cell.getTimeTextWidth());
            cell.setTimeWidth(ceil + cell.getTimeWidth());
        }

    }

}
