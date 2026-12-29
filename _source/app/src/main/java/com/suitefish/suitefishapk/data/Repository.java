package com.suitefish.suitefishapk.data;

import android.content.Context;
import android.database.sqlite.SQLiteException;
import android.os.SystemClock;

import com.suitefish.suitefishapk.model.AppItem;
import com.suitefish.suitefishapk.net.ApiClient;
import com.suitefish.suitefishapk.net.Http;
import com.suitefish.suitefishapk.net.ServerConfig;
import com.suitefish.suitefishapk.util.ImageLoader;
import com.suitefish.suitefishapk.util.InstallUtils;
import com.suitefish.suitefishapk.util.Prefs;
import com.suitefish.suitefishapk.util.VersionUtils;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Coordinates the network API, the local catalog database and the on-disk caches.
 * All heavy methods are blocking and must be called from a background thread.
 */
public class Repository {

    /** The catalog was loaded but could not be saved, usually because the storage is full. */
    public static final class StorageException extends IOException {
        StorageException(Throwable cause) {
            super("Could not save the catalog", cause);
        }
    }

    /** The automatic sync and a tap on "Sync" must not write at the same time. */
    private static final Object SYNC = new Object();
    /** Counts resets. A sync that started before a reset must not write its data back. */
    private static final AtomicInteger RESETS = new AtomicInteger();
    /** An installer file is kept this long, because Android reads it while installing. */
    private static final long KEEP_DOWNLOADS = 24L * 60 * 60 * 1000;
    /** Waiting time in ms for icons that never arrive, for all of them together. */
    private static final long MAX_ICON_WAIT = 60_000;

    private final Context ctx;
    private final CatalogDb db;
    private final Prefs prefs;

    public Repository(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.db = CatalogDb.getInstance(this.ctx);
        this.prefs = new Prefs(this.ctx);
    }

    public CatalogDb db() {
        return db;
    }

    private ApiClient api() {
        return new ApiClient(ctx, ServerConfig.from(prefs));
    }

    /**
     * Fetches the catalog from the active server, stores it locally, then downloads
     * any not-yet-cached icons. Returns the number of stored apps.
     */
    public int syncCatalog() throws IOException {
        synchronized (SYNC) {
            int resets = RESETS.get();
            List<AppItem> remote = api().fetchCatalog();
            try {
                synchronized (RESETS) {
                    if (RESETS.get() != resets) throw new IOException("Local data was reset");
                    db.replaceAll(remote);
                    prefs.setLastSync(System.currentTimeMillis());
                }
                cacheImages(resets);
                return db.count();
            } catch (SQLiteException e) {
                throw new StorageException(e);
            }
        }
    }

    /** Downloads and records local paths for any catalog icons not yet cached. */
    private void cacheImages(int resets) {
        File root = ctx.getFilesDir();
        Set<String> used = new HashSet<>();
        long waited = 0;
        for (AppItem it : db.query(null, null)) {
            if (it.imageUrl == null || it.imageUrl.isEmpty()) continue;
            if (RESETS.get() != resets) return;
            long start = SystemClock.elapsedRealtime();
            String path = ImageLoader.ensureCached(root, it.imageUrl);
            if (path == null) {
                // With a picture server that hangs, the sync would otherwise take hours.
                waited += SystemClock.elapsedRealtime() - start;
                if (waited > MAX_ICON_WAIT) return;
                continue;
            }
            used.add(path);
            if (!path.equals(it.cachedImagePath)) {
                db.updateImagePath(it.packageName, path);
            }
        }
        ImageLoader.prune(root, used);
    }

    /** Download and check an APK for a catalog item (blocking). progress may be null. */
    public File downloadApk(AppItem item, Http.Progress progress) throws IOException {
        return api().downloadApk(item, progress);
    }

    /** Removes installer files after a day, and those of version 1.0.4 and older at once. */
    public static void cleanDownloads(Context ctx) {
        deleteRecursive(oldDownloadsDir(ctx));
        File[] files = ApiClient.downloadsDir(ctx).listFiles();
        if (files == null) return;
        long limit = System.currentTimeMillis() - KEEP_DOWNLOADS;
        for (File f : files) {
            if (f.lastModified() < limit) deleteRecursive(f);
        }
    }

    /** Up to version 1.0.4 the files were in shared storage. */
    private static File oldDownloadsDir(Context ctx) {
        File ext = ctx.getExternalFilesDir(null);
        return ext == null ? null : new File(ext, "downloads");
    }

    /**
     * Fills installed / installedVersion / updateAvailable on each item from the
     * platform package manager.
     */
    public void decorateInstallState(List<AppItem> items) {
        for (AppItem it : items) decorateInstallState(it);
    }

    public void decorateInstallState(AppItem it) {
        String iv = InstallUtils.installedVersion(ctx, it.packageName);
        it.installed = iv != null;
        it.installedVersion = iv;
        it.updateAvailable = iv != null && VersionUtils.isNewer(it.version, iv);
    }

    /**
     * Deletes every piece of local state: catalog rows, cached icons and downloaded
     * APKs. Does not touch installed apps or the server preference.
     */
    public void wipeLocalData() {
        synchronized (RESETS) {
            RESETS.incrementAndGet();
            db.wipe();
            deleteRecursive(ImageLoader.cacheDir(ctx.getFilesDir()));
            deleteRecursive(oldDownloadsDir(ctx));
            deleteRecursive(ApiClient.downloadsDir(ctx));
            prefs.setLastSync(0L);
        }
    }

    private static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) deleteRecursive(c);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
