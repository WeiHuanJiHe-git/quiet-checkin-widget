package com.quietcheckin.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

public final class CheckinWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_TOGGLE_REMINDER = "com.quietcheckin.widget.TOGGLE";

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        AlarmScheduler.ensureScheduled(c);
        KeepAliveService.sync(c);
        updateAllWidgets(c);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (i == null || !ACTION_TOGGLE_REMINDER.equals(i.getAction())) return;
        ReminderConfig cfg = ReminderPrefs.read(c);
        if (!cfg.configured || cfg.daysMask == 0 || !cfg.hasActiveSlot()) {
            return;
        }
        ReminderPrefs.save(c, cfg.withEnabled(!cfg.enabled));
        AlarmScheduler.rescheduleFromScratch(c);
        KeepAliveService.sync(c);
        if (cfg.enabled) {
            NotificationHelper.cancelReminderNotification(c);
        }
        updateAllWidgets(c);
    }

    @Override
    public void onDisabled(Context c) {
        ReminderConfig cfg = ReminderPrefs.read(c);
        ReminderPrefs.save(c, cfg.withEnabled(false));
        AlarmScheduler.cancel(c);
        KeepAliveService.stop(c);
        NotificationHelper.cancelReminderNotification(c);
    }

    public static void updateAllWidgets(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] ids = manager.getAppWidgetIds(new ComponentName(c, CheckinWidgetProvider.class));
        if (ids == null || ids.length == 0) return;
        ReminderConfig cfg = ReminderPrefs.read(c);
        RemoteViews views = new RemoteViews(c.getPackageName(), R.layout.widget_checkin);
        views.setTextViewText(R.id.widget_title, cfg.autoOpenWeCom ? "企业微信打卡" : "打卡提醒");
        views.setTextViewText(R.id.widget_time, cfg.widgetTimeText());
        views.setTextViewText(R.id.widget_days, cfg.daysText());
        views.setTextViewText(R.id.widget_toggle, cfg.enabled ? "已开启" : "已关闭");
        PendingIntent openMain = PendingIntent.getActivity(
                c,
                4001,
                new Intent(c, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, openMain);
        boolean canToggle = cfg.configured && cfg.daysMask != 0 && cfg.hasActiveSlot();
        PendingIntent toggleIntent = canToggle
                ? PendingIntent.getBroadcast(
                        c,
                        4002,
                        new Intent(c, CheckinWidgetProvider.class).setAction(ACTION_TOGGLE_REMINDER),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)
                : openMain;
        views.setOnClickPendingIntent(R.id.widget_toggle, toggleIntent);
        manager.updateAppWidget(ids, views);
    }
}
