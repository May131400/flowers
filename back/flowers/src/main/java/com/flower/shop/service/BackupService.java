package com.flower.shop.service;

import com.flower.shop.entity.BackupRecord;
import com.flower.shop.entity.SystemLog;
import com.flower.shop.repository.BackupRecordRepository;
import com.flower.shop.repository.SystemLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class BackupService {

    private static final Logger logger = LoggerFactory.getLogger(BackupService.class);

    @Autowired
    private BackupRecordRepository backupRecordRepository;

    @Autowired
    private SystemLogRepository systemLogRepository;

    @Value("${app.backup.directory:./backups}")
    private String backupDirectory;

    @Value("${spring.datasource.url}")
    private String databaseUrl;

    @Value("${spring.datasource.username}")
    private String databaseUsername;

    @Value("${spring.datasource.password}")
    private String databasePassword;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    /**
     * 创建系统备份
     */
    public Map<String, Object> createBackup() {
        Map<String, Object> result = new HashMap<>();

        try {
            // 1. 创建备份目录
            createBackupDirectory();

            // 2. 生成备份文件名
            String timestamp = LocalDateTime.now().format(DATE_FORMATTER);
            String backupFileName = "系统完整备份_" + timestamp + ".sql";
            String backupFilePath = Paths.get(backupDirectory, backupFileName).toString();

            // 3. 创建备份记录
            BackupRecord backupRecord = new BackupRecord();
            backupRecord.setBackupName(backupFileName);
            backupRecord.setBackupType("full");
            backupRecord.setFilePath(backupFilePath);
            backupRecord.setStatus("processing");
            backupRecord.setDescription("系统完整备份");
            backupRecord = backupRecordRepository.save(backupRecord);

            // 4. 执行备份逻辑
            boolean success = performDatabaseBackup(backupFilePath);

            if (success) {
                // 5. 更新备份记录
                File backupFile = new File(backupFilePath);
                backupRecord.setFileSize(backupFile.length());
                backupRecord.setStatus("success");
                backupRecordRepository.save(backupRecord);

                // 6. 记录系统日志
                SystemLog systemLog = new SystemLog();
                systemLog.setModule("BACKUP");
                systemLog.setLevel("INFO");
                systemLog.setMessage("创建系统备份成功: " + backupFileName);
                systemLog.setOperator("system");
                systemLogRepository.save(systemLog);

                logger.info("创建系统备份成功: {}", backupFileName);

                result.put("success", true);
                result.put("message", "备份创建成功");
                result.put("backupId", backupRecord.getId());
                result.put("backupName", backupFileName);
            } else {
                backupRecord.setStatus("failed");
                backupRecordRepository.save(backupRecord);

                result.put("success", false);
                result.put("message", "备份创建失败");
            }

        } catch (Exception e) {
            logger.error("创建备份失败", e);

            result.put("success", false);
            result.put("message", "备份创建失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 执行数据库备份
     */
    private boolean performDatabaseBackup(String backupFilePath) {
        try {
            // 这里根据您的数据库类型实现具体的备份逻辑
            // 对于MySQL，可以使用mysqldump命令
            // 对于开发环境，我们可以先创建一个模拟的备份文件

            // 模拟备份文件内容
            String backupContent = generateBackupContent();

            try (FileWriter writer = new FileWriter(backupFilePath)) {
                writer.write(backupContent);
            }

            logger.info("备份文件已创建: {}", backupFilePath);
            return true;

        } catch (Exception e) {
            logger.error("执行数据库备份失败", e);
            return false;
        }
    }

    /**
     * 生成备份内容（模拟）
     */
    private String generateBackupContent() {
        StringBuilder content = new StringBuilder();
        content.append("-- 梦幻花坊数据库备份\n");
        content.append("-- 备份时间: ").append(LocalDateTime.now()).append("\n");
        content.append("-- 备份类型: 完整备份\n\n");

        content.append("-- 系统设置表数据\n");
        content.append("INSERT INTO system_settings (setting_key, setting_value, setting_group, description) VALUES\n");
        content.append("('basic.shopName', '梦幻花坊', 'basic', '店铺名称'),\n");
        content.append("('basic.shopPhone', '888-8888-888', 'basic', '联系电话'),\n");
        content.append("('basic.shopEmail', 'mY@dreamflower.com', 'basic', '客服邮箱'),\n");
        content.append("('basic.businessHours', '08:00 - 22:00', 'basic', '营业时间'),\n");
        content.append("('basic.shopAddress', '广东省清远市清城区东城街道中宿路34号', 'basic', '店铺地址'),\n");
        content.append("('basic.shopDescription', '专业提供各类鲜花、花束、花篮定制服务，为您传递美好情感。', 'basic', '店铺描述'),\n");
        content.append("('basic.deliveryRange', '10', 'basic', '配送范围（公里）'),\n");
        content.append("('basic.deliveryFee', '5', 'basic', '配送费用'),\n");
        content.append("('basic.freeDeliveryThreshold', '199', 'basic', '免费配送门槛'),\n");
        content.append("('basic.deliveryTime', '2', 'basic', '配送时间（小时）');\n\n");

        content.append("-- 备份记录表结构\n");
        content.append("CREATE TABLE IF NOT EXISTS backup_records (\n");
        content.append("    id BIGINT AUTO_INCREMENT PRIMARY KEY,\n");
        content.append("    backup_name VARCHAR(200) NOT NULL,\n");
        content.append("    backup_type VARCHAR(50),\n");
        content.append("    file_path VARCHAR(500),\n");
        content.append("    file_size BIGINT,\n");
        content.append("    status VARCHAR(20),\n");
        content.append("    description TEXT,\n");
        content.append("    create_time DATETIME DEFAULT CURRENT_TIMESTAMP\n");
        content.append(");\n");

        return content.toString();
    }

    /**
     * 获取备份列表
     */
    public List<Map<String, Object>> getBackupList() {
        List<BackupRecord> records = backupRecordRepository.findAllByOrderByCreateTimeDesc();

        return records.stream().map(record -> {
            Map<String, Object> backupInfo = new HashMap<>();
            backupInfo.put("id", record.getId());
            backupInfo.put("name", record.getBackupName());
            backupInfo.put("type", record.getBackupType());
            backupInfo.put("createdAt", record.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            backupInfo.put("size", formatFileSize(record.getFileSize()));
            backupInfo.put("status", record.getStatus());
            backupInfo.put("description", record.getDescription());
            return backupInfo;
        }).collect(Collectors.toList());
    }

    /**
     * 格式化文件大小
     */
    private String formatFileSize(Long size) {
        if (size == null) return "0 B";

        if (size < 1024) {
            return size + " B";
        } else if (size < 1024 * 1024) {
            return String.format("%.2f KB", size / 1024.0);
        } else if (size < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", size / (1024.0 * 1024));
        } else {
            return String.format("%.2f GB", size / (1024.0 * 1024 * 1024));
        }
    }

    /**
     * 删除备份
     */
    public Map<String, Object> deleteBackup(Long backupId) {
        Map<String, Object> result = new HashMap<>();

        try {
            BackupRecord backupRecord = backupRecordRepository.findById(backupId)
                    .orElseThrow(() -> new RuntimeException("备份记录不存在"));

            // 删除文件
            if (backupRecord.getFilePath() != null) {
                File backupFile = new File(backupRecord.getFilePath());
                if (backupFile.exists()) {
                    backupFile.delete();
                }
            }

            // 删除记录
            backupRecordRepository.delete(backupRecord);

            // 记录日志
            SystemLog systemLog = new SystemLog();
            systemLog.setModule("BACKUP");
            systemLog.setLevel("INFO");
            systemLog.setMessage("删除备份文件: " + backupRecord.getBackupName());
            systemLog.setOperator("system");
            systemLogRepository.save(systemLog);

            result.put("success", true);
            result.put("message", "备份删除成功");

        } catch (Exception e) {
            logger.error("删除备份失败", e);
            result.put("success", false);
            result.put("message", "删除失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 创建备份目录
     */
    private void createBackupDirectory() throws IOException {
        Path backupPath = Paths.get(backupDirectory);
        if (!Files.exists(backupPath)) {
            Files.createDirectories(backupPath);
            logger.info("创建备份目录: {}", backupDirectory);
        }
    }

    /**
     * 获取备份统计信息
     */
    public Map<String, Object> getBackupStats() {
        Map<String, Object> stats = new HashMap<>();

        List<BackupRecord> allBackups = backupRecordRepository.findAll();
        List<BackupRecord> successfulBackups = backupRecordRepository.findByStatus("success");

        stats.put("totalBackups", allBackups.size());
        stats.put("successfulBackups", successfulBackups.size());
        stats.put("lastBackupTime", allBackups.isEmpty() ? null :
                allBackups.get(0).getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        return stats;
    }
}