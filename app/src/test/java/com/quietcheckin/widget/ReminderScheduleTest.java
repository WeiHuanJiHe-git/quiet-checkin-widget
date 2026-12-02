package com.quietcheckin.widget;
import org.junit.Test;
import static org.junit.Assert.*;
import java.time.ZonedDateTime;
import java.time.ZoneOffset;
public class ReminderScheduleTest {
    private ReminderConfig config(int mask, int h, int m) {
        return new ReminderConfig(true, true, mask, h, m);
    }
    private ZonedDateTime next(ReminderConfig c, String now) {
        return ReminderSchedule.computeNextTrigger(c, ZonedDateTime.parse(now));
    }
    @Test
    public void defaultsAndNormalization() {
        ReminderConfig c = ReminderConfig.defaults();
        assertFalse(c.configured);
        assertFalse(c.enabled);
        assertEquals(31, c.daysMask);
        assertEquals("09:00", c.timeText());
        assertEquals("工作日", c.daysText());
        ReminderConfig v = config(255, 30, -1);
        assertEquals(127, v.daysMask);
        assertEquals(23, v.hour);
        assertEquals(0, v.minute);
    }
    @Test
    public void todayBeforeAfterEqual() {
        ReminderConfig c = config(31, 9, 0);
        assertEquals(ZonedDateTime.parse("2026-12-02T09:00+08:00"), next(c, "2026-12-02T08:59:59+08:00"));
        assertEquals(ZonedDateTime.parse("2026-12-03T09:00+08:00"), next(c, "2026-12-02T09:00+08:00"));
        assertEquals(ZonedDateTime.parse("2026-12-03T09:00+08:00"), next(c, "2026-12-02T10:00+08:00"));
    }
    @Test
    public void weekendAndWeekly() {
        assertEquals(ZonedDateTime.parse("2026-12-07T09:00+08:00"), next(config(31, 9, 0), "2026-12-04T10:00+08:00"));
        assertEquals(ZonedDateTime.parse("2026-12-09T09:00+08:00"), next(config(4, 9, 0), "2026-12-02T09:00+08:00"));
    }
    @Test
    public void noDaysOrDisabled() {
        assertNull(next(config(0, 9, 0), "2026-12-02T08:00Z"));
        assertNull(next(ReminderConfig.defaults(), "2026-12-02T08:00Z"));
    }
    @Test
    public void rollbackNewEpochContinues() {
        long consumed = 40;
        long oldTime = ZonedDateTime.parse("2026-12-03T09:00Z").toInstant().toEpochMilli();
        long rolled = ZonedDateTime.parse("2026-12-02T08:00Z").toInstant().toEpochMilli();
        long trigger = next(config(127, 9, 0), "2026-12-02T08:00Z").toInstant().toEpochMilli();
        assertTrue(trigger<oldTime);
        assertTrue(ReminderSchedule.shouldDeliverEpoch(41, 41, consumed));
        consumed = 41;
        assertFalse(ReminderSchedule.shouldDeliverEpoch(41, 41, consumed));
        assertTrue(ReminderSchedule.shouldDeliverEpoch(42, 42, consumed));
        assertFalse(ReminderSchedule.shouldDeliverEpoch(40, 42, consumed));
        assertFalse(ReminderSchedule.shouldDeliverEpoch(0, 0, consumed));
        assertEquals(trigger+1000, ReminderSchedule.computeNextBaseMillis(rolled, trigger));
        assertEquals(oldTime, ReminderSchedule.computeNextBaseMillis(oldTime, trigger));
    }
    @Test
    public void staleWindowBoundaries() {
        long t = 1000000;
        assertTrue(ReminderSchedule.isWithinStaleWindow(t-1, t));
        assertTrue(ReminderSchedule.isWithinStaleWindow(t, t));
        assertTrue(ReminderSchedule.isWithinStaleWindow(t+900000, t));
        assertFalse(ReminderSchedule.isWithinStaleWindow(t+900001, t));
    }
    @Test
    public void springDst() {
        ZonedDateTime n = next(config(127, 2, 30), "2026-03-08T00:00-05:00[America/New_York]");
        assertEquals(ZonedDateTime.parse("2026-03-08T03:30-04:00[America/New_York]"), n);
        assertEquals(ZoneOffset.ofHours(-4), n.getOffset());
    }
    @Test
    public void autumnDstOncePerDay() {
        ReminderConfig c = config(127, 1, 30);
        ZonedDateTime first = next(c, "2026-11-01T00:00-04:00[America/New_York]");
        assertEquals(ZonedDateTime.parse("2026-11-01T01:30-04:00[America/New_York]"), first);
        ZonedDateTime tomorrow = ReminderSchedule.computeNextTrigger(c, first);
        assertEquals(ZonedDateTime.parse("2026-11-02T01:30-05:00[America/New_York]"), tomorrow);
        assertEquals(tomorrow, next(c, "2026-11-01T01:15-05:00[America/New_York]"));
    }
}
