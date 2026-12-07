package com.quietcheckin.widget;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

public final class KeepAliveService extends Service {
    public static void sync(Context c) {
        ReminderConfig cfg = ReminderPrefs.read(c);
        Intent intent = new Intent(c, KeepAliveService.class);
        if (cfg.canSchedule() && cfg.keepAliveEnabled) {
            try {
                c.startForegroundService(intent);
            } catch (RuntimeException blocked) {
                /* Android 12+ 后台限制启动前台服务时安全忽略，留待前台恢复。 */
            }
        } else {
            c.stopService(intent);
        }
    }

    public static void stop(Context c) {
        c.stopService(new Intent(c, KeepAliveService.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification notification = NotificationHelper.buildKeepAliveNotification(this);
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                    NotificationHelper.KEEPALIVE_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NotificationHelper.KEEPALIVE_NOTIFICATION_ID, notification);
        }

        ReminderConfig cfg = ReminderPrefs.read(this);
        if (!cfg.canSchedule() || !cfg.keepAliveEnabled) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        AlarmScheduler.ensureScheduled(this);
        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        AlarmScheduler.ensureScheduled(this);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopForeground(STOP_FOREGROUND_REMOVE);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
