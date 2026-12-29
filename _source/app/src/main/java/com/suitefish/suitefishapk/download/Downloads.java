package com.suitefish.suitefishapk.download;

import android.content.Context;

import com.suitefish.suitefishapk.data.Repository;
import com.suitefish.suitefishapk.model.AppItem;
import com.suitefish.suitefishapk.net.Http;
import com.suitefish.suitefishapk.util.Bg;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The running downloads, and the finished ones whose result nobody has seen yet. They do
 * not belong to a screen, so leaving it does not end them. {@link DownloadService} keeps
 * them alive while the app is in the background.
 *
 * Everything here is only used on the main thread, except where noted.
 */
public final class Downloads {

    public interface Listener {
        void onDownloadsChanged();
    }

    /** One download. It is running until it has either a file or an error. */
    public static final class Entry {
        public final String packageName;
        public final String name;
        /** -1 as long as the size is not known. */
        public int percent = -1;
        /** The checked file, ready to be installed. */
        public File apk;
        public IOException error;
        private volatile boolean cancelled; // also read by the downloading thread

        private Entry(AppItem item) {
            packageName = item.packageName;
            name = item.name != null && !item.name.isEmpty() ? item.name : item.packageName;
        }

        public boolean isRunning() {
            return apk == null && error == null;
        }
    }

    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();
    private static final List<Listener> LISTENERS = new ArrayList<>();

    private Downloads() {
    }

    public static void addListener(Listener l) {
        LISTENERS.add(l);
    }

    public static void removeListener(Listener l) {
        LISTENERS.remove(l);
    }

    private static void changed() {
        for (Listener l : new ArrayList<>(LISTENERS)) l.onDownloadsChanged();
    }

    /** Must be called while the app is visible, otherwise Android refuses the service. */
    public static void start(Context context, AppItem item) {
        if (isRunning(item.packageName)) return;
        final Context ctx = context.getApplicationContext();
        final Entry entry = new Entry(item);
        ENTRIES.put(entry.packageName, entry);
        DownloadNotifications.cancelResult(ctx, entry.packageName);
        Bg.run(() -> run(ctx, item, entry));
        DownloadService.start(ctx);
        changed();
    }

    /** On a background thread. */
    private static void run(Context ctx, AppItem item, Entry entry) {
        File apk = null;
        IOException error = null;
        try {
            apk = new Repository(ctx).downloadApk(item, new Http.Progress() {
                @Override
                public void onProgress(int percent) {
                    Bg.post(() -> {
                        entry.percent = percent;
                        if (isCurrent(entry)) changed();
                    });
                }

                @Override
                public boolean isCancelled() {
                    return entry.cancelled;
                }
            });
        } catch (IOException e) {
            error = e;
        }
        final File file = apk;
        final IOException failure = error;
        Bg.post(() -> {
            if (!isCurrent(entry)) return; // cancelled
            entry.apk = file;
            entry.error = failure;
            changed();
            // The screen of this app takes the result at once if it is visible.
            if (isCurrent(entry)) DownloadNotifications.showResult(ctx, entry);
        });
    }

    private static boolean isCurrent(Entry entry) {
        return ENTRIES.get(entry.packageName) == entry;
    }

    /** The oldest running download, or null if none is running. */
    static Entry firstRunning() {
        for (Entry e : ENTRIES.values()) {
            if (e.isRunning()) return e;
        }
        return null;
    }

    /** The running download of an app, or null. */
    public static Entry running(String packageName) {
        Entry e = ENTRIES.get(packageName);
        return e != null && e.isRunning() ? e : null;
    }

    public static boolean isRunning(String packageName) {
        return running(packageName) != null;
    }

    /** Hands out the result of a finished download, once. Null if there is none. */
    public static Entry takeResult(Context ctx, String packageName) {
        Entry e = ENTRIES.get(packageName);
        if (e == null || e.isRunning()) return null;
        ENTRIES.remove(packageName);
        DownloadNotifications.cancelResult(ctx, packageName);
        return e;
    }

    public static void cancel(String packageName) {
        Entry e = running(packageName);
        if (e == null) return;
        e.cancelled = true;
        ENTRIES.remove(packageName);
        changed();
    }

    /** Ends everything and forgets all results, because the local data is being deleted. */
    public static void clear(Context ctx) {
        for (Entry e : new ArrayList<>(ENTRIES.values())) {
            e.cancelled = true;
            DownloadNotifications.cancelResult(ctx, e.packageName);
        }
        ENTRIES.clear();
        changed();
    }
}
