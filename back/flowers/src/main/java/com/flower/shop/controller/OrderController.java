package com.flower.shop.controller;

import com.flower.shop.dto.*;
import com.flower.shop.entity.*;
import com.flower.shop.repository.FlowerRepository;
import com.flower.shop.repository.OrderRepository;
import com.flower.shop.service.CartService;
import com.flower.shop.service.OrderService;
import com.flower.shop.service.OrderValidationService;
import com.flower.shop.service.ReviewService;
import com.flower.shop.service.ReservationService;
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
@RequestMapping("/order")
public class OrderController {

    private static final Logger logger = LoggerFactory.getLogger(OrderController.class);

    @Autowired
    private OrderService orderService;

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private CartService cartService;

    @Autowired
    private FlowerRepository flowerRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderValidationService orderValidationService;

    @Autowired
    private ReservationService reservationService;

    /**
     * 订单列表页面 - 支持预订订单
     */
    @GetMapping("/list")
    public String orderList(@RequestParam(required = false) String status,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "10") int size,
                            HttpSession session,
                            Model model) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/user/login";
        }

        // 获取订单数据
        Map<String, Object> orderData = orderService.getUserOrdersWithPagination(user.getId(), status, page, size);

        // 获取订单统计
        Map<String, Long> stats = orderService.getUserOrderStats(user.getId());

        model.addAttribute("orders", orderData.get("orders"));
        model.addAttribute("totalCount", orderData.get("totalCount"));
        model.addAttribute("totalPages", orderData.get("totalPages"));
        model.addAttribute("currentPage", page);
        model.addAttribute("pageSize", size);
        model.addAttribute("status", status);
        model.addAttribute("stats", stats);

        logger.info("用户 {} 查看订单列表，状态: {}, 页码: {}, 大小: {}",
                user.getUsername(), status, page, size);
        logger.info("订单统计 - 总订单: {}, 待支付: {}, 待发货: {}, 已发货: {}, 已完成: {}, 已取消: {}, 预订: {}",
                stats.get("total"), stats.get("pending"), stats.get("paid"),
                stats.get("shipped"), stats.get("completed"), stats.get("cancelled"),
                stats.get("reserved"));

        return "order-list";
    }

    /**
     * 检查订单评价状态
     */
    @GetMapping("/{orderId}/review-status")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getReviewStatus(@PathVariable Long orderId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            boolean hasReviewed = reviewService.hasUserReviewedOrder(user.getId(), orderId);
            List<Review> reviews = reviewService.getReviewsByOrderId(orderId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("hasReviewed", hasReviewed);
            response.put("reviews", reviews);
            response.put("reviewCount", reviews.size());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("检查订单评价状态失败 - 订单ID: {}, 错误: {}", orderId, e.getMessage(), e);

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "检查评价状态失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 订单详情页面
     */
    @GetMapping("/detail/{id}")
    public String orderDetail(@PathVariable Long id, Model model, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/login";
        }

        try {
            Order order = orderService.getOrderDetail(id);

            // 添加调试信息
            logger.info("=== 订单详情调试 ===");
            logger.info("订单ID: {}, 订单号: {}", order.getId(), order.getOrderNumber());
            logger.info("主状态: {}", order.getStatus());
            logger.info("支付状态: {}", order.getPaymentStatus());
            logger.info("支付方式: {}", order.getPaymentMethod());

            if (!order.getUserId().equals(user.getId())) {
                return "redirect:/order/list";
            }

            // 获取预订记录
            List<Reservation> reservations = orderService.getReservationsByOrderId(id);

            // 修复预订单ID显示问题 - 如果预订单ID为空但有预订记录，重新生成
            if ((order.getPreorderId() == null || order.getPreorderId().isEmpty()) && !reservations.isEmpty()) {
                // 使用订单ID生成预订单ID
                String newPreorderId = "RES" + order.getId() + System.currentTimeMillis();
                order.setPreorderId(newPreorderId);
                logger.info("修复预订单ID显示 - 订单ID: {}, 新预订单ID: {}", id, newPreorderId);
            }

            // ★★★★ 获取订单的评价（包含图片） ★★★★
            List<Review> reviews = reviewService.getReviewsByOrderId(id);

            // 调试评价和图片信息
            logger.info("订单 {} 的评价记录数: {}", id, reviews.size());
            for (Review review : reviews) {
                logger.info("评价 ID: {}, 商品名: {}, 评分: {}, 图片数量: {}",
                        review.getId(), review.getFlowerName(), review.getRating(),
                        review.getImages() != null ? review.getImages().size() : 0);
                if (review.getImages() != null && !review.getImages().isEmpty()) {
                    for (int i = 0; i < review.getImages().size(); i++) {
                        logger.info("  图片 {}: {}", i + 1, review.getImages().get(i));
                    }
                }
            }

            // 检查预订单是否可以确认收货
            boolean canConfirmReceipt = true;
            if (orderService.isReservationOrder(order) && "已发货".equals(order.getStatus())) {
                canConfirmReceipt = orderService.canConfirmReservationOrder(order);
            }

            // 检查订单是否已评价
            boolean hasReviewed = reviewService.hasUserReviewedOrder(user.getId(), id);

            model.addAttribute("order", order);
            model.addAttribute("reviews", reviews);
            model.addAttribute("reservations", reservations);
            model.addAttribute("canConfirmReceipt", canConfirmReceipt);
            model.addAttribute("hasReviewed", hasReviewed);

            // 调试信息
            logger.info("订单详情 - 订单ID: {}, 预订单ID: {}, 备注: {}, 预订记录数: {}, 评价数: {}",
                    order.getId(), order.getPreorderId(), order.getNote(),
                    reservations.size(), reviews.size());

            return "order-detail";

        } catch (Exception e) {
            logger.error("获取订单详情失败: {}", e.getMessage(), e);
            return "redirect:/order/list";
        }
    }

    /**
     * 结算页面
     */
    @GetMapping("/checkout")
    public String checkoutPage(@RequestParam(required = false) Long orderId,
                               @RequestParam(required = false) String type,
                               @RequestParam(required = false) Long flowerId,
                               @RequestParam(required = false) Integer quantity,
                               Model model, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/user/login";
        }

        try {
            if (orderId != null && "existing".equals(type)) {
                Order order = orderService.getOrderDetail(orderId);
                if (!order.getUserId().equals(user.getId())) {
                    model.addAttribute("error", "无权访问此订单");
                    return "checkout";
                }
                model.addAttribute("order", order);
                model.addAttribute("checkoutType", "existing");
            } else if (flowerId != null && quantity != null && "direct".equals(type)) {
                model.addAttribute("flowerId", flowerId);
                model.addAttribute("quantity", quantity);
                model.addAttribute("checkoutType", "direct");
            } else {
                model.addAttribute("checkoutType", "cart");
            }

            model.addAttribute("user", user);
            return "checkout";

        } catch (Exception e) {
            logger.error("加载结算页面失败", e);
            model.addAttribute("error", "加载结算页面失败");
            return "checkout";
        }
    }

    /**
     * 从购物车创建订单
     */
    @PostMapping("/create-from-cart")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> createOrderFromCart(
            @RequestBody OrderRequest request, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Order order = orderService.createOrderFromCart(
                    user.getId(),
                    request.getShippingAddress(),
                    request.getRecipientName(),
                    request.getRecipientPhone(),
                    request.getNote(),
                    request.getNeedPay()
            );

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单创建成功");
            response.put("orderId", order.getId());
            response.put("orderNumber", order.getOrderNumber());
            response.put("preorderId", order.getPreorderId());

            logger.info("用户 {} 从购物车创建订单成功，订单号: {}, 预订单ID: {}",
                    user.getUsername(), order.getOrderNumber(), order.getPreorderId());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("从购物车创建订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 立即购买创建订单
     */
    @PostMapping("/create-direct")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> createDirectOrder(
            @RequestBody DirectOrderRequest request, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Order order = orderService.createDirectOrder(
                    user.getId(),
                    request.getFlowerId(),
                    request.getQuantity(),
                    request.getShippingAddress(),
                    request.getRecipientName(),
                    request.getRecipientPhone(),
                    request.getNote(),
                    request.getNeedPay()
            );

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单创建成功");
            response.put("orderId", order.getId());
            response.put("orderNumber", order.getOrderNumber());
            response.put("preorderId", order.getPreorderId());

            logger.info("用户 {} 立即购买创建订单成功，订单号: {}, 预订单ID: {}",
                    user.getUsername(), order.getOrderNumber(), order.getPreorderId());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("立即购买创建订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 支付订单
     */
    @PostMapping("/pay")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> payOrder(
            @RequestBody PayOrderRequest request, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            orderService.payOrder(request.getOrderId(), request.getPaymentMethod());

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "支付成功");

            logger.info("用户 {} 支付订单成功，订单ID: {}",
                    user.getUsername(), request.getOrderId());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("支付订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 支付成功页面
     */
    @GetMapping("/payment-success/{orderId}")
    public String paymentSuccess(@PathVariable Long orderId, Model model, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/user/login";
        }

        try {
            Order order = orderService.getOrderDetail(orderId);
            if (!order.getUserId().equals(user.getId())) {
                model.addAttribute("error", "无权访问此订单");
                return "payment-success";
            }
            model.addAttribute("order", order);

            logger.info("用户 {} 支付成功，订单号: {}",
                    user.getUsername(), order.getOrderNumber());

            return "payment-success";
        } catch (Exception e) {
            logger.error("加载支付成功页面失败", e);
            model.addAttribute("error", "订单不存在");
            return "payment-success";
        }
    }

    /**
     * 取消订单
     */
    @PostMapping("/cancel")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> cancelOrder(
            @RequestBody CancelOrderRequest request, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            orderService.cancelOrder(request.getOrderId());

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单取消成功");

            logger.info("用户 {} 取消订单，订单ID: {}",
                    user.getUsername(), request.getOrderId());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("取消订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 确认收货
     */
    @PostMapping("/complete")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> completeOrder(
            @RequestBody Map<String, Long> request, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Long orderId = request.get("orderId");
            Order order = orderService.getOrderDetail(orderId);

            if (!order.getUserId().equals(user.getId())) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "无权操作此订单");
                return ResponseEntity.status(403).body(response);
            }

            // 检查预订单是否可以确认收货
            if (orderService.isReservationOrder(order)) {
                if (!orderService.canConfirmReservationOrder(order)) {
                    Map<String, Object> response = new HashMap<>();
                    response.put("success", false);
                    response.put("message", "还未到配送时间，暂时无法确认收货");
                    return ResponseEntity.badRequest().body(response);
                }
            }

            // 关键修改：更新为中文状态 "已收货"
            orderService.updateOrderStatus(orderId, "已收货");

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "确认收货成功");

            logger.info("用户 {} 确认收货，订单ID: {}", user.getUsername(), orderId);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("确认收货失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }


    /**
     * 完成订单（从已收货到已完成）
     */
    @PostMapping("/completeOrder")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> markOrderCompleted(
            @RequestBody Map<String, Long> request, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Long orderId = request.get("orderId");
            Order order = orderService.getOrderDetail(orderId);

            if (!order.getUserId().equals(user.getId())) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "无权操作此订单");
                return ResponseEntity.status(403).body(response);
            }

            // 检查订单状态是否可以完成
            if (!"received".equalsIgnoreCase(order.getStatus())) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "只有已收货的订单可以完成");
                return ResponseEntity.badRequest().body(response);
            }

            // 从 received -> completed
            orderService.updateOrderStatus(orderId, "completed");

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单已完成");

            logger.info("用户 {} 完成订单，订单ID: {}",
                    user.getUsername(), orderId);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("完成订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 获取订单数据（用于结算页面）
     */
    @GetMapping("/detail-data/{orderId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getOrderDetailData(@PathVariable Long orderId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Order order = orderService.getOrderDetail(orderId);
            if (!order.getUserId().equals(user.getId())) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "无权访问此订单");
                return ResponseEntity.status(403).body(response);
            }

            // 创建安全的响应对象，包含完整的库存信息
            Map<String, Object> safeOrder = createSafeOrderResponseWithStock(order);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("order", safeOrder);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("获取订单数据失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 预订订单管理页面
     */
    @GetMapping("/reservations")
    public String reservationList(HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/user/login";
        }

        try {
            model.addAttribute("user", user);
            return "reservation-list";
        } catch (Exception e) {
            logger.error("获取预订列表失败", e);
            model.addAttribute("error", "获取预订列表失败");
            return "reservation-list";
        }
    }

    /**
     * 再来一单功能
     */
    @PostMapping("/reorder/{orderId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> reorder(@PathVariable Long orderId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Long userId = user.getId();

            Order originalOrder = orderService.getOrderById(orderId);
            if (originalOrder == null) {
                throw new RuntimeException("订单不存在");
            }

            if (!originalOrder.getUserId().equals(userId)) {
                throw new RuntimeException("无权操作此订单");
            }

            List<OrderItem> orderItems = orderService.getOrderItemsByOrderId(orderId);
            if (orderItems == null || orderItems.isEmpty()) {
                throw new RuntimeException("订单中没有商品");
            }

            int successCount = 0;
            int failCount = 0;
            for (OrderItem item : orderItems) {
                try {
                    cartService.addToCart(userId, item.getFlowerId(), item.getQuantity());
                    successCount++;
                } catch (Exception e) {
                    logger.warn("添加商品到购物车失败: {}, 错误: {}", item.getFlowerId(), e.getMessage());
                    failCount++;
                }
            }

            Map<String, Object> response = new HashMap<>();
            if (failCount == 0) {
                response.put("success", true);
                response.put("message", "所有商品已成功添加到购物车");
            } else if (successCount > 0) {
                response.put("success", true);
                response.put("message", successCount + "件商品添加到购物车成功，" + failCount + "件商品添加失败（可能库存不足）");
            } else {
                response.put("success", false);
                response.put("message", "所有商品添加失败，请检查商品库存");
            }

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("再来一单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 删除订单功能
     */
    @PostMapping("/delete/{orderId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> deleteOrder(@PathVariable Long orderId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Long userId = user.getId();
            orderService.deleteOrder(orderId, userId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单删除成功");

            logger.info("用户 {} 删除订单，订单ID: {}", user.getUsername(), orderId);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("删除订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 检查订单预订单ID状态
     */
    @GetMapping("/check-preorder/{orderId}")
    @ResponseBody
    public Map<String, Object> checkPreorderId(@PathVariable Long orderId, HttpSession session) {
        Map<String, Object> result = new HashMap<>();
        try {
            Order order = orderService.getOrderById(orderId);
            List<Reservation> reservations = orderService.getReservationsByOrderId(orderId);

            logger.info("🔍 检查订单 {} 的预订单ID状态:", orderId);
            logger.info("  订单预订单ID: {}", order.getPreorderId());
            logger.info("  订单备注: {}", order.getNote());
            logger.info("  预订记录数量: {}", reservations.size());

            for (Reservation res : reservations) {
                logger.info("  预订记录 {} - 订单ID: {}, 备注: {}", res.getId(), res.getOrderId(), res.getNote());
            }

            result.put("success", true);
            result.put("preorderId", order.getPreorderId());
            result.put("reservationCount", reservations.size());
            result.put("isReservationOrder", orderService.isReservationOrder(order));

        } catch (Exception e) {
            logger.error("检查预订单ID失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 评价预订订单的API
     */
    @PostMapping("/{orderId}/review-reservation")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> createReservationOrderReview(
            @PathVariable Long orderId,
            @RequestBody ReviewRequest request,
            HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            logger.info("用户 {} 评价预订订单，订单ID: {}", user.getUsername(), orderId);

            // 验证订单存在且属于该用户
            Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                    .orElseThrow(() -> new RuntimeException("订单不存在"));

            // ✅ 修复：允许预订订单评价
            if (!orderValidationService.canReviewOrder(order)) {
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("success", false);
                errorResponse.put("message", "订单无法评价");
                return ResponseEntity.badRequest().body(errorResponse);
            }

            // 检查是否已经评价过
            if (reviewService.hasUserReviewedOrder(user.getId(), orderId)) {
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("success", false);
                errorResponse.put("message", "订单已评价");
                return ResponseEntity.badRequest().body(errorResponse);
            }

            // 提交评价
            reviewService.submitReview(user.getId(), request);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "评价提交成功");

            logger.info("用户 {} 评价预订订单 {} 成功", user.getUsername(), orderId);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("评价预订订单失败: {}", e.getMessage());
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "评价失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 修复预订ID为null的问题
     */
    @PostMapping("/fix-reservation-ids")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> fixReservationIds(HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            // 调用服务修复预订ID
            reservationService.fixNullReservationIds();

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "预订ID修复完成");

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("修复预订ID失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "修复失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 创建安全的订单响应对象，包含库存信息
     */
    private Map<String, Object> createSafeOrderResponseWithStock(Order order) {
        Map<String, Object> safeOrder = new HashMap<>();
        safeOrder.put("id", order.getId());
        safeOrder.put("orderNumber", order.getOrderNumber());
        safeOrder.put("userId", order.getUserId());
        safeOrder.put("totalAmount", order.getTotalAmount());
        safeOrder.put("status", order.getStatus());
        safeOrder.put("paymentMethod", order.getPaymentMethod());
        safeOrder.put("paymentStatus", order.getPaymentStatus());
        safeOrder.put("shippingAddress", order.getShippingAddress());
        safeOrder.put("recipientName", order.getRecipientName());
        safeOrder.put("recipientPhone", order.getRecipientPhone());
        safeOrder.put("note", order.getNote());
        safeOrder.put("preorderId", order.getPreorderId());
        safeOrder.put("deliveryTime", order.getDeliveryTime());
        safeOrder.put("createdTime", order.getCreatedTime());
        safeOrder.put("updatedTime", order.getUpdatedTime());

        // 处理订单项，确保包含库存信息
        if (order.getOrderItems() != null) {
            List<Map<String, Object>> safeOrderItems = new java.util.ArrayList<>();
            for (OrderItem item : order.getOrderItems()) {
                Map<String, Object> safeItem = new HashMap<>();
                safeItem.put("id", item.getId());
                safeItem.put("flowerId", item.getFlowerId());
                safeItem.put("flowerName", item.getFlowerName());
                safeItem.put("flowerImage", item.getFlowerImage());
                safeItem.put("quantity", item.getQuantity());
                safeItem.put("unitPrice", item.getUnitPrice());
                safeItem.put("totalPrice", item.getTotalPrice());

                // 关键：获取实时库存信息
                try {
                    Flower flower = flowerRepository.findById(item.getFlowerId()).orElse(null);
                    if (flower != null) {
                        safeItem.put("stock", flower.getStock());
                        safeItem.put("flowerStock", flower.getStock()); // 双重保险
                    } else {
                        safeItem.put("stock", 0);
                        safeItem.put("flowerStock", 0);
                    }
                } catch (Exception e) {
                    logger.warn("获取商品库存失败: {}", item.getFlowerId(), e);
                    safeItem.put("stock", 0);
                    safeItem.put("flowerStock", 0);
                }

                safeOrderItems.add(safeItem);
            }
            safeOrder.put("orderItems", safeOrderItems);
        }

        return safeOrder;
    }

    @ModelAttribute
    public void addOrderServiceToModel(Model model) {
        model.addAttribute("orderService", orderService);
    }

    /**
     * 用户确认收货
     */
    @PostMapping("/receive")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> receiveOrder(
            @RequestBody Map<String, Object> request,
            HttpSession session) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Long orderId = Long.valueOf(request.get("orderId").toString());
            orderService.confirmReceipt(orderId, user.getId());

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "确认收货成功");

            return ResponseEntity.ok(response);

        } catch (RuntimeException e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "确认收货失败");
            return ResponseEntity.badRequest().body(response);
        }
    }

    // 评价订单详情页
    @GetMapping("/review/create/{orderId}")
    public String createReviewPage(@PathVariable Long orderId, Model model, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/user/login";
        }

        try {
            Order order = orderService.getOrderDetail(orderId);

            // 检查订单是否属于该用户
            if (!order.getUserId().equals(user.getId())) {
                return "redirect:/order/list";
            }

            // 检查订单状态是否可以评价
            if (!orderValidationService.canReviewOrder(order)) {
                return "redirect:/order/detail/" + orderId;
            }

            // 检查是否已经评价过
            if (reviewService.hasUserReviewedOrder(user.getId(), orderId)) {
                return "redirect:/order/detail/" + orderId;
            }

            model.addAttribute("order", order);
            model.addAttribute("orderId", orderId);

            return "review-create";

        } catch (Exception e) {
            logger.error("进入评价页面失败", e);
            return "redirect:/order/list";
        }
    }
}