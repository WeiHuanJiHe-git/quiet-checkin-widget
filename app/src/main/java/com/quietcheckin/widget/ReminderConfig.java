package com.quietcheckin.widget;

import java.util.Locale;

public final class ReminderConfig {
    public enum Slot {
        MORNING,
        EVENING
    }

    public static final int DEFAULT_DAYS_MASK = 0x1F;
    public static final int DEFAULT_MORNING_HOUR = 8;
    public static final int DEFAULT_MORNING_MINUTE = 50;
    public static final int DEFAULT_EVENING_HOUR = 18;
    public static final int DEFAULT_EVENING_MINUTE = 5;

    public final boolean configured;
    public final boolean enabled;
    public final int daysMask;
    public final boolean morningEnabled;
    public final int morningHour;
    public final int morningMinute;
    public final boolean eveningEnabled;
    public final int eveningHour;
    public final int eveningMinute;
    public final boolean autoOpenWeCom;
    public final boolean keepAliveEnabled;

    public ReminderConfig(
            boolean configured,
            boolean enabled,
            int daysMask,
            boolean morningEnabled,
            int morningHour,
            int morningMinute,
            boolean eveningEnabled,
            int eveningHour,
            int eveningMinute,
            boolean autoOpenWeCom,
            boolean keepAliveEnabled) {
        this.configured = configured;
        this.enabled = enabled;
        this.daysMask = daysMask & 0x7F;
        this.morningEnabled = morningEnabled;
        this.morningHour = clamp(morningHour, 0, 23);
        this.morningMinute = clamp(morningMinute, 0, 59);
        this.eveningEnabled = eveningEnabled;
        this.eveningHour = clamp(eveningHour, 0, 23);
        this.eveningMinute = clamp(eveningMinute, 0, 59);
        this.autoOpenWeCom = autoOpenWeCom;
        this.keepAliveEnabled = keepAliveEnabled;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static ReminderConfig defaults() {
        return new ReminderConfig(
                false,
                false,
                DEFAULT_DAYS_MASK,
                true,
                DEFAULT_MORNING_HOUR,
                DEFAULT_MORNING_MINUTE,
                true,
                DEFAULT_EVENING_HOUR,
                DEFAULT_EVENING_MINUTE,
                true,
                false);
    }

    public ReminderConfig withEnabled(boolean newEnabled) {
        return new ReminderConfig(
                configured,
                newEnabled,
                daysMask,
                morningEnabled,
                morningHour,
                morningMinute,
                eveningEnabled,
                eveningHour,
                eveningMinute,
                autoOpenWeCom,
                keepAliveEnabled);
    }

    public boolean hasActiveSlot() {
        return morningEnabled || eveningEnabled;
    }

    public boolean canSchedule() {
        return configured && enabled && daysMask != 0 && hasActiveSlot();
    }

    public static String formatTime(int hour, int minute) {
        return String.format(Locale.ROOT, "%02d:%02d", clamp(hour, 0, 23), clamp(minute, 0, 59));
    }

    public static String slotLabel(Slot slot) {
        return slot == Slot.EVENING ? "晚班" : "早班";
    }

    public String morningTimeText() {
        return formatTime(morningHour, morningMinute);
    }

    public String eveningTimeText() {
        return formatTime(eveningHour, eveningMinute);
    }

    public String widgetTimeText() {
        if (morningEnabled && eveningEnabled) {
            return morningTimeText() + " / " + eveningTimeText();
        }
        if (morningEnabled) {
            return "早 " + morningTimeText();
        }
        if (eveningEnabled) {
            return "晚 " + eveningTimeText();
        }
        return "未选时段";
    }

    public String daysText() {
        if (daysMask == 31) return "工作日";
        if (daysMask == 127) return "每天";
        if (daysMask == 96) return "周末";
        if (daysMask == 0) return "未选择日期";
        StringBuilder s = new StringBuilder("周");
        String[] days = {"一", "二", "三", "四", "五", "六", "日"};
        for (int i = 0; i < 7; i++) {
            if ((daysMask & (1 << i)) != 0) {
                if (s.length() > 1) s.append("、");
                s.append(days[i]);
            }
        }
        return s.toString();
    }
}
