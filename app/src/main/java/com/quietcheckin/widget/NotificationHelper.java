package com.quietcheckin.widget;
import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
public final class NotificationHelper {
    public static final String CHANNEL_ID = "quiet_checkin_fullscreen_v1";
    public static final int REQUEST_CODE_FULLSCREEN = 2001, NOTIFICATION_ID = 3001;
    public enum ChannelStatus {
        READY_HIGH_SILENT, SILENT_LOW_IMPORTANCE, NOISY_MODIFIED, CHANNEL_BLOCKED, NOTIFICATIONS_DISABLED
    }
    private NotificationHelper() {
    }
    public static void ensureChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "安静打卡提醒", NotificationManager.IMPORTANCE_HIGH);
        channel.setSound(null, null);
        channel.enableVibration(false);
        channel.enableLights(false);
        channel.setShowBadge(false);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        channel.setBypassDnd(false);
        nm.createNotificationChannel(channel);
    }
    public static ChannelStatus getChannelStatus(Context c) {
        ensureChannel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if ((Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) || !nm.areNotificationsEnabled()) return ChannelStatus.NOTIFICATIONS_DISABLED;
        NotificationChannel channel = nm.getNotificationChannel(CHANNEL_ID);
        if (channel == null || channel.getImportance() == NotificationManager.IMPORTANCE_NONE) return ChannelStatus.CHANNEL_BLOCKED;
        if (channel.getSound() != null || channel.shouldVibrate()) return ChannelStatus.NOISY_MODIFIED;
        return channel.getImportance() >= NotificationManager.IMPORTANCE_HIGH ? ChannelStatus.READY_HIGH_SILENT : ChannelStatus.SILENT_LOW_IMPORTANCE;
    }
    public static Intent formalIntent(Context c, long epoch, long trigger, int hour, int minute) {
        return new Intent(c, FullScreenReminderActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP) .putExtra(FullScreenReminderActivity.EXTRA_PREVIEW_MODE,
                 false).putExtra(AlarmScheduler.EXTRA_SCHEDULE_EPOCH, epoch) .putExtra(FullScreenReminderActivity.EXTRA_TRIGGER_MILLIS,
                 trigger).putExtra("hour", hour).putExtra("minute", minute);
    }
    @SuppressLint("MissingPermission")
    public static void postSilentNotification(Context c, long epoch, long triggerMillis, int hour,
             int minute, boolean attachFullScreenIntent) {
        ChannelStatus ch = getChannelStatus(c);
        if (ch != ChannelStatus.READY_HIGH_SILENT && ch != ChannelStatus.SILENT_LOW_IMPORTANCE) return;
        PendingIntent pi = PendingIntent.getActivity(c, REQUEST_CODE_FULLSCREEN, formalIntent(c, epoch,
                 triggerMillis, hour, minute), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = new Notification.Builder(c, CHANNEL_ID).setSmallIcon(R.drawable.ic_reminder_quiet) .setContentTitle("该打卡了").setContentText(new ReminderConfig(true,
                 true, 127, hour, minute).timeText()) .setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(pi);
        if (ch == ChannelStatus.READY_HIGH_SILENT && attachFullScreenIntent) builder.setFullScreenIntent(pi, true);
        try {
            c.getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, builder.build());
            ReminderPrefs.number(c, "activeNotificationEpoch", epoch);
        }
        catch (SecurityException revoked) {
            /* 安全降级。 */
        }
    }
    public static void cancelReminderNotification(Context c) {
        c.getSystemService(NotificationManager.class).cancel(NOTIFICATION_ID);
        ReminderPrefs.number(c, "activeNotificationEpoch", 0);
    }
    public static void cancelReminderNotificationIfMatching(Context c, long epoch) {
        if (epoch>0 && ReminderPrefs.number(c, "activeNotificationEpoch") == epoch) cancelReminderNotification(c);
    }
}
