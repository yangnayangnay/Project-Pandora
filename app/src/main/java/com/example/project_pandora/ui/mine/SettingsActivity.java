package com.example.project_pandora.ui.mine;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import com.example.project_pandora.ui.PandoraActivity;

import com.example.project_pandora.R;
import com.example.project_pandora.core.config.BackgroundPrefs;
import com.example.project_pandora.ui.widget.CompanyBackgrounds;
import com.example.project_pandora.core.config.LogCountLimit;
import com.example.project_pandora.core.config.LogDisplayLimitConfig;
import com.example.project_pandora.core.config.LogTimeLimit;
import com.example.project_pandora.core.network.AiClientConfig;
import com.example.project_pandora.core.network.AiConfigManager;
import com.example.project_pandora.core.network.NetworkClient;
import com.example.project_pandora.core.network.NetworkStateMonitor;
import com.example.project_pandora.core.network.ServerUrlManager;
import com.example.project_pandora.ui.ai.AiConfigActivity;
import com.example.project_pandora.core.sync.NetworkMode;
import com.example.project_pandora.core.sync.SyncManager;
import com.example.project_pandora.core.sync.SyncProgress;
import com.example.project_pandora.core.sync.SyncState;
import com.example.project_pandora.core.sync.SyncWorker;
import com.example.project_pandora.core.util.BackToolbarHelper;
import com.example.project_pandora.data.remote.NotificationApi;
import com.example.project_pandora.databinding.ActivitySettingsBinding;
import com.example.project_pandora.repository.SyncRepository;
import com.example.project_pandora.repository.TaskDisplaySettingsRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

public class SettingsActivity extends PandoraActivity {

    private ActivitySettingsBinding binding;
    private TaskDisplaySettingsRepository taskDisplaySettings;
    private boolean applyingTaskDisplaySetting;
    private boolean applyingNotificationPreference;
    private NotificationApi notificationApi;
    private LogDisplayLimitConfig logDisplayLimitConfig;
    private SyncManager syncManager;
    private SyncRepository syncRepository;
    private final CompositeDisposable disposables = new CompositeDisposable();

    /** TASK-R18-018: 5 类通知类型与开关 view id 映射 */
    private static final String[][] NOTIF_SWITCH_MAP = {
            {"NEW_TASK", "switchNotifNewTask"},
            {"STATUS_CHANGE", "switchNotifStatusChange"},
            {"LOG_COMPLETED", "switchNotifLogCompleted"},
            {"LOG_COMMENTED", "switchNotifLogCommented"},
            {"TOP10_DISPATCH_CHANGED", "switchNotifTop10Dispatch"},
            {"TOP10_IMPORTANT_CHANGED", "switchNotifTop10Important"},
            {"CONTRACT_EXPIRING", "switchNotifContractExpiry"}
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        CompanyBackgrounds.bind(binding.getRoot(), CompanyBackgrounds.Scene.MINE);
        binding.toolbar.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        int backgroundStyle = BackgroundPrefs.getStyle(this);
        binding.radioBackgroundStyle.check(backgroundStyle == BackgroundPrefs.SOLID ? R.id.radioBackgroundSolid
                : backgroundStyle == BackgroundPrefs.CUTE ? R.id.radioBackgroundCute : R.id.radioBackgroundCompany);
        binding.radioBackgroundStyle.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.radioBackgroundSolid || checkedId == R.id.radioBackgroundCompany || checkedId == R.id.radioBackgroundCute) {
                BackgroundPrefs.saveStyle(this, checkedId == R.id.radioBackgroundSolid
                        ? BackgroundPrefs.SOLID : checkedId == R.id.radioBackgroundCute ? BackgroundPrefs.CUTE : BackgroundPrefs.COMPANY);
            }
        });
        float[] scales = {.9f, 1f, 1.1f, 1.2f};
        String[] scaleNames = {"较小", "默认", "较大", "大"};
        float currentScale = com.example.project_pandora.core.config.FontSizePrefs.get(this);
        int index = 1;
        for (int i = 0; i < scales.length; i++) if (Float.compare(scales[i], currentScale) == 0) index = i;
        binding.fontSizeSlider.setProgress(index);
        binding.textFontSizePreview.setText("字号预览 · " + scaleNames[index]);
        binding.fontSizeSlider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar bar, int progress, boolean fromUser) {
                binding.textFontSizePreview.setText("字号预览 · " + scaleNames[progress]);
                binding.textFontSizePreview.setTextSize(16 * scales[progress] / currentScale);
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar bar) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar bar) {}
        });
        binding.btnApplyFontSize.setOnClickListener(v -> {
            float next = scales[binding.fontSizeSlider.getProgress()];
            if (Float.compare(next, currentScale) != 0) {
                com.example.project_pandora.core.config.FontSizePrefs.save(this, next); recreate();
            }
        });

        taskDisplaySettings = new TaskDisplaySettingsRepository(this);
        notificationApi = NetworkClient.getInstance(this).createService(NotificationApi.class);
        logDisplayLimitConfig = new LogDisplayLimitConfig(this);
        syncManager = SyncManager.getInstance();
        syncRepository = new SyncRepository(this);

        BackToolbarHelper.setupBack(binding.toolbar, this::finish);

        loadSettings();
        loadLocalLogDisplaySettings();
        initSyncCard();
        // TASK-R18-018: 加载通知偏好并初始化开关
        loadNotificationPreferences();

        binding.switchShowCompleted.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (applyingTaskDisplaySetting) return;
            updateShowCompleted(isChecked);
        });

        // DEF-30-02: 5 类通知开关绑定监听（isPressed 防程序化 setChecked 误触发，同上惯例）
        binding.switchNotifNewTask.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (applyingNotificationPreference) return;
            updateNotificationPreference("NEW_TASK", isChecked, binding.switchNotifNewTask);
        });
        binding.switchNotifStatusChange.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (applyingNotificationPreference) return;
            updateNotificationPreference("STATUS_CHANGE", isChecked, binding.switchNotifStatusChange);
        });
        binding.switchNotifLogCompleted.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (applyingNotificationPreference) return;
            updateNotificationPreference("LOG_COMPLETED", isChecked, binding.switchNotifLogCompleted);
        });
        binding.switchNotifLogCommented.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (applyingNotificationPreference) return;
            updateNotificationPreference("LOG_COMMENTED", isChecked, binding.switchNotifLogCommented);
        });
        binding.switchNotifTop10Dispatch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (applyingNotificationPreference) return;
            updateNotificationPreference("TOP10_DISPATCH_CHANGED", isChecked, binding.switchNotifTop10Dispatch);
        });
        binding.switchNotifContractExpiry.setOnCheckedChangeListener((button, checked) -> {
            if (applyingNotificationPreference) return;
            updateNotificationPreference("CONTRACT_EXPIRING",checked,binding.switchNotifContractExpiry);
        });
        binding.switchNotifTop10Important.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (applyingNotificationPreference) return;
            updateNotificationPreference("TOP10_IMPORTANT_CHANGED", isChecked, binding.switchNotifTop10Important);
        });

        binding.cardLogTimeLimit.setOnClickListener(v -> showTimeLimitSelector());
        binding.cardLogCountLimit.setOnClickListener(v -> showCountLimitSelector());

        // Round28 REQ-28-01: AI 模型配置入口
        binding.cardAiConfig.setOnClickListener(v ->
                startActivity(new Intent(this, AiConfigActivity.class)));

        // Round29: 服务器地址配置入口
        binding.cardServerConfig.setOnClickListener(v ->
                startActivity(new Intent(this, ServerConfigActivity.class)));

        // Round29: 首次进入刷新服务器地址摘要
        binding.btnBatteryWhitelist.setOnClickListener(v -> requestBatteryWhitelist());
        binding.btnSystemNotifications.setOnClickListener(v -> {
            try {
                startActivity(new android.content.Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName())
                        .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID,com.example.project_pandora.notification.TaskNotificationService.CHANNEL_ID));
            } catch(Exception error) {
                startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:"+getPackageName())));
            }
        });

        refreshServerSummary();
        refreshKeepAliveSummary();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Round28 REQ-28-01: 从 AiConfigActivity 返回后刷新摘要（设备级配置随时可能变更）
        refreshAiConfigSummary();
        // Round29: 从 ServerConfigActivity 返回后刷新服务器地址摘要
        refreshServerSummary();
        refreshKeepAliveSummary();
    }

    /** R45 REQ-D: 跳转系统电池优化白名单对话框（降级链：对话框→列表页→手动路径 Toast） */
    private void requestBatteryWhitelist() {
        try {
            startActivity(new android.content.Intent(
                    android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    android.net.Uri.parse("package:" + getPackageName())));
        } catch (Exception e1) {
            try {
                startActivity(new android.content.Intent(
                        android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception e2) {
                android.widget.Toast.makeText(this, R.string.keep_alive_manual_path, android.widget.Toast.LENGTH_LONG).show();
            }
        }
    }

    /** R45 REQ-D: 电池优化白名单状态刷新 */
    private void refreshKeepAliveSummary() {
        boolean ignoring = ((android.os.PowerManager) getSystemService(POWER_SERVICE))
                .isIgnoringBatteryOptimizations(getPackageName());
        boolean enabled=com.example.project_pandora.notification.TaskNotificationService.alertsAllowed(this);
        String alert=enabled ? "系统通知已开启" : "系统通知未开启，无法显示锁屏及横幅提醒";
        if(enabled && android.os.Build.VERSION.SDK_INT>=26) {
            var channel=getSystemService(android.app.NotificationManager.class).getNotificationChannel(
                    com.example.project_pandora.notification.TaskNotificationService.CHANNEL_ID);
            if(channel!=null && channel.getImportance()<android.app.NotificationManager.IMPORTANCE_HIGH)
                alert="通知横幅提醒未开启，请进入系统通知设置调整";
        }
        binding.textKeepAliveSummary.setText(alert+"\n"+(ignoring ? "已允许忽略电池优化" : "电池优化可能延迟息屏通知")
                +"\n锁屏显示、横幅及勿扰模式由系统通知设置控制");
    }

    private void refreshServerSummary() {
        ServerUrlManager manager = ServerUrlManager.getInstance(this);
        // R44: 列表概要（当前:{活跃地址}（共 N 台）——列表化升级）
        String summary = getString(R.string.server_summary_current,
                manager.getActiveUrl() + "（" + manager.getServerList().size() + " 台）");
        binding.textServerSummary.setText(summary);
    }

    /** Round28 REQ-28-01: 设置页 AI 配置卡片摘要（未配置/已配置未启用/配置不完整/已启用:模型名） */
    private void refreshAiConfigSummary() {
        AiClientConfig c = AiConfigManager.getInstance(this).getConfig();
        String summary;
        if (c.apiUrl.trim().isEmpty() && c.model.trim().isEmpty()) {
            summary = "未配置，使用服务端内置分析";
        } else if (!c.enabled) {
            summary = "已配置，未启用";
        } else if (c.apiUrl.startsWith("http://") || c.apiUrl.startsWith("https://")) {
            summary = "已启用：" + c.model.trim();
        } else {
            summary = "配置不完整";
        }
        binding.textAiConfigSummary.setText(summary);
    }

    private void loadSettings() {
        renderShowCompleted(taskDisplaySettings.cachedShowCompleted());
        binding.switchShowCompleted.setEnabled(false);
        disposables.add(taskDisplaySettings.loadShowCompleted()
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                        show -> {
                            renderShowCompleted(show);
                            binding.switchShowCompleted.setEnabled(true);
                        },
                        error -> {
                            renderShowCompleted(taskDisplaySettings.cachedShowCompleted());
                            binding.switchShowCompleted.setEnabled(true);
                            Toast.makeText(this, "设置读取失败，保留上次选择", Toast.LENGTH_SHORT).show();
                        }
                ));
    }

    private void renderShowCompleted(boolean show) {
        applyingTaskDisplaySetting = true;
        binding.switchShowCompleted.setChecked(show);
        applyingTaskDisplaySetting = false;
    }

    private void loadLocalLogDisplaySettings() {
        int timeDays = logDisplayLimitConfig.getTimeLimitDays();
        int countLimit = logDisplayLimitConfig.getCountLimit();
        binding.textLogTimeLimitValue.setText(LogTimeLimit.fromDays(timeDays).getDisplayName());
        binding.textLogCountLimitValue.setText(LogCountLimit.fromCount(countLimit).getDisplayName());
    }

    private void showTimeLimitSelector() {
        List<LogTimeLimit> options = LogTimeLimit.orderedValues();
        int currentDays = logDisplayLimitConfig.getTimeLimitDays();
        int checkedItem = 0;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).getDays() == currentDays) {
                checkedItem = i;
                break;
            }
        }
        String[] items = new String[options.size()];
        for (int i = 0; i < options.size(); i++) {
            items[i] = options.get(i).getDisplayName();
        }
        new AlertDialog.Builder(this)
                .setTitle("直接展示的日志限制时间")
                .setSingleChoiceItems(items, checkedItem, (dialog, which) -> {
                    LogTimeLimit selected = options.get(which);
                    boolean success = logDisplayLimitConfig.setTimeLimitDays(selected.getDays());
                    if (success) {
                        binding.textLogTimeLimitValue.setText(selected.getDisplayName());
                    } else {
                        Toast.makeText(this, "保存失败，请重试", Toast.LENGTH_SHORT).show();
                    }
                    dialog.dismiss();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showCountLimitSelector() {
        List<LogCountLimit> options = LogCountLimit.orderedValues();
        int currentCount = logDisplayLimitConfig.getCountLimit();
        int checkedItem = 0;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).getCount() == currentCount) {
                checkedItem = i;
                break;
            }
        }
        String[] items = new String[options.size()];
        for (int i = 0; i < options.size(); i++) {
            items[i] = options.get(i).getDisplayName();
        }
        new AlertDialog.Builder(this)
                .setTitle("直接展示的日志限制数量")
                .setSingleChoiceItems(items, checkedItem, (dialog, which) -> {
                    LogCountLimit selected = options.get(which);
                    boolean success = logDisplayLimitConfig.setCountLimit(selected.getCount());
                    if (success) {
                        binding.textLogCountLimitValue.setText(selected.getDisplayName());
                    } else {
                        Toast.makeText(this, "保存失败，请重试", Toast.LENGTH_SHORT).show();
                    }
                    dialog.dismiss();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void updateShowCompleted(boolean showCompleted) {
        binding.switchShowCompleted.setEnabled(false);
        disposables.add(taskDisplaySettings.saveShowCompleted(showCompleted)
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                        saved -> binding.switchShowCompleted.setEnabled(true),
                        error -> {
                            renderShowCompleted(taskDisplaySettings.cachedShowCompleted());
                            binding.switchShowCompleted.setEnabled(true);
                            Toast.makeText(this, "保存失败，请重试", Toast.LENGTH_SHORT).show();
                        }
                ));
    }

    private void initSyncCard() {
        disposables.add(syncRepository.hasUnsyncedData()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(hasUnsynced -> {
                    if (hasUnsynced) {
                        binding.btnResync.setVisibility(View.VISIBLE);
                        updateSyncStatusText();
                    } else {
                        binding.textSyncStatus.setText("所有数据已同步");
                        binding.btnResync.setVisibility(View.GONE);
                        binding.textSyncProgress.setVisibility(View.GONE);
                    }
                }, error -> binding.textSyncStatus.setText("同步状态未知")));

        binding.btnResync.setOnClickListener(v -> {
            if (NetworkStateMonitor.getInstance().getCurrentMode() == NetworkMode.OFFLINE) {
                Toast.makeText(this, "请先连接网络", Toast.LENGTH_SHORT).show();
                return;
            }
            binding.btnResync.setEnabled(false);
            binding.btnResync.setText("同步中...");
            disposables.add(syncManager.manualResync()
                    .timeout(60, java.util.concurrent.TimeUnit.SECONDS)
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(
                            progress -> {
                                if (progress.isCompleted()) {
                                    binding.textSyncProgress.setText(progress.summaryText());
                                    binding.btnResync.setEnabled(true);
                                    binding.btnResync.setText("重新同步");
                                } else {
                                    binding.textSyncProgress.setVisibility(View.VISIBLE);
                                    binding.textSyncProgress.setText(progress.displayText());
                                }
                            },
                            error -> {
                                binding.btnResync.setEnabled(true);
                                binding.btnResync.setText("重新同步");
                                Toast.makeText(this, "同步失败: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                            }
                    ));
        });

        disposables.add(syncManager.statusStream()
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(state -> {
                    updateSyncStatusText();
                }));

        disposables.add(syncManager.progressStream()
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(progress -> {
                    if (!progress.isCompleted() && progress.getTotal() > 0) {
                        binding.textSyncProgress.setVisibility(View.VISIBLE);
                        binding.textSyncProgress.setText(progress.displayText());
                    } else if (progress.isCompleted() && progress.getTotal() > 0) {
                        binding.textSyncProgress.setText(progress.summaryText());
                        binding.btnResync.setEnabled(true);
                        binding.btnResync.setText("重新同步");
                    }
                }));
    }

    private void updateSyncStatusText() {
        SyncState state = syncManager.getCurrentStatus();
        NetworkMode mode = NetworkStateMonitor.getInstance().getCurrentMode();
        if (mode == NetworkMode.OFFLINE) {
            binding.textSyncStatus.setText("离线模式");
            return;
        }
        if (state == SyncState.SYNCING) {
            binding.textSyncStatus.setText("同步中...");
            return;
        }
        disposables.add(syncRepository.hasUnsyncedData()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(hasUnsynced -> {
                    if (!hasUnsynced) {
                        binding.textSyncStatus.setText("所有数据已同步");
                    } else if (state == SyncState.PARTIAL_FAILED) {
                        binding.textSyncStatus.setText("部分同步失败，可重新同步");
                    } else if (state == SyncState.TOKEN_EXPIRED) {
                        binding.textSyncStatus.setText("登录已过期，请重新登录");
                    } else {
                        binding.textSyncStatus.setText("有数据待同步");
                    }
                }, error -> binding.textSyncStatus.setText("同步状态未知")));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        disposables.clear();
    }

    /**
     * TASK-R18-018: 加载通知偏好（GET /notification/preferences）初始化 5 个开关状态
     * 接口失败默认全部开启
     */
    private void loadNotificationPreferences() {
        disposables.add(notificationApi.getPreferences()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                        response -> {
                            if (response.isSuccess() && response.getData() != null) {
                                Map<String, Object> data = response.getData();
                                setNotificationSwitch(binding.switchNotifNewTask, getPrefBool(data, "NEW_TASK", true));
                                setNotificationSwitch(binding.switchNotifStatusChange, getPrefBool(data, "STATUS_CHANGE", true));
                                setNotificationSwitch(binding.switchNotifLogCompleted, getPrefBool(data, "LOG_COMPLETED", true));
                                setNotificationSwitch(binding.switchNotifLogCommented, getPrefBool(data, "LOG_COMMENTED", true));
                                setNotificationSwitch(binding.switchNotifTop10Dispatch, getPrefBool(data, "TOP10_DISPATCH_CHANGED", true));
                                setNotificationSwitch(binding.switchNotifTop10Important, getPrefBool(data, "TOP10_IMPORTANT_CHANGED", true));
                                setNotificationSwitch(binding.switchNotifContractExpiry, getPrefBool(data, "CONTRACT_EXPIRING", true));
                                var cache=com.example.project_pandora.notification.NotificationState.preferences(this,
                                        com.example.project_pandora.core.network.TokenManager.getInstance(this).getUserId()).edit();
                                for(String type:com.example.project_pandora.notification.NotificationContent.TYPES)
                                    cache.putBoolean("pref_type_"+type,getPrefBool(data,type,true));
                                cache.putLong("pref_timestamp",System.currentTimeMillis()).apply();
                            } else {
                                setAllNotifSwitches(true);
                            }
                        },
                        error -> setAllNotifSwitches(true)
                ));
    }

    private boolean getPrefBool(Map<String, Object> data, String key, boolean defaultVal) {
        Object value = data.get(key);
        if (value instanceof Boolean) return (Boolean) value;
        if (value != null) {
            try { return Boolean.parseBoolean(value.toString()); } catch (Exception ignored) {}
        }
        return defaultVal;
    }

    private void setAllNotifSwitches(boolean enabled) {
        setNotificationSwitch(binding.switchNotifNewTask, enabled);
        setNotificationSwitch(binding.switchNotifStatusChange, enabled);
        setNotificationSwitch(binding.switchNotifLogCompleted, enabled);
        setNotificationSwitch(binding.switchNotifLogCommented, enabled);
        setNotificationSwitch(binding.switchNotifTop10Dispatch, enabled);
        setNotificationSwitch(binding.switchNotifTop10Important, enabled);
        setNotificationSwitch(binding.switchNotifContractExpiry, enabled);
    }

    /**
     * TASK-R18-018: 保存通知偏好（PUT /notification/preferences）并更新本地 SharedPreferences 偏好缓存
     * 保存失败时开关回弹至保存前状态并提示"保存失败，请重试"（复用现有交互模式）
     */
    private void updateNotificationPreference(String type, boolean enabled,
                                              com.google.android.material.materialswitch.MaterialSwitch switchView) {
        switchView.setEnabled(false);
        Map<String, Object> request = new HashMap<>();
        request.put(type, enabled);

        disposables.add(notificationApi.updatePreferences(request)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                        response -> {
                            switchView.setEnabled(true);
                            if (!response.isSuccess()) {
                                setNotificationSwitch(switchView, !enabled);
                                Toast.makeText(this, "保存失败，请重试", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            // 更新本地 SharedPreferences 偏好缓存（轮询 Worker 读取该缓存）
                            android.content.SharedPreferences prefs = com.example.project_pandora.notification.NotificationState.preferences(
                                    this,com.example.project_pandora.core.network.TokenManager.getInstance(this).getUserId());
                            prefs.edit().putBoolean("pref_type_" + type, enabled)
                                    .putLong("pref_timestamp", System.currentTimeMillis())
                                    .apply();
                        },
                        error -> {
                            // 失败回弹至保存前状态
                            switchView.setEnabled(true);
                            setNotificationSwitch(switchView, !enabled);
                            Toast.makeText(this, "\u4FDD\u5B58\u5931\u8D25\uFF0C\u8BF7\u91CD\u8BD5", Toast.LENGTH_SHORT).show();
                        }
                ));
    }
    private void setNotificationSwitch(com.google.android.material.materialswitch.MaterialSwitch switchView, boolean checked) {
        boolean previous = applyingNotificationPreference;
        applyingNotificationPreference = true;
        switchView.setChecked(checked);
        applyingNotificationPreference = previous;
    }
}
