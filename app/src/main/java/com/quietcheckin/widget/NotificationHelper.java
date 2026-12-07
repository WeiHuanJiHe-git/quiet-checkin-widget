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
    public static final String KEEPALIVE_CHANNEL_ID = "quiet_checkin_keepalive_v1";
    public static final int REQUEST_CODE_FULLSCREEN = 2001;
    public static final int REQUEST_CODE_KEEPALIVE = 2002;
    public static final int NOTIFICATION_ID = 3001;
    public static final int KEEPALIVE_NOTIFICATION_ID = 3002;

    public enum ChannelStatus {
        READY_HIGH_SILENT,
        SILENT_LOW_IMPORTANCE,
        NOISY_MODIFIED,
        CHANNEL_BLOCKED,
        NOTIFICATIONS_DISABLED
    }

    private NotificationHelper() {
    }

    public static void ensureChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "安静打卡提醒",
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setSound(null, null);
            channel.enableVibration(false);
            channel.enableLights(false);
            channel.setShowBadge(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            channel.setBypassDnd(false);
            nm.createNotificationChannel(channel);
        }
    }

    public static void ensureKeepAliveChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(KEEPALIVE_CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                    KEEPALIVE_CHANNEL_ID,
                    "后台保活状态（静音折叠）",
                    NotificationManager.IMPORTANCE_MIN);
            channel.setSound(null, null);
            channel.enableVibration(false);
            channel.enableLights(false);
            channel.setShowBadge(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
            channel.setBypassDnd(false);
            nm.createNotificationChannel(channel);
        }
    }

    public static ChannelStatus getChannelStatus(Context c) {
        ensureChannel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if ((Build.VERSION.SDK_INT >= 33
                && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                || !nm.areNotificationsEnabled()) {
            return ChannelStatus.NOTIFICATIONS_DISABLED;
        }
        NotificationChannel channel = nm.getNotificationChannel(CHANNEL_ID);
        if (channel == null || channel.getImportance() == NotificationManager.IMPORTANCE_NONE) {
            return ChannelStatus.CHANNEL_BLOCKED;
        }
        if (channel.getSound() != null || channel.shouldVibrate()) {
            return ChannelStatus.NOISY_MODIFIED;
        }
        return channel.getImportance() >= NotificationManager.IMPORTANCE_HIGH
                ? ChannelStatus.READY_HIGH_SILENT
                : ChannelStatus.SILENT_LOW_IMPORTANCE;
    }

    public static Intent formalIntent(
            Context c,
            long epoch,
            long trigger,
            ReminderConfig.Slot slot,
            int hour,
            int minute,
            boolean autoOpenWeCom) {
        return new Intent(c, FullScreenReminderActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(FullScreenReminderActivity.EXTRA_PREVIEW_MODE, false)
                .putExtra(AlarmScheduler.EXTRA_SCHEDULE_EPOCH, epoch)
                .putExtra(FullScreenReminderActivity.EXTRA_TRIGGER_MILLIS, trigger)
                .putExtra(AlarmScheduler.EXTRA_SLOT, slot.name())
                .putExtra(AlarmScheduler.EXTRA_HOUR, hour)
                .putExtra(AlarmScheduler.EXTRA_MINUTE, minute)
                .putExtra(FullScreenReminderActivity.EXTRA_AUTO_OPEN_WECOM, autoOpenWeCom);
    }

    @SuppressLint("MissingPermission")
    public static void postSilentNotification(
            Context c,
            long epoch,
            long triggerMillis,
            ReminderConfig.Slot slot,
            int hour,
            int minute,
            boolean autoOpenWeCom,
            boolean attachFullScreenIntent) {
        ChannelStatus ch = getChannelStatus(c);
        if (ch != ChannelStatus.READY_HIGH_SILENT && ch != ChannelStatus.SILENT_LOW_IMPORTANCE) {
            return;
        }
        PendingIntent pi = PendingIntent.getActivity(
                c,
                REQUEST_CODE_FULLSCREEN,
                formalIntent(c, epoch, triggerMillis, slot, hour, minute, autoOpenWeCom),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String title = ReminderConfig.slotLabel(slot) + "打卡提醒";
        String body = ReminderConfig.formatTime(hour, minute) + (autoOpenWeCom ? " · 点击打开企业微信" : "");
        Notification.Builder builder = new Notification.Builder(c, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_reminder_quiet)
                .setContentTitle(title)
                .setContentText(body)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(pi);
        if (ch == ChannelStatus.READY_HIGH_SILENT && attachFullScreenIntent) {
            builder.setFullScreenIntent(pi, true);
        }
        try {
            c.getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, builder.build());
            ReminderPrefs.number(c, "activeNotificationEpoch", epoch);
        } catch (SecurityException revoked) {
            /* 安全降级。 */
        }
    }

    public static Notification buildKeepAliveNotification(Context c) {
        ensureKeepAliveChannel(c);
        PendingIntent openMain = PendingIntent.getActivity(
                c,
                REQUEST_CODE_KEEPALIVE,
                new Intent(c, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String nextSummary = AlarmScheduler.formatNextScheduleSummary(c);
        return new Notification.Builder(c, KEEPALIVE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_reminder_quiet)
                .setContentTitle("安静打卡后台守护中")
                .setContentText("下次：" + nextSummary)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setContentIntent(openMain)
                .build();
    }

    public static void cancelReminderNotification(Context c) {
        c.getSystemService(NotificationManager.class).cancel(NOTIFICATION_ID);
        ReminderPrefs.number(c, "activeNotificationEpoch", 0L);
    }

    public static void cancelReminderNotificationIfMatching(Context c, long epoch) {
        if (epoch > 0 && ReminderPrefs.number(c, "activeNotificationEpoch") == epoch) {
            cancelReminderNotification(c);
        }
    }
}
