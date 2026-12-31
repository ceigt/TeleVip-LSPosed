package com.my.televip.obfuscate.resolve;

import com.my.televip.obfuscate.dex.*;
import com.my.televip.features.ghostMode.PrivacyRequestKind;
import java.util.*;

/** Verify the host protocol used by local privacy completions, without executing host code. */
final class PrivacyProtocolAudit {
    private static final String BASE = "org.telegram.tgnet.";
    private static final String[] REQUESTS = {
        "TLRPC$TL_messages_readHistory", "TLRPC$TL_messages_readDiscussion",
        "TLRPC$TL_messages_readEncryptedHistory", "TLRPC$TL_messages_readMessageContents",
        "TLRPC$TL_channels_readHistory", "TLRPC$TL_channels_readMessageContents",
        "TLRPC$TL_messages_setTyping", "TLRPC$TL_messages_setEncryptedTyping",
        "tl.TL_account$updateStatus", "tl.TL_stories$TL_stories_readStories",
        "tl.TL_stories$TL_stories_incrementStoryViews"
    };
    static List<String> check(DexIndex index, Mapping mapping) {
        List<String> errors = new ArrayList<>();
        String stream = descriptor(mapping, BASE + "InputSerializedData");
        String bool = descriptor(mapping, BASE + "TLRPC$Bool");
        String affected = descriptor(mapping, BASE + "TLRPC$TL_messages_affectedMessages");
        String vector = descriptor(mapping, BASE + "Vector");
        for (String suffix : REQUESTS) {
            String source = BASE + suffix;
            PrivacyRequestKind kind = PrivacyRequestKind.named(source);
            if (kind == PrivacyRequestKind.OTHER) { errors.add("Unclassified privacy request: " + source); continue; }
            String expected = kind == PrivacyRequestKind.STORY_READ ? vector
                    : kind == PrivacyRequestKind.READ_DIALOG || kind == PrivacyRequestKind.READ_PRIVATE ? affected : bool;
            DexClass request = cls(index, mapping, source);
            boolean decoded = false;
            if (request != null) for (DexClass.Method method : request.methods) {
                if (method.isStatic() || !method.hasCode() || (method.accessFlags & 0x40) != 0
                        || !(method.name().equals("deserializeResponse") || method.name().equals("deserializeResponseT"))
                        || !Arrays.equals(method.parameterTypes(), new String[]{stream, "I", "Z"})) continue;
                final boolean[] match = {false};
                method.scan(new CodeScanner.Visitor() {
                    @Override public void invoke(int opcode, int called) {
                        DexFile dex = method.owner.dex;
                        // Require a decode call taking this stream, constructor id and exception flag.
                        if (Play74941.matches(index) && expected.equals("Lorg/telegram/tgnet/TLEnumObject;")
                                && dex.methodClass(called).equals(expected) && dex.methodName(called).equals("TLdeserialize")
                                && dex.protoReturnType(dex.methodProto(called)).equals(expected)
                                && Arrays.equals(dex.protoParameters(dex.methodProto(called)), new String[]{stream,"I","Z","Lorg/telegram/tgnet/Vector$TLDeserializer;"}))
                            match[0] = true;
                        if (dex.protoReturnType(dex.methodProto(called)).equals(expected)
                                && Arrays.equals(dex.protoParameters(dex.methodProto(called)), new String[]{stream, "I", "Z"}))
                            match[0] = true;
                    }
                });
                decoded |= match[0];
            }
            if (!decoded) errors.add("Privacy response decoder differs: " + source);
        }
        if (Play74941.matches(index)) {
            DexClass truth = cls(index,mapping,BASE+"TLRPC$TL_boolTrue");
            DexClass wrapper = index.findClass(BASE+"TLEnumObject");
            if (truth == null || !"Ljava/lang/Enum;".equals(truth.superclass)
                    || truth.fieldNamed("constructor") == null || !truth.fieldNamed("constructor").type().equals("I")
                    || !Arrays.asList(truth.interfaces).contains("Lorg/telegram/tgnet/TLEnum;")
                    || !hasTrueConstant(truth)
                    || wrapper == null || wrapper.methodsNamed("<init>").stream().noneMatch(m ->
                        Arrays.equals(m.parameterTypes(),new String[]{"Lorg/telegram/tgnet/TLEnum;"})))
                errors.add("Missing Play Boolean enum response");
        } else constructor(index, mapping, BASE + "TLRPC$TL_boolTrue", false, errors);
        constructor(index, mapping, BASE + "TLRPC$TL_messages_affectedMessages", false, errors);
        constructor(index, mapping, BASE + "TLRPC$TL_error", false, errors);
        constructor(index, mapping, BASE + "Vector", true, errors);
        field(index, mapping, BASE + "TLRPC$TL_messages_affectedMessages", "TLRPC$TL_messages_affectedMessages", "pts", "I", errors);
        field(index, mapping, BASE + "TLRPC$TL_messages_affectedMessages", "TLRPC$TL_messages_affectedMessages", "pts_count", "I", errors);
        // Error fallback uses the protocol's literal public field names.
        field(index, mapping, BASE + "TLRPC$TL_error", null, "code", "I", errors);
        field(index, mapping, BASE + "TLRPC$TL_error", null, "text", "Ljava/lang/String;", errors);
        field(index, mapping, BASE + "tl.TL_account$updateStatus", "TL_account$updateStatus", "offline", "Z", errors);
        field(index, mapping, BASE + "TLRPC$TL_messages_readHistory", "TLRPC$TL_messages_readHistory", "peer",
                descriptor(mapping, BASE + "TLRPC$InputPeer"), errors);
        for (String name : new String[]{"channel_id", "chat_id"})
            field(index, mapping, BASE + "TLRPC$InputPeer", "TLRPC$InputPeer", name, "J", errors);
        // Audit both extraction of the suppressed range and the reply/reaction bound before dispatch.
        constructor(index, mapping, BASE + "TLRPC$TL_messages_readDiscussion", false, errors);
        if (Play74941.matches(index)) {
            constructor(index,mapping,BASE+"TLRPC$TL_messages_readHistory",false,errors);
            constructor(index,mapping,BASE+"TLRPC$TL_channels_readHistory",false,errors);
        }
        field(index, mapping, BASE + "TLRPC$InputPeer", "TLRPC$InputPeer", "user_id", "J", errors);
        for (String owner : new String[]{"TLRPC$TL_messages_readHistory", "TLRPC$TL_channels_readHistory"})
            field(index, mapping, BASE + owner, owner, "max_id", "I", errors);
        field(index, mapping, BASE + "TLRPC$TL_channels_readHistory", "TLRPC$TL_channels_readHistory", "channel",
                descriptor(mapping, BASE + "TLRPC$InputChannel"), errors);
        String discussion = "TLRPC$TL_messages_readDiscussion";
        field(index, mapping, BASE + discussion, discussion, "peer", descriptor(mapping, BASE + "TLRPC$InputPeer"), errors);
        for (String name : new String[]{"msg_id", "read_max_id"})
            field(index, mapping, BASE + discussion, discussion, name, "I", errors);
        for (String owner : new String[]{"TLRPC$TL_messages_sendReaction", "TLRPC$TL_messages_sendPaidReaction"})
            field(index, mapping, BASE + owner, owner, "msg_id", "I", errors);
        String reply = BASE + "TLRPC$InputReplyTo";
        for (String owner : new String[]{"TLRPC$TL_messages_sendMessage", "TLRPC$TL_messages_sendMedia", "TLRPC$TL_messages_sendMultiMedia"})
            field(index, mapping, BASE + owner, owner, "reply_to", descriptor(mapping, reply), errors);
        field(index, mapping, reply, null, "monoforum_peer_id", descriptor(mapping, BASE + "TLRPC$InputPeer"), errors);
        field(index,mapping,reply,null,"reply_to_msg_id","I",errors);
        String concrete = Play74941.matches(index) ? BASE+"TLRPC$TL_inputReplyToMessage" : reply;
        field(index,mapping,concrete,null,"top_msg_id","I",errors);
        if (!concrete.equals(reply) && !index.extendsClass(descriptor(mapping, concrete), descriptor(mapping,reply)))
            errors.add("Invalid concrete reply type");
        delegate(index, mapping, BASE + "RequestDelegate", false, errors);
        delegate(index, mapping, BASE + "RequestDelegateTimestamp", true, errors);
        return errors;
    }
    private static boolean hasTrueConstant(DexClass truth) {
        boolean[] found = new boolean[2];
        for (DexClass.Method m : truth.methodsNamed("<clinit>")) m.scan(new CodeScanner.Visitor() {
            public void constant(long value) { if ((int)value == 0x997275b5) found[0] = true; }
            public void string(int id) { if ("boolTrue".equals(truth.dex.string(id))) found[1] = true; }
        });
        return found[0] && found[1];
    }
    static boolean stripped(DexIndex index, DexClass type) {
        return Play74941.matches(index) && type != null && !type.isAbstract() && !type.isInterface()
                && type.methodsNamed("<init>").isEmpty()
                && Arrays.asList("rxc","yod","bpd","yed","s1d","ivc").contains(type.javaName())
                && index.extendsClass(type.descriptor,"Lorg/telegram/tgnet/TLObject;");
    }
    private static void constructor(DexIndex index, Mapping mapping, String source, boolean nullableArgument, List<String> errors) {
        DexClass type = cls(index, mapping, source);
        int count = 0;
        if (type != null && !type.isAbstract() && !type.isInterface()) for (DexClass.Method m : type.methods) {
            String[] p = m.parameterTypes();
            if (m.isConstructor() && !m.isStatic() && (nullableArgument
                    ? p.length == 1 && (p[0].startsWith("L") || p[0].startsWith("[")) : p.length == 0)) count++;
        }
        if (count != 1 && !stripped(index,type)) errors.add("Privacy response constructor unavailable/ambiguous: " + source);
    }
    private static void field(DexIndex index, Mapping mapping, String source, String alias, String name, String expected, List<String> errors) {
        String resolved = alias == null ? null : mapping.resolveField(alias, name);
        if (resolved == null) resolved = name;
        DexClass type = cls(index, mapping, source);
        Set<String> seen = new HashSet<>();
        DexClass.Field found = null;
        while (type != null && seen.add(type.descriptor)) {
            found = type.fieldNamed(resolved);
            if (found != null) break;
            type = type.superclass == null ? null : index.byDescriptor(type.superclass);
        }
        if (found == null || found.isStatic() || !found.type().equals(expected)) errors.add("Privacy field differs: " + source + "#" + name);
    }
    private static void delegate(DexIndex index, Mapping mapping, String source, boolean timestamp, List<String> errors) {
        DexClass type = cls(index, mapping, source);
        String tl = descriptor(mapping, BASE + "TLObject"), error = descriptor(mapping, BASE + "TLRPC$TL_error");
        String[] expected = timestamp ? new String[]{tl, error, "J"} : new String[]{tl, error};
        int count = 0;
        if (type != null && type.isInterface()) for (DexClass.Method m : type.methods)
            if (!m.isStatic() && m.returnType().equals("V") && Arrays.equals(m.parameterTypes(), expected)) count++;
        if (count != 1) errors.add("Privacy delegate differs: " + source);
    }
    private static DexClass cls(DexIndex index, Mapping mapping, String source) {
        String name = mapping.resolveClass(source); return index.findClass(name == null ? source : name);
    }
    private static String descriptor(Mapping mapping, String source) {
        String name = mapping.resolveClass(source); return DexNames.toDescriptor(name == null ? source : name);
    }
}
