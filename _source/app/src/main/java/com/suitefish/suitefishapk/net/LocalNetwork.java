package com.suitefish.suitefishapk.net;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import com.suitefish.suitefishapk.util.Prefs;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Android 17 and newer only let an app reach devices in the local network if the user
 * allows it. Without that, a custom server at home just looks as if it were switched off.
 */
public final class LocalNetwork {

    private static final int ANDROID_17 = 37;

    /** Only to be requested if {@link #needsPermission} says so; older versions do not know it. */
    @SuppressLint("InlinedApi")
    public static final String PERMISSION = Manifest.permission.ACCESS_LOCAL_NETWORK;

    private LocalNetwork() {
    }

    /** As below, for the saved server. The default server is never in the local network. */
    public static boolean needsPermission(Context ctx, Prefs prefs) {
        return prefs.isUsingCustomServer() && needsPermission(ctx, prefs.getCustomHost());
    }

    /**
     * True if the user has to be asked before this server can be reached. Looks up the
     * address, so it must be called from a background thread.
     *
     * @param host host[:port]
     */
    public static boolean needsPermission(Context ctx, String host) {
        if (Build.VERSION.SDK_INT < ANDROID_17
                || ctx.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        int port = host.indexOf(':');
        try {
            for (InetAddress a : InetAddress.getAllByName(port < 0 ? host : host.substring(0, port))) {
                if (isLocal(a)) return true;
            }
        } catch (UnknownHostException e) {
            // Then the request itself fails too, and that is reported.
        }
        return false;
    }

    static boolean isLocal(InetAddress address) {
        if (address.isSiteLocalAddress() || address.isLinkLocalAddress()) return true;
        byte[] b = address.getAddress();
        if (b.length == 4) return (b[0] & 0xFF) == 100 && (b[1] & 0xC0) == 64; // 100.64.0.0/10
        return (b[0] & 0xFE) == 0xFC; // fc00::/7
    }
}
