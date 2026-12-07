package com.quietcheckin.widget;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;

public final class ReminderSchedule {
    public static final long STALE_WINDOW_MILLIS = 15L * 60_000L;

    public static final class NextTrigger {
        public final ZonedDateTime triggerTime;
        public final ReminderConfig.Slot slot;
        public final int hour;
        public final int minute;

        public NextTrigger(ZonedDateTime triggerTime, ReminderConfig.Slot slot, int hour, int minute) {
            this.triggerTime = triggerTime;
            this.slot = slot;
            this.hour = hour;
            this.minute = minute;
        }
    }

    private ReminderSchedule() {
    }

    public static NextTrigger computeNextTrigger(ReminderConfig config, ZonedDateTime referenceNow) {
        if (!config.enabled || (config.daysMask & 0x7F) == 0 || !config.hasActiveSlot()) {
            return null;
        }
        for (int offset = 0; offset <= 7; offset++) {
            LocalDate date = referenceNow.toLocalDate().plusDays(offset);
            int bit = 1 << (date.getDayOfWeek().getValue() - 1);
            if ((config.daysMask & bit) == 0) {
                continue;
            }
            NextTrigger bestForDay = null;
            if (config.morningEnabled) {
                ZonedDateTime candidate = ZonedDateTime.of(
                        date,
                        LocalTime.of(config.morningHour, config.morningMinute),
                        referenceNow.getZone());
                if (candidate.isAfter(referenceNow)) {
                    bestForDay = new NextTrigger(
                            candidate,
                            ReminderConfig.Slot.MORNING,
                            config.morningHour,
                            config.morningMinute);
                }
            }
            if (config.eveningEnabled) {
                ZonedDateTime candidate = ZonedDateTime.of(
                        date,
                        LocalTime.of(config.eveningHour, config.eveningMinute),
                        referenceNow.getZone());
                if (candidate.isAfter(referenceNow)) {
                    if (bestForDay == null || candidate.isBefore(bestForDay.triggerTime)) {
                        bestForDay = new NextTrigger(
                                candidate,
                                ReminderConfig.Slot.EVENING,
                                config.eveningHour,
                                config.eveningMinute);
                    }
                }
            }
            if (bestForDay != null) {
                return bestForDay;
            }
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
