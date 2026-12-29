package com.suitefish.suitefishapk.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import com.suitefish.suitefishapk.R;
import com.suitefish.suitefishapk.net.Http;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Set;

/**
 * Loads app icons with a persistent on-disk cache (icons are downloaded once and
 * reused). A small in-memory cache avoids redecoding while scrolling.
 */
public final class ImageLoader {

    /** The web interface accepts pictures up to 8 MB. */
    private static final long MAX_BYTES = 10L * 1024 * 1024;
    /** Icons are shown at up to 72dp, so more pixels than this only cost memory. */
    private static final int MAX_PIXELS = 384;

    private static final LruCache<String, Bitmap> MEM =
            new LruCache<String, Bitmap>((int) Math.min(Runtime.getRuntime().maxMemory() / 16, 32L << 20)) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };

    private ImageLoader() {
    }

    /** Cache directory for downloaded icons. */
    public static File cacheDir(File filesRoot) {
        return new File(filesRoot, "images");
    }

    /** Deterministic local filename for a given image URL. */
    public static File fileFor(File filesRoot, String url) {
        return new File(cacheDir(filesRoot), hash(url) + ".img");
    }

    /**
     * Ensures the image at {@code url} is cached locally; returns the local file path,
     * or null on failure. Blocking: call it from a background thread.
     */
    public static String ensureCached(File filesRoot, String url) {
        if (url == null || url.trim().isEmpty()) return null;
        File f = fileFor(filesRoot, url);
        if (f.length() > 0) return f.getAbsolutePath();
        try {
            Http.download(url, f, MAX_BYTES, null, null);
        } catch (IOException e) {
            return null;
        }
        if (bounds(f.getPath()) == null) { // an error page, for example
            //noinspection ResultOfMethodCallIgnored
            f.delete();
            return null;
        }
        return f.getAbsolutePath();
    }

    /** Deletes cached icons that no catalog entry uses any more. */
    public static void prune(File filesRoot, Set<String> usedPaths) {
        File[] files = cacheDir(filesRoot).listFiles();
        if (files == null) return;
        for (File f : files) {
            //noinspection ResultOfMethodCallIgnored
            if (!usedPaths.contains(f.getAbsolutePath())) f.delete();
        }
    }

    /**
     * Binds an icon into an ImageView. Uses the pre-resolved local path when present,
     * otherwise falls back to the placeholder. Decoding happens off the main thread.
     */
    public static void bind(ImageView view, String localPath) {
        view.setTag(localPath);
        Bitmap cached = localPath == null ? null : MEM.get(localPath);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageResource(R.drawable.ic_placeholder);
        if (localPath == null) return;
        Bg.runImage(() -> {
            Bitmap bmp = decode(localPath);
            if (bmp == null) return;
            MEM.put(localPath, bmp);
            Bg.post(() -> {
                if (localPath.equals(view.getTag())) {
                    view.setImageBitmap(bmp);
                }
            });
        });
    }

    /** Width and height of a picture without loading it, or null if it is not one. */
    private static BitmapFactory.Options bounds(String path) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, opts);
        return opts.outWidth > 0 && opts.outHeight > 0 ? opts : null;
    }

    private static Bitmap decode(String path) {
        BitmapFactory.Options opts = bounds(path);
        if (opts == null) return null;
        opts.inJustDecodeBounds = false;
        opts.inSampleSize = sampleSize(opts.outWidth, opts.outHeight);
        try {
            return BitmapFactory.decodeFile(path, opts);
        } catch (OutOfMemoryError e) {
            return null; // the placeholder stays
        }
    }

    /** How much to shrink a picture so that its longer side needs at most twice MAX_PIXELS. */
    static int sampleSize(int width, int height) {
        int sample = 1;
        while (Math.max(width, height) / (sample * 2) >= MAX_PIXELS) sample *= 2;
        return sample;
    }

    private static String hash(String s) {
        try {
            return Http.hex(MessageDigest.getInstance("SHA-1").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every Android version has it
        }
    }
}
