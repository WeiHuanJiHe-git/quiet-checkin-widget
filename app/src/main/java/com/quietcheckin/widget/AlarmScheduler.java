package com.quietcheckin.widget;
import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
public final class AlarmScheduler {
    public static final String ACTION_FIRE_REMINDER = "com.quietcheckin.widget.FIRE";
    public static final String EXTRA_SCHEDULE_EPOCH = "scheduleEpoch", EXTRA_EXPECTED_TRIGGER_MILLIS = "expectedTriggerMillis";
    public static final int REQUEST_CODE_ALARM = 1001;
    private AlarmScheduler() {
    }
    private static Intent alarmIntent(Context c) {
        return new Intent(c, AlarmReceiver.class).setAction(ACTION_FIRE_REMINDER);
    }
    public static boolean canExact(Context c) {
        return Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }
    private static PendingIntent existing(Context c) {
        return PendingIntent.getBroadcast(c, REQUEST_CODE_ALARM, alarmIntent(c), PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
    }
    private static void remove(Context c) {
        PendingIntent p = existing(c);
        if (p != null) {
            c.getSystemService(AlarmManager.class).cancel(p);
            p.cancel();
        }
    }
    public static void cancel(Context c) {
        ReminderPrefs.get(c).edit().putLong("scheduleEpoch", ReminderPrefs.nextEpoch(c)).putLong("scheduledTriggerMillis",
                 0).putBoolean("exactModeActive", false).commit();
        remove(c);
    }
    public static void ensureScheduled(Context c) {
        ReminderConfig cfg = ReminderPrefs.read(c);
        if (!cfg.configured || !cfg.enabled || cfg.daysMask == 0) {
            if (existing(c) != null || ReminderPrefs.number(c, "scheduledTriggerMillis") != 0) cancel(c);
            return;
        }
        long epoch = ReminderPrefs.number(c, "scheduleEpoch");
        if (epoch>0 && epoch != ReminderPrefs.number(c, "lastConsumedEpoch") && existing(c) != null && ReminderPrefs.get(c).getBoolean("exactModeActive",
                 false) == canExact(c) && ReminderPrefs.number(c, "scheduledTriggerMillis")>System.currentTimeMillis()-ReminderSchedule.STALE_WINDOW_MILLIS) return;
        rescheduleFromScratch(c);
    }
    public static void rescheduleFromScratch(Context c) {
        rescheduleAfter(c, System.currentTimeMillis());
    }
    @SuppressLint("MissingPermission")
    public static void rescheduleAfter(Context c, long baseMillis) {
        ReminderConfig cfg = ReminderPrefs.read(c);
        if (!cfg.configured || !cfg.enabled || cfg.daysMask == 0) {
            cancel(c);
            return;
        }
        ZonedDateTime next = ReminderSchedule.computeNextTrigger(cfg, Instant.ofEpochMilli(baseMillis).atZone(ZoneId.systemDefault()));
        if (next == null) {
            cancel(c);
            return;
        }
        long epoch = ReminderPrefs.nextEpoch(c), trigger = next.toInstant().toEpochMilli();
        boolean exact = canExact(c);
        remove(c);
        ReminderPrefs.get(c).edit().putLong("scheduleEpoch", epoch).putLong("scheduledTriggerMillis",
                 trigger).putBoolean("exactModeActive", exact).commit();
        PendingIntent alarmPi = PendingIntent.getBroadcast(c, REQUEST_CODE_ALARM, alarmIntent(c).putExtra(EXTRA_SCHEDULE_EPOCH,
                 epoch).putExtra(EXTRA_EXPECTED_TRIGGER_MILLIS, trigger), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent openMainPi = PendingIntent.getActivity(c, 1002, new Intent(c, MainActivity.class),
                 PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (exact) {
            try {
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(trigger, openMainPi), alarmPi);
                return;
            }
            catch (SecurityException revoked) {
                ReminderPrefs.get(c).edit().putBoolean("exactModeActive", false).commit();
            }
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, alarmPi);
    }
}
