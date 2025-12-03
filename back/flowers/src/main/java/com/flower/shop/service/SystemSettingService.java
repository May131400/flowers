package com.flower.shop.service;

import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class SystemSettingService {

    // 模拟数据存储，实际应该使用数据库
    private Map<String, Object> settingsStore = new HashMap<>();

    public SystemSettingService() {
        // 初始化默认设置
        initializeDefaultSettings();
    }

    private void initializeDefaultSettings() {
        // 基本设置
        Map<String, Object> basicSettings = new HashMap<>();
        basicSettings.put("shopName", "梦幻花坊");
        basicSettings.put("shopPhone", "400-888-9999");
        basicSettings.put("shopEmail", "service@dreamflower.com");
        basicSettings.put("businessHours", "08:00 - 22:00");
        basicSettings.put("shopAddress", "北京市朝阳区xxx街道xxx号");
        basicSettings.put("shopDescription", "专业提供各类鲜花、花束、花篮定制服务，为您传递美好情感。");
        basicSettings.put("deliveryRange", 10);
        basicSettings.put("deliveryFee", 0);
        basicSettings.put("freeDeliveryThreshold", 199);
        basicSettings.put("deliveryTime", 2);
        settingsStore.put("basic", basicSettings);

        // 支付设置
        Map<String, Object> paymentSettings = new HashMap<>();
        paymentSettings.put("wechatPay", true);
        paymentSettings.put("alipay", true);
        paymentSettings.put("bankCard", false);
        paymentSettings.put("cod", true);
        paymentSettings.put("wechatMerchantId", "");
        paymentSettings.put("alipayMerchantId", "");
        paymentSettings.put("paymentCallback", "");
        settingsStore.put("payment", paymentSettings);

        // 通知设置
        Map<String, Object> notificationSettings = new HashMap<>();
        notificationSettings.put("newOrderNotify", true);
        notificationSettings.put("paymentSuccessNotify", true);
        notificationSettings.put("shippingNotify", true);
        notificationSettings.put("stockAlertNotify", true);
        notificationSettings.put("smtpServer", "smtp.163.com");
        notificationSettings.put("smtpPort", 465);
        notificationSettings.put("smtpEmail", "");
        notificationSettings.put("smtpPassword", "");
        settingsStore.put("notification", notificationSettings);

        // 备份设置
        Map<String, Object> backupSettings = new HashMap<>();
        backupSettings.put("backupFrequency", "weekly");
        backupSettings.put("backupTime", "02:00");
        backupSettings.put("backupRetention", 30);
        settingsStore.put("backup", backupSettings);
    }

    public Map<String, Object> getBasicSettings() {
        return (Map<String, Object>) settingsStore.getOrDefault("basic", new HashMap<>());
    }

    public void saveBasicSettings(Map<String, Object> settings) {
        settingsStore.put("basic", settings);
        System.out.println("基本设置已保存: " + settings);
    }

    public Map<String, Object> getPaymentSettings() {
        return (Map<String, Object>) settingsStore.getOrDefault("payment", new HashMap<>());
    }

    public void savePaymentSettings(Map<String, Object> settings) {
        settingsStore.put("payment", settings);
        System.out.println("支付设置已保存: " + settings);
    }

    public Map<String, Object> getNotificationSettings() {
        return (Map<String, Object>) settingsStore.getOrDefault("notification", new HashMap<>());
    }

    public void saveNotificationSettings(Map<String, Object> settings) {
        settingsStore.put("notification", settings);
        System.out.println("通知设置已保存: " + settings);
    }

    public Map<String, Object> getBackupSettings() {
        return (Map<String, Object>) settingsStore.getOrDefault("backup", new HashMap<>());
    }

    public void saveBackupSettings(Map<String, Object> settings) {
        settingsStore.put("backup", settings);
        System.out.println("备份设置已保存: " + settings);
    }
}