package com.flower.shop.controller.admin;

import com.flower.shop.entity.User;
import com.flower.shop.service.SystemLogService;
import com.flower.shop.utils.AuthUtil;
import com.flower.shop.utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/logs")
public class SystemLogController {

    @Autowired
    private SystemLogService systemLogService;

    /**
     * 测试接口：生成测试日志
     */
    @PostMapping("/test")
    public ResponseEntity<Result> generateTestLogs(HttpSession session) {
        // 权限检查
        if (!AuthUtil.checkAdminPermission(session)) {
            return ResponseEntity.status(403)
                    .body(Result.error("权限不足"));
        }

        try {
            // 生成一些测试日志
            systemLogService.log("info", "测试信息日志 - 系统启动", "system", "系统");
            systemLogService.log("warning", "测试警告日志 - 磁盘空间不足", "system", "系统");
            systemLogService.log("error", "测试错误日志 - 数据库连接失败", "system", "系统");
            systemLogService.log("info", "用户管理员登录成功", "user", "admin");
            systemLogService.log("info", "鲜花玫瑰花上架成功", "flower", "admin");
            systemLogService.log("info", "订单#1001支付成功", "order", "admin");

            return ResponseEntity.ok(Result.success("测试日志生成成功"));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Result.error("生成测试日志失败: " + e.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<Result> getSystemLogs(
            @RequestParam(defaultValue = "all") String level,
            @RequestParam(defaultValue = "24") int hours,
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String module,
            @RequestParam(defaultValue = "") String operator,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "8") int limit,
            HttpSession session) {

        System.out.println("=== 收到日志查询请求 ===");
        System.out.println("level: " + level + ", hours: " + hours + ", keyword: " + keyword +
                ", module: " + module + ", operator: " + operator + ", page: " + page + ", limit: " + limit);

        // 权限检查
        if (!AuthUtil.checkAdminPermission(session)) {
            System.out.println("权限检查失败");
            return ResponseEntity.status(403)
                    .body(Result.error("权限不足"));
        }

        try {
            Map<String, Object> result;

            // 如果有关键词，使用搜索
            if (keyword != null && !keyword.trim().isEmpty()) {
                result = systemLogService.searchLogs(keyword, level, hours, page, limit);
            } else {
                // 否则使用普通查询，支持模块和操作者筛选
                result = systemLogService.getLogs(level, hours, keyword, module, operator, page, limit);
            }

            System.out.println("查询结果条数: " + ((List<?>)result.get("logs")).size());
            return ResponseEntity.ok(Result.success("获取日志成功", result));
        } catch (Exception e) {
            System.out.println("查询异常: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(500)
                    .body(Result.error("获取日志失败: " + e.getMessage()));
        }
    }

    /**
     * 搜索日志
     */
    @GetMapping("/search")
    public ResponseEntity<Result> searchLogs(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "all") String level,
            @RequestParam(defaultValue = "24") int hours,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int limit,
            HttpSession session) {

        System.out.println("=== 收到日志搜索请求 ===");
        System.out.println("keyword: " + keyword + ", level: " + level);

        // 权限检查
        if (!AuthUtil.checkAdminPermission(session)) {
            return ResponseEntity.status(403)
                    .body(Result.error("权限不足"));
        }

        try {
            Map<String, Object> result = systemLogService.searchLogs(keyword, level, hours, page, limit);
            return ResponseEntity.ok(Result.success("搜索成功", result));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Result.error("搜索失败: " + e.getMessage()));
        }
    }

    /**
     * 获取日志详情
     */
    @GetMapping("/{id}")
    public ResponseEntity<Result> getLogDetail(
            @PathVariable Long id,
            HttpSession session) {

        System.out.println("=== 获取日志详情 ===");
        System.out.println("日志ID: " + id);

        // 权限检查
        if (!AuthUtil.checkAdminPermission(session)) {
            return ResponseEntity.status(403)
                    .body(Result.error("权限不足"));
        }

        try {
            Map<String, Object> result = systemLogService.getLogDetail(id);
            return ResponseEntity.ok(Result.success("获取成功", result));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Result.error("获取失败: " + e.getMessage()));
        }
    }

    @DeleteMapping("/batch")
    public ResponseEntity<Result> batchDeleteLogs(
            @RequestBody List<Long> ids,
            HttpSession session) {

        System.out.println("=== 批量删除日志 ===");
        System.out.println("删除IDs: " + ids);

        // 权限检查
        if (!AuthUtil.checkAdminPermission(session)) {
            return ResponseEntity.status(403)
                    .body(Result.error("权限不足"));
        }

        try {
            // 获取当前操作者
            User currentUser = AuthUtil.getCurrentAdmin(session);
            String operator = currentUser != null ? currentUser.getUsername() : "未知用户";

            int deletedCount = systemLogService.batchDeleteLogs(ids, operator);
            return ResponseEntity.ok(Result.success("删除成功，删除了 " + deletedCount + " 条日志"));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Result.error("删除失败: " + e.getMessage()));
        }
    }

    @DeleteMapping("/clear")
    public ResponseEntity<Result> clearLogs(
            @RequestParam(required = false) String level,
            @RequestParam(required = false, defaultValue = "0") int hours,
            @RequestParam(required = false) String module,
            HttpSession session) {

        System.out.println("=== 清空日志 ===");
        System.out.println("条件 - level: " + level + ", hours: " + hours + ", module: " + module);

        // 权限检查
        if (!AuthUtil.checkAdminPermission(session)) {
            return ResponseEntity.status(403)
                    .body(Result.error("权限不足"));
        }

        try {
            // 获取当前操作者
            User currentUser = AuthUtil.getCurrentAdmin(session);
            String operator = currentUser != null ? currentUser.getUsername() : "未知用户";

            int deletedCount = systemLogService.clearLogsByCondition(
                    level != null ? level : "all",
                    hours,
                    module != null ? module : "",
                    operator);  // 添加操作者参数
            return ResponseEntity.ok(Result.success("清空成功，删除了 " + deletedCount + " 条日志"));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Result.error("清空失败: " + e.getMessage()));
        }
    }

    /**
     * 导出日志
     */
    @GetMapping("/export")
    public ResponseEntity<Result> exportLogs(
            @RequestParam(defaultValue = "all") String level,
            @RequestParam(defaultValue = "24") int hours,
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "txt") String format,
            HttpSession session) {

        System.out.println("=== 导出日志 ===");
        System.out.println("导出参数: level=" + level + ", hours=" + hours + ", format=" + format);

        // 权限检查
        if (!AuthUtil.checkAdminPermission(session)) {
            return ResponseEntity.status(403)
                    .body(Result.error("权限不足"));
        }

        try {
            if ("csv".equalsIgnoreCase(format)) {
                String csvContent = systemLogService.exportLogsAsCsv(level, hours, keyword);
                return ResponseEntity.ok(Result.success("导出成功", csvContent));
            } else {
                String txtContent = systemLogService.exportLogsAsTxt(level, hours, keyword);
                return ResponseEntity.ok(Result.success("导出成功", txtContent));
            }
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Result.error("导出失败: " + e.getMessage()));
        }
    }

    /**
     * 获取日志统计信息
     */
    @GetMapping("/stats")
    public ResponseEntity<Result> getLogStats(
            @RequestParam(defaultValue = "24") int hours,
            HttpSession session) {

        System.out.println("=== 获取日志统计 ===");
        System.out.println("时间范围: " + hours + "小时");

        // 权限检查
        if (!AuthUtil.checkAdminPermission(session)) {
            return ResponseEntity.status(403)
                    .body(Result.error("权限不足"));
        }

        try {
            Map<String, Object> stats = systemLogService.getLogStats(hours);
            System.out.println("统计结果: " + stats);
            return ResponseEntity.ok(Result.success("获取日志统计成功", stats));
        } catch (Exception e) {
            System.out.println("统计异常: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(500)
                    .body(Result.error("获取日志统计失败: " + e.getMessage()));
        }
    }
}