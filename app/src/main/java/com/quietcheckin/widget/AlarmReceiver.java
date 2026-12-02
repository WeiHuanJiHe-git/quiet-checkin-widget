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
        long intentEpoch = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULE_EPOCH, 0);
        long expectedTriggerMillis = intent.getLongExtra(AlarmScheduler.EXTRA_EXPECTED_TRIGGER_MILLIS, 0);
        long scheduledEpoch = ReminderPrefs.number(context, "scheduleEpoch"), lastConsumedEpoch = ReminderPrefs.number(context,
                 "lastConsumedEpoch");
        if (!cfg.configured || !cfg.enabled || cfg.daysMask == 0) {
            AlarmScheduler.cancel(context);
            return;
        }
        if (!ReminderSchedule.shouldDeliverEpoch(intentEpoch, scheduledEpoch, lastConsumedEpoch)) return;
        if (expectedTriggerMillis != ReminderPrefs.number(context, "scheduledTriggerMillis")) return;
        PowerManager powerManager = context.getSystemService(PowerManager.class);
        PowerManager.WakeLock wake = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "quietcheckin:delivery");
        try {
            wake.acquire(10_000L);
            long nowMillis = System.currentTimeMillis();
            ReminderPrefs.number(context, "lastConsumedEpoch", intentEpoch);
            AlarmScheduler.rescheduleAfter(context, ReminderSchedule.computeNextBaseMillis(nowMillis,
                     expectedTriggerMillis));
            CheckinWidgetProvider.updateAllWidgets(context);
            if (!ReminderSchedule.isWithinStaleWindow(nowMillis, expectedTriggerMillis)) return;
            boolean isLockedOrOff = !powerManager.isInteractive() || context.getSystemService(KeyguardManager.class).isKeyguardLocked();
            boolean canOverlay = Settings.canDrawOverlays(context);
            boolean canFsi = Build.VERSION.SDK_INT<34 || context.getSystemService(NotificationManager.class).canUseFullScreenIntent();
            NotificationHelper.ChannelStatus ch = NotificationHelper.getChannelStatus(context);
            if (isLockedOrOff && ch == READY_HIGH_SILENT && canFsi) {
                NotificationHelper.postSilentNotification(context, intentEpoch, expectedTriggerMillis,
                         cfg.hour, cfg.minute, true);
            }
            else if (canOverlay) {
                try {
                    context.startActivity(NotificationHelper.formalIntent(context, intentEpoch, expectedTriggerMillis,
                             cfg.hour, cfg.minute));
                }
                catch (android.content.ActivityNotFoundException | SecurityException blocked) {
                    /* 安全降级。 */
                }
                if (ch == READY_HIGH_SILENT || ch == SILENT_LOW_IMPORTANCE) NotificationHelper.postSilentNotification(context,
                         intentEpoch, expectedTriggerMillis, cfg.hour, cfg.minute, false);
            }
            else if (ch == READY_HIGH_SILENT) {
                NotificationHelper.postSilentNotification(context, intentEpoch, expectedTriggerMillis,
                         cfg.hour, cfg.minute, false);
            }
            else if (ch == SILENT_LOW_IMPORTANCE) {
                NotificationHelper.postSilentNotification(context, intentEpoch, expectedTriggerMillis,
                         cfg.hour, cfg.minute, false);
            }
            else {
                /* 安全降级。 */
            }
        }
        finally {
            if (wake.isHeld()) wake.release();
        }
    }
}
