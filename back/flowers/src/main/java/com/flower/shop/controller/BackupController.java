package com.flower.shop.controller;

import com.flower.shop.service.BackupService;
import com.flower.shop.service.SystemLogService;
import com.flower.shop.utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/backup")
public class BackupController {

    @Autowired
    private BackupService backupService;

    @Autowired
    private SystemLogService systemLogService;

    /**
     * 创建备份
     */
    @PostMapping("/create")
    public Result createBackup() {
        try {
            // 修复：调用返回Map的方法
            Map<String, Object> result = backupService.createBackup();
            boolean success = (Boolean) result.get("success");

            if (success) {
                systemLogService.logBackupOperation("创建备份", "系统完整备份", true);
                return Result.success("备份创建成功", result);
            } else {
                systemLogService.logBackupOperation("创建备份", "系统完整备份", false);
                return Result.error("备份创建失败: " + result.get("message"));
            }
        } catch (Exception e) {
            systemLogService.logBackupOperation("创建备份", "系统完整备份", false);
            return Result.error("备份创建失败: " + e.getMessage());
        }
    }

    /**
     * 获取备份列表
     */
    @GetMapping("/list")
    public Result getBackupList() {
        try {
            // 修复：调用返回Map的方法
            Map<String, Object> result = backupService.getBackupList();
            boolean success = (Boolean) result.get("success");

            if (success) {
                List<Map<String, Object>> backups = (List<Map<String, Object>>) result.get("backups");
                return Result.success("获取备份列表成功", backups);
            } else {
                return Result.error("获取备份列表失败: " + result.get("message"));
            }
        } catch (Exception e) {
            return Result.error("获取备份列表失败: " + e.getMessage());
        }
    }

    /**
     * 恢复备份
     */
    @PostMapping("/restore/{backupId}")
    public Result restoreBackup(@PathVariable String backupId) {
        try {
            // 修复：调用返回Map的方法
            Map<String, Object> result = backupService.restoreBackup(backupId);
            boolean success = (Boolean) result.get("success");

            if (success) {
                systemLogService.logBackupOperation("恢复备份", "备份ID: " + backupId, true);
                return Result.success("数据恢复成功", result);
            } else {
                systemLogService.logBackupOperation("恢复备份", "备份ID: " + backupId, false);
                return Result.error("数据恢复失败: " + result.get("message"));
            }
        } catch (Exception e) {
            systemLogService.logBackupOperation("恢复备份", "备份ID: " + backupId, false);
            return Result.error("数据恢复失败: " + e.getMessage());
        }
    }

    /**
     * 删除备份
     */
    @DeleteMapping("/delete/{backupId}")
    public Result deleteBackup(@PathVariable String backupId) {
        try {
            // 修复：调用返回Map的方法
            Map<String, Object> result = backupService.deleteBackup(backupId);
            boolean success = (Boolean) result.get("success");

            if (success) {
                systemLogService.logBackupOperation("删除备份", "备份ID: " + backupId, true);
                return Result.success("备份删除成功", result);
            } else {
                systemLogService.logBackupOperation("删除备份", "备份ID: " + backupId, false);
                return Result.error("备份删除失败: " + result.get("message"));
            }
        } catch (Exception e) {
            systemLogService.logBackupOperation("删除备份", "备份ID: " + backupId, false);
            return Result.error("备份删除失败: " + e.getMessage());
        }
    }

    /**
     * 下载备份
     */
    @GetMapping("/download/{backupId}")
    public Result downloadBackup(@PathVariable String backupId) {
        try {
            // 修复：调用返回Map的方法
            Map<String, Object> result = backupService.downloadBackup(backupId);
            boolean success = (Boolean) result.get("success");

            if (success) {
                systemLogService.logBackupOperation("下载备份", "备份ID: " + backupId, true);
                return Result.success("开始下载备份文件", result);
            } else {
                systemLogService.logBackupOperation("下载备份", "备份ID: " + backupId, false);
                return Result.error("下载备份失败: " + result.get("message"));
            }
        } catch (Exception e) {
            systemLogService.logBackupOperation("下载备份", "备份ID: " + backupId, false);
            return Result.error("下载备份失败: " + e.getMessage());
        }
    }
}