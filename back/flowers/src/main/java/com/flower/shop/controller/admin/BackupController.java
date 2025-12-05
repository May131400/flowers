package com.flower.shop.controller.admin;

import com.flower.shop.service.BackupService;
import com.flower.shop.utils.AuthUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/admin/backup")
public class BackupController {

    private static final Logger logger = LoggerFactory.getLogger(BackupController.class);

    @Autowired
    private BackupService backupService;

    /**
     * 创建备份
     */
    @PostMapping("/create")
    public ResponseEntity<Map<String, Object>> createBackup(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        // 检查权限 - 使用工具类
        if (!AuthUtil.checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            Map<String, Object> backupResult = backupService.createBackup();
            return ResponseEntity.ok(backupResult);
        } catch (Exception e) {
            logger.error("创建备份失败", e);
            result.put("success", false);
            result.put("message", "创建备份失败: " + e.getMessage());
            return ResponseEntity.status(500).body(result);
        }
    }

    /**
     * 获取备份列表
     */
    @GetMapping("/list")
    public ResponseEntity<Map<String, Object>> getBackupList(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        // 检查权限 - 使用工具类
        if (!AuthUtil.checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            result.put("success", true);
            result.put("backups", backupService.getBackupList());
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            logger.error("获取备份列表失败", e);
            result.put("success", false);
            result.put("message", "获取备份列表失败: " + e.getMessage());
            return ResponseEntity.status(500).body(result);
        }
    }

    /**
     * 删除备份
     */
    @DeleteMapping("/delete/{backupId}")
    public ResponseEntity<Map<String, Object>> deleteBackup(@PathVariable Long backupId, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        // 检查权限 - 使用工具类
        if (!AuthUtil.checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            Map<String, Object> deleteResult = backupService.deleteBackup(backupId);
            return ResponseEntity.ok(deleteResult);
        } catch (Exception e) {
            logger.error("删除备份失败", e);
            result.put("success", false);
            result.put("message", "删除备份失败: " + e.getMessage());
            return ResponseEntity.status(500).body(result);
        }
    }

    /**
     * 下载备份文件
     */
    @GetMapping("/download/{backupId}")
    public ResponseEntity<?> downloadBackup(@PathVariable Long backupId, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        // 检查权限 - 使用工具类
        if (!AuthUtil.checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        // 这里实现文件下载逻辑
        result.put("success", false);
        result.put("message", "文件下载功能暂未实现");
        return ResponseEntity.ok(result);
    }
}