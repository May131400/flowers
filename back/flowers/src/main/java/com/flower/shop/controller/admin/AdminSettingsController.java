package com.flower.shop.controller.admin;

import com.flower.shop.service.SystemSettingService;
import com.flower.shop.utils.AuthUtil;
import com.flower.shop.utils.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

@Controller
@RequestMapping("/admin")
public class AdminSettingsController {

    private static final Logger logger = LoggerFactory.getLogger(AdminSettingsController.class);

    @Autowired
    private SystemSettingService systemSettingService;

    // 系统设置页面
    @GetMapping("/settings")
    public String settings(HttpSession session, Model model) {
        if (!AuthUtil.checkAdminPermission(session)) {
            return "redirect:/login?role=admin&error=请以管理员身份登录";
        }

        model.addAttribute("admin", AuthUtil.getCurrentAdmin(session));

        // 加载所有系统设置数据
        model.addAttribute("basicSettings", systemSettingService.getBasicSettings());
        model.addAttribute("paymentSettings", systemSettingService.getPaymentSettings());
        model.addAttribute("notificationSettings", systemSettingService.getNotificationSettings());
        model.addAttribute("backupSettings", systemSettingService.getBackupSettings());

        return "admin/settings-management";
    }

    @PostMapping("/settings/basic")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> saveBasicSettings(@RequestBody Map<String, Object> settings, HttpSession session) {
        return saveSettings("basic", settings, session);
    }

    @PostMapping("/settings/payment")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> savePaymentSettings(@RequestBody Map<String, Object> settings, HttpSession session) {
        return saveSettings("payment", settings, session);
    }

    @PostMapping("/settings/notification")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> saveNotificationSettings(@RequestBody Map<String, Object> settings, HttpSession session) {
        return saveSettings("notification", settings, session);
    }

    @PostMapping("/settings/backup")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> saveBackupSettings(@RequestBody Map<String, Object> settings, HttpSession session) {
        return saveSettings("backup", settings, session);
    }

    // 获取设置的方法
    @GetMapping("/settings/basic")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getBasicSettings(HttpSession session) {
        return getSettings("basic", session);
    }

    @GetMapping("/settings/payment")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getPaymentSettings(HttpSession session) {
        return getSettings("payment", session);
    }

    @GetMapping("/settings/notification")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getNotificationSettings(HttpSession session) {
        return getSettings("notification", session);
    }

    @GetMapping("/settings/backup")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getBackupSettings(HttpSession session) {
        return getSettings("backup", session);
    }

    // 统一的获取设置方法
    private ResponseEntity<Map<String, Object>> getSettings(String type, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        try {
            Map<String, Object> settings;
            switch (type) {
                case "basic":
                    settings = systemSettingService.getBasicSettings();
                    break;
                case "payment":
                    settings = systemSettingService.getPaymentSettings();
                    break;
                case "notification":
                    settings = systemSettingService.getNotificationSettings();
                    break;
                case "backup":
                    settings = systemSettingService.getBackupSettings();
                    break;
                default:
                    settings = new HashMap<>();
            }

            // 直接将设置数据作为响应返回
            result.putAll(settings);
            result.put("success", true);
            logger.info("获取{}设置成功，返回数据: {}", type, settings.keySet());

        } catch (Exception e) {
            logger.error("获取{}设置失败", type, e);
            result.put("success", false);
            result.put("message", "获取设置失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 统一的保存设置方法
    private ResponseEntity<Map<String, Object>> saveSettings(String type, Map<String, Object> settings, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        try {
            logger.info("开始保存{}设置: {}", type, settings);

            switch (type) {
                case "basic":
                    systemSettingService.saveBasicSettings(settings);
                    break;
                case "payment":
                    systemSettingService.savePaymentSettings(settings);
                    break;
                case "notification":
                    systemSettingService.saveNotificationSettings(settings);
                    break;
                case "backup":
                    systemSettingService.saveBackupSettings(settings);
                    break;
            }

            logger.info("管理员保存{}设置成功: {}", type, settings);
            result.put("success", true);
            result.put("message", type + "设置保存成功");
        } catch (Exception e) {
            logger.error("保存{}设置失败", type, e);
            result.put("success", false);
            result.put("message", "保存失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 保存支付设置（添加验证）
     */
    @PostMapping("/payment")
    @ResponseBody
    public Result savePaymentSettings(@RequestBody Map<String, Object> settings) {
        try {
            logger.info("保存支付设置: {}", settings);

            // 将Object转换为Boolean
            Map<String, Boolean> booleanSettings = new HashMap<>();

            // 只处理已知的支付方式
            String[] paymentMethods = {"wechatPay", "alipay", "bankCard", "cod"};

            for (String method : paymentMethods) {
                Object value = settings.get(method);
                boolean enabled = false;

                if (value != null) {
                    if (value instanceof Boolean) {
                        enabled = (Boolean) value;
                    } else if (value instanceof String) {
                        enabled = "true".equalsIgnoreCase((String) value);
                    } else if (value instanceof Number) {
                        enabled = ((Number) value).intValue() == 1;
                    }
                }

                booleanSettings.put(method, enabled);
            }

            // 验证：至少启用一种支付方式
            boolean atLeastOneEnabled = booleanSettings.values().stream()
                    .anyMatch(enabled -> Boolean.TRUE.equals(enabled));

            if (!atLeastOneEnabled) {
                logger.warn("保存失败：至少需要启用一种支付方式");
                return Result.error("至少需要启用一种支付方式");
            }

            // 保存设置 - 这里需要将Boolean转换回Object
            Map<String, Object> settingsToSave = new HashMap<>(booleanSettings);
            systemSettingService.savePaymentSettings(settingsToSave);

            logger.info("支付设置保存成功");
            return Result.success("支付设置保存成功");

        } catch (Exception e) {
            logger.error("保存支付设置失败: {}", e.getMessage(), e);
            return Result.error("保存失败: " + e.getMessage());
        }
    }
}