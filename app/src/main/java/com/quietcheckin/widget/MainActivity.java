package com.quietcheckin.widget;
import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import static com.quietcheckin.widget.NotificationHelper.ChannelStatus.*;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;
public final class MainActivity extends Activity {
    private boolean isWidgetConfigureMode;
    private int widgetId, daysMask;
    private Switch enabled;
    private TimePicker timePicker;
    private final Button[] dayButtons = new Button[7];
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        widgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        isWidgetConfigureMode = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID;
        if (isWidgetConfigureMode) setResult(RESULT_CANCELED);
        setContentView(R.layout.activity_main);
        ReminderConfig cfg = ReminderPrefs.read(this);
        enabled = findViewById(R.id.enabled);
        timePicker = findViewById(R.id.time_picker);
        timePicker.setIs24HourView(true);
        daysMask = state == null ? cfg.daysMask : state.getInt("draftDays");
        enabled.setChecked(state == null ? (!cfg.configured || cfg.enabled) : state.getBoolean("draftEnabled"));
        timePicker.setHour(state == null ? cfg.hour : state.getInt("draftHour"));
        timePicker.setMinute(state == null ? cfg.minute : state.getInt("draftMinute"));
        LinearLayout days = findViewById(R.id.days);
        String[] names = {
            "一", "二", "三", "四", "五", "六", "日"
        }
        ;
        for (int i = 0; i<7; i++) {
            final int bit = 1 << i;
            Button b = new Button(this);
            dayButtons[i] = b;
            b.setText(names[i]);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(0, 0, 0, 0);
            b.setTextColor(getColor(R.color.text_primary));
            b.setBackgroundResource(R.drawable.bg_day_chip);
            b.setContentDescription("周"+names[i]);
            b.setOnClickListener(v -> {
                daysMask ^= bit; refreshDays();
            }
            );
            float density = getResources().getDisplayMetrics().density;
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Math.round(44 * density), 1);
            params.setMargins(Math.round(3 * density), 0, Math.round(3 * density), 0);
            days.addView(b, params);
        }
        refreshDays();
        findViewById(R.id.save).setOnClickListener(v -> save());
        findViewById(R.id.preview).setOnClickListener(v -> {
            timePicker.clearFocus(); startActivity(new Intent(this, FullScreenReminderActivity.class).putExtra(FullScreenReminderActivity.EXTRA_PREVIEW_MODE,
                     true).putExtra("hour", timePicker.getHour()).putExtra("minute", timePicker.getMinute()));
        }
        );
        findViewById(R.id.notification_settings).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(new String[] {
                Manifest.permission.POST_NOTIFICATIONS
            }
            , 10); else openSettings(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,
                     getPackageName()));
        }
        );
        findViewById(R.id.channel_settings).setOnClickListener(v -> openSettings(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,
                 getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID, NotificationHelper.CHANNEL_ID)));
        findViewById(R.id.exact_settings).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 31) openSettings(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                     Uri.parse("package:"+getPackageName())));
        }
        );
        findViewById(R.id.fullscreen_settings).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 34) openSettings(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                     Uri.parse("package:"+getPackageName())));
        }
        );
        findViewById(R.id.overlay_settings).setOnClickListener(v -> openSettings(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                 Uri.parse("package:"+getPackageName()))));
    }
    private void refreshDays() {
        for (int i = 0; i<7; i++) dayButtons[i].setSelected((daysMask & (1 << i)) != 0);
    }
    private void openSettings(Intent i) {
        try {
            startActivity(i);
        }
        catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "系统未提供此设置入口", Toast.LENGTH_LONG).show();
        }
    }
    @Override
    protected void onResume() {
        super.onResume();
        if (!isWidgetConfigureMode) AlarmScheduler.ensureScheduled(this);
        refreshStatus();
    }
    private void refreshStatus() {
        String channel;
        NotificationHelper.ChannelStatus ch = NotificationHelper.getChannelStatus(this);
        switch (ch) {
            case READY_HIGH_SILENT: channel = "通知渠道：高重要性、静音";
            break;
            case SILENT_LOW_IMPORTANCE: channel = "渠道重要性较低，仅通知栏提醒；请恢复高/紧急重要性";
            break;
            case NOISY_MODIFIED: channel = "渠道已改为有声或震动，已阻止通知；请恢复静音并关闭震动";
            break;
            case CHANNEL_BLOCKED: channel = "通知渠道已关闭，请进入渠道设置开启";
            break;
            default: channel = "通知权限或总开关未开启，请进入通知设置";
        }
        boolean fsi = Build.VERSION.SDK_INT<34 || getSystemService(NotificationManager.class).canUseFullScreenIntent();
        boolean canExact = AlarmScheduler.canExact(this);
        boolean canDrawOverlays = Settings.canDrawOverlays(this);
        findViewById(R.id.notification_settings).setVisibility(ch == NOTIFICATIONS_DISABLED ? View.VISIBLE : View.GONE);
        findViewById(R.id.channel_settings).setVisibility(ch == NOISY_MODIFIED || ch == CHANNEL_BLOCKED || ch == SILENT_LOW_IMPORTANCE ? View.VISIBLE : View.GONE);
        findViewById(R.id.exact_settings).setVisibility(Build.VERSION.SDK_INT >= 31 && !canExact ? View.VISIBLE : View.GONE);
        findViewById(R.id.fullscreen_settings).setVisibility(Build.VERSION.SDK_INT >= 34 && !fsi ? View.VISIBLE : View.GONE);
        findViewById(R.id.overlay_settings).setVisibility(!canDrawOverlays ? View.VISIBLE : View.GONE);
        ((TextView)findViewById(R.id.status)).setText(channel+"\n"+(AlarmScheduler.canExact(this) ? "精确闹钟可用" : "非精确模式：可能延迟，延迟超过 15 分钟将跳过本次提醒")+"\n全屏权限："+(fsi ? "可用" : "未允许，请开启")+"\n可选悬浮窗权限："+(Settings.canDrawOverlays(this) ? "已开启" : "未开启，解锁时可能仅通知栏提醒"));
    }
    private void save() {
        timePicker.clearFocus();
        if (enabled.isChecked() && daysMask == 0) {
            Toast.makeText(this, "请至少选择一天", Toast.LENGTH_SHORT).show();
            return;
        }
        ReminderPrefs.save(this, new ReminderConfig(true, enabled.isChecked(), daysMask, timePicker.getHour(),
                 timePicker.getMinute()));
        if (!enabled.isChecked()) NotificationHelper.cancelReminderNotification(this);
        AlarmScheduler.rescheduleFromScratch(this);
        CheckinWidgetProvider.updateAllWidgets(this);
        if (isWidgetConfigureMode) {
            setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId));
            finish();
        }
        else Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show();
    }
    @Override
    protected void onSaveInstanceState(Bundle out) {
        timePicker.clearFocus();
        super.onSaveInstanceState(out);
        out.putInt("draftDays", daysMask);
        out.putBoolean("draftEnabled", enabled.isChecked());
        out.putInt("draftHour", timePicker.getHour());
        out.putInt("draftMinute", timePicker.getMinute());
    }
}
