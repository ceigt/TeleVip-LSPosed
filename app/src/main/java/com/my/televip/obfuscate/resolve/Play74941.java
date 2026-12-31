package com.my.televip.obfuscate.resolve;

import com.my.televip.obfuscate.dex.DexIndex;

/** R8 names verified against the exact Play base. Never transfer these to a different APK. */
public final class Play74941 {
    private static final String TG = "org.telegram.tgnet.";
    public static final String SHA = "c3f747d0914394c1a61376d60fcab8552d369c8f80eef55c0172ffce48571ec7";

    public static boolean matches(DexIndex index) {
        return index.hasClass(TG + "TLMethod") && SHA.equals(index.sourceSha256());
    }

    static void apply(DexIndex index, Mapping m) {
        if (!matches(index)) return;
        // TLMethod is the request superclass. Responses and delegates still use TLObject.
        m.classes.put(TG + "TLObject", TG + "TLObject");
        m.classes.put(TG + "tl.TL_account$initPasskeyLogin", "mcd");
        for (String[] pair : new String[][] {
                {"TL_auth_sendCode","tcd"}, {"TL_codeSettings","flb"}, {"TL_messages_translateText","xrd"},
                {"TL_messages_translateResult","c2d"}, {"TL_inputPeerSelf","stb"}, {"TL_help_appUpdate","iwc"},
                {"TL_messages_importChatInvite","qod"}, {"TL_channels_joinChannel","wed"}, {"InputReplyTo","nub"}, {"TL_inputReplyToMessage","pub"},
                {"ChatFull","pib"}, {"UserFull","lnc"}, {"TL_boolTrue","beb"}, {"Bool",TG+"TLEnumObject"}
        }) m.classes.put(TG + "TLRPC$" + pair[0], pair[1]);
        for (String owner : new String[]{"TL_account$initPasskeyLogin","TLRPC$TL_auth_sendCode","TLRPC$TL_codeSettings"})
            m.methods.put(owner+"#serializeToStream","serializeToStream");
        for (String key : new String[]{"TL_account$initPasskeyLogin#api_id","TL_account$initPasskeyLogin#api_hash",
                "TLRPC$TL_auth_sendCode#api_id","TLRPC$TL_auth_sendCode#api_hash","TLRPC$TL_codeSettings#allow_firebase",
                "TLRPC$TL_messages_translateText#peer","TLRPC$TL_messages_translateText#id","TLRPC$TL_messages_translateText#text",
                "TLRPC$TL_messages_translateText#to_lang","TLRPC$TL_messages_translateResult#result","TLRPC$User#phone",
                "TLRPC$TL_messages_sendMultiMedia#peer","TLRPC$UserFull#read_dates_private","TLRPC$UserFull#pinned_msg_id",
                "TLRPC$UserFull#noforwards_my_enabled","TLRPC$UserFull#noforwards_peer_enabled","TLRPC$ChatFull#pinned_msg_id",
                "TLRPC$TL_channels_joinChannel#channel"}) m.fields.put(key,key.substring(key.indexOf('#')+1));
        m.methods.put("ConnectionsManager#sendRequest","sendRequest");
        m.methods.put("ConnectionsManager#sendRequestInternal","sendRequestInternal");
        m.parameters.put("sendRequestInternal", new String[]{TG+"TLMethod",TG+"RequestDelegate",TG+"RequestDelegateTimestamp",
                TG+"QuickAckDelegate",TG+"WriteToSocketDelegate","int","int","int","boolean","int"});
        m.methods.put("MessagesController#deleteMessagesAAOJZIZJOIZI","Z");
        m.parameters.put("deleteMessages",new String[]{"java.util.ArrayList","java.util.ArrayList",TG+"TLRPC$EncryptedChat",
                "long","boolean","int","boolean","long",TG+"TLMethod","int","boolean","int"});
        m.methods.put("MessagesController#getChatFull","P0");
        m.methods.put("MessagesController#getUserFull","c2");
        m.methods.put("ChatActivity#isPeerNoForwards","j8");
        m.fields.put("NotificationCenter#messagesDeleted","u");
        m.fields.put("SharedConfig#pendingAppUpdate","f1");
        m.methods.put("FileLoadOperation#updateParams","u");
        m.methods.put("FileLoadOperation#initializeDownload","r");
        m.fields.put("FileLoadOperation#activeDownloadChunk","i0");
        m.fields.put("FileLoadOperation#downloadChunkSizeBig","o");
        m.fields.put("FileLoadOperation#maxDownloadRequests","p");
        m.fields.put("FileLoadOperation#maxDownloadRequestsBig","q");
        m.fields.put("FileLoadOperation#forceSmallChunk","e");
        m.fields.put("FileLoadOperation#downloadStory","j");
    }
}
