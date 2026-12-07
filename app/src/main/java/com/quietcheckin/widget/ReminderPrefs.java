package com.quietcheckin.widget;

import android.content.Context;
import android.content.SharedPreferences;

public final class ReminderPrefs {
    private static final String PREFS_NAME = "quiet_checkin_prefs";

    private ReminderPrefs() {
    }

    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static ReminderConfig read(Context c) {
        SharedPreferences p = get(c);
        int defaultMorningHour = p.contains("morningHour")
                ? p.getInt("morningHour", ReminderConfig.DEFAULT_MORNING_HOUR)
                : p.getInt("hour", ReminderConfig.DEFAULT_MORNING_HOUR);
        int defaultMorningMinute = p.contains("morningMinute")
                ? p.getInt("morningMinute", ReminderConfig.DEFAULT_MORNING_MINUTE)
                : p.getInt("minute", ReminderConfig.DEFAULT_MORNING_MINUTE);
        return new ReminderConfig(
                p.getBoolean("configured", false),
                p.getBoolean("enabled", false),
                p.getInt("daysMask", ReminderConfig.DEFAULT_DAYS_MASK),
                p.getBoolean("morningEnabled", true),
                defaultMorningHour,
                defaultMorningMinute,
                p.getBoolean("eveningEnabled", true),
                p.getInt("eveningHour", ReminderConfig.DEFAULT_EVENING_HOUR),
                p.getInt("eveningMinute", ReminderConfig.DEFAULT_EVENING_MINUTE),
                p.getBoolean("autoOpenWeCom", true),
                p.getBoolean("keepAliveEnabled", false));
    }

    public static void save(Context c, ReminderConfig v) {
        get(c).edit()
                .putBoolean("configured", v.configured)
                .putBoolean("enabled", v.enabled)
                .putInt("daysMask", v.daysMask)
                .putBoolean("morningEnabled", v.morningEnabled)
                .putInt("morningHour", v.morningHour)
                .putInt("morningMinute", v.morningMinute)
                .putBoolean("eveningEnabled", v.eveningEnabled)
                .putInt("eveningHour", v.eveningHour)
                .putInt("eveningMinute", v.eveningMinute)
                .putBoolean("autoOpenWeCom", v.autoOpenWeCom)
                .putBoolean("keepAliveEnabled", v.keepAliveEnabled)
                .commit();
    }

    public static long number(Context c, String key) {
        return get(c).getLong(key, 0L);
    }

    public static void number(Context c, String key, long value) {
        get(c).edit().putLong(key, value).commit();
    }

    public static String text(Context c, String key, String fallback) {
        String value = get(c).getString(key, fallback);
        return value == null ? fallback : value;
    }

    public static void text(Context c, String key, String value) {
        get(c).edit().putString(key, value).commit();
    }

    public static long nextEpoch(Context c) {
        return Math.addExact(number(c, "scheduleEpoch"), 1L);
    }

    public static void recordLastTrigger(Context c, String summary) {
        get(c).edit()
                .putLong("lastTriggerTimeMillis", System.currentTimeMillis())
                .putString("lastTriggerSummary", summary)
                .commit();
    }
}
