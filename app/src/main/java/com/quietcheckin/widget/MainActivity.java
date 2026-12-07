package com.quietcheckin.widget;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationManager;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import static com.quietcheckin.widget.NotificationHelper.ChannelStatus.*;

public final class MainActivity extends Activity {
    private boolean isWidgetConfigureMode;
    private int widgetId;
    private int daysMask;
    private Switch enabled;
    private Switch morningEnabled;
    private Switch eveningEnabled;
    private Switch autoOpenWeCom;
    private Switch keepAliveEnabled;
    private TimePicker morningPicker;
    private TimePicker eveningPicker;
    private final Button[] dayButtons = new Button[7];

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        widgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        isWidgetConfigureMode = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID;
        if (isWidgetConfigureMode) {
            setResult(RESULT_CANCELED);
        }
        setContentView(R.layout.activity_main);

        ReminderConfig cfg = ReminderPrefs.read(this);
        enabled = findViewById(R.id.enabled);
        morningEnabled = findViewById(R.id.morning_enabled);
        eveningEnabled = findViewById(R.id.evening_enabled);
        autoOpenWeCom = findViewById(R.id.auto_open_wecom);
        keepAliveEnabled = findViewById(R.id.keep_alive_enabled);
        morningPicker = findViewById(R.id.time_picker_morning);
        eveningPicker = findViewById(R.id.time_picker_evening);
        morningPicker.setIs24HourView(true);
        eveningPicker.setIs24HourView(true);

        if (state == null) {
            daysMask = cfg.daysMask;
            enabled.setChecked(!cfg.configured || cfg.enabled);
            morningEnabled.setChecked(cfg.morningEnabled);
            morningPicker.setHour(cfg.morningHour);
            morningPicker.setMinute(cfg.morningMinute);
            eveningEnabled.setChecked(cfg.eveningEnabled);
            eveningPicker.setHour(cfg.eveningHour);
            eveningPicker.setMinute(cfg.eveningMinute);
            autoOpenWeCom.setChecked(cfg.autoOpenWeCom);
            keepAliveEnabled.setChecked(cfg.keepAliveEnabled);
        } else {
            daysMask = state.getInt("draftDays");
            enabled.setChecked(state.getBoolean("draftEnabled"));
            morningEnabled.setChecked(state.getBoolean("draftMorningEnabled"));
            morningPicker.setHour(state.getInt("draftMorningHour"));
            morningPicker.setMinute(state.getInt("draftMorningMinute"));
            eveningEnabled.setChecked(state.getBoolean("draftEveningEnabled"));
            eveningPicker.setHour(state.getInt("draftEveningHour"));
            eveningPicker.setMinute(state.getInt("draftEveningMinute"));
            autoOpenWeCom.setChecked(state.getBoolean("draftAutoOpenWeCom"));
            keepAliveEnabled.setChecked(state.getBoolean("draftKeepAliveEnabled"));
        }

        morningEnabled.setOnCheckedChangeListener((btn, checked) -> updatePickerVisibility());
        eveningEnabled.setOnCheckedChangeListener((btn, checked) -> updatePickerVisibility());
        updatePickerVisibility();

        LinearLayout days = findViewById(R.id.days);
        String[] names = {"一", "二", "三", "四", "五", "六", "日"};
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < 7; i++) {
            final int bit = 1 << i;
            Button b = new Button(this);
            dayButtons[i] = b;
            b.setText(names[i]);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(0, 0, 0, 0);
            b.setTextColor(getColor(R.color.text_primary));
            b.setBackgroundResource(R.drawable.bg_day_chip);
            b.setContentDescription("周" + names[i]);
            b.setOnClickListener(v -> {
                daysMask ^= bit;
                refreshDays();
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Math.round(44 * density), 1);
            params.setMargins(Math.round(3 * density), 0, Math.round(3 * density), 0);
            days.addView(b, params);
        }
        refreshDays();

        findViewById(R.id.save).setOnClickListener(v -> save());
        findViewById(R.id.preview).setOnClickListener(v -> openPreview());
        findViewById(R.id.notification_settings).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10);
            } else {
                openSettings(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            }
        });
        findViewById(R.id.channel_settings).setOnClickListener(v ->
                openSettings(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                        .putExtra(Settings.EXTRA_CHANNEL_ID, NotificationHelper.CHANNEL_ID)));
        findViewById(R.id.exact_settings).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 31) {
                openSettings(new Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName())));
            }
        });
        findViewById(R.id.fullscreen_settings).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 34) {
                openSettings(new Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:" + getPackageName())));
            }
        });
        findViewById(R.id.overlay_settings).setOnClickListener(v ->
                openSettings(new Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()))));
        findViewById(R.id.battery_settings).setOnClickListener(v -> requestIgnoreBatteryOptimization());
        findViewById(R.id.app_details_settings).setOnClickListener(v ->
                openSettings(new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()))));
    }

    @SuppressLint("BatteryLife")
    private void requestIgnoreBatteryOptimization() {
        openSettings(new Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + getPackageName())));
    }

    private void updatePickerVisibility() {
        morningPicker.setVisibility(morningEnabled.isChecked() ? View.VISIBLE : View.GONE);
        eveningPicker.setVisibility(eveningEnabled.isChecked() ? View.VISIBLE : View.GONE);
    }

    private void refreshDays() {
        for (int i = 0; i < 7; i++) {
            dayButtons[i].setSelected((daysMask & (1 << i)) != 0);
        }
    }

    private void openPreview() {
        morningPicker.clearFocus();
        eveningPicker.clearFocus();
        boolean useMorning = morningEnabled.isChecked() || !eveningEnabled.isChecked();
        int previewHour = useMorning ? morningPicker.getHour() : eveningPicker.getHour();
        int previewMinute = useMorning ? morningPicker.getMinute() : eveningPicker.getMinute();
        ReminderConfig.Slot slot = useMorning ? ReminderConfig.Slot.MORNING : ReminderConfig.Slot.EVENING;
        startActivity(new Intent(this, FullScreenReminderActivity.class)
                .putExtra(FullScreenReminderActivity.EXTRA_PREVIEW_MODE, true)
                .putExtra(FullScreenReminderActivity.EXTRA_AUTO_OPEN_WECOM, autoOpenWeCom.isChecked())
                .putExtra(AlarmScheduler.EXTRA_SLOT, slot.name())
                .putExtra(AlarmScheduler.EXTRA_HOUR, previewHour)
                .putExtra(AlarmScheduler.EXTRA_MINUTE, previewMinute));
    }

    private void openSettings(Intent i) {
        try {
            startActivity(i);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "系统未提供此设置入口", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isWidgetConfigureMode) {
            AlarmScheduler.ensureScheduled(this);
            KeepAliveService.sync(this);
        }
        refreshStatus();
    }

    private void refreshStatus() {
        String channel;
        NotificationHelper.ChannelStatus ch = NotificationHelper.getChannelStatus(this);
        switch (ch) {
            case READY_HIGH_SILENT:
                channel = "通知渠道：高重要性、静音";
                break;
            case SILENT_LOW_IMPORTANCE:
                channel = "渠道重要性较低，仅通知栏提醒；请恢复高/紧急重要性";
                break;
            case NOISY_MODIFIED:
                channel = "渠道已改为有声或震动，已阻止通知；请恢复静音并关闭震动";
                break;
            case CHANNEL_BLOCKED:
                channel = "通知渠道已关闭，请进入渠道设置开启";
                break;
            default:
                channel = "通知权限或总开关未开启，请进入通知设置";
        }
        boolean fsi = Build.VERSION.SDK_INT < 34
                || getSystemService(NotificationManager.class).canUseFullScreenIntent();
        boolean canExact = AlarmScheduler.canExact(this);
        boolean canDrawOverlays = Settings.canDrawOverlays(this);
        PowerManager pm = getSystemService(PowerManager.class);
        boolean ignoringBattery = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        boolean weComInstalled = WeComLauncher.isInstalled(this);

        findViewById(R.id.notification_settings).setVisibility(
                ch == NOTIFICATIONS_DISABLED ? View.VISIBLE : View.GONE);
        findViewById(R.id.channel_settings).setVisibility(
                ch == NOISY_MODIFIED || ch == CHANNEL_BLOCKED || ch == SILENT_LOW_IMPORTANCE
                        ? View.VISIBLE : View.GONE);
        findViewById(R.id.exact_settings).setVisibility(
                Build.VERSION.SDK_INT >= 31 && !canExact ? View.VISIBLE : View.GONE);
        findViewById(R.id.fullscreen_settings).setVisibility(
                Build.VERSION.SDK_INT >= 34 && !fsi ? View.VISIBLE : View.GONE);
        findViewById(R.id.overlay_settings).setVisibility(
                !canDrawOverlays ? View.VISIBLE : View.GONE);
        findViewById(R.id.battery_settings).setVisibility(
                !ignoringBattery ? View.VISIBLE : View.GONE);

        long lastMillis = ReminderPrefs.number(this, "lastTriggerTimeMillis");
        String lastSummary;
        if (lastMillis > 0L) {
            String ts = Instant.ofEpochMilli(lastMillis)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("M月d日 HH:mm"));
            lastSummary = ts + "（" + ReminderPrefs.text(this, "lastTriggerSummary", "") + "）";
        } else {
            lastSummary = "暂无记录";
        }

        String statusText = "下次提醒：" + AlarmScheduler.formatNextScheduleSummary(this)
                + "\n上次触发：" + lastSummary
                + "\n企业微信：" + (weComInstalled ? "已安装，可自动拉起" : "未检测到，将显示全屏提醒")
                + "\n" + channel
                + "\n精确闹钟：" + (canExact ? "可用" : "非精确模式（延迟超 15 分钟将跳过）")
                + "\n全屏权限：" + (fsi ? "可用" : "未允许，请开启")
                + "\n悬浮窗：" + (canDrawOverlays ? "已开启（亮屏可自动打开企业微信）" : "未开启（亮屏仅顶部通知）")
                + "\n电池优化：" + (ignoringBattery ? "已无限制" : "受省电限制，建议点下方忽略电池优化");
        ((TextView) findViewById(R.id.status)).setText(statusText);
    }

    private void save() {
        morningPicker.clearFocus();
        eveningPicker.clearFocus();
        if (enabled.isChecked() && daysMask == 0) {
            Toast.makeText(this, "请至少选择一天", Toast.LENGTH_SHORT).show();
            return;
        }
        if (enabled.isChecked() && !morningEnabled.isChecked() && !eveningEnabled.isChecked()) {
            Toast.makeText(this, "请至少开启早班或晚班中的一个时段", Toast.LENGTH_SHORT).show();
            return;
        }
        ReminderConfig newCfg = new ReminderConfig(
                true,
                enabled.isChecked(),
                daysMask,
                morningEnabled.isChecked(),
                morningPicker.getHour(),
                morningPicker.getMinute(),
                eveningEnabled.isChecked(),
                eveningPicker.getHour(),
                eveningPicker.getMinute(),
                autoOpenWeCom.isChecked(),
                keepAliveEnabled.isChecked());
        ReminderPrefs.save(this, newCfg);
        if (!newCfg.enabled) {
            NotificationHelper.cancelReminderNotification(this);
        }
        AlarmScheduler.rescheduleFromScratch(this);
        KeepAliveService.sync(this);
        CheckinWidgetProvider.updateAllWidgets(this);
        refreshStatus();
        if (isWidgetConfigureMode) {
            setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId));
            finish();
        } else {
            Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        morningPicker.clearFocus();
        eveningPicker.clearFocus();
        super.onSaveInstanceState(out);
        out.putInt("draftDays", daysMask);
        out.putBoolean("draftEnabled", enabled.isChecked());
        out.putBoolean("draftMorningEnabled", morningEnabled.isChecked());
        out.putInt("draftMorningHour", morningPicker.getHour());
        out.putInt("draftMorningMinute", morningPicker.getMinute());
        out.putBoolean("draftEveningEnabled", eveningEnabled.isChecked());
        out.putInt("draftEveningHour", eveningPicker.getHour());
        out.putInt("draftEveningMinute", eveningPicker.getMinute());
        out.putBoolean("draftAutoOpenWeCom", autoOpenWeCom.isChecked());
        out.putBoolean("draftKeepAliveEnabled", keepAliveEnabled.isChecked());
    }
}
