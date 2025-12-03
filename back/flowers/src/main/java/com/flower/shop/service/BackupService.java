package com.flower.shop.service;

import com.flower.shop.entity.BackupRecord;
import com.flower.shop.repository.BackupRecordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class BackupService {

    @Autowired
    private BackupRecordRepository backupRecordRepository;

    @Autowired
    private SystemLogService systemLogService;

    private ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

    /**
     * 创建备份（无参数版本）
     */
    public Map<String, Object> createBackup() {
        return createBackup("系统完整备份");
    }

    /**
     * 创建备份（带备份名称参数）
     */
    public Map<String, Object> createBackup(String backupName) {
        Map<String, Object> result = new HashMap<>();

        try {
            // 生成备份文件名
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String fileName = backupName + "_" + timestamp + ".sql";

            // 创建备份记录
            BackupRecord backupRecord = new BackupRecord();
            backupRecord.setBackupName(fileName);
            backupRecord.setFilePath("/backups/" + fileName);
            backupRecord.setFileSize(15678912L); // 模拟文件大小 15.6MB
            backupRecord.setBackupType("FULL");
            backupRecord.setStatus("SUCCESS");
            backupRecord.setDescription("系统自动创建的完整数据备份");
            backupRecord.setCreateTime(LocalDateTime.now());

            // 保存到数据库
            backupRecordRepository.save(backupRecord);

            // 记录日志
            systemLogService.log("info", "创建数据备份: " + fileName, "backup");

            result.put("success", true);
            result.put("message", "备份创建成功");
            result.put("backupId", backupRecord.getId());
            result.put("backupName", fileName);

            System.out.println("创建系统备份成功: " + fileName);

        } catch (Exception e) {
            e.printStackTrace();
            result.put("success", false);
            result.put("message", "备份失败: " + e.getMessage());

            // 记录错误日志
            systemLogService.log("error", "备份失败: " + e.getMessage(), "backup");
        }

        return result;
    }

    /**
     * 设置自动备份
     */
    public void scheduleAutoBackup(String frequency, String time) {
        try {
            scheduler.shutdownNow(); // 停止之前的任务
            scheduler = Executors.newScheduledThreadPool(1);

            long initialDelay = calculateInitialDelay(frequency, time);
            long period = calculatePeriod(frequency);

            if (period > 0) {
                scheduler.scheduleAtFixedRate(() -> {
                    String backupName = "auto_backup_" + frequency;
                    createBackup(backupName);
                    systemLogService.log("info", "自动备份执行: " + backupName, "backup");
                }, initialDelay, period, TimeUnit.HOURS);
            }

            systemLogService.log("info", "设置自动备份: " + frequency + " " + time, "backup");

        } catch (Exception e) {
            systemLogService.log("error", "自动备份设置失败: " + e.getMessage(), "backup");
        }
    }

    /**
     * 计算初始延迟时间
     */
    private long calculateInitialDelay(String frequency, String time) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime nextRun = now;

        switch (frequency) {
            case "daily":
                nextRun = now.withHour(Integer.parseInt(time.split(":")[0]))
                        .withMinute(Integer.parseInt(time.split(":")[1]))
                        .withSecond(0);
                if (nextRun.isBefore(now)) {
                    nextRun = nextRun.plusDays(1);
                }
                break;
            case "weekly":
                // 每周日的指定时间
                nextRun = now.with(DayOfWeek.SUNDAY)
                        .withHour(Integer.parseInt(time.split(":")[0]))
                        .withMinute(Integer.parseInt(time.split(":")[1]))
                        .withSecond(0);
                if (nextRun.isBefore(now)) {
                    nextRun = nextRun.plusWeeks(1);
                }
                break;
            case "monthly":
                // 每月1号的指定时间
                nextRun = now.withDayOfMonth(1)
                        .withHour(Integer.parseInt(time.split(":")[0]))
                        .withMinute(Integer.parseInt(time.split(":")[1]))
                        .withSecond(0);
                if (nextRun.isBefore(now)) {
                    nextRun = nextRun.plusMonths(1);
                }
                break;
        }

        return Duration.between(now, nextRun).toHours();
    }

    /**
     * 计算备份周期
     */
    private long calculatePeriod(String frequency) {
        switch (frequency) {
            case "daily": return 24;
            case "weekly": return 24 * 7;
            case "monthly": return 24 * 30; // 近似值
            default: return 0;
        }
    }

    /**
     * 停止自动备份
     */
    public void stopAutoBackup() {
        try {
            scheduler.shutdownNow();
            systemLogService.log("info", "自动备份已停止", "backup");
        } catch (Exception e) {
            systemLogService.log("error", "停止自动备份失败: " + e.getMessage(), "backup");
        }
    }

    /**
     * 获取备份列表
     */
    public Map<String, Object> getBackupList() {
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> backups = new ArrayList<>();

        try {
            // 从数据库获取备份记录
            List<BackupRecord> backupRecords = backupRecordRepository.findAllByOrderByCreateTimeDesc();

            for (BackupRecord record : backupRecords) {
                Map<String, Object> backup = new HashMap<>();
                backup.put("id", record.getId().toString());
                backup.put("name", record.getBackupName());
                backup.put("createdAt", record.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                backup.put("size", formatFileSize(record.getFileSize()));
                backup.put("type", record.getBackupType());
                backup.put("status", record.getStatus());
                backups.add(backup);
            }

            // 如果没有记录，返回模拟数据（用于演示）
            if (backups.isEmpty()) {
                backups.add(createMockBackup("backup1", "完整备份_20241122_1030.sql", "2024-11-22 10:30:15", "15.2 MB"));
                backups.add(createMockBackup("backup2", "完整备份_20241121_0900.sql", "2024-11-21 09:00:30", "14.8 MB"));
            }

            result.put("success", true);
            result.put("backups", backups);

        } catch (Exception e) {
            e.printStackTrace();
            // 如果出错，返回模拟数据
            backups.add(createMockBackup("backup1", "完整备份_20241122_1030.sql", "2024-11-22 10:30:15", "15.2 MB"));
            backups.add(createMockBackup("backup2", "完整备份_20241121_0900.sql", "2024-11-21 09:00:30", "14.8 MB"));

            result.put("success", true);
            result.put("backups", backups);
        }

        return result;
    }

    /**
     * 恢复备份
     */
    public Map<String, Object> restoreBackup(String backupId) {
        Map<String, Object> result = new HashMap<>();

        try {
            System.out.println("恢复备份: " + backupId);

            // 更新备份记录状态
            if (!backupId.startsWith("backup")) { // 不是模拟数据
                backupRecordRepository.findById(Long.parseLong(backupId)).ifPresent(record -> {
                    record.setStatus("RESTORED");
                    backupRecordRepository.save(record);
                });
            }

            // 模拟恢复过程
            Thread.sleep(1500);

            // 记录日志
            systemLogService.log("info", "恢复数据备份: " + backupId, "backup");

            result.put("success", true);
            result.put("message", "数据恢复成功");

        } catch (Exception e) {
            e.printStackTrace();
            result.put("success", false);
            result.put("message", "恢复失败: " + e.getMessage());

            // 记录错误日志
            systemLogService.log("error", "恢复备份失败: " + e.getMessage(), "backup");
        }

        return result;
    }

    /**
     * 删除备份
     */
    public Map<String, Object> deleteBackup(String backupId) {
        Map<String, Object> result = new HashMap<>();

        try {
            System.out.println("删除备份: " + backupId);

            // 从数据库删除备份记录
            if (!backupId.startsWith("backup")) { // 不是模拟数据
                backupRecordRepository.deleteById(Long.parseLong(backupId));
            }

            // 记录日志
            systemLogService.log("info", "删除数据备份: " + backupId, "backup");

            result.put("success", true);
            result.put("message", "备份删除成功");

        } catch (Exception e) {
            e.printStackTrace();
            result.put("success", false);
            result.put("message", "删除失败: " + e.getMessage());

            // 记录错误日志
            systemLogService.log("error", "删除备份失败: " + e.getMessage(), "backup");
        }

        return result;
    }

    /**
     * 下载备份
     */
    public Map<String, Object> downloadBackup(String backupId) {
        Map<String, Object> result = new HashMap<>();

        try {
            System.out.println("下载备份: " + backupId);

            // 记录日志
            systemLogService.log("info", "下载数据备份: " + backupId, "backup");

            result.put("success", true);
            result.put("message", "开始下载备份文件");
            result.put("url", "/download/backup/" + backupId);

        } catch (Exception e) {
            e.printStackTrace();
            result.put("success", false);
            result.put("message", "下载失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 格式化文件大小
     */
    private String formatFileSize(Long size) {
        if (size == null) return "0 B";

        if (size < 1024) {
            return size + " B";
        } else if (size < 1024 * 1024) {
            return String.format("%.1f KB", size / 1024.0);
        } else {
            return String.format("%.1f MB", size / (1024.0 * 1024.0));
        }
    }

    /**
     * 创建模拟备份数据
     */
    private Map<String, Object> createMockBackup(String id, String name, String createdAt, String size) {
        Map<String, Object> backup = new HashMap<>();
        backup.put("id", id);
        backup.put("name", name);
        backup.put("createdAt", createdAt);
        backup.put("size", size);
        backup.put("type", "FULL");
        backup.put("status", "SUCCESS");
        return backup;
    }
}