//package com.flower.shop.controller;
//
//import com.flower.shop.service.BackupService;
//import com.flower.shop.service.SystemLogService;
//import com.flower.shop.service.SystemSettingService;
//import com.flower.shop.utils.Result;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.http.ResponseEntity;
//import org.springframework.web.bind.annotation.*;
//
//import java.util.HashMap;
//import java.util.Map;
//
//@RestController
//@RequestMapping("/admin/settings")
//public class SystemSettingController {
//
//    @Autowired
//    private SystemSettingService systemSettingService;
//
//    @Autowired
//    private BackupService backupService;
//
//    @Autowired
//    private SystemLogService systemLogService;
//
//    /**
//     * 获取基本设置
//     */
//    @GetMapping("/basic")
//    public Result getBasicSettings() {
//        try {
//            Map<String, Object> settings = systemSettingService.getBasicSettings();
//            return Result.success("获取基本设置成功", settings);
//        } catch (Exception e) {
//            return Result.error("获取基本设置失败: " + e.getMessage());
//        }
//    }
//
//    /**
//     * 保存基本设置
//     */
//    @PostMapping("/basic")
//    public Result saveBasicSettings(@RequestBody Map<String, Object> settings) {
//        try {
//            systemSettingService.saveBasicSettings(settings);
//            return Result.success("基本设置保存成功");
//        } catch (Exception e) {
//            return Result.error("保存基本设置失败: " + e.getMessage());
//        }
//    }
//
//    /**
//     * 获取支付设置
//     */
//    @GetMapping("/payment")
//    public Result getPaymentSettings() {
//        try {
//            Map<String, Object> settings = systemSettingService.getPaymentSettings();
//            return Result.success("获取支付设置成功", settings);
//        } catch (Exception e) {
//            return Result.error("获取支付设置失败: " + e.getMessage());
//        }
//    }
//
//    /**
//     * 保存支付设置
//     */
//    @PostMapping("/payment")
//    public ResponseEntity<?> savePaymentSettings(@RequestBody Map<String, Object> settings) {
//        try {
//            systemSettingService.savePaymentSettings(settings);
//
//            // 修复：使用HashMap替代Map.of
//            Map<String, Object> response = new HashMap<>();
//            response.put("success", true);
//            response.put("message", "支付设置保存成功");
//            return ResponseEntity.ok().body(response);
//        } catch (Exception e) {
//            e.printStackTrace();
//
//            // 修复：使用HashMap替代Map.of
//            Map<String, Object> response = new HashMap<>();
//            response.put("success", false);
//            response.put("message", "保存失败: " + e.getMessage());
//            return ResponseEntity.badRequest().body(response);
//        }
//    }
//
//    /**
//     * 获取通知设置
//     */
//    @GetMapping("/notification")
//    public Result getNotificationSettings() {
//        try {
//            Map<String, Object> settings = systemSettingService.getNotificationSettings();
//            return Result.success("获取通知设置成功", settings);
//        } catch (Exception e) {
//            return Result.error("获取通知设置失败: " + e.getMessage());
//        }
//    }
//
//    /**
//     * 保存通知设置
//     */
//    @PostMapping("/notification")
//    public Result saveNotificationSettings(@RequestBody Map<String, Object> settings) {
//        try {
//            systemSettingService.saveNotificationSettings(settings);
//            return Result.success("通知设置保存成功");
//        } catch (Exception e) {
//            return Result.error("保存通知设置失败: " + e.getMessage());
//        }
//    }
//
//    /**
//     * 获取备份设置
//     */
//    @GetMapping("/backup")
//    public Result getBackupSettings() {
//        try {
//            Map<String, Object> settings = systemSettingService.getBackupSettings();
//            return Result.success("获取备份设置成功", settings);
//        } catch (Exception e) {
//            return Result.error("获取备份设置失败: " + e.getMessage());
//        }
//    }
//
//    /**
//     * 保存备份设置
//     */
//    @PostMapping("/backup")
//    public Result saveBackupSettings(@RequestBody Map<String, Object> settings) {
//        try {
//            systemSettingService.saveBackupSettings(settings);
//            return Result.success("备份设置保存成功");
//        } catch (Exception e) {
//            return Result.error("保存备份设置失败: " + e.getMessage());
//        }
//    }
//}