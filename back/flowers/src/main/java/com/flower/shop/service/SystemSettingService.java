package com.flower.shop.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flower.shop.entity.SystemSetting;
import com.flower.shop.repository.SystemSettingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class SystemSettingService {

    @Autowired
    private SystemSettingRepository systemSettingRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 获取基本设置
     */
    public Map<String, Object> getBasicSettings() {
        return getSettingsByGroup("basic");
    }

    /**
     * 保存基本设置
     */
    public void saveBasicSettings(Map<String, Object> settings) {
        saveSettingsGroup("basic", settings);
    }

    /**
     * 获取支付设置
     */
    public Map<String, Object> getPaymentSettings() {
        return getSettingsByGroup("payment");
    }

    /**
     * 保存支付设置
     */
    public void savePaymentSettings(Map<String, Object> settings) {
        saveSettingsGroup("payment", settings);
    }

    /**
     * 获取通知设置
     */
    public Map<String, Object> getNotificationSettings() {
        return getSettingsByGroup("notification");
    }

    /**
     * 保存通知设置
     */
    public void saveNotificationSettings(Map<String, Object> settings) {
        saveSettingsGroup("notification", settings);
    }

    /**
     * 获取备份设置
     */
    public Map<String, Object> getBackupSettings() {
        return getSettingsByGroup("backup");
    }

    /**
     * 保存备份设置
     */
    public void saveBackupSettings(Map<String, Object> settings) {
        saveSettingsGroup("backup", settings);
    }

    /**
     * 根据组名获取设置（通用方法）
     */
    private Map<String, Object> getSettingsByGroup(String group) {
        Map<String, Object> result = new HashMap<>();

        try {
            // 从数据库获取该组的所有设置
            List<SystemSetting> settings = systemSettingRepository.findByGroup(group);

            if (settings.isEmpty()) {
                // 如果没有设置，初始化默认设置
                initializeDefaultSettings(group);
                settings = systemSettingRepository.findByGroup(group);
            }

            // 将数据库中的设置转换为Map
            for (SystemSetting setting : settings) {
                String key = setting.getKey().replace(group + ".", "");
                String value = setting.getValue();

                // 统一键名格式：将点分隔转换为驼峰
                String unifiedKey = convertKeyToCamelCase(key);

                if (value != null && !value.trim().isEmpty()) {
                    try {
                        // 尝试解析JSON
                        Object parsedValue = objectMapper.readValue(value, Object.class);
                        result.put(unifiedKey, parsedValue);
                    } catch (JsonProcessingException e) {
                        // 如果不是JSON，直接作为字符串存储
                        result.put(unifiedKey, value);
                    }
                } else {
                    result.put(unifiedKey, "");
                }
            }

            // 确保所有字段都有值
            fillMissingFields(group, result);

        } catch (Exception e) {
            e.printStackTrace();
            // 如果出错，返回默认设置
            result.putAll(getDefaultSettings(group));
        }

        return result;
    }

    /**
     * 将键名从点分隔转换为驼峰命名
     * 例如: delivery.free_threshold -> deliveryFreeThreshold
     *       shop.name -> shopName
     */
    private String convertKeyToCamelCase(String key) {
        if (key == null || key.isEmpty()) {
            return key;
        }

        // 已经使用驼峰命名的键，直接返回
        if (!key.contains(".") && !key.contains("_")) {
            return key;
        }

        // 处理旧格式的点分隔键名
        StringBuilder result = new StringBuilder();
        boolean nextUpperCase = false;

        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);

            if (c == '.' || c == '_') {
                nextUpperCase = true;
            } else {
                if (nextUpperCase) {
                    result.append(Character.toUpperCase(c));
                    nextUpperCase = false;
                } else {
                    result.append(c);
                }
            }
        }

        return result.toString();
    }

    /**
     * 填充缺失的字段
     */
    private void fillMissingFields(String group, Map<String, Object> result) {
        Map<String, Object> defaultSettings = getDefaultSettings(group);

        for (Map.Entry<String, Object> entry : defaultSettings.entrySet()) {
            String camelKey = convertKeyToCamelCase(entry.getKey());
            if (!result.containsKey(camelKey)) {
                result.put(camelKey, entry.getValue());
            }
        }
    }

    /**
     * 保存设置组（通用方法）
     */
    private void saveSettingsGroup(String group, Map<String, Object> settings) {
        try {
            for (Map.Entry<String, Object> entry : settings.entrySet()) {
                String camelKey = entry.getKey(); // 前端传的是驼峰式
                String value;

                // 将值转换为JSON字符串存储
                if (entry.getValue() != null) {
                    if (entry.getValue() instanceof Map || entry.getValue() instanceof Boolean
                            || entry.getValue() instanceof List || entry.getValue() instanceof Number) {
                        value = objectMapper.writeValueAsString(entry.getValue());
                    } else {
                        value = entry.getValue().toString();
                    }
                } else {
                    value = "";
                }

                // 检查设置是否存在（检查所有可能的键名格式）
                String fullKey = group + "." + camelKey;
                Optional<SystemSetting> existingSetting = systemSettingRepository.findByKey(fullKey);

                // 如果没有找到，尝试查找旧格式的键
                if (!existingSetting.isPresent()) {
                    // 尝试查找点分隔格式的键
                    String oldFormatKey = convertCamelToDotFormat(camelKey);
                    if (!oldFormatKey.equals(camelKey)) {
                        existingSetting = systemSettingRepository.findByKey(group + "." + oldFormatKey);
                    }
                }

                if (existingSetting.isPresent()) {
                    // 更新现有设置
                    SystemSetting setting = existingSetting.get();
                    setting.setValue(value);
                    setting.setUpdatedTime(LocalDateTime.now());
                    // 如果需要，更新键名为新格式
                    if (!setting.getKey().equals(fullKey)) {
                        setting.setKey(fullKey);
                    }
                    systemSettingRepository.save(setting);
                } else {
                    // 创建新设置
                    SystemSetting setting = new SystemSetting();
                    setting.setKey(fullKey);
                    setting.setValue(value);
                    setting.setGroup(group);
                    setting.setDescription(getSettingDescription(group, camelKey));
                    systemSettingRepository.save(setting);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("保存设置失败: " + e.getMessage());
        }
    }

    /**
     * 将驼峰命名转换为点分隔格式（用于查找旧格式键）
     * 例如: deliveryFreeThreshold -> delivery.free_threshold
     *       shopName -> shop.name
     */
    private String convertCamelToDotFormat(String camelKey) {
        if (camelKey == null || camelKey.isEmpty()) {
            return camelKey;
        }

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < camelKey.length(); i++) {
            char c = camelKey.charAt(i);

            if (Character.isUpperCase(c)) {
                result.append('.').append(Character.toLowerCase(c));
            } else {
                result.append(c);
            }
        }

        return result.toString();
    }

    /**
     * 初始化默认设置
     */
    private void initializeDefaultSettings(String group) {
        Map<String, Object> defaultSettings = getDefaultSettings(group);
        saveSettingsGroup(group, defaultSettings);
    }

    /**
     * 获取默认设置（使用驼峰命名）
     */
    private Map<String, Object> getDefaultSettings(String group) {
        Map<String, Object> defaultSettings = new HashMap<>();

        switch (group) {
            case "basic":
                defaultSettings.put("shopName", "梦幻花坊");
                defaultSettings.put("shopPhone", "400-888-9999");
                defaultSettings.put("shopEmail", "service@dreamflower.com");
                defaultSettings.put("businessHours", "08:00 - 22:00");
                defaultSettings.put("shopAddress", "北京市朝阳区xxx街道xxx号");
                defaultSettings.put("shopDescription", "专业提供各类鲜花、花束、花篮定制服务，为您传递美好情感。");
                defaultSettings.put("deliveryRange", 10);
                defaultSettings.put("deliveryFee", 0);
                defaultSettings.put("freeDeliveryThreshold", 199);
                defaultSettings.put("deliveryTime", 2);
                break;

            case "payment":
                defaultSettings.put("wechatPay", true);
                defaultSettings.put("alipay", true);
                defaultSettings.put("bankCard", false);
                defaultSettings.put("cod", true);
                defaultSettings.put("wechatMerchantId", "");
                defaultSettings.put("alipayMerchantId", "");
                defaultSettings.put("paymentCallback", "");
                break;

            case "notification":
                defaultSettings.put("newOrderNotify", true);
                defaultSettings.put("paymentSuccessNotify", true);
                defaultSettings.put("shippingNotify", true);
                defaultSettings.put("stockAlertNotify", true);
                defaultSettings.put("soundAlert", true);
                defaultSettings.put("smtpServer", "smtp.163.com");
                defaultSettings.put("smtpPort", 465);
                defaultSettings.put("smtpEmail", "");
                defaultSettings.put("smtpPassword", "");
                break;

            case "backup":
                defaultSettings.put("backupFrequency", "weekly");
                defaultSettings.put("backupTime", "02:00");
                defaultSettings.put("backupRetention", 30);
                break;
        }

        return defaultSettings;
    }

    /**
     * 获取设置描述
     */
    private String getSettingDescription(String group, String key) {
        Map<String, String> descriptions = new HashMap<>();

        // 基本设置描述
        descriptions.put("shopName", "店铺名称");
        descriptions.put("shopPhone", "联系电话");
        descriptions.put("shopEmail", "客服邮箱");
        descriptions.put("businessHours", "营业时间");
        descriptions.put("shopAddress", "店铺地址");
        descriptions.put("shopDescription", "店铺描述");
        descriptions.put("deliveryRange", "配送范围（公里）");
        descriptions.put("deliveryFee", "配送费用");
        descriptions.put("freeDeliveryThreshold", "免费配送门槛");
        descriptions.put("deliveryTime", "配送时间（小时）");

        // 支付设置描述
        descriptions.put("wechatPay", "微信支付开关");
        descriptions.put("alipay", "支付宝开关");
        descriptions.put("bankCard", "银行卡支付开关");
        descriptions.put("cod", "货到付款开关");
        descriptions.put("wechatMerchantId", "微信商户号");
        descriptions.put("alipayMerchantId", "支付宝商户号");
        descriptions.put("paymentCallback", "支付回调地址");

        // 通知设置描述
        descriptions.put("newOrderNotify", "新订单提醒");
        descriptions.put("paymentSuccessNotify", "支付成功通知");
        descriptions.put("shippingNotify", "发货提醒");
        descriptions.put("stockAlertNotify", "库存预警");
        descriptions.put("soundAlert", "声音提醒");
        descriptions.put("smtpServer", "SMTP服务器");
        descriptions.put("smtpPort", "SMTP端口");
        descriptions.put("smtpEmail", "发件邮箱");
        descriptions.put("smtpPassword", "邮箱密码");

        // 备份设置描述
        descriptions.put("backupFrequency", "备份频率");
        descriptions.put("backupTime", "备份时间");
        descriptions.put("backupRetention", "保留备份数量");

        return descriptions.getOrDefault(key, group + "." + key);
    }

    /**
     * 清理旧格式的设置（可选，可以运行一次来清理数据库）
     */
    public void cleanupOldFormatSettings() {
        try {
            List<SystemSetting> allSettings = systemSettingRepository.findAll();

            for (SystemSetting setting : allSettings) {
                String key = setting.getKey();
                if (key.contains(".")) {
                    String[] parts = key.split("\\.");
                    if (parts.length > 2) {
                        // 这是旧格式的键，如 basic.shop.name
                        // 可以删除或更新为新格式
                        System.out.println("发现旧格式键: " + key);
                        // systemSettingRepository.delete(setting); // 谨慎使用
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}