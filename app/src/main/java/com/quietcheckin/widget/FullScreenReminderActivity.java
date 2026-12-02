package com.quietcheckin.widget;
import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.TextView;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
public final class FullScreenReminderActivity extends Activity {
    public static final String EXTRA_PREVIEW_MODE = "previewMode", EXTRA_TRIGGER_MILLIS = "triggerMillis";
    private boolean previewMode;
    private long currentEpoch;
    private String timeText, dateText;
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_fullscreen_reminder);
        if (state == null) readIntent(getIntent());
        else {
            previewMode = state.getBoolean("previewMode");
            currentEpoch = state.getLong("currentEpoch");
            timeText = state.getString("timeText");
            dateText = state.getString("dateText");
        }
        render();
        findViewById(R.id.close).setOnClickListener(v -> closeReminder());
    }
    private void readIntent(Intent i) {
        previewMode = i.getBooleanExtra(EXTRA_PREVIEW_MODE, false);
        currentEpoch = i.getLongExtra(AlarmScheduler.EXTRA_SCHEDULE_EPOCH, 0);
        timeText = new ReminderConfig(true, true, 127, i.getIntExtra("hour", 9), i.getIntExtra("minute", 0)).timeText();
        dateText = Instant.ofEpochMilli(i.getLongExtra(EXTRA_TRIGGER_MILLIS, System.currentTimeMillis())).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy年M月d日"));
    }
    private void render() {
        ((TextView)findViewById(R.id.reminder_title)).setText(previewMode ? "提醒预览" : "打卡提醒");
        ((TextView)findViewById(R.id.reminder_time)).setText(timeText);
        ((TextView)findViewById(R.id.reminder_date)).setText(dateText);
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
        out.putLong("currentEpoch", currentEpoch);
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
        }
        else {
            finish();
        }
    }
    @Override
    public void onBackPressed() {
        closeReminder();
    }
}
