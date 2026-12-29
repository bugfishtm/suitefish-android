package com.suitefish.suitefishapk.net;

import android.content.Context;

import com.suitefish.suitefishapk.model.AppItem;
import com.suitefish.suitefishapk.util.InstallUtils;
import com.suitefish.suitefishapk.util.LanguageUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * High-level access to the Suitefish catalog API and the file downloads.
 */
public class ApiClient {

    /** The server answered, but not with a Suitefish catalog. */
    public static final class FormatException extends IOException {
        FormatException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** No app comes close to this; it only stops a server that never stops sending. */
    private static final long MAX_APK = 8L * 1024 * 1024 * 1024;

    // Same rule as in the web interface (app/packages.php).
    private static final Pattern PACKAGE =
            Pattern.compile("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+");
    private static final Pattern SHA256 = Pattern.compile("[0-9a-fA-F]{64}");

    private final Context ctx;
    private final ServerConfig server;

    public ApiClient(Context ctx, ServerConfig server) {
        this.ctx = ctx.getApplicationContext();
        this.server = server;
    }

    /** GET fetch.php (with the device's API language) and parse the JSON array of apps. */
    public List<AppItem> fetchCatalog() throws IOException {
        String body = Http.getString(server.fetchUrl(LanguageUtils.apiLanguageCode()));
        return parse(body);
    }

    static List<AppItem> parse(String body) throws IOException {
        List<AppItem> out = new ArrayList<>();
        try {
            JSONArray arr = extractArray(body);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                AppItem it = new AppItem();
                it.packageName = optStr(o, "app_package", 255);
                it.name = optStr(o, "app_name", 200);
                it.category = optStr(o, "app_category", 100);
                it.version = optStr(o, "app_version", 100);
                it.description = optStr(o, "app_description", 20000);
                it.imageUrl = httpsOrNull(optStr(o, "app_image_url", 2000));
                it.downloadUrl = httpsOrNull(optStr(o, "app_download_url", 2000));
                it.sha256 = sha256OrNull(optStr(o, "app_sha256", 64));
                if (isPackageName(it.packageName)) {
                    out.add(it);
                }
            }
        } catch (JSONException e) {
            throw new FormatException("Malformed catalog response", e);
        } catch (StackOverflowError e) {
            // Android reads nested JSON recursively, so "[[[[…" would end the app at every start.
            throw new FormatException("Catalog response is nested too deeply", e);
        }
        return out;
    }

    /** Accepts either a bare JSON array or an object wrapping one (e.g. {"apps":[...]}). */
    private static JSONArray extractArray(String body) throws JSONException, IOException {
        String s = body == null ? "" : body.trim();
        if (s.startsWith("[")) {
            return new JSONArray(s);
        }
        if (s.startsWith("{")) {
            JSONObject obj = new JSONObject(s);
            for (String key : new String[]{"apps", "data", "results", "list"}) {
                JSONArray a = obj.optJSONArray(key);
                if (a != null) return a;
            }
        }
        throw new FormatException("Response is not a JSON array", null);
    }

    private static String optStr(JSONObject o, String key, int max) {
        if (o.isNull(key)) return null;
        String v = o.optString(key, "").trim();
        return v.length() > max ? v.substring(0, max) : v;
    }

    // ---- Checks of what a server sends ----

    static boolean isPackageName(String s) {
        return s != null && PACKAGE.matcher(s).matches();
    }

    static String httpsOrNull(String url) {
        return Http.isHttpsUrl(url) ? url : null;
    }

    /** Servers before web interface 1.1.1 do not send a checksum. */
    static String sha256OrNull(String s) {
        return s != null && SHA256.matcher(s).matches() ? s : null;
    }

    // ---- Files ----

    /**
     * Where downloaded APKs are kept: private storage, because on older Android versions
     * other apps could replace a file in the shared storage before it gets installed.
     */
    public static File downloadsDir(Context ctx) {
        return new File(ctx.getFilesDir(), "downloads");
    }

    /**
     * Downloads the APK of an item and makes sure that it is the announced app.
     * Anything else is deleted again and never reaches the installer.
     */
    public File downloadApk(AppItem item, Http.Progress progress) throws IOException {
        if (item.downloadUrl == null) throw new IOException("No download URL");
        File dest = new File(downloadsDir(ctx), fileName(item.packageName, item.version));
        Http.download(item.downloadUrl, dest, MAX_APK, item.sha256, progress);
        String found = InstallUtils.packageNameOf(ctx, dest);
        if (!item.packageName.equals(found)) {
            //noinspection ResultOfMethodCallIgnored
            dest.delete();
            throw new Http.DamagedException("Expected " + item.packageName + " but got " + found);
        }
        return dest;
    }

    static String fileName(String packageName, String version) {
        String v = version == null || version.isEmpty() ? "0" : version;
        String name = (packageName + "_" + v).replaceAll("[^a-zA-Z0-9._-]", "_");
        return (name.length() > 180 ? name.substring(0, 180) : name) + ".apk";
    }
}
