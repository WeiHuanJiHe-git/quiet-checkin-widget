package com.quietcheckin.widget;
import android.content.Context;
import android.content.SharedPreferences;
public final class ReminderPrefs {
    private ReminderPrefs() {
    }
    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences("quiet_checkin_prefs", Context.MODE_PRIVATE);
    }
    public static ReminderConfig read(Context c) {
        SharedPreferences p = get(c);
        return new ReminderConfig(p.getBoolean("configured", false), p.getBoolean("enabled", false),
                 p.getInt("daysMask", 31), p.getInt("hour", 9), p.getInt("minute", 0));
    }
    public static void save(Context c, ReminderConfig v) {
        get(c).edit().putBoolean("configured", v.configured).putBoolean("enabled", v.enabled).putInt("daysMask",
                 v.daysMask).putInt("hour", v.hour).putInt("minute", v.minute).commit();
    }
    public static long number(Context c, String key) {
        return get(c).getLong(key, 0);
    }
    public static void number(Context c, String key, long value) {
        get(c).edit().putLong(key, value).commit();
    }
    public static long nextEpoch(Context c) {
        return Math.addExact(number(c, "scheduleEpoch"), 1L);
    }
}
