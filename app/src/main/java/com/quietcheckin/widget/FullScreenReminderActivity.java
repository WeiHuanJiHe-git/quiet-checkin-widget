package com.quietcheckin.widget;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class FullScreenReminderActivity extends Activity {
    public static final String EXTRA_PREVIEW_MODE = "previewMode";
    public static final String EXTRA_TRIGGER_MILLIS = "triggerMillis";
    public static final String EXTRA_AUTO_OPEN_WECOM = "autoOpenWeCom";

    private boolean previewMode;
    private boolean autoOpenWeCom;
    private long currentEpoch;
    private String titleText;
    private String timeText;
    private String dateText;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                            | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_fullscreen_reminder);
        if (state == null) {
            readIntent(getIntent());
        } else {
            previewMode = state.getBoolean("previewMode");
            autoOpenWeCom = state.getBoolean("autoOpenWeCom");
            currentEpoch = state.getLong("currentEpoch");
            titleText = state.getString("titleText");
            timeText = state.getString("timeText");
            dateText = state.getString("dateText");
        }
        render();
        findViewById(R.id.open_wecom).setOnClickListener(v -> handleOpenWeCom());
        findViewById(R.id.close).setOnClickListener(v -> closeReminder());
    }

    private void readIntent(Intent i) {
        previewMode = i.getBooleanExtra(EXTRA_PREVIEW_MODE, false);
        autoOpenWeCom = i.getBooleanExtra(EXTRA_AUTO_OPEN_WECOM, false);
        currentEpoch = i.getLongExtra(AlarmScheduler.EXTRA_SCHEDULE_EPOCH, 0L);
        String slotName = i.getStringExtra(AlarmScheduler.EXTRA_SLOT);
        ReminderConfig.Slot slot = ReminderConfig.Slot.EVENING.name().equals(slotName)
                ? ReminderConfig.Slot.EVENING
                : ReminderConfig.Slot.MORNING;
        int hour = i.getIntExtra(AlarmScheduler.EXTRA_HOUR, ReminderConfig.DEFAULT_MORNING_HOUR);
        int minute = i.getIntExtra(AlarmScheduler.EXTRA_MINUTE, ReminderConfig.DEFAULT_MORNING_MINUTE);
        titleText = previewMode ? "提醒预览" : (ReminderConfig.slotLabel(slot) + "打卡提醒");
        timeText = ReminderConfig.formatTime(hour, minute);
        dateText = Instant.ofEpochMilli(i.getLongExtra(EXTRA_TRIGGER_MILLIS, System.currentTimeMillis()))
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("yyyy年M月d日"));
    }

    private void render() {
        ((TextView) findViewById(R.id.reminder_title)).setText(titleText);
        ((TextView) findViewById(R.id.reminder_time)).setText(timeText);
        ((TextView) findViewById(R.id.reminder_date)).setText(dateText);
        boolean showWeCom = autoOpenWeCom && WeComLauncher.isInstalled(this);
        findViewById(R.id.open_wecom).setVisibility(showWeCom ? View.VISIBLE : View.GONE);
    }

    private void handleOpenWeCom() {
        KeyguardManager km = getSystemService(KeyguardManager.class);
        if (km != null && km.isKeyguardLocked()) {
            km.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                @Override
                public void onDismissSucceeded() {
                    launchWeComAndFinish();
                }

                @Override
                public void onDismissError() {
                    Toast.makeText(FullScreenReminderActivity.this, "解锁后可打开企业微信", Toast.LENGTH_SHORT).show();
                }
            });
            return;
        }
        launchWeComAndFinish();
    }

    private void launchWeComAndFinish() {
        if (WeComLauncher.tryLaunch(this)) {
            closeReminder();
        } else {
            Toast.makeText(this, "未检测到企业微信", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readIntent(intent);
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("previewMode", previewMode);
        out.putBoolean("autoOpenWeCom", autoOpenWeCom);
        out.putLong("currentEpoch", currentEpoch);
        out.putString("titleText", titleText);
        out.putString("timeText", timeText);
        out.putString("dateText", dateText);
    }

    private void closeReminder() {
        if (previewMode) {
            finish();
            return;
        }
        NotificationHelper.cancelReminderNotificationIfMatching(this, currentEpoch);
        if (isTaskRoot()) {
            finishAndRemoveTask();
        } else {
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        closeReminder();
    }
}
