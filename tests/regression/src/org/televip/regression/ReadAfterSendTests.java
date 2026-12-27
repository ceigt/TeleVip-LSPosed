package org.televip.regression;

import com.my.televip.features.ghostMode.ReadAfterSend;
import com.my.televip.features.ghostMode.ReadAfterSend.Receipt;
import com.my.televip.virtuals.tgnet.RequestDelegate;

/** Production range selection and delegate wrappers. No Telegram requests leave this process. */
public final class ReadAfterSendTests {
    public interface Normal { void run(Object response, Object error); }
    public interface Timed { void run(Object response, Object error, long timestamp); }
    private static int checks;
    private static void check(boolean pass, String message) {
        checks++;
        if (!pass) throw new AssertionError(message);
    }

    public static int run() {
        checks = 0;
        long[] clock = {123L};
        ReadAfterSend reads = new ReadAfterSend(() -> clock[0]);
        check(reads.snapshot(101, 42, false) == null, "read without a suppressed request");
        reads.remember(101, 42, false, 0, 120);
        Receipt normal = reads.snapshot(101, 42, false);
        check(reads.snapshot(102, 42, false) == null, "cross-account receipt");
        check(reads.snapshot(101, 43, false) == null, "cross-dialog receipt");
        check(reads.snapshot(101, 42, true) == null, "channel and chat IDs conflated");
        check(normal.forReaction(100).maxId == 100, "old reaction acknowledged later messages");
        check(normal.forReaction(140).maxId == 120, "reaction exceeded known read range");
        check(normal.forReaction(-2) == null && normal.forReaction(0) == null, "pending reaction accepted");
        check(normal.forMessage(0, 17) == normal && normal.forMessage(20, 22) == null, "reply scope");

        int[] counts = {0, 0};
        Receipt frozen = normal.forMessage(0, 0);
        Normal wrapped = (Normal) RequestDelegate.afterSuccess((Normal) (result, error) -> counts[0]++,
                Normal.class, () -> counts[1] = frozen.maxId);
        reads.remember(101, 42, false, 0, 123);
        wrapped.run(null, new Object());
        check(counts[0] == 1 && counts[1] == 0, "failed send advanced read range");
        wrapped.run(new Object(), null);
        check(counts[0] == 2 && counts[1] == 120, "new arrivals widened successful receipt");
        check(reads.valid(frozen, 101, 42, false) && !reads.valid(frozen, 102, 42, false), "owner changed");
        Receipt reaction = normal.forReaction(83);
        Timed timed = (Timed) RequestDelegate.afterSuccess(
                (Timed) (result, error, time) -> counts[0] = (int) time, Timed.class, () -> counts[1] = reaction.maxId);
        timed.run(new Object(), null, 777L);
        check(counts[0] == 777 && counts[1] == 83, "timestamp callback or reaction bound lost");

        reads.remember(101, -9, true, 0, 200);
        reads.remember(101, -9, true, 15, 180);
        Receipt thread = reads.snapshot(101, -9, true);
        check(thread.topic == 15 && thread.maxId == 180, "discussion flattened");
        check(thread.forMessage(15, 18) == thread && thread.forMessage(0, 15) == thread, "topic send rejected");
        check(thread.forMessage(17, 18) == null && thread.forMessage(0, 0) == null, "wrong topic allowed");
        check(thread.forReaction(18) == null, "ambiguous reaction used discussion history");
        reads.clear();
        check(reads.snapshot(101, -9, true) == null && !reads.valid(frozen, 101, 42, false), "settings change retained receipt");
        reads.remember(101, 42, false, 0, 160);
        reads.remember(101, 42, false, 0, Integer.MAX_VALUE);
        check(reads.snapshot(101, 42, false) == null, "unbounded sentinel accepted");
        reads.remember(101, 42, false, 0, 160);
        clock[0] += 16L * 60 * 1_000_000_000;
        check(reads.snapshot(101, 42, false) == null, "stale receipt");
        for (int i = 1; i <= 65; i++) reads.remember(101, i, false, 0, 160);
        check(reads.snapshot(101, 1, false) == null && reads.snapshot(101, 65, false) != null, "unbounded history");
        return checks;
    }
}
