package com.my.televip.features.ghostMode;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/** Only replay a range Telegram itself tried to read. Never infer visibility from stored messages. */
public final class ReadAfterSend {
    private static final long MAX_AGE_NS = 15L * 60 * 1_000_000_000;
    private final LongSupplier clock;
    private final Map<String, Receipt> recent = new LinkedHashMap<String, Receipt>() {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Receipt> eldest) {
            return size() > 64;
        }
    };
    private long generation;

    public ReadAfterSend() { this(System::nanoTime); }
    public ReadAfterSend(LongSupplier clock) { this.clock = clock; }

    private static String key(long account, long dialog, boolean channel) {
        return account + ":" + dialog + (channel ? ":channel" : ":dialog");
    }

    public synchronized void clear() {
        generation++;
        recent.clear();
    }

    /** Keep the latest scope per peer. A discussion must supersede any older whole-chat receipt. */
    public synchronized void remember(long account, long dialog, boolean channel, int topic, int maxId) {
        if (account <= 0 || dialog == 0) return;
        String key = key(account, dialog, channel);
        recent.remove(key);
        if (topic < 0 || maxId <= 0 || maxId == Integer.MAX_VALUE) return;
        recent.put(key, new Receipt(key, generation, clock.getAsLong(), topic, maxId));
    }

    public synchronized Receipt snapshot(long account, long dialog, boolean channel) {
        Receipt receipt = recent.get(key(account, dialog, channel));
        return valid(receipt, account, dialog, channel) ? receipt : null;
    }

    /** Re-check identity and policy lifetime, never replace the frozen range with a newer one. */
    public synchronized boolean valid(Receipt receipt, long account, long dialog, boolean channel) {
        return receipt != null && receipt.generation == generation
                && receipt.key.equals(key(account, dialog, channel))
                && clock.getAsLong() - receipt.created < MAX_AGE_NS;
    }

    public static final class Receipt {
        private final String key;
        private final long generation, created;
        public final int topic, maxId;

        private Receipt(String key, long generation, long created, int topic, int maxId) {
            this.key = key;
            this.generation = generation;
            this.created = created;
            this.topic = topic;
            this.maxId = maxId;
        }

        public Receipt forMessage(int topId, int replyId) {
            if (topId < 0 || replyId < 0) return null;
            if (topId > 0) return topId == topic ? this : null;
            // A direct post to a topic can carry only its root as the reply target.
            return topic == 0 || replyId == topic ? this : null;
        }

        public Receipt forReaction(int targetId) {
            // Reaction requests carry no topic. Never convert discussion history to dialog history.
            if (targetId <= 0 || topic != 0) return null;
            return new Receipt(key, generation, created, 0, Math.min(maxId, targetId));
        }
    }
}
