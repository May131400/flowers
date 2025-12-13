package com.flower.shop.controller.admin;

import com.flower.shop.dto.OrderStatsDTO;
import com.flower.shop.entity.Order;
import com.flower.shop.entity.OrderItem;
import com.flower.shop.entity.User;
import com.flower.shop.repository.OrderItemRepository;
import com.flower.shop.repository.OrderRepository;
import com.flower.shop.repository.UserRepository;
import com.flower.shop.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Controller
@RequestMapping("/admin/orders")
public class AdminOrderController {

    private static final Logger logger = LoggerFactory.getLogger(AdminOrderController.class);

    // 订单状态常量
    private static final String STATUS_PENDING = "pending";
    private static final String STATUS_PAID = "paid";
    private static final String STATUS_SHIPPED = "shipped";
    private static final String STATUS_RECEIVED = "received";
    private static final String STATUS_COMPLETED = "completed";
    private static final String STATUS_CANCELLED = "cancelled";

    @Autowired
    private OrderService orderService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private OrderRepository orderRepository;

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
        return "admin/orders-management";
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
     * 批量发货（多个订单）
     */
    @PostMapping("/batch-ship")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> batchShipOrders(
            @RequestBody List<Map<String, Object>> shipmentList,
            HttpSession session) {

        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限操作");
            return ResponseEntity.status(403).body(response);
        }

        try {
            int successCount = 0;
            int failCount = 0;
            List<String> failMessages = new ArrayList<>();

            for (Map<String, Object> shipment : shipmentList) {
                try {
                    Long orderId = Long.valueOf(shipment.get("orderId").toString());
                    String shippingCompany = shipment.get("shippingCompany").toString();
                    String shippingNumber = shipment.get("shippingNumber").toString();

                    orderService.shipOrder(orderId, shippingCompany, shippingNumber);
                    successCount++;

                    logger.info("批量发货成功 - 订单ID: {}, 物流公司: {}, 物流单号: {}",
                            orderId, shippingCompany, shippingNumber);
                } catch (Exception e) {
                    failCount++;
                    failMessages.add("订单 " + shipment.get("orderId") + ": " + e.getMessage());
                    logger.error("批量发货失败 - 订单ID: {}", shipment.get("orderId"), e);
                }
            }

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("total", shipmentList.size());
            response.put("successCount", successCount);
            response.put("failCount", failCount);

            if (failCount == 0) {
                response.put("message", String.format("批量发货完成，成功 %d 个订单", successCount));
            } else if (successCount > 0) {
                response.put("message", String.format("批量发货完成，成功 %d 个订单，失败 %d 个订单", successCount, failCount));
                response.put("failMessages", failMessages);
            } else {
                response.put("message", "批量发货全部失败");
                response.put("failMessages", failMessages);
                response.put("success", false);
            }

            logger.info("管理员 {} 批量发货完成 - 总数: {}, 成功: {}, 失败: {}",
                    getCurrentAdmin(session).getUsername(), shipmentList.size(), successCount, failCount);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("批量发货失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "批量发货失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 确认收货
     */
    @PostMapping("/{orderId}/receive")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> receiveOrder(
            @PathVariable Long orderId,
            HttpSession session) {

        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限操作");
            return ResponseEntity.status(403).body(response);
        }

        try {
            orderService.confirmReceipt(orderId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单确认收货成功");

            logger.info("管理员 {} 确认收货，订单ID: {}",
                    getCurrentAdmin(session).getUsername(), orderId);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("确认收货失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "确认收货失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 完成订单
     */
    @PostMapping("/{orderId}/complete")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> completeOrder(
            @PathVariable Long orderId,
            HttpSession session) {

        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限操作");
            return ResponseEntity.status(403).body(response);
        }

        try {
            orderService.completeOrder(orderId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单完成成功");

            logger.info("管理员 {} 完成订单，订单ID: {}",
                    getCurrentAdmin(session).getUsername(), orderId);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("完成订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "完成订单失败: " + e.getMessage());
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
     * 管理员获取订单详情（修复版）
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
            // 使用Repository获取订单（先不连接用户表）
            Order order = orderRepository.findById(orderId)
                    .orElseThrow(() -> new RuntimeException("订单不存在"));

            // 获取订单项
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);
            order.setOrderItems(orderItems);

            // 获取用户信息
            User user = null;
            if (order.getUserId() != null) {
                user = userRepository.findById(order.getUserId()).orElse(null);
                if (user != null) {
                    order.setUser(user);
                }
            }

            // 手动构建返回数据
            Map<String, Object> orderMap = new HashMap<>();

            // 基础信息
            orderMap.put("id", order.getId());
            orderMap.put("orderNumber", order.getOrderNumber());
            orderMap.put("userId", order.getUserId());
            orderMap.put("totalAmount", order.getTotalAmount());
            orderMap.put("status", order.getStatus());
            orderMap.put("paymentMethod", order.getPaymentMethod());
            orderMap.put("paymentStatus", order.getPaymentStatus());
            orderMap.put("shippingAddress", order.getShippingAddress());
            orderMap.put("recipientName", order.getRecipientName());
            orderMap.put("recipientPhone", order.getRecipientPhone());
            orderMap.put("note", order.getNote());
            orderMap.put("deliveryTime", order.getDeliveryTime());
            orderMap.put("createdTime", order.getCreatedTime());
            orderMap.put("updatedTime", order.getUpdatedTime());
            orderMap.put("preorderId", order.getPreorderId());
            orderMap.put("shippingNumber", order.getShippingNumber());
            orderMap.put("shippingCompany", order.getShippingCompany());

            // 取消相关信息
            orderMap.put("cancelReason", order.getCancelReason());
            orderMap.put("cancelledBy", order.getCancelledBy());
            orderMap.put("cancelledTime", order.getCancelledTime());
            orderMap.put("cancelNote", order.getNote()); // 使用note作为取消备注

            // 调试日志
            logger.info("订单详情 - ID: {}, 状态: {}, 取消原因: {}, 取消人: {}, 取消时间: {}, note字段: {}",
                    orderId, order.getStatus(), order.getCancelReason(),
                    order.getCancelledBy(), order.getCancelledTime(), order.getNote());

            // 用户信息
            if (user != null) {
                Map<String, Object> userMap = new HashMap<>();
                userMap.put("id", user.getId());
                userMap.put("username", user.getUsername());
                userMap.put("name", user.getUsername()); // 兼容前端
                userMap.put("avatar", user.getAvatar());
                userMap.put("email", user.getEmail());
                userMap.put("phone", user.getPhone());
                userMap.put("role", user.getRole());
                userMap.put("address", user.getAddress());
                orderMap.put("user", userMap);
            }

            // 订单项
            orderMap.put("orderItems", orderItems);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("order", orderMap);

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

    /**
     * 导出订单
     */
    @GetMapping("/export")
    public void exportOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            HttpSession session,
            HttpServletResponse response) throws IOException {

        if (!checkAdminPermission(session)) {
            response.sendError(403, "无权限访问");
            return;
        }

        try {
            // 获取筛选后的订单数据
            Map<String, Object> orderData = orderService.getAllOrdersWithPagination(status, keyword, 1, Integer.MAX_VALUE);

            // 修复这里的类型转换，添加类型检查和转换
            Object ordersObj = orderData.get("orders");
            List<Order> orders = new ArrayList<>();

            if (ordersObj instanceof List) {
                @SuppressWarnings("unchecked")
                List<?> list = (List<?>) ordersObj;
                for (Object obj : list) {
                    if (obj instanceof Order) {
                        orders.add((Order) obj);
                    }
                }
            }

            // 设置响应头
            response.setContentType("text/csv");
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Content-Disposition", "attachment; filename=orders_export_" +
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".csv");

            // 写入CSV数据
            try (PrintWriter writer = response.getWriter()) {
                // 写入表头
                writer.write("\uFEFF"); // UTF-8 BOM
                writer.write("订单号,收货人,联系电话,订单金额,订单状态,支付状态,支付方式,下单时间,配送时间,收货地址,备注,取消原因,取消人,取消时间\r\n");

                // 写入数据行
                for (Order order : orders) {
                    writer.write(String.format("\"%s\",\"%s\",\"%s\",\"%.2f\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\"\r\n",
                            order.getOrderNumber(),
                            order.getRecipientName() != null ? order.getRecipientName() : "",
                            order.getRecipientPhone() != null ? order.getRecipientPhone() : "",
                            order.getTotalAmount() != null ? order.getTotalAmount().doubleValue() : 0.0,
                            order.getStatus() != null ? order.getStatus() : "",
                            order.getPaymentStatus() != null ? order.getPaymentStatus() : "",
                            order.getPaymentMethod() != null ? order.getPaymentMethod() : "",
                            order.getCreatedTime() != null ? order.getCreatedTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : "",
                            order.getDeliveryTime() != null ? order.getDeliveryTime() : "",
                            order.getShippingAddress() != null ? order.getShippingAddress() : "",
                            order.getNote() != null ? order.getNote().replace("\"", "\"\"") : "",
                            order.getCancelReason() != null ? order.getCancelReason().replace("\"", "\"\"") : "",
                            order.getCancelledBy() != null ? order.getCancelledBy().replace("\"", "\"\"") : "",
                            order.getCancelledTime() != null ? order.getCancelledTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : ""
                    ));
                }
            }

            logger.info("管理员 {} 导出订单，导出数量: {}", getCurrentAdmin(session).getUsername(), orders.size());

        } catch (Exception e) {
            logger.error("导出订单失败", e);
            response.sendError(500, "导出订单失败: " + e.getMessage());
        }
    }

    /**
     * 获取按时间范围的统计信息（扩展接口）
     */
    @GetMapping("/stats/range")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getOrderStatsByRange(
            @RequestParam(value = "type", required = false, defaultValue = "totalOrders") String type,
            @RequestParam(value = "range", required = false, defaultValue = "all") String range,
            HttpSession session) {

        if (!checkAdminPermission(session)) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "无权限访问");
            return ResponseEntity.status(403).body(response);
        }

        try {
            OrderStatsDTO stats = orderService.getOrderStatsByRange(type, range);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("stats", stats);

            logger.info("管理员 {} 查看时间范围统计 - 类型: {}, 范围: {}",
                    getCurrentAdmin(session).getUsername(), type, range);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("获取时间范围统计失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "获取统计信息失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 待发货订单管理页面
     */
    @GetMapping("/pending-shipment")
    public String pendingShipmentView(HttpSession session, Model model) {
        if (!checkAdminPermission(session)) {
            return "redirect:/login?role=admin&error=请以管理员身份登录";
        }

        User admin = getCurrentAdmin(session);
        model.addAttribute("admin", admin);
        return "admin/order-shipment";
    }

    /**
     * 管理员发货订单（带物流信息）
     */
    @PostMapping("/{orderId}/ship-with-info")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> shipOrderWithInfo(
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
            String shippingCompany = request.get("shippingCompany");
            String shippingNumber = request.get("shippingNumber");

            if (shippingCompany == null || shippingCompany.trim().isEmpty()) {
                throw new RuntimeException("请输入物流公司");
            }

            if (shippingNumber == null || shippingNumber.trim().isEmpty()) {
                throw new RuntimeException("请输入物流单号");
            }

            // 调用新的发货方法，带物流信息
            orderService.shipOrder(orderId, shippingCompany, shippingNumber);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单发货成功");

            logger.info("管理员 {} 发货订单成功，订单ID: {}, 物流公司: {}, 物流单号: {}",
                    getCurrentAdmin(session).getUsername(), orderId, shippingCompany, shippingNumber);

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
     * 获取待发货订单列表
     */
    @GetMapping("/pending-shipment/list")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getPendingShipmentOrdersList(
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
            Map<String, Object> orderData = orderService.getPendingShipmentOrders(page, size);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("orders", orderData.get("orders"));
            response.put("totalCount", orderData.get("totalCount"));
            response.put("totalPages", orderData.get("totalPages"));
            response.put("currentPage", page);
            response.put("pageSize", size);

            logger.info("管理员 {} 查看待发货订单列表，页码: {}, 大小: {}",
                    getCurrentAdmin(session).getUsername(), page, size);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("获取待发货订单列表失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "获取待发货订单列表失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 管理员发货订单（简化版，默认物流信息）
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
            // 调用发货方法，使用默认物流信息
            orderService.shipOrder(orderId, "默认快递", generateTrackingNumber());

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单发货成功");

            logger.info("管理员 {} 发货订单成功（简化版），订单ID: {}",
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
     * 生成物流单号
     */
    private String generateTrackingNumber() {
        return "EX" + System.currentTimeMillis() + String.format("%04d", new Random().nextInt(10000));
    }

}