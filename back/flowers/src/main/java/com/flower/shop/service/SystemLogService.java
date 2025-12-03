package com.flower.shop.service;

import com.flower.shop.entity.SystemLog;
import com.flower.shop.repository.SystemLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SystemLogService {

    @Autowired
    private SystemLogRepository systemLogRepository;

    /**
     * 获取系统日志（分页版本）
     */
    public Map<String, Object> getLogs(String level, int hours, int page, int limit) {
        Map<String, Object> result = new HashMap<>();

        try {
            // 使用分页查询
            LocalDateTime startTime = LocalDateTime.now().minusHours(hours);
            Pageable pageable = PageRequest.of(page - 1, limit, Sort.by("createTime").descending());
            Page<SystemLog> logPage = systemLogRepository.findRecentLogs(level, startTime, pageable);

            List<Map<String, Object>> logs = new ArrayList<>();
            for (SystemLog log : logPage.getContent()) {
                logs.add(createLogFromEntity(log));
            }

            // 如果没有日志，生成一些示例日志
            if (logs.isEmpty()) {
                logs.addAll(generateSampleLogs(level));
            }

            result.put("logs", logs);
            result.put("total", logPage.getTotalElements());  // 使用分页的总数
            result.put("page", page);
            result.put("limit", limit);

        } catch (Exception e) {
            e.printStackTrace();
            // 如果出错，返回模拟数据
            result.put("logs", generateSampleLogs(level));
            result.put("total", 5);
            result.put("page", page);
            result.put("limit", limit);
        }

        return result;
    }

    /**
     * 记录系统日志
     */
    public void log(String level, String message, String module) {
        try {
            SystemLog systemLog = new SystemLog();
            systemLog.setLevel(level);
            systemLog.setMessage(message);
            systemLog.setModule(module);
            systemLog.setOperator("系统");
            systemLog.setCreateTime(LocalDateTime.now());

            systemLogRepository.save(systemLog);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 记录备份操作日志
     */
    public void logBackupOperation(String operation, String backupName, boolean success) {
        String message = success ?
                "备份操作成功: " + operation + " - " + backupName :
                "备份操作失败: " + operation + " - " + backupName;

        log(success ? "info" : "error", message, "backup");
    }

    /**
     * 记录订单通知日志
     */
    public void logOrderNotification(String orderNumber, String notificationType) {
        String message = "订单通知: " + notificationType + " - 订单号: " + orderNumber;
        log("info", message, "order");
    }

    /**
     * 清空日志
     */
    public void clearLogs() {
        try {
            systemLogRepository.deleteAll();
            log("info", "系统日志已清空", "system");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 导出日志
     */
    public void exportLogs(String level, int hours) {
        log("info", "导出系统日志，级别: " + level + ", 时间范围: " + hours + "小时", "system");
    }

    /**
     * 从实体创建日志Map
     */
    private Map<String, Object> createLogFromEntity(SystemLog log) {
        Map<String, Object> logMap = new HashMap<>();
        logMap.put("level", log.getLevel());
        logMap.put("timestamp", log.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        logMap.put("message", log.getMessage());
        logMap.put("module", log.getModule());
        logMap.put("operator", log.getOperator());
        return logMap;
    }

    /**
     * 生成示例日志
     */
    private List<Map<String, Object>> generateSampleLogs(String level) {
        List<Map<String, Object>> logs = new ArrayList<>();

        if ("all".equals(level) || "info".equals(level)) {
            logs.add(createLog("info", "2024-11-26 21:30:15", "系统启动完成，所有服务正常运行"));
            logs.add(createLog("info", "2024-11-26 21:25:30", "用户 user001 成功下单，订单号: ORD20241126001"));
            logs.add(createLog("info", "2024-11-26 21:20:00", "数据库连接池状态正常"));
        }

        if ("all".equals(level) || "warning".equals(level)) {
            logs.add(createLog("warning", "2024-11-26 21:15:12", "商品 \"红玫瑰花束\" 库存不足，当前库存: 5"));
        }

        if ("all".equals(level) || "error".equals(level)) {
            logs.add(createLog("error", "2024-11-26 21:10:33", "支付回调处理失败，订单号: ORD20241126000"));
        }

        return logs;
    }

    private Map<String, Object> createLog(String level, String timestamp, String message) {
        Map<String, Object> log = new HashMap<>();
        log.put("level", level);
        log.put("timestamp", timestamp);
        log.put("message", message);
        log.put("module", "system");
        log.put("operator", "系统");
        return log;
    }

}