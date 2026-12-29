package com.suitefish.suitefishapk.net;

import android.annotation.SuppressLint;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import javax.net.ssl.HttpsURLConnection;

/**
 * Tiny HTTPS client built on HttpsURLConnection. HTTPS is required for every request,
 * including every step of a redirect, and nothing is read without an upper limit.
 *
 * Certificates are checked by Android. The only exception is a custom server whose
 * certificate the user chose to accept, see {@link SelfSignedTls}.
 */
public final class Http {

    private static final int CONNECT_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 30000;
    private static final int MAX_REDIRECTS = 5;
    /** Far above any real catalog. */
    private static final int MAX_TEXT = 8 * 1024 * 1024;
    /** Storage that a download must leave free. */
    private static final long SPACE_RESERVE = 50L * 1024 * 1024;
    /** The free storage is looked up again after this much data. */
    private static final long SPACE_INTERVAL = 8L * 1024 * 1024;

    /** The server answered with an error status. */
    public static final class StatusException extends IOException {
        public final int code;

        StatusException(int code, URL url) {
            super("HTTP " + code + " for " + url);
            this.code = code;
        }
    }

    /** The device has not enough free storage for a download. */
    public static final class NoSpaceException extends IOException {
        NoSpaceException() {
            super("Not enough free storage");
        }
    }

    /** The downloaded data is not what the catalog announced. */
    public static final class DamagedException extends IOException {
        DamagedException(String message) {
            super(message);
        }
    }

    /** The user stopped the download. */
    public static final class CancelledException extends IOException {
        CancelledException() {
            super("Cancelled");
        }
    }

    /** Both methods are called on the downloading thread. */
    public interface Progress {
        /** Called once per full percent, and never if the server does not announce the size. */
        void onProgress(int percent);

        /** Asked again and again; true ends the download. */
        boolean isCancelled();
    }

    private Http() {
    }

    // ---- Addresses ----

    /** Only complete https addresses without a user name in them. */
    static URL httpsUrl(String url) throws IOException {
        if (url == null) throw new IOException("No address");
        URL u = new URL(url.trim());
        if (!"https".equalsIgnoreCase(u.getProtocol()) || u.getHost().isEmpty() || u.getUserInfo() != null) {
            throw new IOException("Only HTTPS addresses are allowed: " + url);
        }
        return u;
    }

    static boolean isHttpsUrl(String url) {
        try {
            httpsUrl(url);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    static URL redirectTarget(URL from, String location) throws IOException {
        if (location == null || location.isEmpty()) throw new IOException("Redirect without a target");
        return httpsUrl(new URL(from, location).toString());
    }

    // ---- Requests ----

    /** Connects and follows redirects. Returns a connection that answered with 2xx. */
    private static HttpsURLConnection connect(String url, boolean file) throws IOException {
        URL u = httpsUrl(url);
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            HttpsURLConnection c = (HttpsURLConnection) u.openConnection();
            boolean keep = false;
            try {
                // Decided for every hop: a redirect to another host gets the normal checks.
                SelfSignedTls.apply(c, u);
                c.setConnectTimeout(CONNECT_TIMEOUT);
                c.setReadTimeout(READ_TIMEOUT);
                c.setInstanceFollowRedirects(false);
                c.setRequestProperty("User-Agent", "Suitefish-Android");
                c.setRequestProperty("Accept", file ? "*/*" : "application/json, */*");
                // Without compression the announced length is the length of the file.
                if (file) c.setRequestProperty("Accept-Encoding", "identity");
                int code = c.getResponseCode();
                if (code >= 200 && code < 300) {
                    keep = true;
                    return c;
                }
                boolean redirect = code == 301 || code == 302 || code == 303 || code == 307 || code == 308;
                if (!redirect) throw new StatusException(code, u);
                u = redirectTarget(u, c.getHeaderField("Location"));
            } finally {
                if (!keep) c.disconnect();
            }
        }
        throw new IOException("Too many redirects: " + url);
    }

    /** GET a URL and return the body as a UTF-8 string. Throws on non-2xx. */
    public static String getString(String url) throws IOException {
        HttpsURLConnection c = connect(url, false);
        try (InputStream in = new BufferedInputStream(c.getInputStream())) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                if (bos.size() + n > MAX_TEXT) throw new IOException("Answer is too large: " + url);
                bos.write(buf, 0, n);
            }
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }

    /**
     * Downloads a URL to a file. The file only appears once it is complete and correct;
     * an interrupted or damaged download leaves nothing behind.
     *
     * @param maxBytes upper limit for the size
     * @param sha256   expected SHA-256 as hex, or null if it is not known
     * @param progress may be null
     */
    @SuppressLint("UsableSpace") // the exact call needs Android 8; this one is only more careful
    public static void download(String url, File dest, long maxBytes, String sha256, Progress progress)
            throws IOException {
        File dir = dest.getParentFile();
        if (dir == null) throw new IOException("No folder for " + dest);
        // In private storage this only fails if nothing at all can be written any more.
        if (!dir.isDirectory() && !dir.mkdirs()) throw new NoSpaceException();
        HttpsURLConnection c = connect(url, true);
        File part = null;
        try {
            long length = c.getContentLengthLong();
            if (length > maxBytes) throw new IOException("File is too large: " + url);
            if (dir.getUsableSpace() < Math.max(length, 0) + SPACE_RESERVE) throw new NoSpaceException();
            part = File.createTempFile("download", ".part", dir);
            MessageDigest digest = sha256();
            long total = copy(c, part, digest, length, maxBytes, progress);
            if (length >= 0 && total != length) throw new IOException("Download ended early: " + url);
            if (sha256 != null && !sha256.equalsIgnoreCase(hex(digest.digest()))) {
                throw new DamagedException("Checksum does not match: " + url);
            }
            if (!part.renameTo(dest)) throw new IOException("Could not store " + dest);
        } finally {
            c.disconnect();
            //noinspection ResultOfMethodCallIgnored
            if (part != null) part.delete(); // already gone if everything went well
        }
    }

    @SuppressLint("UsableSpace")
    private static long copy(HttpsURLConnection c, File part, MessageDigest digest, long length,
                             long maxBytes, Progress progress) throws IOException {
        long total = 0;
        long nextSpaceCheck = 0;
        int shown = -1;
        try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(part)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) != -1) {
                if (progress != null && progress.isCancelled()) throw new CancelledException();
                total += n;
                if (total > maxBytes) throw new IOException("File is too large");
                // A server does not have to announce the length, and could fill the storage then.
                if (total >= nextSpaceCheck) {
                    if (part.getUsableSpace() < SPACE_RESERVE) throw new NoSpaceException();
                    nextSpaceCheck = total + SPACE_INTERVAL;
                }
                try {
                    out.write(buf, 0, n);
                } catch (IOException e) {
                    throw part.getUsableSpace() < buf.length ? new NoSpaceException() : e;
                }
                digest.update(buf, 0, n);
                int percent = length > 0 ? (int) (total * 100 / length) : -1;
                if (progress != null && percent != shown) {
                    shown = percent;
                    progress.onProgress(percent);
                }
            }
            out.getFD().sync();
        }
        return total;
    }

    static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every Android version has it
        }
    }

    public static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
