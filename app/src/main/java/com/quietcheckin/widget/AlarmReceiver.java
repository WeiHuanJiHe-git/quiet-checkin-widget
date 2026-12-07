package com.quietcheckin.widget;

import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import static com.quietcheckin.widget.NotificationHelper.ChannelStatus.*;

public final class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        if (!AlarmScheduler.ACTION_FIRE_REMINDER.equals(intent.getAction())) return;

        ReminderConfig cfg = ReminderPrefs.read(context);
        long intentEpoch = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULE_EPOCH, 0L);
        long expectedTriggerMillis = intent.getLongExtra(AlarmScheduler.EXTRA_EXPECTED_TRIGGER_MILLIS, 0L);
        long scheduledEpoch = ReminderPrefs.number(context, "scheduleEpoch");
        long lastConsumedEpoch = ReminderPrefs.number(context, "lastConsumedEpoch");

        if (!cfg.canSchedule()) {
            AlarmScheduler.cancel(context);
            KeepAliveService.stop(context);
            return;
        }
        if (!ReminderSchedule.shouldDeliverEpoch(intentEpoch, scheduledEpoch, lastConsumedEpoch)) return;
        if (expectedTriggerMillis != ReminderPrefs.number(context, "scheduledTriggerMillis")) return;

        String slotName = intent.getStringExtra(AlarmScheduler.EXTRA_SLOT);
        ReminderConfig.Slot slot = ReminderConfig.Slot.EVENING.name().equals(slotName)
                ? ReminderConfig.Slot.EVENING
                : ReminderConfig.Slot.MORNING;
        int hour = intent.getIntExtra(
                AlarmScheduler.EXTRA_HOUR,
                slot == ReminderConfig.Slot.EVENING ? cfg.eveningHour : cfg.morningHour);
        int minute = intent.getIntExtra(
                AlarmScheduler.EXTRA_MINUTE,
                slot == ReminderConfig.Slot.EVENING ? cfg.eveningMinute : cfg.morningMinute);

        PowerManager powerManager = context.getSystemService(PowerManager.class);
        PowerManager.WakeLock wake = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "quietcheckin:delivery");
        try {
            wake.acquire(10_000L);
            long nowMillis = System.currentTimeMillis();
            ReminderPrefs.number(context, "lastConsumedEpoch", intentEpoch);
            AlarmScheduler.rescheduleAfter(
                    context,
                    ReminderSchedule.computeNextBaseMillis(nowMillis, expectedTriggerMillis));
            CheckinWidgetProvider.updateAllWidgets(context);
            KeepAliveService.sync(context);

            String slotPrefix = ReminderConfig.slotLabel(slot) + " " + ReminderConfig.formatTime(hour, minute) + " · ";
            if (!ReminderSchedule.isWithinStaleWindow(nowMillis, expectedTriggerMillis)) {
                ReminderPrefs.recordLastTrigger(context, slotPrefix + "延迟超15分钟已跳过");
                return;
            }

            boolean isLockedOrOff = !powerManager.isInteractive()
                    || context.getSystemService(KeyguardManager.class).isKeyguardLocked();
            boolean canOverlay = Settings.canDrawOverlays(context);
            boolean canFsi = Build.VERSION.SDK_INT < 34
                    || context.getSystemService(NotificationManager.class).canUseFullScreenIntent();
            NotificationHelper.ChannelStatus ch = NotificationHelper.getChannelStatus(context);

            if (!isLockedOrOff && cfg.autoOpenWeCom) {
                if (canOverlay) {
                    if (WeComLauncher.tryLaunch(context)) {
                        ReminderPrefs.recordLastTrigger(context, slotPrefix + "已自动打开企业微信");
                        if (ch == READY_HIGH_SILENT || ch == SILENT_LOW_IMPORTANCE) {
                            NotificationHelper.postSilentNotification(
                                    context, intentEpoch, expectedTriggerMillis, slot, hour, minute, true, false);
                        }
                        return;
                    }
                    try {
                        context.startActivity(NotificationHelper.formalIntent(
                                context, intentEpoch, expectedTriggerMillis, slot, hour, minute, true));
                    } catch (android.content.ActivityNotFoundException | SecurityException blocked) {
                        /* 安全降级。 */
                    }
                    if (ch == READY_HIGH_SILENT || ch == SILENT_LOW_IMPORTANCE) {
                        NotificationHelper.postSilentNotification(
                                context, intentEpoch, expectedTriggerMillis, slot, hour, minute, true, false);
                    }
                    ReminderPrefs.recordLastTrigger(context, slotPrefix + "未打开企业微信，已回退全屏提醒");
                    return;
                }
                if (ch == READY_HIGH_SILENT || ch == SILENT_LOW_IMPORTANCE) {
                    NotificationHelper.postSilentNotification(
                            context, intentEpoch, expectedTriggerMillis, slot, hour, minute, true, false);
                    ReminderPrefs.recordLastTrigger(context, slotPrefix + "亮屏无悬浮窗，已发静音通知");
                } else {
                    ReminderPrefs.recordLastTrigger(context, slotPrefix + "无悬浮窗且通知受限，未弹出");
                }
                return;
            }

            if (isLockedOrOff && ch == READY_HIGH_SILENT && canFsi) {
                NotificationHelper.postSilentNotification(
                        context, intentEpoch, expectedTriggerMillis, slot, hour, minute, cfg.autoOpenWeCom, true);
                ReminderPrefs.recordLastTrigger(context, slotPrefix + "锁屏已触发静音全屏提醒");
            } else if (canOverlay) {
                try {
                    context.startActivity(NotificationHelper.formalIntent(
                            context, intentEpoch, expectedTriggerMillis, slot, hour, minute, cfg.autoOpenWeCom));
                } catch (android.content.ActivityNotFoundException | SecurityException blocked) {
                    /* 安全降级。 */
                }
                if (ch == READY_HIGH_SILENT || ch == SILENT_LOW_IMPORTANCE) {
                    NotificationHelper.postSilentNotification(
                            context, intentEpoch, expectedTriggerMillis, slot, hour, minute, cfg.autoOpenWeCom, false);
                }
                ReminderPrefs.recordLastTrigger(context, slotPrefix + "已通过悬浮窗触发全屏提醒");
            } else if (ch == READY_HIGH_SILENT) {
                NotificationHelper.postSilentNotification(
                        context, intentEpoch, expectedTriggerMillis, slot, hour, minute, cfg.autoOpenWeCom, false);
                ReminderPrefs.recordLastTrigger(context, slotPrefix + "已发静音顶部通知");
            } else if (ch == SILENT_LOW_IMPORTANCE) {
                NotificationHelper.postSilentNotification(
                        context, intentEpoch, expectedTriggerMillis, slot, hour, minute, cfg.autoOpenWeCom, false);
                ReminderPrefs.recordLastTrigger(context, slotPrefix + "渠道重要性较低，仅发通知栏提醒");
            } else {
                ReminderPrefs.recordLastTrigger(context, slotPrefix + "通知受限或渠道有声，安全静默跳过");
            }
        } finally {
            if (wake.isHeld()) wake.release();
        }
    }
}
