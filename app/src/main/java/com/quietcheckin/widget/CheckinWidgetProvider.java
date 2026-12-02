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
        updateAllWidgets(c);
    }
    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (!ACTION_TOGGLE_REMINDER.equals(i.getAction())) return;
        ReminderConfig cfg = ReminderPrefs.read(c);
        if (!cfg.configured || cfg.daysMask == 0) {
            return;
        }
        ReminderPrefs.save(c, new ReminderConfig(true, !cfg.enabled, cfg.daysMask, cfg.hour, cfg.minute));
        AlarmScheduler.rescheduleFromScratch(c);
        if (cfg.enabled) NotificationHelper.cancelReminderNotification(c);
        updateAllWidgets(c);
    }
    @Override
    public void onDisabled(Context c) {
        ReminderConfig cfg = ReminderPrefs.read(c);
        ReminderPrefs.save(c, new ReminderConfig(cfg.configured, false, cfg.daysMask, cfg.hour, cfg.minute));
        AlarmScheduler.cancel(c);
        NotificationHelper.cancelReminderNotification(c);
    }
    public static void updateAllWidgets(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] ids = manager.getAppWidgetIds(new ComponentName(c, CheckinWidgetProvider.class));
        if (ids == null || ids.length == 0) return;
        ReminderConfig cfg = ReminderPrefs.read(c);
        RemoteViews views = new RemoteViews(c.getPackageName(), R.layout.widget_checkin);
        views.setTextViewText(R.id.widget_time, cfg.timeText());
        views.setTextViewText(R.id.widget_days, cfg.daysText());
        views.setTextViewText(R.id.widget_toggle, cfg.enabled ? "已开启" : "已关闭");
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(c, 4001, new Intent(c,
                 MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        boolean canToggle = cfg.configured && cfg.daysMask != 0;
        views.setOnClickPendingIntent(R.id.widget_toggle, canToggle ? PendingIntent.getBroadcast(c,
                 4002, new Intent(c, CheckinWidgetProvider.class).setAction(ACTION_TOGGLE_REMINDER),
                 PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE) : PendingIntent.getActivity(c,
                 4001, new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        manager.updateAppWidget(ids, views);
    }
}
