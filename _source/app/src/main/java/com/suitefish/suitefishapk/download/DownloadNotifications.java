package com.suitefish.suitefishapk.download;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationChannelCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.suitefish.suitefishapk.AppDetailActivity;
import com.suitefish.suitefishapk.R;

/** The notifications about running and finished downloads. */
final class DownloadNotifications {

    static final int PROGRESS_ID = 1;
    /** Used together with the package name as tag, so every app has its own. */
    private static final int RESULT_ID = 2;

    /** Silent, because it is only there to look at. */
    private static final String CHANNEL_PROGRESS = "download_progress";
    private static final String CHANNEL_RESULT = "download_result";

    private DownloadNotifications() {
    }

    private static NotificationCompat.Builder builder(Context ctx, String channel) {
        boolean result = channel.equals(CHANNEL_RESULT);
        // Creating it again only updates the name, for example after a change of language.
        NotificationManagerCompat.from(ctx).createNotificationChannel(new NotificationChannelCompat.Builder(channel,
                result ? NotificationManagerCompat.IMPORTANCE_DEFAULT : NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(ctx.getString(result ? R.string.channel_result : R.string.channel_progress))
                .build());
        return new NotificationCompat.Builder(ctx, channel)
                .setSmallIcon(R.drawable.ic_download)
                .setColor(ContextCompat.getColor(ctx, R.color.orange_primary));
    }

    /** @param entry null if the last download ended just now; the notification then goes away at once */
    static Notification progress(Context ctx, @Nullable Downloads.Entry entry) {
        NotificationCompat.Builder b = builder(ctx, CHANNEL_PROGRESS)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setContentTitle(entry == null ? ctx.getString(R.string.app_name) : entry.name)
                .setProgress(100, entry == null ? 0 : Math.max(entry.percent, 0), entry == null || entry.percent < 0);
        if (entry == null) return b.build();
        if (entry.percent >= 0) b.setContentText(ctx.getString(R.string.detail_downloading, entry.percent));
        PendingIntent cancel = PendingIntent.getService(ctx, 0,
                DownloadService.cancelIntent(ctx).setData(packageUri(entry.packageName)),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return b.setContentIntent(open(ctx, entry, null))
                .addAction(0, ctx.getString(android.R.string.cancel), cancel)
                .build();
    }

    static void updateProgress(Context ctx, Downloads.Entry entry) {
        notify(ctx, null, PROGRESS_ID, progress(ctx, entry));
    }

    static void showResult(Context ctx, Downloads.Entry entry) {
        boolean ready = entry.apk != null;
        notify(ctx, entry.packageName, RESULT_ID, builder(ctx, CHANNEL_RESULT)
                .setAutoCancel(true)
                .setContentTitle(entry.name)
                .setContentText(ctx.getString(ready ? R.string.download_ready : R.string.download_failed_title))
                .setContentIntent(open(ctx, entry, ready ? entry.apk.getName() : null))
                .build());
    }

    static void cancelResult(Context ctx, String packageName) {
        NotificationManagerCompat.from(ctx).cancel(packageName, RESULT_ID);
    }

    private static PendingIntent open(Context ctx, Downloads.Entry entry, @Nullable String apkName) {
        Intent i = AppDetailActivity.intent(ctx, entry.packageName, apkName)
                .setData(packageUri(entry.packageName)) // otherwise all apps would share one PendingIntent
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Uri packageUri(String packageName) {
        return Uri.fromParts("package", packageName, null);
    }

    @SuppressLint("MissingPermission") // without the permission nothing is shown, and nothing else happens
    private static void notify(Context ctx, @Nullable String tag, int id, Notification n) {
        NotificationManagerCompat nm = NotificationManagerCompat.from(ctx);
        if (nm.areNotificationsEnabled()) nm.notify(tag, id, n);
    }
}
