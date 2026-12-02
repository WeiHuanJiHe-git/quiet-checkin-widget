package com.quietcheckin.widget;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
public final class ReminderSchedule {
    public static final long STALE_WINDOW_MILLIS = 15L * 60_000L;
    private ReminderSchedule() {
    }
    public static ZonedDateTime computeNextTrigger(ReminderConfig config, ZonedDateTime referenceNow) {
        if (!config.enabled || (config.daysMask & 0x7F) == 0) return null;
        // 检查未来一周的候选日期。
        for (int offset = 0; offset <= 7; offset++) {
            LocalDate date = referenceNow.toLocalDate().plusDays(offset);
            if ((config.daysMask & (1 << (date.getDayOfWeek().getValue()-1))) == 0) continue;
            ZonedDateTime candidate = ZonedDateTime.of(date, LocalTime.of(config.hour, config.minute),
                     referenceNow.getZone());
            if (candidate.isAfter(referenceNow)) return candidate;
        }
        return null;
    }
    public static long computeNextBaseMillis(long nowMillis, long expectedTriggerMillis) {
        return Math.max(nowMillis, expectedTriggerMillis + 1000L);
    }
    public static boolean isWithinStaleWindow(long nowMillis, long expectedTriggerMillis) {
        return nowMillis - expectedTriggerMillis <= STALE_WINDOW_MILLIS;
    }
    public static boolean shouldDeliverEpoch(long intentEpoch, long scheduledEpoch, long lastConsumedEpoch) {
        return intentEpoch > 0 && intentEpoch == scheduledEpoch && intentEpoch != lastConsumedEpoch;
    }
}
