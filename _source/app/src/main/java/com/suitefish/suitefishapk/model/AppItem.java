package com.suitefish.suitefishapk.model;

/**
 * A single catalog entry as returned by fetch.php.
 */
public class AppItem {
    public String packageName;
    public String name;
    public String category;
    public String version;
    public String description;
    public String imageUrl;
    public String downloadUrl;
    /** Expected SHA-256 of the APK as hex, or null if the server does not send it. */
    public String sha256;

    /** Local absolute path of the cached image, resolved at query time. May be null. */
    public String cachedImagePath;

    // Install state, filled in by the UI layer from PackageManager.
    public boolean installed;
    public String installedVersion;
    public boolean updateAvailable;

    public AppItem() {
    }
}
