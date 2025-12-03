//管理员端订单控制类
package com.flower.shop.controller;

import com.flower.shop.dto.OrderStatsDTO;
import com.flower.shop.entity.Order;
import com.flower.shop.entity.User;
import com.flower.shop.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/orders")
public class AdminOrderController {

    private static final Logger logger = LoggerFactory.getLogger(AdminOrderController.class);

    @Autowired
    private OrderService orderService;

    /**
     * 检查管理员权限
     */
    private boolean checkAdminPermission(HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) return false;
        if ("disabled".equals(user.getStatus())) return false;
        String userRole = user.getRole();
        return userRole != null && userRole.toLowerCase().contains("admin");
    }

    /**
     * 获取当前管理员
     */
    private User getCurrentAdmin(HttpSession session) {
        return (User) session.getAttribute("user");
    }

    /**
     * 订单管理页面
     */
    @GetMapping
    public String orderManagement(HttpSession session, Model model) {
        if (!checkAdminPermission(session)) {
            return "redirect:/login?role=admin&error=请以管理员身份登录";
        }

        User admin = getCurrentAdmin(session);
        model.addAttribute("admin", admin);
        return "admin/order-management";
    }

    /**
     * 获取所有订单列表（管理员）
     */
    @GetMapping("/list")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getAllOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpSession session) {

        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限访问");
            return ResponseEntity.status(403).body(response);
        }

        try {
            Map<String, Object> orderData = orderService.getAllOrdersWithPagination(status, keyword, page, size);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("orders", orderData.get("orders"));
            response.put("totalCount", orderData.get("totalCount"));
            response.put("totalPages", orderData.get("totalPages"));
            response.put("currentPage", page);
            response.put("pageSize", size);

            logger.info("管理员 {} 查看订单列表，状态: {}, 关键词: {}, 页码: {}, 大小: {}",
                    getCurrentAdmin(session).getUsername(), status, keyword, page, size);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("管理员获取订单列表失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "获取订单列表失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 获取订单统计信息（管理员）
     */
    @GetMapping("/stats")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getOrderStats(HttpSession session) {
        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限访问");
            return ResponseEntity.status(403).body(response);
        }

        try {
            OrderStatsDTO stats = orderService.getAdminOrderStats();

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("stats", stats);

            logger.info("管理员 {} 查看订单统计", getCurrentAdmin(session).getUsername());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("获取订单统计失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "获取统计信息失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 管理员更新订单状态
     */
    @PostMapping("/{orderId}/status")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updateOrderStatus(
            @PathVariable Long orderId,
            @RequestBody Map<String, String> request,
            HttpSession session) {

        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限操作");
            return ResponseEntity.status(403).body(response);
        }

        try {
            String status = request.get("status");
            orderService.updateOrderStatus(orderId, status);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单状态更新成功");

            logger.info("管理员 {} 更新订单状态，订单ID: {}, 新状态: {}",
                    getCurrentAdmin(session).getUsername(), orderId, status);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("更新订单状态失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "更新订单状态失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 管理员发货订单（不需要快递信息）
     */
    @PostMapping("/{orderId}/ship")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> shipOrder(
            @PathVariable Long orderId,
            HttpSession session) {

        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限操作");
            return ResponseEntity.status(403).body(response);
        }

        try {
            // 直接调用只需要 orderId 的发货方法
            orderService.shipOrder(orderId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单发货成功");

            logger.info("管理员 {} 发货订单，订单ID: {}",
                    getCurrentAdmin(session).getUsername(), orderId);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("发货订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "发货失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 管理员取消订单
     */
    @PostMapping("/{orderId}/cancel")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> cancelOrder(
            @PathVariable Long orderId,
            @RequestBody Map<String, String> request,
            HttpSession session) {

        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限操作");
            return ResponseEntity.status(403).body(response);
        }

        try {
            String cancelReason = request.get("cancelReason");
            orderService.cancelOrderByAdmin(orderId, cancelReason);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单取消成功");

            logger.info("管理员 {} 取消订单，订单ID: {}, 取消原因: {}",
                    getCurrentAdmin(session).getUsername(), orderId, cancelReason);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("取消订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "取消订单失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 管理员获取订单详情
     */
    @GetMapping("/{orderId}/detail")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getOrderDetail(
            @PathVariable Long orderId,
            HttpSession session) {

        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限访问");
            return ResponseEntity.status(403).body(response);
        }

        try {
            Order order = orderService.getOrderDetail(orderId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("order", order);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("获取订单详情失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "获取订单详情失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 管理员删除订单
     */
    @DeleteMapping("/{orderId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> deleteOrder(
            @PathVariable Long orderId,
            HttpSession session) {

        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限操作");
            return ResponseEntity.status(403).body(response);
        }

        try {
            orderService.deleteOrderByAdmin(orderId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单删除成功");

            logger.info("管理员 {} 删除订单，订单ID: {}",
                    getCurrentAdmin(session).getUsername(), orderId);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("删除订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "删除订单失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 预订订单管理页面
     */
    @GetMapping("/reservations")
    public String reservationManagement(HttpSession session, Model model) {
        if (!checkAdminPermission(session)) {
            return "redirect:/login?role=admin&error=请以管理员身份登录";
        }

        User admin = getCurrentAdmin(session);
        model.addAttribute("admin", admin);
        return "admin/reservation-management";
    }

    /**
     * 获取所有预订订单
     */
    @GetMapping("/reservations/list")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getAllReservations(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpSession session) {

        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限访问");
            return ResponseEntity.status(403).body(response);
        }

        try {
            Map<String, Object> reservationData = orderService.getAllReservationsWithPagination(status, page, size);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("reservations", reservationData.get("reservations"));
            response.put("totalCount", reservationData.get("totalCount"));
            response.put("totalPages", reservationData.get("totalPages"));
            response.put("currentPage", page);
            response.put("pageSize", size);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("获取预订订单列表失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "获取预订订单列表失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }
}