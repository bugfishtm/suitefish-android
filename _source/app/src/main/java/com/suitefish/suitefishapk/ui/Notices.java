package com.suitefish.suitefishapk.ui;

import android.content.Context;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.suitefish.suitefishapk.R;
import com.suitefish.suitefishapk.data.Repository;
import com.suitefish.suitefishapk.net.ApiClient;
import com.suitefish.suitefishapk.net.Http;
import com.suitefish.suitefishapk.net.SelfSignedTls;
import com.suitefish.suitefishapk.net.ServerConfig;
import com.suitefish.suitefishapk.util.Prefs;

import java.io.IOException;

/**
 * Central place for the legally-relevant notices so the wording stays consistent
 * wherever they are shown (onboarding, every launch, and Settings).
 */
public final class Notices {

    public interface Callback {
        void onResult(boolean accepted);
    }

    private Notices() {
    }

    /** True if a server answered, but not as a Suitefish server does. */
    public static boolean isWrongAnswer(IOException e) {
        return e instanceof Http.StatusException || e instanceof ApiClient.FormatException;
    }

    /** The text that explains why the catalog could not be loaded. */
    @StringRes
    public static int syncError(IOException e) {
        if (e instanceof Repository.StorageException) return R.string.download_no_space;
        if (SelfSignedTls.isCertificateChanged(e)) return R.string.cert_changed;
        return isWrongAnswer(e) ? R.string.server_no_catalog : R.string.sync_offline;
    }

    /**
     * Tells the user why the catalog could not be loaded. Being offline is a short toast.
     * The other texts say what to do and need a dialog: Android cuts a toast after two lines.
     */
    public static void showSyncError(Context ctx, IOException e) {
        int text = syncError(e);
        if (text == R.string.sync_offline) {
            Toast.makeText(ctx, text, Toast.LENGTH_LONG).show();
            return;
        }
        new MaterialAlertDialogBuilder(ctx)
                .setMessage(text)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    /** "Use at your own risk" notice. */
    public static void showRisk(Context ctx, @Nullable Runnable onAck) {
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(ctx)
                .setTitle(R.string.risk_title)
                .setMessage(R.string.risk_body)
                .setCancelable(onAck == null)
                .setPositiveButton(R.string.privacy_accept, (d, w) -> {
                    if (onAck != null) onAck.run();
                });
        b.show();
    }

    /**
     * Privacy notice shown on every launch. The body differs for default vs custom
     * server. The callback reports accept (true) or exit (false).
     */
    public static void showPrivacy(Context ctx, Prefs prefs, Callback cb) {
        String message;
        if (prefs.isUsingCustomServer()) {
            message = ctx.getString(R.string.privacy_body_custom,
                    ServerConfig.from(prefs).displayHost());
        } else {
            message = ctx.getString(R.string.privacy_body_default);
        }
        new MaterialAlertDialogBuilder(ctx)
                .setTitle(R.string.privacy_title)
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton(R.string.privacy_accept, (d, w) -> cb.onResult(true))
                .setNegativeButton(R.string.privacy_decline, (d, w) -> cb.onResult(false))
                .show();
    }

    /** Read-only privacy notice (from Settings). */
    public static void showPrivacyInfo(Context ctx, Prefs prefs) {
        String message = prefs.isUsingCustomServer()
                ? ctx.getString(R.string.privacy_body_custom, ServerConfig.from(prefs).displayHost())
                : ctx.getString(R.string.privacy_body_default);
        new MaterialAlertDialogBuilder(ctx)
                .setTitle(R.string.privacy_title)
                .setMessage(message)
                .setPositiveButton(R.string.privacy_accept, null)
                .show();
    }

    /** How to allow installs from untrusted sources. */
    public static void showInstallHelp(Context ctx) {
        new MaterialAlertDialogBuilder(ctx)
                .setTitle(R.string.install_help_title)
                .setMessage(R.string.install_help_body)
                .setPositiveButton(R.string.install_help_got_it, null)
                .show();
    }
}
