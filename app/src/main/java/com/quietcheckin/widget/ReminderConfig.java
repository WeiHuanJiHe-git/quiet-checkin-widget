package com.quietcheckin.widget;
import java.util.Locale;
public final class ReminderConfig {
    public final boolean configured, enabled;
    public final int daysMask, hour, minute;
    public ReminderConfig(boolean configured, boolean enabled, int daysMask, int hour, int minute) {
        this.configured = configured;
        this.enabled = enabled;
        this.daysMask = daysMask & 0x7F;
        this.hour = Math.max(0, Math.min(23, hour));
        this.minute = Math.max(0, Math.min(59, minute));
    }
    public static ReminderConfig defaults() {
        return new ReminderConfig(false, false, 0x1F, 9, 0);
    }
    public String timeText() {
        return String.format(Locale.ROOT, "%02d:%02d", hour, minute);
    }
    public String daysText() {
        if (daysMask == 31) return "工作日";
        if (daysMask == 127) return "每天";
        if (daysMask == 96) return "周末";
        if (daysMask == 0) return "未选择日期";
        StringBuilder s = new StringBuilder("周");
        String[] days = {
            "一", "二", "三", "四", "五", "六", "日"
        }
        ;
        for (int i = 0; i<7; i++) if ((daysMask & (1 << i)) != 0) {
            if (s.length()>1) s.append("、");
            s.append(days[i]);
        }
        return s.toString();
    }
}
