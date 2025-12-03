package com.flower.shop.controller;

import com.flower.shop.service.SystemLogService;
import com.flower.shop.utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/admin/logs")
public class SystemLogController {

    @Autowired
    private SystemLogService systemLogService;

    /**
     * 获取系统日志
     */
    @GetMapping
    public Result getSystemLogs(
            @RequestParam(defaultValue = "info") String level,
            @RequestParam(defaultValue = "24") int hours,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int limit) {
        try {
            Map<String, Object> result = systemLogService.getLogs(level, hours, page, limit);
            return Result.success("获取日志成功", result);
        } catch (Exception e) {
            return Result.error("获取日志失败: " + e.getMessage());
        }
    }

    /**
     * 清空日志
     */
    @DeleteMapping("/clear")
    public Result clearLogs() {
        try {
            systemLogService.clearLogs();
            return Result.success("日志清空成功");
        } catch (Exception e) {
            return Result.error("清空日志失败: " + e.getMessage());
        }
    }

    /**
     * 导出日志
     */
    @GetMapping("/export")
    public Result exportLogs(
            @RequestParam(defaultValue = "info") String level,
            @RequestParam(defaultValue = "24") int hours) {
        try {
            systemLogService.exportLogs(level, hours);
            return Result.success("日志导出成功");
        } catch (Exception e) {
            return Result.error("导出日志失败: " + e.getMessage());
        }
    }
}