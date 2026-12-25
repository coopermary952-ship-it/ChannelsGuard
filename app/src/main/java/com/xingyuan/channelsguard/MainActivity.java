package com.xingyuan.channelsguard;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {

    static final String KEY_LOCK_UNTIL = GuardService.KEY_LOCK_UNTIL;

    private static final long DAY = 86_400_000L;

    // 严格模式承诺期选项：以「天」为最小单位
    private static final String[] LOCK_LABELS = {"1 天", "7 天", "两周", "1 个月", "半年"};
    private static final long[] LOCK_DURATIONS = {DAY, 7 * DAY, 14 * DAY, 30 * DAY, 180 * DAY};

    private SharedPreferences prefs;
    private TextView statusView;
    private TextView versionView;
    private TextView statsView;
    private TextView debugView;
    private TextView rawLogView;
    private TextView lockInfoView;
    private RadioGroup modeGroup;
    private RadioButton rbStrict;
    private RadioButton rbTimed;
    private RadioButton rbOff;
    private RadioGroup minutesGroup;
    private TextView minutesLabel;
    private TextView sensLabel;
    private RadioGroup sensGroup;
    private LinearLayout lockRows;
    private final List<RadioButton> lockButtons = new ArrayList<>();
    private TextView lockNote;
    private TextView batteryView;
    private TextView lastStoppedView;
    private TextView lockCardView;
    private TextView lastBlockView;
    private Button lockConfirmButton;
    private Button batteryButton;
    private TextView keepAliveNote;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(GuardService.PREFS, MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("视频号守门员");
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.BLACK);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        versionView = new TextView(this);
        versionView.setTextSize(12);
        versionView.setTextColor(Color.GRAY);
        versionView.setGravity(Gravity.CENTER);
        versionView.setText("版本 " + appVersionName() + "  ·  构建 " + BuildConfig.BUILD_ID);
        root.addView(versionView);

        statusView = new TextView(this);
        statusView.setTextSize(15);
        statusView.setPadding(0, dp(16), 0, dp(8));
        root.addView(statusView);

        Button openSettings = new Button(this);
        openSettings.setText("开启 / 重新开启无障碍服务");
        openSettings.setOnClickListener(v -> openAccessibilitySettings());
        root.addView(openSettings);

        // ===== 加锁引导卡：唯一能抵抗「清理内存」的系统级手段 =====
        lockCardView = new TextView(this);
        lockCardView.setTextSize(14);
        lockCardView.setTextColor(Color.rgb(0x5D, 0x40, 0x37));
        lockCardView.setTypeface(Typeface.DEFAULT_BOLD);
        lockCardView.setBackgroundColor(Color.rgb(0xFF, 0xF3, 0xD6));
        lockCardView.setPadding(dp(14), dp(12), dp(14), dp(12));
        lockCardView.setText(buildLockCardText());
        root.addView(lockCardView);

        lockConfirmButton = new Button(this);
        lockConfirmButton.setText("我已加锁 ✓（点此标记）");
        lockConfirmButton.setOnClickListener(v -> {
            prefs.edit()
                    .putBoolean(GuardService.KEY_LOCK_CONFIRMED, true)
                    .putLong(GuardService.KEY_LOCK_CONFIRMED_AT, System.currentTimeMillis())
                    .apply();
            Toast.makeText(this, "已记录。到系统多任务界面给本 App 加锁后就不会被清理了",
                    Toast.LENGTH_LONG).show();
            refreshLockCard();
        });
        root.addView(lockConfirmButton);

        batteryView = new TextView(this);
        batteryView.setTextSize(14);
        batteryView.setPadding(0, dp(10), 0, 0);
        root.addView(batteryView);

        lastBlockView = new TextView(this);
        lastBlockView.setTextSize(13);
        lastBlockView.setTextColor(Color.rgb(0x1B, 0x7D, 0x32));
        lastBlockView.setPadding(0, dp(4), 0, 0);
        root.addView(lastBlockView);

        lastStoppedView = new TextView(this);
        lastStoppedView.setTextSize(13);
        lastStoppedView.setTextColor(Color.rgb(0x8A, 0x6D, 0x3B));
        lastStoppedView.setPadding(0, dp(4), 0, 0);
        root.addView(lastStoppedView);

        batteryButton = new Button(this);
        batteryButton.setText("① 加入电池优化白名单（允许后台运行）");
        batteryButton.setOnClickListener(v -> requestIgnoreBatteryOptimization());
        root.addView(batteryButton);

        Button startupButton = new Button(this);
        startupButton.setText("② 打开应用启动管理（华为：三开关全开）");
        startupButton.setOnClickListener(v -> openAppStartupManager());
        root.addView(startupButton);

        keepAliveNote = new TextView(this);
        keepAliveNote.setTextSize(13);
        keepAliveNote.setTextColor(Color.DKGRAY);
        keepAliveNote.setPadding(0, dp(8), 0, 0);
        keepAliveNote.setText(
                "为什么关掉后台后服务就没了（华为官方说法）：\n" +
                "清理后台或重启设备后，第三方应用被清理，服务无法启动，\n" +
                "系统就把无障碍开关显示为关闭。这是系统行为，不是本 App 的 bug。\n\n" +
                "华为官方三步解法（照做即可根治）：\n" +
                "① 多任务界面给本 App 加锁：下拉卡片 → 点锁形图标，\n" +
                "   锁定后点「清理后台」不会被清除；\n" +
                "② 手机管家 → 应用启动管理（鸿蒙5：设置 → 应用 → 应用启动管理）\n" +
                "   → 找到本 App → 关闭「自动管理」→ 手动管理 → 三个全开：\n" +
                "   允许自启动、允许关联启动、允许后台活动；\n" +
                "③ 加入电池优化白名单（上方按钮 ①）。\n\n" +
                "注意：华为系统下重启手机也会关闭第三方无障碍开关，\n" +
                "重启后需再打开一次。另外，卸载重装会清空以上所有设置，\n" +
                "装完新版请把①②③重新做一遍。\n\n" +
                "说明：第三方 App 无法用代码替你打开无障碍开关，这是系统限制。"
        );
        root.addView(keepAliveNote);

        statsView = new TextView(this);
        statsView.setTextSize(16);
        statsView.setTextColor(Color.rgb(0x1B, 0x3A, 0x6B));
        statsView.setPadding(0, dp(18), 0, dp(4));
        root.addView(statsView);

        lockInfoView = new TextView(this);
        lockInfoView.setTextSize(15);
        lockInfoView.setTextColor(Color.rgb(0xC6, 0x28, 0x28));
        lockInfoView.setTypeface(Typeface.DEFAULT_BOLD);
        lockInfoView.setPadding(0, dp(10), 0, 0);
        root.addView(lockInfoView);

        root.addView(sectionLabel("守护模式"));

        modeGroup = new RadioGroup(this);
        rbStrict = new RadioButton(this);
        rbStrict.setText("严格模式：在视频号里一滑动就退出（需承诺期）");
        rbTimed = new RadioButton(this);
        rbTimed.setText("限时模式：可自由观看，到点自动退出");
        rbOff = new RadioButton(this);
        rbOff.setText("暂停守护");
        modeGroup.addView(rbStrict);
        modeGroup.addView(rbTimed);
        modeGroup.addView(rbOff);
        root.addView(modeGroup);

        TextView lockTitle = sectionLabel("严格模式承诺期（选定后到期前不可更改模式）");
        root.addView(lockTitle);
        lockRows = new LinearLayout(this);
        lockRows.setOrientation(LinearLayout.VERTICAL);
        buildLockRows(lockRows);
        root.addView(lockRows);

        lockNote = new TextView(this);
        lockNote.setTextSize(13);
        lockNote.setTextColor(Color.GRAY);
        lockNote.setText("小时级的不算数。最短一天，最长半年，选了就不能反悔。");
        root.addView(lockNote);

        minutesLabel = sectionLabel("限时时长");
        root.addView(minutesLabel);

        minutesGroup = new RadioGroup(this);
        minutesGroup.setOrientation(RadioGroup.HORIZONTAL);
        int[] options = {5, 10, 20};
        for (int m : options) {
            RadioButton rb = new RadioButton(this);
            rb.setText(m + " 分钟");
            rb.setId(1000 + m);
            rb.setTag(m);
            minutesGroup.addView(rb);
        }
        root.addView(minutesGroup);

        sensLabel = sectionLabel("拦截灵敏度（滑动几次触发退出）");
        root.addView(sensLabel);

        sensGroup = new RadioGroup(this);
        sensGroup.setOrientation(RadioGroup.HORIZONTAL);
        int[] sensOpts = {1, 2, 4};
        String[] sensTexts = {"1 次最猛", "2 次推荐", "4 次宽松"};
        for (int i = 0; i < sensOpts.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setText(sensTexts[i]);
            rb.setId(3000 + sensOpts[i]);
            rb.setTag(sensOpts[i]);
            sensGroup.addView(rb);
        }
        root.addView(sensGroup);

        Button sensMax = new Button(this);
        sensMax.setText("一键设为最灵敏（滑一次就退）");
        sensMax.setOnClickListener(v -> {
            RadioButton rb = sensGroup.findViewById(3001); // 1 次
            if (rb != null) {
                rb.setChecked(true); // 触发 listener 保存
            }
            prefs.edit().putInt(GuardService.KEY_SENSITIVITY, 1).apply();
            Toast.makeText(this, "已设为 1 次触发，立即生效", Toast.LENGTH_SHORT).show();
        });
        root.addView(sensMax);

        TextView sensNote = new TextView(this);
        sensNote.setTextSize(12);
        sensNote.setTextColor(Color.GRAY);
        sensNote.setPadding(0, dp(2), 0, 0);
        sensNote.setText("说明：滑动次数是**累计**的，退出视频号再点开下一个链接不会清零——\n"
                + "这是为了拦住「刷好几条」。只想看 1 条就把灵敏度调到 2 以上。\n"
                + "进入视频号后微信自己恢复位置的那一下不会算你的滑动。");
        root.addView(sensNote);

        TextView debugLabel = sectionLabel("调试日志（拦截记录，用于排查问题）");
        root.addView(debugLabel);

        debugView = new TextView(this);
        debugView.setTextSize(12);
        debugView.setTextColor(Color.GRAY);
        debugView.setTypeface(Typeface.MONOSPACE);
        root.addView(debugView);

        Button copyLog = new Button(this);
        copyLog.setText("复制调试日志");
        copyLog.setOnClickListener(v -> copyDebugLog());
        root.addView(copyLog);

        TextView rawLabel = sectionLabel("原始事件日志（微信更新后失效时，把这个发出去）");
        root.addView(rawLabel);

        rawLogView = new TextView(this);
        rawLogView.setTextSize(11);
        rawLogView.setTextColor(Color.rgb(0x55, 0x55, 0x55));
        rawLogView.setTypeface(Typeface.MONOSPACE);
        root.addView(rawLogView);

        Button copyRaw = new Button(this);
        copyRaw.setText("复制原始日志");
        copyRaw.setOnClickListener(v -> copyRawLog());
        root.addView(copyRaw);

        Button copyBundle = new Button(this);
        copyBundle.setText("📋 一键复制诊断包（两个日志 + 状态）");
        copyBundle.setOnClickListener(v -> copyDiagnosticBundle());
        root.addView(copyBundle);

        TextView howto = new TextView(this);
        howto.setTextSize(14);
        howto.setTextColor(Color.DKGRAY);
        howto.setPadding(0, dp(18), 0, 0);
        howto.setText(
                "使用方法：\n" +
                "1. 点击上方按钮，在系统无障碍设置里找到「视频号守门员」并开启。\n" +
                "2. 回到本页确认状态显示「服务运行中」。\n" +
                "3. 选好模式后，在微信里点开视频号链接即可。\n\n" +
                "微信/系统更新后突然失效怎么办：\n" +
                "① 先看「服务状态」是不是运行中，不是就点按钮重新开一次；\n" +
                "② 看调试日志里有没有「进入视频号」——没有说明微信改了内部类名，\n" +
                "   把下方「原始事件日志」复制出来发出去即可精准适配；\n" +
                "③ 有「进入视频号」但没「滑动」记录 → 灵敏度调「1 次最猛」；\n" +
                "④ 滑动记录都没有 → 说明你的微信不发标准滚动事件，\n" +
                "   本工具出于隐私考虑不读取界面内容，只能等微信适配或反馈。\n\n" +
                "已知限制：\n" +
                "· 严格模式下，快速滑动评论区也可能触发退出。\n" +
                "· 承诺期只能锁定 App 内的模式切换；\n" +
                "   直接关闭无障碍服务、卸载 App 或清除数据无法阻止。\n" +
                "· 限时模式的倒计时在服务被系统回收后会失效，\n" +
                "   重新进入视频号会重新开始计时。\n" +
                "· 微信大版本更新后若失效，请联系小沃更新识别规则。"
        );
        root.addView(howto);

        restoreSavedState();
        bindListeners();
        updateVisibility();
        requestNotificationPermission();
        setContentView(scroll);
    }

    /** 承诺期按钮按行排布（每行 3 个），避免横向挤成一团。 */
    private void buildLockRows(LinearLayout container) {
        LinearLayout row = null;
        for (int i = 0; i < LOCK_LABELS.length; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                container.addView(row);
            }
            RadioButton rb = new RadioButton(this);
            rb.setText(LOCK_LABELS[i]);
            rb.setTextSize(14);
            rb.setId(2000 + i);
            rb.setTag(LOCK_DURATIONS[i]);
            rb.setOnClickListener(v -> {
                RadioButton target = (RadioButton) v;
                if (!target.isChecked()) {
                    return; // 取消勾选不处理
                }
                clearLockChecks();
                target.setChecked(true);
                confirmLock(target);
            });
            if (row != null) {
                row.addView(rb);
            }
            lockButtons.add(rb);
        }
    }

    private void clearLockChecks() {
        for (RadioButton b : lockButtons) {
            b.setChecked(false);
        }
    }

    private void confirmLock(final RadioButton rb) {
        long duration = (long) rb.getTag();
        new AlertDialog.Builder(this)
                .setTitle("确认开启严格模式")
                .setMessage("承诺期：" + rb.getText() + "\n\n"
                        + "到期之前，你将无法在 App 内切换到限时模式或暂停守护。确定吗？")
                .setPositiveButton("确定，锁定", (d, w) -> {
                    long until = System.currentTimeMillis() + duration;
                    prefs.edit()
                            .putLong(KEY_LOCK_UNTIL, until)
                            .putString(GuardService.KEY_MODE, GuardService.MODE_STRICT)
                            .apply();
                    rbStrict.setChecked(true);
                    updateVisibility();
                    Toast.makeText(this, "严格模式已锁定 " + rb.getText(),
                            Toast.LENGTH_LONG).show();
                })
                .setNegativeButton("再想想", (d, w) -> clearLockChecks())
                .setCancelable(false)
                .show();
    }

    private void restoreSavedState() {
        String mode = prefs.getString(GuardService.KEY_MODE, GuardService.MODE_STRICT);
        if (GuardService.MODE_TIMED.equals(mode)) {
            rbTimed.setChecked(true);
        } else if (GuardService.MODE_OFF.equals(mode)) {
            rbOff.setChecked(true);
        } else {
            rbStrict.setChecked(true);
        }
        int savedMinutes = prefs.getInt(GuardService.KEY_TIMED_MINUTES, 10);
        for (int i = 0; i < minutesGroup.getChildCount(); i++) {
            RadioButton rb = (RadioButton) minutesGroup.getChildAt(i);
            if ((int) rb.getTag() == savedMinutes) {
                rb.setChecked(true);
            }
        }
        int savedSens = prefs.getInt(GuardService.KEY_SENSITIVITY, 2);
        for (int i = 0; i < sensGroup.getChildCount(); i++) {
            RadioButton rb = (RadioButton) sensGroup.getChildAt(i);
            if ((int) rb.getTag() == savedSens) {
                rb.setChecked(true);
            }
        }
    }

    private void bindListeners() {
        modeGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == rbStrict.getId()) {
                if (isLockActive()) {
                    saveMode(GuardService.MODE_STRICT);
                } else {
                    // 尚未选择承诺期：模式暂不落库，等用户在下方选定时长
                    Toast.makeText(this, "请选择一个承诺期，到期前将无法更改模式",
                            Toast.LENGTH_LONG).show();
                }
            } else if (checkedId == rbTimed.getId()) {
                saveMode(GuardService.MODE_TIMED);
            } else if (checkedId == rbOff.getId()) {
                saveMode(GuardService.MODE_OFF);
            }
            updateVisibility();
        });

        minutesGroup.setOnCheckedChangeListener((group, checkedId) -> {
            RadioButton rb = group.findViewById(checkedId);
            if (rb != null) {
                prefs.edit().putInt(GuardService.KEY_TIMED_MINUTES, (int) rb.getTag()).apply();
            }
        });

        sensGroup.setOnCheckedChangeListener((group, checkedId) -> {
            RadioButton rb = group.findViewById(checkedId);
            if (rb != null) {
                prefs.edit().putInt(GuardService.KEY_SENSITIVITY, (int) rb.getTag()).apply();
            }
        });

    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        refreshStats();
        refreshDebugLog();
        refreshRawLog();
        refreshBatteryStatus();
        refreshLockCard();
        updateVisibility();
    }

    private boolean isLockActive() {
        String mode = prefs.getString(GuardService.KEY_MODE, GuardService.MODE_STRICT);
        long until = prefs.getLong(KEY_LOCK_UNTIL, 0);
        return GuardService.MODE_STRICT.equals(mode) && until > System.currentTimeMillis();
    }

    private void saveMode(String mode) {
        prefs.edit().putString(GuardService.KEY_MODE, mode).apply();
    }

    private void updateVisibility() {
        boolean locked = isLockActive();

        // 锁定期间：禁止切换到限时 / 暂停
        rbTimed.setEnabled(!locked);
        rbOff.setEnabled(!locked);

        if (locked) {
            lockInfoView.setVisibility(android.view.View.VISIBLE);
            lockInfoView.setText("严格模式锁定中，" + formatRemaining() + "后可更改模式");
        } else {
            lockInfoView.setVisibility(android.view.View.GONE);
        }

        // 承诺期选择区：仅在勾选严格模式且未锁定时显示
        boolean showLockPicker = rbStrict.isChecked() && !locked;
        int lockVis = showLockPicker ? android.view.View.VISIBLE : android.view.View.GONE;
        lockRows.setVisibility(lockVis);
        lockNote.setVisibility(lockVis);

        // 限时时长：仅在勾选限时模式时显示
        boolean timed = rbTimed.isChecked();
        minutesLabel.setVisibility(timed ? android.view.View.VISIBLE : android.view.View.GONE);
        minutesGroup.setVisibility(timed ? android.view.View.VISIBLE : android.view.View.GONE);

        // 灵敏度：严格模式下才有意义
        boolean strict = GuardService.MODE_STRICT.equals(
                prefs.getString(GuardService.KEY_MODE, GuardService.MODE_STRICT));
        sensLabel.setVisibility(strict ? android.view.View.VISIBLE : android.view.View.GONE);
        sensGroup.setVisibility(strict ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    private String formatRemaining() {
        long remain = prefs.getLong(KEY_LOCK_UNTIL, 0) - System.currentTimeMillis();
        if (remain <= 0) {
            return "已到期";
        }
        long days = TimeUnit.MILLISECONDS.toDays(remain);
        long hours = TimeUnit.MILLISECONDS.toHours(remain) % 24;
        if (days > 0) {
            return "剩余 " + days + " 天 " + hours + " 小时";
        }
        long minutes = TimeUnit.MILLISECONDS.toMinutes(remain) % 60;
        if (hours > 0) {
            return "剩余 " + hours + " 小时 " + minutes + " 分";
        }
        return "剩余 " + minutes + " 分钟";
    }

    /** 尝试直接打开本 App 的无障碍详情页；不支持的 ROM 回退到无障碍列表页。 */
    private void openAccessibilitySettings() {
        try {
            // 该 action 没有公开的 Settings 常量，需用字符串
            Intent detail = new Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS");
            detail.setData(Uri.parse("package:" + getPackageName()));
            detail.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(detail);
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (Throwable ignored) {
            }
        }
    }

    private boolean isIgnoringBatteryOptimization() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    /**
     * 跳转到各家 ROM 的「应用启动管理 / 自启动管理」页面。
     * 华为的入口类名各版本不同（手机管家 vs 鸿蒙系统设置），逐个尝试，
     * 全部失败则回退到本应用的系统详情页。
     */
    private void openAppStartupManager() {
        String[] candidates = {
                // 华为手机管家（HarmonyOS 4.x 及更早）
                "com.huawei.systemmanager/.startupmgr.ui.StartupNormalAppListActivity",
                "com.huawei.systemmanager/.appcontrol.activity.StartupAppControlActivity",
                "com.huawei.systemmanager/.optimize.process.ProtectActivity",
                // 鸿蒙 5 / Next：系统设置里的应用启动管理
                "com.huawei.hmos.appmanager/.StartupAppControlActivity",
                "com.huawei.systemmanager/.startupmgr.ui.StartupAppControlActivity",
        };
        for (String c : candidates) {
            try {
                Intent intent = new Intent();
                intent.setComponent(new ComponentName(c.substring(0, c.indexOf('/')),
                        c.substring(c.indexOf('/'))));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                return;
            } catch (Throwable ignored) {
                // 换下一个候选
            }
        }
        // 都失败：跳应用详情页，让用户自己在系统里找
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
            Toast.makeText(this, "请在系统设置里搜索「应用启动管理」", Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
            Toast.makeText(this, "未找到应用启动管理入口，请手动到手机管家查找",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void requestIgnoreBatteryOptimization() {
        if (isIgnoringBatteryOptimization()) {
            Toast.makeText(this, "已在白名单里，无需再设置", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Throwable t) {
            // 部分 ROM 没有这个授权页，改跳应用详情页
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        }
    }

    private void refreshBatteryStatus() {
        boolean ok = isIgnoringBatteryOptimization();
        if (ok) {
            batteryView.setText("后台保护：已加入电池优化白名单 ✔");
            batteryView.setTextColor(Color.rgb(0x1B, 0x7D, 0x32));
            batteryButton.setEnabled(false);
        } else {
            batteryView.setText("后台保护：未加入白名单，进程容易被系统回收");
            batteryView.setTextColor(Color.rgb(0xC6, 0x28, 0x28));
            batteryButton.setEnabled(true);
        }
    }

    /** Android 13+ 需要通知权限才能显示常驻通知（前台服务靠它提升存活率）。 */
    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) {
            return;
        }
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 100);
        }
    }


    /**
     * 保命设置引导卡。
     * 加锁是华为多任务界面的系统手势，App 无法代劳；不同系统版本入口不一样
     * （有的版本要「长按卡片」，有的要「下拉卡片」），所以两种都写上。
     */
    private String buildLockCardText() {
        StringBuilder sb = new StringBuilder();
        sb.append("⚠ 两条保命设置，请都做完\n\n");
        sb.append("【设置一】应用启动管理（三开关全开）← 更管用\n");
        sb.append("点上方「② 打开应用启动管理」按钮，或手动进入：\n");
        sb.append("  鸿蒙4.x：手机管家 → 应用启动管理\n");
        sb.append("  鸿蒙5/Next：设置 → 应用 → 应用启动管理\n");
        sb.append("  找到「视频号守门员」→ 关闭「自动管理」→ 手动管理 →\n");
        sb.append("  把【允许自启动】【允许关联启动】【允许后台活动】全打开\n");
        sb.append("  效果：系统的任何自动清理规则都不会删掉它\n\n");
        sb.append("【设置二】给多任务卡片加锁\n");
        sb.append("  1. 从屏幕底部上滑并停顿，进入多任务界面\n");
        sb.append("  2. 找到「视频号守门员」卡片\n");
        sb.append("  3. 长按卡片 → 菜单里选「锁定任务 / 锁定应用」🔒\n");
        sb.append("     （有的版本是下拉卡片出现锁图标，两种都试一下）\n");
        sb.append("  4. 卡片右上角出现小锁即成功\n");
        sb.append("  效果：点「清理内存」时不会被清除\n\n");
        sb.append("说明：加锁是系统手势，App 无法代劳，只能你手动点一次。");
        return sb.toString();
    }

    private void refreshLockCard() {
        boolean confirmed = prefs.getBoolean(GuardService.KEY_LOCK_CONFIRMED, false);
        long at = prefs.getLong(GuardService.KEY_LOCK_CONFIRMED_AT, 0);
        if (confirmed) {
            String time = at > 0
                    ? new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(at))
                    : "";
            lockCardView.setText("✅ 已标记（" + time + "）\n\n"
                    + "但设置状态由系统管理，本 App 读不到。\n"
                    + "如果最近又失效了，多半是：\n"
                    + "· 卡片上的锁被清掉了 → 重新长按加锁\n"
                    + "· 「自动管理」被系统改回去了 → 重设三开关\n"
                    + "· 手机重启过 → 华为会关掉第三方无障碍开关，需手动重开");
            lockConfirmButton.setText("重新标记「已加锁」");
        } else {
            lockCardView.setText(buildLockCardText());
            lockConfirmButton.setText("我已加锁 ✓（点此标记）");
        }
    }

    private void refreshStatus() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        boolean running = enabled != null && enabled.contains(getPackageName());
        if (running) {
            statusView.setText("服务状态：运行中 ✔");
            statusView.setTextColor(Color.rgb(0x1B, 0x7D, 0x32));
        } else {
            statusView.setText("服务状态：未开启 ✘\n"
                    + "常见原因：你在最近任务里把本 App 划掉了，或刚重启过手机——\n"
                    + "华为系统会把第三方无障碍服务判为关闭。点上方按钮重新开一次。");
            statusView.setTextColor(Color.rgb(0xC6, 0x28, 0x28));
        }
        refreshLastStopped();
    }

    /** 显示服务上次被停用的时刻，帮用户判断是不是又被清理后台了。 */
    private void refreshLastStopped() {
        long last = prefs.getLong(GuardService.KEY_LAST_STOPPED, 0);
        if (last <= 0) {
            lastStoppedView.setText("");
            return;
        }
        String time = new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(last));
        long hours = (System.currentTimeMillis() - last) / 3_600_000L;
        String when = hours < 1 ? "不到 1 小时前" : hours < 24 ? hours + " 小时前" : (hours / 24) + " 天前";
        lastStoppedView.setText("上次停止：" + time + "（" + when + "）");
    }

    private void refreshStats() {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        int todayCount = prefs.getInt(GuardService.KEY_DAY_PREFIX + today, 0);
        long total = prefs.getLong(GuardService.KEY_TOTAL_BLOCKS, 0);
        long days = 0;
        String first = prefs.getString(GuardService.KEY_FIRST_DATE, null);
        if (first != null) {
            try {
                Date d0 = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(first);
                if (d0 != null) {
                    long diff = new Date().getTime() - d0.getTime();
                    days = TimeUnit.MILLISECONDS.toDays(diff) + 1;
                }
            } catch (ParseException ignored) {
            }
        }
        statsView.setText("今日拦截 " + todayCount + " 次 ｜ 累计拦截 " + total + " 次"
                + (days > 0 ? " ｜ 已守护 " + days + " 天" : ""));

        long lastBlock = prefs.getLong(GuardService.KEY_LAST_BLOCK_AT, 0);
        if (lastBlock <= 0) {
            lastBlockView.setText("上次拦截：从未 —— 若下方日志也没有「滑动」记录，说明检测环节没工作");
            lastBlockView.setTextColor(Color.rgb(0xC6, 0x28, 0x28));
        } else {
            long mins = (System.currentTimeMillis() - lastBlock) / 60000L;
            String when = mins < 1 ? "刚刚" : mins < 60 ? mins + " 分钟前" : (mins / 60) + " 小时前";
            lastBlockView.setText("上次拦截：" + when + "（拦截功能在工作）");
            lastBlockView.setTextColor(Color.rgb(0x1B, 0x7D, 0x32));
        }
    }

    private void refreshDebugLog() {
        String log = prefs.getString(GuardService.KEY_DEBUG_LOG, "");
        debugView.setText(log.isEmpty() ? "（暂无记录）" : log.trim());
    }

    /** 原始日志只显示最近若干行，全部内容通过复制按钮取。 */
    private void refreshRawLog() {
        String log = prefs.getString(GuardService.KEY_RAW_LOG, "");
        if (log.isEmpty()) {
            rawLogView.setText("（暂无记录）");
            return;
        }
        String[] lines = log.trim().split("\n");
        int show = Math.min(lines.length, 12);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < show; i++) {
            sb.append(lines[i]).append("\n");
        }
        if (lines.length > show) {
            sb.append("… 共 ").append(lines.length).append(" 行，点下方按钮复制全部");
        }
        rawLogView.setText(sb.toString().trim());
    }

    /** 把原始日志 + 调试日志 + 关键状态打包成一段文本，一次性发出去即可定位问题。 */
    private void copyDiagnosticBundle() {
        StringBuilder sb = new StringBuilder();
        sb.append("===== ChannelsGuard 诊断包 =====\n");
        sb.append("时间: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                .format(new Date())).append("\n");
        sb.append("版本: ").append(appVersionName())
                .append("  构建: ").append(BuildConfig.BUILD_TIME)
                .append(" (").append(BuildConfig.BUILD_ID).append(")\n");
        sb.append("服务状态: ").append(isServiceRunning() ? "运行中" : "未开启").append("\n");
        sb.append("模式: ").append(prefs.getString(GuardService.KEY_MODE, "strict")).append("\n");
        sb.append("灵敏度: ").append(prefs.getInt(GuardService.KEY_SENSITIVITY, 2)).append("\n");
        sb.append("电池白名单: ").append(isIgnoringBatteryOptimization() ? "已加入" : "未加入").append("\n");
        sb.append("上次拦截: ").append(prefs.getLong(GuardService.KEY_LAST_BLOCK_AT, 0)).append("\n");
        sb.append("上次停止: ").append(prefs.getLong(GuardService.KEY_LAST_STOPPED, 0)).append("\n");
        sb.append("\n----- 原始事件日志（最近）-----\n");
        sb.append(prefs.getString(GuardService.KEY_RAW_LOG, "（空）"));
        sb.append("\n----- 调试日志（最近）-----\n");
        sb.append(prefs.getString(GuardService.KEY_DEBUG_LOG, "（空）"));
        sb.append("\n===== 诊断包结束 =====");

        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) {
            Toast.makeText(this, "无法访问剪贴板", Toast.LENGTH_SHORT).show();
            return;
        }
        cm.setPrimaryClip(ClipData.newPlainText("ChannelsGuard-diagnostic", sb.toString()));
        Toast.makeText(this, "诊断包已复制，直接粘贴发给我即可", Toast.LENGTH_LONG).show();
    }

    /** 取当前安装的版本名（不依赖 BuildConfig，AGP 9 默认不生成它）。 */
    private String appVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "未知";
        }
    }

    private boolean isServiceRunning() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return enabled != null && enabled.contains(getPackageName());
    }

    private void copyRawLog() {
        String log = prefs.getString(GuardService.KEY_RAW_LOG, "");
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) {
            Toast.makeText(this, "无法访问剪贴板", Toast.LENGTH_SHORT).show();
            return;
        }
        cm.setPrimaryClip(ClipData.newPlainText("ChannelsGuard-raw-log",
                log.isEmpty() ? "（暂无记录）" : log.trim()));
        Toast.makeText(this, "原始日志已复制", Toast.LENGTH_SHORT).show();
    }

    private void copyDebugLog() {
        String log = prefs.getString(GuardService.KEY_DEBUG_LOG, "");
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) {
            Toast.makeText(this, "无法访问剪贴板", Toast.LENGTH_SHORT).show();
            return;
        }
        cm.setPrimaryClip(ClipData.newPlainText("ChannelsGuard-debug-log",
                log.isEmpty() ? "（暂无记录）" : log));
        Toast.makeText(this, "日志已复制，可直接粘贴发送", Toast.LENGTH_SHORT).show();
    }

    private TextView sectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(Color.GRAY);
        tv.setPadding(0, dp(18), 0, dp(4));
        return tv;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
