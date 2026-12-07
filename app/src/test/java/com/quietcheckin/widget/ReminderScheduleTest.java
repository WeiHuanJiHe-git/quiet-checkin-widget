package com.quietcheckin.widget;

import org.junit.Test;
import static org.junit.Assert.*;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

public class ReminderScheduleTest {
    private ReminderConfig config(
            int mask,
            boolean morningOn,
            int mh,
            int mm,
            boolean eveningOn,
            int eh,
            int em) {
        return new ReminderConfig(true, true, mask, morningOn, mh, mm, eveningOn, eh, em, true, false);
    }

    private ReminderSchedule.NextTrigger next(ReminderConfig c, String now) {
        return ReminderSchedule.computeNextTrigger(c, ZonedDateTime.parse(now));
    }

    @Test
    public void defaultsAndNormalization() {
        ReminderConfig c = ReminderConfig.defaults();
        assertFalse(c.configured);
        assertFalse(c.enabled);
        assertEquals(31, c.daysMask);
        assertTrue(c.morningEnabled);
        assertEquals("08:50", c.morningTimeText());
        assertTrue(c.eveningEnabled);
        assertEquals("18:05", c.eveningTimeText());
        assertTrue(c.autoOpenWeCom);
        assertFalse(c.keepAliveEnabled);
        assertEquals("08:50 / 18:05", c.widgetTimeText());
        assertEquals("工作日", c.daysText());

        ReminderConfig clamped = config(255, true, 30, -1, true, -5, 99);
        assertEquals(127, clamped.daysMask);
        assertEquals(23, clamped.morningHour);
        assertEquals(0, clamped.morningMinute);
        assertEquals(0, clamped.eveningHour);
        assertEquals(59, clamped.eveningMinute);
    }

    @Test
    public void morningThenEveningThenNextWeekday() {
        ReminderConfig c = config(31, true, 8, 50, true, 18, 5);

        ReminderSchedule.NextTrigger t1 = next(c, "2026-12-07T08:49:59+08:00");
        assertNotNull(t1);
        assertEquals(ReminderConfig.Slot.MORNING, t1.slot);
        assertEquals(ZonedDateTime.parse("2026-12-07T08:50+08:00"), t1.triggerTime);

        ReminderSchedule.NextTrigger t2 = next(c, "2026-12-07T08:50:00+08:00");
        assertNotNull(t2);
        assertEquals(ReminderConfig.Slot.EVENING, t2.slot);
        assertEquals(ZonedDateTime.parse("2026-12-07T18:05+08:00"), t2.triggerTime);

        ReminderSchedule.NextTrigger t3 = next(c, "2026-12-07T18:05:00+08:00");
        assertNotNull(t3);
        assertEquals(ReminderConfig.Slot.MORNING, t3.slot);
        assertEquals(ZonedDateTime.parse("2026-12-08T08:50+08:00"), t3.triggerTime);
    }

    @Test
    public void fridayEveningJumpsToMondayMorning() {
        ReminderConfig c = config(31, true, 8, 50, true, 18, 5);
        ReminderSchedule.NextTrigger t = next(c, "2026-12-04T18:06+08:00");
        assertNotNull(t);
        assertEquals(ReminderConfig.Slot.MORNING, t.slot);
        assertEquals(ZonedDateTime.parse("2026-12-07T08:50+08:00"), t.triggerTime);
    }

    @Test
    public void singleSlotMorningOrEveningOnly() {
        ReminderConfig morningOnly = config(31, true, 9, 0, false, 18, 0);
        ReminderSchedule.NextTrigger m = next(morningOnly, "2026-12-02T09:00+08:00");
        assertNotNull(m);
        assertEquals(ReminderConfig.Slot.MORNING, m.slot);
        assertEquals(ZonedDateTime.parse("2026-12-03T09:00+08:00"), m.triggerTime);

        ReminderConfig eveningOnly = config(4, false, 9, 0, true, 18, 30);
        ReminderSchedule.NextTrigger e = next(eveningOnly, "2026-12-02T18:30+08:00");
        assertNotNull(e);
        assertEquals(ReminderConfig.Slot.EVENING, e.slot);
        assertEquals(ZonedDateTime.parse("2026-12-09T18:30+08:00"), e.triggerTime);
    }

    @Test
    public void noDaysOrNoSlotsOrDisabledReturnsNull() {
        assertNull(next(config(0, true, 8, 50, true, 18, 5), "2026-12-02T08:00Z"));
        assertNull(next(config(31, false, 8, 50, false, 18, 5), "2026-12-02T08:00Z"));
        assertNull(next(ReminderConfig.defaults(), "2026-12-02T08:00Z"));
    }

    @Test
    public void rollbackNewEpochContinues() {
        long consumed = 40;
        long oldTime = ZonedDateTime.parse("2026-12-03T08:50Z").toInstant().toEpochMilli();
        long rolled = ZonedDateTime.parse("2026-12-02T08:00Z").toInstant().toEpochMilli();
        ReminderSchedule.NextTrigger nt = next(config(127, true, 8, 50, false, 18, 5), "2026-12-02T08:00Z");
        assertNotNull(nt);
        long trigger = nt.triggerTime.toInstant().toEpochMilli();
        assertTrue(trigger < oldTime);
        assertTrue(ReminderSchedule.shouldDeliverEpoch(41, 41, consumed));
        consumed = 41;
        assertFalse(ReminderSchedule.shouldDeliverEpoch(41, 41, consumed));
        assertTrue(ReminderSchedule.shouldDeliverEpoch(42, 42, consumed));
        assertFalse(ReminderSchedule.shouldDeliverEpoch(40, 42, consumed));
        assertFalse(ReminderSchedule.shouldDeliverEpoch(0, 0, consumed));
        assertEquals(trigger + 1000, ReminderSchedule.computeNextBaseMillis(rolled, trigger));
        assertEquals(oldTime, ReminderSchedule.computeNextBaseMillis(oldTime, trigger));
    }

    @Test
    public void staleWindowBoundaries() {
        long t = 1_000_000L;
        assertTrue(ReminderSchedule.isWithinStaleWindow(t - 1, t));
        assertTrue(ReminderSchedule.isWithinStaleWindow(t, t));
        assertTrue(ReminderSchedule.isWithinStaleWindow(t + 900_000L, t));
        assertFalse(ReminderSchedule.isWithinStaleWindow(t + 900_001L, t));
    }

    @Test
    public void springDst() {
        ReminderSchedule.NextTrigger n = next(
                config(127, true, 2, 30, false, 18, 0),
                "2026-03-08T00:00-05:00[America/New_York]");
        assertNotNull(n);
        assertEquals(ZonedDateTime.parse("2026-03-08T03:30-04:00[America/New_York]"), n.triggerTime);
        assertEquals(ZoneOffset.ofHours(-4), n.triggerTime.getOffset());
    }

    @Test
    public void autumnDstOncePerDay() {
        ReminderConfig c = config(127, true, 1, 30, false, 18, 0);
        ReminderSchedule.NextTrigger first = next(c, "2026-11-01T00:00-04:00[America/New_York]");
        assertNotNull(first);
        assertEquals(ZonedDateTime.parse("2026-11-01T01:30-04:00[America/New_York]"), first.triggerTime);
        ReminderSchedule.NextTrigger tomorrow = ReminderSchedule.computeNextTrigger(c, first.triggerTime);
        assertNotNull(tomorrow);
        assertEquals(ZonedDateTime.parse("2026-11-02T01:30-05:00[America/New_York]"), tomorrow.triggerTime);
        ReminderSchedule.NextTrigger secondCheck = next(c, "2026-11-01T01:15-05:00[America/New_York]");
        assertNotNull(secondCheck);
        assertEquals(tomorrow.triggerTime, secondCheck.triggerTime);
    }
}
