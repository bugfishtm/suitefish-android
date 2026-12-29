package com.suitefish.suitefishapk;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.suitefish.suitefishapk.data.Repository;
import com.suitefish.suitefishapk.download.Downloads;
import com.suitefish.suitefishapk.model.AppItem;
import com.suitefish.suitefishapk.net.ApiClient;
import com.suitefish.suitefishapk.net.Http;
import com.suitefish.suitefishapk.net.SelfSignedTls;
import com.suitefish.suitefishapk.ui.Notices;
import com.suitefish.suitefishapk.util.Bg;
import com.suitefish.suitefishapk.util.ImageLoader;
import com.suitefish.suitefishapk.util.InstallUtils;

import java.io.File;
import java.io.IOException;

/**
 * App details, with download/install, update and uninstall actions. All state-changing
 * actions delegate to the system install/uninstall routines. The download itself belongs
 * to {@link Downloads}, so it goes on when this screen is closed.
 */
public class AppDetailActivity extends AppCompatActivity implements Downloads.Listener {

    private static final String EXTRA_PACKAGE = "extra_package";
    /** Name of a finished download, if this screen was opened from its notification. */
    private static final String EXTRA_APK = "extra_apk";

    private Repository repo;
    private String pkg;
    private AppItem item;
    /** The download starts whatever the answer is; only its notifications depend on it. */
    private final ActivityResultLauncher<String> askNotifications = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> startDownload());

    private ImageView icon;
    private TextView name, version, category, installedVersion, packageName, description;
    private TextView badgeInstalled, badgeUpdate;
    private MaterialButton primary, cancel, uninstall, installHelp;
    private ProgressBar progress;

    public static void start(Context ctx, String pkg) {
        ctx.startActivity(intent(ctx, pkg, null));
    }

    /** @param apkName file name of a finished download that is to be installed, or null */
    public static Intent intent(Context ctx, String pkg, @Nullable String apkName) {
        return new Intent(ctx, AppDetailActivity.class).putExtra(EXTRA_PACKAGE, pkg).putExtra(EXTRA_APK, apkName);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_detail);

        // Edge-to-edge (enforced from targetSdk 35): keep content out of the system bars.
        View root = findViewById(R.id.detail_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        MaterialToolbar toolbar = findViewById(R.id.detail_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.app_name);
        }

        repo = new Repository(this);

        icon = findViewById(R.id.detail_icon);
        name = findViewById(R.id.detail_name);
        version = findViewById(R.id.detail_version);
        category = findViewById(R.id.detail_category);
        installedVersion = findViewById(R.id.detail_installed_version);
        packageName = findViewById(R.id.detail_package);
        description = findViewById(R.id.detail_description);
        badgeInstalled = findViewById(R.id.detail_badge_installed);
        badgeUpdate = findViewById(R.id.detail_badge_update);
        primary = findViewById(R.id.detail_primary);
        cancel = findViewById(R.id.detail_cancel);
        uninstall = findViewById(R.id.detail_uninstall);
        installHelp = findViewById(R.id.detail_install_help);
        progress = findViewById(R.id.detail_progress);

        installHelp.setOnClickListener(v -> Notices.showInstallHelp(this));
        uninstall.setOnClickListener(v -> confirmUninstall());
        primary.setOnClickListener(v -> confirmDownload());
        cancel.setOnClickListener(v -> Downloads.cancel(pkg));

        // Restored by Android: the installer was already opened the first time.
        if (savedInstanceState != null) getIntent().removeExtra(EXTRA_APK);
        pkg = getIntent().getStringExtra(EXTRA_PACKAGE);
        loadItem();
    }

    /** A notification was tapped while this screen is open, maybe with another app. */
    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        pkg = intent.getStringExtra(EXTRA_PACKAGE);
        item = null;
        loadItem();
        openResult();
    }

    @Override
    protected void onStart() {
        super.onStart();
        Downloads.addListener(this);
        onDownloadsChanged();
    }

    @Override
    protected void onStop() {
        Downloads.removeListener(this);
        super.onStop();
    }

    /** Only called while this screen is visible. */
    @Override
    public void onDownloadsChanged() {
        openResult();
        if (item != null) bindActions();
    }

    /** Installs what was downloaded for this app, or says why that failed. */
    private void openResult() {
        String apkName = getIntent().getStringExtra(EXTRA_APK);
        getIntent().removeExtra(EXTRA_APK);
        Downloads.Entry done = Downloads.takeResult(this, pkg);
        if (done != null) {
            if (done.apk != null) install(done.apk); else showFailure(done.error);
        } else if (apkName != null) {
            // Android ended the app since the download; the checked file is still there.
            File apk = new File(ApiClient.downloadsDir(this), apkName);
            if (apk.isFile()) install(apk);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reflect any install/uninstall that happened via the system UI.
        if (item != null) loadItem();
    }

    private void loadItem() {
        final String wanted = pkg;
        Bg.run(() -> {
            AppItem it = repo.db().getByPackage(wanted);
            if (it != null) repo.decorateInstallState(it);
            Bg.post(() -> {
                if (isGone() || !wanted.equals(pkg)) return;
                if (it == null) {
                    Toast.makeText(this, R.string.app_not_in_catalog, Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                item = it;
                bind();
            });
        });
    }

    /** True once this screen can no longer show anything; a dialog would crash then. */
    private boolean isGone() {
        return isFinishing() || isDestroyed();
    }

    private void bind() {
        ImageLoader.bind(icon, item.cachedImagePath);
        name.setText(item.name != null ? item.name : item.packageName);
        version.setText(getString(R.string.detail_version, safe(item.version)));
        category.setText(getString(R.string.detail_category,
                item.category != null ? item.category : "-"));
        packageName.setText(getString(R.string.detail_package, item.packageName));
        description.setText(item.description != null ? item.description : "");

        badgeInstalled.setVisibility(item.installed ? View.VISIBLE : View.GONE);
        badgeUpdate.setVisibility(item.updateAvailable ? View.VISIBLE : View.GONE);

        if (item.installed) {
            installedVersion.setVisibility(View.VISIBLE);
            installedVersion.setText(getString(R.string.detail_installed_version,
                    safe(item.installedVersion)));
            uninstall.setVisibility(View.VISIBLE);
        } else {
            installedVersion.setVisibility(View.GONE);
            uninstall.setVisibility(View.GONE);
        }

        bindActions();
    }

    private void bindActions() {
        Downloads.Entry running = Downloads.running(pkg);
        boolean busy = running != null;
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        cancel.setVisibility(busy ? View.VISIBLE : View.GONE);
        primary.setEnabled(!busy);
        uninstall.setEnabled(!busy);
        if (busy) {
            primary.setVisibility(View.VISIBLE);
            primary.setText(getString(R.string.detail_downloading, Math.max(running.percent, 0)));
        } else if (item.updateAvailable) {
            primary.setVisibility(View.VISIBLE);
            primary.setText(R.string.detail_update);
        } else if (item.installed) {
            // Installed and current: no download action needed.
            primary.setVisibility(View.GONE);
        } else {
            primary.setVisibility(View.VISIBLE);
            primary.setText(R.string.detail_download);
        }
    }

    private void confirmDownload() {
        if (item == null) return; // not loaded yet
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_online_title)
                .setMessage(R.string.confirm_download_body)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) -> download())
                .show();
    }

    private void download() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            startDownload();
        }
    }

    private void startDownload() {
        if (item != null) Downloads.start(this, item);
    }

    private void install(File apk) {
        // The system installer handles the "unknown sources" prompt itself.
        boolean allowed = InstallUtils.canRequestInstalls(this);
        if (!InstallUtils.installApk(this, apk) || !allowed) Notices.showInstallHelp(this);
    }

    private void showFailure(IOException e) {
        int title = R.string.download_offline_title;
        int body = R.string.download_offline_body;
        if (e instanceof Http.DamagedException) {
            title = R.string.download_rejected_title;
            body = R.string.download_rejected_body;
        } else if (e instanceof Http.NoSpaceException) {
            title = R.string.download_failed_title;
            body = R.string.download_no_space;
        } else if (e instanceof Http.StatusException) {
            title = R.string.download_failed_title;
            body = R.string.download_not_available;
        } else if (SelfSignedTls.isCertificateChanged(e)) {
            title = R.string.download_failed_title;
            body = R.string.cert_changed;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(body)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void confirmUninstall() {
        if (item == null) return; // not loaded yet
        // Always routes through the system uninstall routine.
        InstallUtils.uninstall(this, item.packageName);
    }

    private static String safe(String s) {
        return s == null ? "?" : s;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            // Opened from a notification after the app was closed: there is no list below.
            if (isTaskRoot()) startActivity(new Intent(this, MainActivity.class));
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
