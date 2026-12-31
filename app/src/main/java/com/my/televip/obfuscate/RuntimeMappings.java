package com.my.televip.obfuscate;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.my.televip.logging.Logger;
import com.my.televip.obfuscate.dex.DexIndex;
import com.my.televip.obfuscate.resolve.Mapping;
import com.my.televip.obfuscate.resolve.Resolver;
import com.my.televip.obfuscate.resolve.TelegramFingerprints;
import com.my.televip.utils.Utils;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/** Resolve only this installed APK. Never wait for a scan on the activity thread. */
public final class RuntimeMappings {
    private static final Object lock = new Object();
    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static final List<Runnable> listeners = new ArrayList<>();
    private static volatile Mapping active = new Mapping();
    private static volatile boolean ready;
    private static boolean started;
    private static volatile boolean verifiedLegacy;
    private static volatile String activeDigest;
    private static volatile String summary = "compatibility scan pending";
    private RuntimeMappings() {}
    public static Mapping active() { return active; }
    public static boolean isReady() { return ready; }
    public static boolean mayUseLegacyTable() { return verifiedLegacy; }
    public static String apkDigest() { return activeDigest; }
    public static String summary() { return summary; }

    public static void prefetch(String packageName, ClassLoader loader) {
        String text = String.valueOf(loader);
        int start = text.indexOf("/data/app/"), end = start < 0 ? -1 : text.indexOf(".apk", start);
        if (end > start) start(packageName, new File(text.substring(start, end + 4)),
                new File("/data/user/" + android.os.Process.myUid() / 100000 + "/" + packageName + "/cache"));
    }

    public static void prefetch(String packageName, File apk, File cacheDir) {
        start(packageName, apk, cacheDir);
    }

    /** False means no worker was available and the caller must retry, with no listener retained. */
    public static boolean whenReady(Context context, Runnable callback) {
        synchronized (lock) {
            if (ready) return ui.post(callback);
            if (!started) {
                String path = context.getApplicationInfo().sourceDir;
                if (path == null || !start(context.getPackageName(), new File(path), context.getCacheDir())) return false;
            }
            listeners.add(callback);
            return true;
        }
    }

    private static boolean start(String pkg, File apk, File cacheDir) {
        synchronized (lock) {
            if (started) return true;
            if (apk == null || !apk.isFile() || !apk.canRead() || cacheDir == null) return false;
            Thread worker = new Thread(() -> resolve(pkg, apk, cacheDir), "TeleVip-compat");
            worker.setPriority(Thread.NORM_PRIORITY - 1);
            worker.start();
            started = true;
            return true;
        }
    }

    private static String cacheName(String digest) {
        return "mapping-" + digest + "-f" + TelegramFingerprints.VERSION + "-i2.txt";
    }

    private static void resolve(String pkg, File apk, File cacheDir) {
        long began = System.nanoTime();
        try {
            File dir = new File(cacheDir, "televip-compat");
            String stamp = fastStamp(apk);
            File sidecar = new File(dir, "fast-v1-f" + TelegramFingerprints.VERSION + ".txt");
            String digest = null;
            Mapping mapping = null;
            if (stamp != null && sidecar.isFile()) {
                try {
                    String[] meta = read(sidecar).split("\n", -1);
                    if (meta.length == 4 && meta[3].isEmpty() && stamp.equals(meta[0])
                            && meta[1].matches("[0-9a-f]{64}") && cacheName(meta[1]).equals(meta[2])) {
                        File fastCache = new File(dir, cacheName(meta[1]));
                        if (fastCache.isFile()) {
                            mapping = Mapping.deserialize(read(fastCache));
                            digest = meta[1];
                            summary = "cached symbols=" + mapping.size();
                        }
                    }
                } catch (Exception ignored) {
                    mapping = null;
                    digest = null;
                }
            }
            if (digest == null) digest = sha256(apk);
            activeDigest = digest;
            // Only this exact, previously audited Play Store APK may supplement missing symbols.
            verifiedLegacy = "org.telegram.messenger".equals(pkg) && digest.equals(
                    "7ebd25d6bce15f7195b0b06d0c74d276182e203e6012eabf57d951daccb9b8e5");
            File cache = new File(dir, cacheName(digest));
            if (mapping == null && cache.isFile()) {
                try {
                    mapping = Mapping.deserialize(read(cache));
                    summary = "cached symbols=" + mapping.size();
                } catch (Exception corrupt) { Logger.w("Compatibility cache rejected: " + corrupt); }
            }
            if (mapping == null) {
                Resolver.Report report = new Resolver.Report();
                mapping = new Resolver(DexIndex.fromApk(apk, digest), TelegramFingerprints.owners())
                        .resolve(TelegramFingerprints.all(), report);
                summary = "resolved=" + mapping.size() + ", ambiguous=" + report.count(Resolver.Outcome.AMBIGUOUS)
                        + ", missing=" + report.count(Resolver.Outcome.UNRESOLVED);
                if (dir.isDirectory() || dir.mkdirs()) {
                    try {
                        write(cache, mapping.serialize());
                        File[] files = dir.listFiles();
                        if (files != null) for (File old : files) {
                            String n = old.getName();
                            if ((!old.equals(cache) && n.startsWith("mapping-") && n.endsWith(".txt"))
                                    || (!old.equals(sidecar) && n.startsWith("fast-v1-f") && n.endsWith(".txt")))
                                old.delete();
                        }
                    } catch (IOException failure) { Logger.w("Compatibility cache write failed: " + failure); }
                }
            }
            if (stamp != null && (dir.isDirectory() || dir.mkdirs())) {
                String expectedMeta = stamp + "\n" + digest + "\n" + cache.getName() + "\n";
                try {
                    if (!sidecar.isFile() || !expectedMeta.equals(read(sidecar))) write(sidecar, expectedMeta);
                } catch (IOException ignored) {}
            }
            active = mapping;
            summary += ", legacy supplement=" + verifiedLegacy + ", time=" + (System.nanoTime()-began)/1000000 + " ms";
            Logger.l("Compatibility: " + summary);
        } catch (Throwable error) {
            // No stale table on an unknown build, even when the scan failed.
            active = new Mapping();
            summary = "scan failed; real names only: " + error;
            Logger.e(error);
        } finally {
            synchronized (lock) {
                ready = true;
                for (Runnable listener : listeners) ui.post(listener);
                listeners.clear();
            }
        }
    }

    private static String fastStamp(File apk) {
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(apk)) {
            StringBuilder sb = new StringBuilder(128);
            sb.append(apk.getAbsolutePath()).append('|').append(apk.length()).append('|').append(apk.lastModified());
            for (int n = 1; ; n++) {
                String name = n == 1 ? "classes.dex" : "classes" + n + ".dex";
                java.util.zip.ZipEntry entry = zip.getEntry(name);
                if (entry == null) break;
                sb.append('|').append(name).append(':').append(entry.getSize()).append(':').append(entry.getCrc());
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[65536]; int n;
            while ((n = in.read(buffer)) != -1) digest.update(buffer, 0, n);
        }
        StringBuilder result = new StringBuilder();
        for (byte b : digest.digest()) result.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
        return result.toString();
    }
    private static String read(File file) throws IOException {
        if (file.length() > 2 * 1024 * 1024) throw new IOException("Oversized mapping cache");
        try (InputStream in = new FileInputStream(file); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] bytes = new byte[8192]; int n;
            while ((n = in.read(bytes)) != -1) out.write(bytes, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
    private static void write(File file, String value) throws IOException {
        File tmp = File.createTempFile("mapping-", ".tmp", file.getParentFile());
        try {
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(value.getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            if (!tmp.renameTo(file)) throw new IOException("Mapping cache rename failed");
        } finally {
            tmp.delete();
        }
    }
}
