package com.suitefish.suitefishapk.download;

import android.annotation.SuppressLint;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;

import androidx.annotation.Nullable;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

/**
 * Runs as long as {@link Downloads} has something to do. It downloads nothing itself: it
 * shows the progress, and as a foreground service it stops Android from cutting the
 * network and sleeping while the app is in the background.
 */
public final class DownloadService extends Service implements Downloads.Listener {

    private static final String ACTION_CANCEL = "com.suitefish.suitefishapk.CANCEL_DOWNLOAD";
    /** Android 15 and newer end the service after six hours anyway. */
    private static final long MAX_TIME = 6L * 60 * 60 * 1000;
    /** Android drops notifications that are updated too often. */
    private static final long UPDATE_INTERVAL = 500;

    private PowerManager.WakeLock wakeLock;
    /** Android ends the app if a service stops before it was in the foreground. */
    private boolean started;
    private long lastUpdate;
    private Downloads.Entry shown;

    static void start(Context ctx) {
        try {
            ContextCompat.startForegroundService(ctx, new Intent(ctx, DownloadService.class));
        } catch (IllegalStateException | SecurityException e) {
            // Not allowed right now. The download still works while the app is open.
        }
    }

    static Intent cancelIntent(Context ctx) {
        return new Intent(ctx, DownloadService.class).setAction(ACTION_CANCEL);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "suitefish:download");
        wakeLock.acquire(MAX_TIME);
        Downloads.addListener(this);
    }

    @SuppressLint("InlinedApi") // ServiceCompat leaves the type out where Android does not know it
    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        if (intent != null && ACTION_CANCEL.equals(intent.getAction()) && intent.getData() != null) {
            Downloads.cancel(intent.getData().getSchemeSpecificPart());
        }
        started = true;
        shown = Downloads.firstRunning();
        try {
            ServiceCompat.startForeground(this, DownloadNotifications.PROGRESS_ID,
                    DownloadNotifications.progress(this, shown), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } catch (IllegalStateException | SecurityException e) {
            stopSelf(); // as in start()
            return START_NOT_STICKY;
        }
        if (shown == null) stopSelf(); // finished or cancelled in the meantime
        return START_NOT_STICKY;
    }

    @Override
    public void onDownloadsChanged() {
        if (!started) return; // onStartCommand looks at the state itself
        Downloads.Entry current = Downloads.firstRunning();
        if (current == null) {
            stopSelf();
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (current == shown && now - lastUpdate < UPDATE_INTERVAL) return;
        shown = current;
        lastUpdate = now;
        DownloadNotifications.updateProgress(this, current);
    }

    /**
     * Android 15 and newer: the time for today is used up, and the app is ended if the
     * service goes on. The download itself continues as long as Android lets it.
     */
    @Override
    public void onTimeout(int startId, int fgsType) {
        stopSelf();
    }

    @Override
    public void onDestroy() {
        Downloads.removeListener(this);
        if (wakeLock.isHeld()) wakeLock.release();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
