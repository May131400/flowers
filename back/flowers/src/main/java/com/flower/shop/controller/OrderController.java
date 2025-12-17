package com.flower.shop.controller;

import com.flower.shop.dto.*;
import com.flower.shop.entity.*;
import com.flower.shop.repository.FlowerRepository;
import com.flower.shop.repository.OrderItemRepository;
import com.flower.shop.repository.OrderRepository;
import com.flower.shop.repository.ReviewImageRepository;
import com.flower.shop.service.*;
import groovy.util.logging.Slf4j;
import lombok.Getter;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.persistence.EntityNotFoundException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Controller
@RequestMapping("/order")
public class OrderController {

    private static final Logger logger = LoggerFactory.getLogger(OrderController.class);

    @Autowired
    private AddressService addressService;
    @Autowired
    private  FlowerService flowerService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private ReviewService reviewService;
    @Autowired
    private CartService cartService;
    @Autowired
    private OrderValidationService orderValidationService;
    @Autowired
    private ReservationService reservationService;
    @Autowired
    private SystemSettingService systemSettingService;

    @Autowired
    private FlowerRepository flowerRepository;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private ReviewImageRepository reviewImageRepository;
    @Autowired
    private OrderItemRepository orderItemRepository;
    // 文件上传目录
    private static final String UPLOAD_DIR = "uploads/reviews/";

//    辅助方法
    private boolean canConfirmReservationOrder(Order order) {
        return orderService.canConfirmReservationOrder(order);
    }


    /**
     * 订单列表页面 - 支持预订订单
     */
    @GetMapping("/list")
    public String orderList(@RequestParam(required = false) String status,
                            @RequestParam(required = false) Boolean isReservation,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "10") int size,
                            HttpSession session,
                            Model model) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/user/login";
        }

        // ✅ 修改：添加 isReservation 参数
        Map<String, Object> orderData = orderService.getUserOrdersWithPagination(
                user.getId(), status, isReservation, page, size);

        // 获取订单统计
        Map<String, Long> stats = orderService.getUserOrderStats(user.getId());

        model.addAttribute("orders", orderData.get("orders"));
        model.addAttribute("totalCount", orderData.get("totalCount"));
        model.addAttribute("totalPages", orderData.get("totalPages"));
        model.addAttribute("currentPage", page);
        model.addAttribute("pageSize", size);
        model.addAttribute("status", status);
        model.addAttribute("isReservation", isReservation); // 新增参数
        model.addAttribute("stats", stats);

        logger.info("用户 {} 查看订单列表，状态: {}, 是否预订: {}, 页码: {}, 大小: {}",
                user.getUsername(), status, isReservation, page, size);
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

            if (!order.getUserId().equals(user.getId())) {
                return "redirect:/order/list";
            }

            // ★★★★★ 增强状态判断逻辑 ★★★★★
            boolean showConfirmReceipt = false;
            String status = order.getStatus();

            if (status != null) {
                // 清理状态字符串
                status = status.trim()
                        .replaceAll("\\s+", " ")  // 替换多个空格为单个空格
                        .replaceAll("[\\u00A0\\u2007\\u202F]", " "); // 替换各种空格字符

                logger.info("🔍 清理后的订单状态: '{}' (原始: '{}')", status, order.getStatus());

                // 多种方式判断是否是已发货状态
                boolean isShippedStatus =
                        "已发货".equals(status) ||
                                "已发货".equals(status.trim()) ||
                                status.contains("发货") ||
                                status.equalsIgnoreCase("shipped") ||
                                status.toLowerCase().contains("shipped");

                logger.info("🔍 状态判断结果 - 是否是已发货状态: {}", isShippedStatus);

                // 额外的条件检查：只有已发货状态的订单才能显示确认收货
                if (isShippedStatus) {
                    // 排除不能确认收货的状态
                    boolean canConfirm = !"已收货".equals(status) &&
                            !"已完成".equals(status) &&
                            !"已取消".equals(status) &&
                            !"已评价".equals(status);

                    logger.info("🔍 是否可以确认收货: {}", canConfirm);
                    showConfirmReceipt = canConfirm;
                }
            }

            logger.info("💡 最终显示确认收货按钮: {} (订单ID: {}, 状态: {})", showConfirmReceipt, id, order.getStatus());

            // ★★★★★ 添加详细的状态日志 ★★★★★
            logger.info("📊 订单详情页面 - 订单ID: {}", id);
            logger.info("📊 订单状态原始值: '{}'", order.getStatus());
            logger.info("📊 订单状态长度: {}", order.getStatus().length());
            logger.info("📊 订单状态字符: {}", Arrays.toString(order.getStatus().toCharArray()));
            logger.info("📊 是否等于'已发货': {}", "已发货".equals(order.getStatus()));
            logger.info("📊 使用equals比较: {}", order.getStatus().equals("已发货"));
            logger.info("📊 使用contains检查: {}", order.getStatus().contains("发货"));

            // 检查是否有隐藏字符
            if (!"已发货".equals(order.getStatus())) {
                logger.warn("⚠️ 状态不匹配！期望: '已发货'，实际: '{}'", order.getStatus());
                logger.warn("⚠️ 尝试去除空格后比较: '{}'", order.getStatus().trim());
            }

            // 获取预订记录
            List<Reservation> reservations = orderService.getReservationsByOrderId(id);

            // ★★★★ 修改：获取去重后的评价（只显示第一个评价）
            List<Review> allReviews = reviewService.getReviewsByOrderId(id);
            List<Review> displayedReviews = new ArrayList<>();

            if (allReviews != null && !allReviews.isEmpty()) {
                // 只取第一个评价用于显示（因为是整体评价，所有商品评价内容相同）
                Review firstReview = allReviews.get(0);

                // ★★★★ 修复：手动加载图片URL
                if (firstReview.getImages() == null || firstReview.getImages().isEmpty()) {
                    // 修复：使用正确的变量名 reviewImageRepository
                    List<ReviewImage> reviewImages = reviewImageRepository.findByReviewId(firstReview.getId());
                    if (reviewImages != null && !reviewImages.isEmpty()) {
                        List<String> imageUrls = new ArrayList<>();
                        for (ReviewImage image : reviewImages) {
                            imageUrls.add(image.getImageUrl());
                        }
                        firstReview.setImages(imageUrls);
                        logger.info("📸 手动为评价 {} 加载 {} 张图片", firstReview.getId(), imageUrls.size());
                    }
                } else {
                    logger.info("📸 评价 {} 已有 {} 张图片", firstReview.getId(), firstReview.getImages().size());
                }

                // 设置商品名称列表（合并所有商品）
                List<String> allFlowerNames = new ArrayList<>();
                for (Review review : allReviews) {
                    if (review.getFlowerName() != null && !allFlowerNames.contains(review.getFlowerName())) {
                        allFlowerNames.add(review.getFlowerName());
                    }
                }

                // 创建一个新的合并显示的Review对象
                Review combinedReview = new Review();
                combinedReview.setId(firstReview.getId());
                combinedReview.setRating(firstReview.getRating());
                combinedReview.setContent(firstReview.getContent());
                combinedReview.setImages(firstReview.getImages());
                combinedReview.setCreatedTime(firstReview.getCreatedTime());
                combinedReview.setUpdatedTime(firstReview.getUpdatedTime());

                // 设置合并的商品名称（用逗号分隔）
                if (!allFlowerNames.isEmpty()) {
                    combinedReview.setFlowerName(String.join("、", allFlowerNames));
                } else {
                    combinedReview.setFlowerName(firstReview.getFlowerName());
                }

                // 设置标记信息
                combinedReview.setCombinedDisplay(true);
                combinedReview.setTotalItems(allReviews.size());

                displayedReviews.add(combinedReview);
                logger.info("🔄 合并显示评价 - 订单ID: {}, 原评价数: {}, 合并后: 1, 包含商品: {}",
                        id, allReviews.size(), combinedReview.getFlowerName());
            }

            // 检查订单是否已评价
            boolean hasReviewed = reviewService.hasUserReviewedOrder(user.getId(), id);

            logger.info("📋 订单详情页面 - 订单ID: {}, 状态: {}, 显示评价数量: {}, 显示确认收货: {}, 已评价: {}",
                    id, order.getStatus(), displayedReviews.size(), showConfirmReceipt, hasReviewed);

            model.addAttribute("order", order);
            model.addAttribute("reviews", displayedReviews); // 使用去重后的评价
            model.addAttribute("reservations", reservations);
            model.addAttribute("showConfirmReceipt", showConfirmReceipt); // 添加新的属性
            model.addAttribute("hasReviewed", hasReviewed);

            return "order-detail";

        } catch (Exception e) {
            logger.error("获取订单详情失败", e);
            return "redirect:/order/list";
        }
    }

    /**
     * 结算页面
     */
    @GetMapping("/checkout")
    public String checkoutPage(@RequestParam(required = false) Long orderId,
                               @RequestParam(required = false) String type,
                               @RequestParam(required = false) String flowerIds,
                               @RequestParam(required = false) Long flowerId,
                               @RequestParam(required = false) Integer quantity,
                               Model model, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/user/login";
        }

        try {
            if ("cart".equals(type) && flowerIds != null && !flowerIds.isEmpty()) {
                // 从购物车结算 - 解析商品ID
                String[] idArray = flowerIds.split(",");
                List<CartItem> cartItems = new ArrayList<>();
                BigDecimal totalAmount = BigDecimal.ZERO;

                for (String idStr : idArray) {
                    try {
                        Long flowerIdLong = Long.parseLong(idStr.trim());
                        // 从购物车获取商品信息
                        CartItem cartItem = cartService.getCartItemByFlowerId(user.getId(), flowerIdLong);
                        if (cartItem != null) {
                            // 这里cartService应该已经设置了flowerName和imageUrl
                            cartItems.add(cartItem);
                            totalAmount = totalAmount.add(cartItem.getTotalPrice());
                        }
                    } catch (Exception e) {
                        logger.warn("解析商品ID失败: {}", idStr, e);
                    }
                }

                if (!cartItems.isEmpty()) {
                    model.addAttribute("cartItems", cartItems);
                    model.addAttribute("totalAmount", totalAmount);
                    model.addAttribute("checkoutType", "cart");
                } else {
                    return "redirect:/cart";
                }
            }
            else if (orderId != null && "existing".equals(type)) {
                // 现有订单支付
                Order order = orderService.getOrderDetail(orderId);
                if (!order.getUserId().equals(user.getId())) {
                    model.addAttribute("error", "无权访问此订单");
                    return "checkout";
                }
                model.addAttribute("order", order);
                model.addAttribute("checkoutType", "existing");
            }
            else if (flowerId != null && quantity != null && "direct".equals(type)) {
                // 立即购买 - 关键修复：查询商品信息
                Flower flower = flowerRepository.findById(flowerId).orElse(null);
                if (flower == null) {
                    model.addAttribute("error", "商品不存在");
                    return "checkout";
                }

                // 调试日志：查看Flower对象的信息
                logger.info("🔍 DEBUG 立即购买 - Flower对象信息:");
                logger.info("  商品ID: {}", flowerId);
                logger.info("  商品名称: {}", flower.getName());
                logger.info("  图片URL: {}", flower.getImageUrl());
                logger.info("  图片URL是否为空: {}", flower.getImageUrl() == null || flower.getImageUrl().isEmpty());
                logger.info("  价格: {}", flower.getPrice());
                logger.info("  库存: {}", flower.getStock());

                // 创建一个临时的CartItem对象用于显示
                CartItem cartItem = new CartItem();
                cartItem.setFlowerId(flowerId);
                cartItem.setFlowerName(flower.getName());
                cartItem.setImageUrl(flower.getImageUrl()); // 设置图片URL
                cartItem.setQuantity(quantity);

                // 调试日志：查看CartItem设置情况
                logger.info("🔍 DEBUG CartItem设置情况:");
                logger.info("  flowerName设置: {}", cartItem.getFlowerName());
                logger.info("  imageUrl设置: {}", cartItem.getImageUrl());

                // 关键修复：处理Double到BigDecimal的转换
                BigDecimal unitPrice = BigDecimal.valueOf(flower.getPrice());
                cartItem.setUnitPrice(unitPrice);

                // 计算总价
                BigDecimal totalPrice = unitPrice.multiply(BigDecimal.valueOf(quantity));
                cartItem.setTotalPrice(totalPrice);

                cartItem.setStock(flower.getStock());

                List<CartItem> directItems = Collections.singletonList(cartItem);
                BigDecimal totalAmount = totalPrice; // 因为只有一个商品

                // 调试日志：查看最终传递给模板的数据
                logger.info("🔍 DEBUG 传递给模板的数据:");
                logger.info("  cartItems数量: {}", directItems.size());
                logger.info("  cartItems第一个元素的imageUrl: {}", directItems.get(0).getImageUrl());
                logger.info("  总金额: {}", totalAmount);

                model.addAttribute("cartItems", directItems);
                model.addAttribute("totalAmount", totalAmount);
                model.addAttribute("checkoutType", "direct");
                model.addAttribute("flowerId", flowerId);
                model.addAttribute("quantity", quantity);

                logger.info("立即购买结算 - 商品ID: {}, 名称: {}, 图片: {}, 数量: {}, 总价: {}",
                        flowerId, flower.getName(), flower.getImageUrl(), quantity, totalAmount);

                return "checkout";
            }

            model.addAttribute("user", user);

            // 获取收货地址
            List<Address> addresses = addressService.getUserAddresses(user.getId());
            model.addAttribute("addresses", addresses);

            // 获取支付方式
            Map<String, Boolean> paymentMethods = getEnabledPaymentMethods();
            model.addAttribute("paymentMethods", paymentMethods);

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
            // 1. 验证支付方式
            String paymentMethod = request.getPaymentMethod();
            if (paymentMethod == null || paymentMethod.trim().isEmpty()) {
                paymentMethod = "wechatPay"; // 设置默认支付方式
            }

            if (!isPaymentMethodEnabled(paymentMethod)) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "该支付方式暂不可用");
                return ResponseEntity.badRequest().body(response);
            }

            // 2. 直接从购物车获取选中商品
            List<CartItem> selectedItems = cartService.getSelectedCartItems(user.getId());
            if (selectedItems.isEmpty()) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "请先选择要购买的商品");
                return ResponseEntity.badRequest().body(response);
            }

            // 3. 调用原有的订单服务创建订单
            Order order = orderService.createOrderFromCart(
                    user.getId(),
                    request.getShippingAddress(),
                    request.getRecipientName(),
                    request.getRecipientPhone(),
                    request.getNote(),
                    request.getNeedPay() != null ? request.getNeedPay() : true,
                    paymentMethod
            );

            // 4. 从购物车删除已结算的商品 - 关键修复！
            for (CartItem cartItem : selectedItems) {
                try {
                    // 修复：使用正确的方法名 removeItem，而不是 removeFromCart
                    cartService.removeItem(user.getId(), cartItem.getFlowerId());
                    logger.info("✅ 从购物车删除商品成功 - 用户ID: {}, 商品ID: {}", user.getId(), cartItem.getFlowerId());
                } catch (Exception e) {
                    logger.warn("⚠️ 删除购物车商品失败 - 商品ID: {}, 错误: {}", cartItem.getFlowerId(), e.getMessage());
                    // 继续删除其他商品，不中断流程
                }
            }

            // 5. 返回成功响应
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单创建成功");
            response.put("orderId", order.getId());
            response.put("orderNumber", order.getOrderNumber());

            logger.info("✅ 用户 {} 从购物车创建订单成功，订单号: {}，已从购物车删除 {} 件商品",
                    user.getUsername(), order.getOrderNumber(), selectedItems.size());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("❌ 从购物车创建订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    // 生成订单号的方法
    private String generateOrderNumber() {
        return "ORD" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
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
            // 验证支付方式是否启用
            if (request.getPaymentMethod() != null) {
                if (!isPaymentMethodEnabled(request.getPaymentMethod())) {
                    Map<String, Object> response = new HashMap<>();
                    response.put("success", false);
                    response.put("message", "该支付方式暂不可用");
                    return ResponseEntity.badRequest().body(response);
                }
            }

            // 方法签名
            Order order = orderService.createDirectOrder(
                    user.getId(),
                    request.getFlowerId(),
                    request.getQuantity(),
                    request.getShippingAddress(),
                    request.getRecipientName(),
                    request.getRecipientPhone(),
                    request.getNote(),
                    request.getNeedPay() != null ? request.getNeedPay() : true,
                    request.getPaymentMethod()
            );

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单创建成功");
            response.put("orderId", order.getId());
            response.put("orderNumber", order.getOrderNumber());
            response.put("preorderId", order.getPreorderId());
            response.put("paymentMethod", request.getPaymentMethod());

            logger.info("用户 {} 立即购买创建订单成功，订单号: {}, 支付方式: {}",
                    user.getUsername(), order.getOrderNumber(), request.getPaymentMethod());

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
            @RequestBody PayOrderRequest request,
            HttpSession session) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Long orderId = request.getOrderId();
            String paymentMethod = request.getPaymentMethod();

            logger.info("💰 模拟支付 - 用户: {}, 订单ID: {}, 支付方式: {}",
                    user.getUsername(), orderId, paymentMethod);

            // 1. 检查支付方式是否启用（未启用就提示不可用）
            if (!isPaymentMethodEnabled(paymentMethod)) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "该支付方式暂不可用");
                return ResponseEntity.badRequest().body(response);
            }

            // 2. 获取订单信息
            Order order = orderRepository.findById(orderId)
                    .orElseThrow(() -> new RuntimeException("订单不存在"));

            // 3. 检查订单状态
            if (!"待支付".equals(order.getStatus())) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "订单当前状态无法支付，状态：" + order.getStatus());
                return ResponseEntity.badRequest().body(response);
            }

            // 4. 模拟支付成功
            order.setStatus("已支付");
            order.setPaymentMethod(getPaymentMethodName(paymentMethod));
            order.setPaymentStatus("已支付");
            order.setUpdatedTime(LocalDateTime.now());
            orderRepository.save(order);

            logger.info("✅ 模拟支付成功 - 订单号: {}, 支付方式: {}",
                    order.getOrderNumber(), paymentMethod);

            // 5. 返回成功响应
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "支付成功");
            response.put("orderId", orderId);
            response.put("orderNumber", order.getOrderNumber());
            response.put("status", order.getStatus());
            response.put("paymentMethod", paymentMethod);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("❌ 支付失败: {}", e.getMessage(), e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 处理Q币支付
     */
    private Map<String, Object> handleQcoinPayment(Order order) {
        try {
            logger.info("🎮 处理Q币支付模拟 - 订单号: {}, 金额: {}",
                    order.getOrderNumber(), order.getTotalAmount());

            // 1. 模拟支付处理时间（用户体验更真实）
            Thread.sleep(800); // 延迟0.8秒模拟支付处理

            // 2. 生成模拟交易号
            String transactionId = "QCOIN_" + order.getId() + "_" + System.currentTimeMillis();

            // 3. 记录支付日志
            logger.info("✅ Q币支付成功 - 订单ID: {}, 交易号: {}, 金额: {}",
                    order.getId(), transactionId, order.getTotalAmount());

            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("message", "Q币支付成功");
            result.put("transactionId", transactionId);
            result.put("isMock", true);
            result.put("paymentMethod", "qcoin");

            return result;

        } catch (InterruptedException e) {
            logger.warn("Q币支付模拟延迟被中断", e);
            Thread.currentThread().interrupt();

            // 即使中断也返回成功，因为是模拟支付
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("message", "Q币支付成功");
            result.put("transactionId", "QCOIN_" + order.getId() + "_" + System.currentTimeMillis());
            result.put("isMock", true);
            result.put("paymentMethod", "qcoin");

            return result;
        }
    }

    /**
     * 处理其他支付方式
     */
    private Map<String, Object> handleOtherPayment(Order order, String paymentMethod) {
        try {
            logger.info("处理{}支付 - 订单ID: {}", getPaymentMethodName(paymentMethod), order.getId());

            // 调用原有的支付服务
            orderService.payOrder(order.getId(), paymentMethod);

            // 重新获取订单信息
            order = orderRepository.findById(order.getId())
                    .orElseThrow(() -> new RuntimeException("订单重新加载失败"));

            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("message", getPaymentMethodName(paymentMethod) + "支付成功");
            result.put("transactionId", "N/A"); // 简化处理，不需要交易号
            result.put("isMock", false);
            result.put("paymentMethod", paymentMethod);

            logger.info("✅ {}支付成功 - 订单ID: {}",
                    getPaymentMethodName(paymentMethod), order.getId());

            return result;

        } catch (Exception e) {
            logger.error("❌ {}支付失败 - 订单ID: {}, 错误: {}",
                    getPaymentMethodName(paymentMethod), order.getId(), e.getMessage(), e);
            throw new RuntimeException(getPaymentMethodName(paymentMethod) + "支付失败: " + e.getMessage());
        }
    }

    /**
     * 更新订单支付状态
     */
    private void updateOrderPaymentStatus(Order order, String paymentMethod, Map<String, Object> paymentResult) {
        try {
            boolean isQcoin = "qcoin".equals(paymentMethod) || "qqCoin".equals(paymentMethod);

            if (isQcoin) {
                // Q币支付需要手动更新状态
                // 1. 更新订单状态为已支付
                order.setStatus("已支付");
                order.setPaymentMethod("Q币支付");
                order.setPaymentStatus("已支付");

                // 2. 更新时间
                order.setUpdatedTime(LocalDateTime.now());

                // 3. 保存订单
                orderRepository.save(order);

                logger.info("✅ Q币支付状态更新完成 - 订单ID: {}, 状态: 已支付",
                        order.getId());
            }

        } catch (Exception e) {
            logger.error("❌ 更新订单支付状态失败 - 订单ID: {}, 错误: {}",
                    order.getId(), e.getMessage(), e);
        }
    }

    /**
     * 获取支付方式中文名称
     */
    private String getPaymentMethodName(String paymentMethod) {
        if (paymentMethod == null) return "未知";

        switch (paymentMethod.toLowerCase()) {
            case "wechat":
            case "wechatpay":
                return "微信支付";
            case "alipay":
                return "支付宝";
            case "bank":
            case "bankcard":
                return "银行卡支付";
            case "cod":
                return "货到付款";
            case "qcoin":
            case "qqcoin":
                return "Q币支付";
            default:
                return paymentMethod;
        }
    }

    /**
     * 支付现有订单 - 详情页直接支付
     */
    @PostMapping("/pay-existing")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> payExistingOrder(
            @RequestBody PayOrderRequest request,
            HttpSession session) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            logger.info("详情页直接支付 - 用户: {}, 订单ID: {}, 支付方式: {}",
                    user.getUsername(), request.getOrderId(), request.getPaymentMethod());

            // 直接调用payOrder方法
            return payOrder(request, session);

        } catch (Exception e) {
            logger.error("详情页支付失败: {}", e.getMessage(), e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "支付失败: " + e.getMessage());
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

    // 获取当前用户的方法
    private User getCurrentUser() {
        return null; // 先返回null，实际使用时需要具体实现
    }

    /**
     * 新增：单独取消预订订单的API
     */
    @PostMapping("/reservation/{orderId}/cancel")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> cancelReservationOrder(
            @PathVariable Long orderId,
            @RequestBody(required = false) Map<String, String> request,
            HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            String cancelReason = "用户取消";
            if (request != null && request.containsKey("cancelReason")) {
                cancelReason = request.get("cancelReason");
            }

            logger.info("用户 {} 取消预订订单 - 订单ID: {}, 原因: {}",
                    user.getUsername(), orderId, cancelReason);

            // 使用两个参数的方法（OrderService中需要添加这个方法）
            boolean result = orderService.cancelOrder(orderId, cancelReason);

            Map<String, Object> response = new HashMap<>();
            response.put("success", result);
            response.put("message", result ? "预订订单取消成功" : "预订订单取消失败");

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("取消预订订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 确认收货 - 修复版本，支持预订订单的精确时间判断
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
            logger.info("📦 用户 {} 尝试确认收货 - 订单ID: {}", user.getUsername(), orderId);

            Order order = orderService.getOrderDetail(orderId);

            if (!order.getUserId().equals(user.getId())) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "无权操作此订单");
                return ResponseEntity.status(403).body(response);
            }

            // ✅ 修复：直接调用void方法，不要尝试获取返回值
            orderService.confirmReceipt(orderId, user.getId());

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "确认收货成功");

            logger.info("✅ 用户 {} 确认收货成功，订单ID: {}", user.getUsername(), orderId);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("❌ 确认收货失败", e);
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
            if (!"已收货".equalsIgnoreCase(order.getStatus())) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "只有已收货的订单可以完成");
                return ResponseEntity.badRequest().body(response);
            }

            // 从 已收货 -> 已完成
            orderService.updateOrderStatus(orderId, "已完成");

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
            // 修复：如果deleteOrder返回void，直接调用即可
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

            // 修复1：这里不能将void方法赋值给boolean变量
            // 原来的代码可能是：boolean result = orderService.confirmReceipt(orderId, user.getId());
            // 应该改为：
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
            // 修复2：这里需要将boolean结果存储在变量中
            boolean canReview = orderValidationService.canReviewOrder(order);
            if (!canReview) {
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

    /**
     * 修复订单状态
     */
    @PostMapping("/fix-order-status/{orderId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> fixOrderStatus(@PathVariable Long orderId, HttpSession session) {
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
                response.put("message", "无权操作此订单");
                return ResponseEntity.status(403).body(response);
            }

            logger.info("🔧 手动修复订单状态 - 订单ID: {}, 原状态: {}", orderId, order.getStatus());

            // 对于预订订单进行详细状态检查
            if (orderService.isReservationOrder(order)) {
                List<Reservation> reservations = orderService.getReservationsByOrderId(orderId);
                if (!reservations.isEmpty()) {
                    Reservation reservation = reservations.get(0);

                    logger.info("📅 预订信息 - 日期: {}, 时间: {}, 状态: {}",
                            reservation.getReservationDate(),
                            reservation.getReservationTime(),
                            reservation.getStatus());

                    // 检查是否应该自动更新为"已发货"状态
                    boolean shouldBeShipped = false;
                    try {
                        String timeStr = reservation.getReservationDate() + " " + reservation.getReservationTime();
                        String[] parts = timeStr.split(" ");
                        if (parts.length == 2 && parts[1].contains("-")) {
                            String startTimeStr = parts[1].split("-")[0];
                            LocalDateTime deliveryStartTime = LocalDateTime.of(
                                    reservation.getReservationDate(),
                                    LocalTime.parse(startTimeStr)
                            );
                            LocalDateTime now = LocalDateTime.now();

                            // 如果当前时间在配送时间内或已过配送时间，且订单状态是"已支付"
                            if (now.isAfter(deliveryStartTime) || now.isEqual(deliveryStartTime)) {
                                if ("已支付".equals(order.getStatus())) {
                                    shouldBeShipped = true;
                                    logger.info("🚚 订单应该自动更新为已发货状态");
                                }
                            }
                        }
                    } catch (Exception e) {
                        logger.warn("时间解析失败", e);
                    }

                    if (shouldBeShipped) {
                        // 修复3：这里直接调用void方法，不要尝试获取返回值
                        orderService.updateOrderStatus(orderId, "已发货");
                        logger.info("✅ 订单状态已更新为: 已发货");
                    }
                }
            }

            // 重新获取订单信息
            order = orderService.getOrderDetail(orderId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "订单状态修复完成");
            response.put("orderStatus", order.getStatus());
            response.put("timestamp", LocalDateTime.now());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("❌ 修复订单状态失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 修改预订订单配送时间
     */
    @PostMapping("/update-delivery-time")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updateDeliveryTime(
            @RequestBody Map<String, String> params,
            HttpSession session) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            String orderIdStr = params.get("orderId");
            String deliveryDate = params.get("deliveryDate");
            String deliveryTime = params.get("deliveryTime");

            if (orderIdStr == null || deliveryDate == null || deliveryTime == null) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "参数不完整");
                return ResponseEntity.badRequest().body(response);
            }

            Long orderId = Long.parseLong(orderIdStr);

            logger.info("🔄 修改配送时间请求 - 用户: {}, 订单ID: {}, 日期: {}, 时间: {}",
                    user.getUsername(), orderId, deliveryDate, deliveryTime);

            // 获取订单
            Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                    .orElseThrow(() -> new RuntimeException("订单不存在或无权操作"));

            // 验证订单状态（只有待支付和已支付可以修改）
            String status = order.getStatus();
            if (!"待支付".equals(status) && !"已支付".equals(status)) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "当前订单状态不能修改配送时间，状态：" + status);
                return ResponseEntity.badRequest().body(response);
            }

            // 验证是否为预订订单
            String note = order.getNote();
            if (note == null || !note.contains("预订订单")) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "只有预订订单可以修改配送时间");
                return ResponseEntity.badRequest().body(response);
            }

            // 验证新日期是否有效
            LocalDate newDate = LocalDate.parse(deliveryDate);
            LocalDate today = LocalDate.now();
            if (newDate.isBefore(today)) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "不能选择过去的日期");
                return ResponseEntity.badRequest().body(response);
            }

            // 验证时间格式
            if (!deliveryTime.matches("\\d{2}:\\d{2}-\\d{2}:\\d{2}")) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "时间格式不正确，应为：HH:mm-HH:mm");
                return ResponseEntity.badRequest().body(response);
            }

            // 检查时间范围是否在08:00-20:00之间
            String[] timeParts = deliveryTime.split("-");
            LocalTime startTime = LocalTime.parse(timeParts[0]);
            LocalTime endTime = LocalTime.parse(timeParts[1]);

            if (startTime.isBefore(LocalTime.of(8, 0)) || endTime.isAfter(LocalTime.of(20, 0))) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "配送时间必须在08:00-20:00之间");
                return ResponseEntity.badRequest().body(response);
            }

            if (!startTime.isBefore(endTime)) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "结束时间必须晚于开始时间");
                return ResponseEntity.badRequest().body(response);
            }

            // 检查是否允许修改（提前3小时规则）
            List<Reservation> reservations = orderService.getReservationsByOrderId(orderId);
            if (!reservations.isEmpty()) {
                Reservation reservation = reservations.get(0);
                LocalDate currentDate = reservation.getReservationDate();
                String currentTime = reservation.getReservationTime();

                if (currentDate != null && currentTime != null && currentTime.contains("-")) {
                    try {
                        String currentStartTime = currentTime.split("-")[0];
                        LocalDateTime currentDeliveryTime = LocalDateTime.of(currentDate, LocalTime.parse(currentStartTime));
                        LocalDateTime threeHoursBefore = currentDeliveryTime.minusHours(3);
                        LocalDateTime now = LocalDateTime.now();

                        logger.info("⏰ 检查修改时间限制 - 当前配送时间: {}, 3小时前: {}, 现在: {}",
                                currentDeliveryTime, threeHoursBefore, now);

                        if (now.isAfter(threeHoursBefore)) {
                            long minutesLate = java.time.Duration.between(threeHoursBefore, now).toMinutes();
                            Map<String, Object> response = new HashMap<>();
                            response.put("success", false);
                            response.put("message", String.format("距离配送时间不足3小时（已超过 %d 分钟），无法修改", minutesLate));
                            return ResponseEntity.badRequest().body(response);
                        }
                    } catch (Exception e) {
                        logger.warn("解析当前配送时间失败", e);
                        // 如果解析失败，继续执行
                    }
                }
            }

            // 更新预订记录的配送时间
            boolean updated = false;
            for (Reservation reservation : reservations) {
                reservation.setReservationDate(newDate);
                reservation.setReservationTime(deliveryTime);

                // 更新备注信息
                String newNote = "预订订单 - " + deliveryDate + " " + deliveryTime;
                if (order.getPreorderId() != null && !order.getPreorderId().isEmpty()) {
                    newNote += " | 预订ID: " + order.getPreorderId();
                }
                reservation.setNote(newNote);

                // 保存预订记录
                orderService.updateReservation(reservation);
                updated = true;

                logger.info("📅 更新预订记录配送时间 - 预订ID: {}, 新日期: {}, 新时间: {}",
                        reservation.getId(), deliveryDate, deliveryTime);
            }

            // 更新订单备注
            String newOrderNote = "预订订单 - " + deliveryDate + " " + deliveryTime;
            if (order.getPreorderId() != null && !order.getPreorderId().isEmpty()) {
                newOrderNote += " | 预订ID: " + order.getPreorderId();
            }
            order.setNote(newOrderNote);
            order.setDeliveryTime(deliveryDate + " " + deliveryTime);

            // 保存订单更新
            orderRepository.save(order);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "配送时间修改成功");
            response.put("newDeliveryDate", deliveryDate);
            response.put("newDeliveryTime", deliveryTime);
            response.put("newNote", newOrderNote);

            logger.info("✅ 配送时间修改成功 - 订单ID: {}, 新时间: {} {}", orderId, deliveryDate, deliveryTime);

            return ResponseEntity.ok(response);

        } catch (RuntimeException e) {
            logger.error("❌ 修改配送时间失败: {}", e.getMessage());
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        } catch (Exception e) {
            logger.error("❌ 修改配送时间异常: {}", e.getMessage(), e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "修改失败，请稍后重试");
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 检查是否可以修改配送时间
     */
    @PostMapping("/check-modify-time/{orderId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> checkModifyTime(
            @PathVariable Long orderId,
            @RequestBody Map<String, String> request,
            HttpSession session) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                    .orElseThrow(() -> new RuntimeException("订单不存在或无权操作"));

            String currentTimeStr = request.get("currentTime");

            // 解析当前配送时间
            LocalDateTime currentDeliveryTime = null;
            if (currentTimeStr != null && !currentTimeStr.isEmpty()) {
                try {
                    String[] parts = currentTimeStr.split(" ");
                    if (parts.length == 2) {
                        String dateStr = parts[0];
                        String timeStr = parts[1];
                        String startTime = timeStr.split("-")[0];

                        LocalDate date = LocalDate.parse(dateStr);
                        LocalTime time = LocalTime.parse(startTime);
                        currentDeliveryTime = LocalDateTime.of(date, time);

                        logger.info("📅 当前配送时间解析成功: {} -> {}", currentTimeStr, currentDeliveryTime);
                    }
                } catch (Exception e) {
                    logger.warn("解析配送时间失败: {}", currentTimeStr, e);
                }
            }

            boolean canModify = false;
            String message = "";
            String buttonText = "修改时间";

            // 检查订单状态
            String status = order.getStatus();
            logger.info("🔍 检查修改时间 - 订单ID: {}, 状态: {}", orderId, status);

            if (!"待支付".equals(status) && !"已支付".equals(status)) {
                message = "当前订单状态无法修改配送时间";
                buttonText = "无法修改";
            } else if (currentDeliveryTime != null) {
                LocalDateTime now = LocalDateTime.now();
                LocalDateTime threeHoursBefore = currentDeliveryTime.minusHours(3);

                logger.info("⏰ 时间比较 - 现在: {}, 3小时前: {}, 配送时间: {}",
                        now, threeHoursBefore, currentDeliveryTime);

                if (now.isAfter(threeHoursBefore)) {
                    long minutesLate = java.time.Duration.between(threeHoursBefore, now).toMinutes();
                    message = String.format("距离配送时间不足3小时（已超过 %d 分钟），无法修改配送时间", minutesLate);
                    buttonText = "无法修改";
                } else {
                    canModify = true;
                    long minutesLeft = java.time.Duration.between(now, threeHoursBefore).toMinutes();
                    long hours = minutesLeft / 60;
                    long minutes = minutesLeft % 60;
                    message = String.format("可以修改配送时间，距离配送时间还有%d小时%d分钟", hours, minutes);
                    buttonText = "修改时间";
                }
            } else {
                message = "无法获取当前配送时间";
                buttonText = "修改时间";
            }

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("canModify", canModify);
            response.put("message", message);
            response.put("buttonText", buttonText);
            response.put("orderStatus", status);
            response.put("currentTime", currentTimeStr);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("❌ 检查修改时间失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "检查失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 检查时间限制
     */
    @GetMapping("/check-time-limit/{orderId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> checkTimeLimit(@PathVariable Long orderId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                    .orElseThrow(() -> new RuntimeException("订单不存在或无权操作"));

            boolean canModify = false;
            String message = "";
            String buttonText = "修改时间";

            // 检查订单状态
            String status = order.getStatus();
            logger.info("⏱️ 检查时间限制 - 订单ID: {}, 状态: {}", orderId, status);

            if (!"待支付".equals(status) && !"已支付".equals(status)) {
                message = "当前订单状态无法修改配送时间";
                buttonText = "无法修改";
            } else {
                // 检查是否是预订订单
                if (orderService.isReservationOrder(order)) {
                    List<Reservation> reservations = orderService.getReservationsByOrderId(orderId);
                    if (!reservations.isEmpty()) {
                        Reservation reservation = reservations.get(0);
                        LocalDate reservationDate = reservation.getReservationDate();
                        String reservationTime = reservation.getReservationTime();

                        if (reservationDate != null && reservationTime != null && reservationTime.contains("-")) {
                            try {
                                String startTime = reservationTime.split("-")[0];
                                LocalDateTime deliveryTime = LocalDateTime.of(reservationDate, LocalTime.parse(startTime));
                                LocalDateTime threeHoursBefore = deliveryTime.minusHours(3);
                                LocalDateTime now = LocalDateTime.now();

                                logger.info("📅 预订时间 - 配送时间: {}, 3小时前: {}, 现在: {}",
                                        deliveryTime, threeHoursBefore, now);

                                if (now.isAfter(threeHoursBefore)) {
                                    long minutesLate = java.time.Duration.between(threeHoursBefore, now).toMinutes();
                                    message = String.format("距离配送时间不足3小时（已超过 %d 分钟），无法修改", minutesLate);
                                    buttonText = "无法修改";
                                } else {
                                    canModify = true;
                                    long minutesLeft = java.time.Duration.between(now, threeHoursBefore).toMinutes();
                                    long hours = minutesLeft / 60;
                                    long minutes = minutesLeft % 60;
                                    message = String.format("可以修改，距离配送时间还有%d小时%d分钟", hours, minutes);
                                    buttonText = "修改时间";
                                }
                            } catch (Exception e) {
                                logger.warn("解析预订时间失败: {}", reservationTime, e);
                                message = "时间格式错误";
                                buttonText = "修改时间";
                            }
                        } else {
                            message = "未设置配送时间";
                            buttonText = "修改时间";
                        }
                    } else {
                        message = "未找到预订记录";
                        buttonText = "修改时间";
                    }
                } else {
                    message = "不是预订订单";
                    buttonText = "修改时间";
                }
            }

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("canModify", canModify);
            response.put("message", message);
            response.put("buttonText", buttonText);
            response.put("status", status);
            response.put("orderId", orderId);

            logger.info("✅ 时间限制检查结果 - 可以修改: {}, 消息: {}", canModify, message);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("❌ 检查时间限制失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "检查失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 提交评价（整体评价） - 修改后的方法
     */
    @PostMapping("/submit-review")
    public String submitReview(
            @RequestParam("orderId") Long orderId,
            @RequestParam("rating") Integer rating,
            @RequestParam("content") String content,
            @RequestParam(value = "reviewImages", required = false) MultipartFile[] reviewImages,
            HttpSession session) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/user/login";
        }

        try {
            logger.info("📝 用户 {} 提交整体评价，订单ID: {}, 评分: {}, 内容: {}",
                    user.getUsername(), orderId, rating, content);

            // 1. 验证订单
            Order order = orderService.getOrderDetail(orderId);
            if (order == null || !order.getUserId().equals(user.getId())) {
                return "redirect:/order/list";
            }

            // 2. 检查是否可以评价
            boolean canReview = orderValidationService.canReviewOrder(order);
            if (!canReview) {
                logger.warn("🚫 订单 {} 状态不可评价，状态: {}", orderId, order.getStatus());
                return "redirect:/order/detail/" + orderId;
            }

            // 3. 检查是否已评价
            if (reviewService.hasUserReviewedOrder(user.getId(), orderId)) {
                logger.warn("🚫 用户 {} 已评价过订单 {}", user.getUsername(), orderId);
                return "redirect:/order/detail/" + orderId;
            }

            // 4. 上传图片并获取图片URL列表
            List<String> imageUrls = new ArrayList<>();
            if (reviewImages != null && reviewImages.length > 0) {
                logger.info("📸 开始上传评价图片，数量: {}", reviewImages.length);

                int maxImages = 5; // 限制最多5张图片
                int uploadedCount = 0;

                for (MultipartFile image : reviewImages) {
                    if (uploadedCount >= maxImages) {
                        logger.info("📸 已达到最大图片数量限制: {}", maxImages);
                        break;
                    }

                    if (!image.isEmpty() && image.getSize() > 0) {
                        try {
                            // 调用本地的图片上传方法
                            String imageUrl = uploadReviewImage(image);
                            if (imageUrl != null && !imageUrl.isEmpty()) {
                                imageUrls.add(imageUrl);
                                uploadedCount++;
                                logger.info("✅ 图片上传成功: {}", imageUrl);
                            }
                        } catch (Exception e) {
                            logger.error("❌ 图片上传失败: {}", e.getMessage());
                        }
                    }
                }
                logger.info("📸 图片上传完成，成功上传 {} 张", imageUrls.size());
            }

            // 5. 获取订单中的所有商品
            List<OrderItem> orderItems = orderService.getOrderItemsByOrderId(orderId);
            if (orderItems == null || orderItems.isEmpty()) {
                logger.warn("⚠️ 订单 {} 没有商品", orderId);
                return "redirect:/order/detail/" + orderId;
            }

            logger.info("📦 订单 {} 包含 {} 个商品，创建整体评价", orderId, orderItems.size());

            // 6. 为每个商品创建评价
            for (OrderItem item : orderItems) {
                try {
                    // 创建ReviewRequest对象
                    ReviewRequest request = new ReviewRequest();
                    request.setOrderId(orderId);

                    // 创建ReviewItem列表
                    List<ReviewRequest.ReviewItem> items = new ArrayList<>();
                    ReviewRequest.ReviewItem reviewItem = new ReviewRequest.ReviewItem();
                    reviewItem.setFlowerId(item.getFlowerId());
                    reviewItem.setFlowerName(item.getFlowerName());
                    reviewItem.setRating(rating);
                    reviewItem.setContent(content);
                    reviewItem.setImages(imageUrls);
                    items.add(reviewItem);

                    request.setItems(items);

                    // 调用reviewService提交评价
                    reviewService.submitReview(user.getId(), request);

                    logger.info("✅ 为商品 {} 创建评价成功", item.getFlowerName());

                } catch (Exception e) {
                    logger.error("❌ 为商品 {} 创建评价失败: {}", item.getFlowerName(), e.getMessage());
                }
            }

            logger.info("🎉 整体评价提交完成，订单ID: {}", orderId);

            // 7. 重定向回订单详情页
            return "redirect:/order/detail/" + orderId;

        } catch (Exception e) {
            logger.error("❌ 提交评价失败: {}", e.getMessage(), e);
            // 即使失败也重定向回订单详情页
            return "redirect:/order/detail/" + orderId;
        }
    }

    /**
     * 上传评价图片的辅助方法
     */
    private String uploadReviewImage(MultipartFile image) throws IOException {
        if (image == null || image.isEmpty()) {
            return null;
        }

        // 验证文件类型
        String originalFilename = image.getOriginalFilename();
        if (originalFilename == null || !originalFilename.toLowerCase().matches(".*\\.(jpg|jpeg|png|gif|webp)$")) {
            throw new IllegalArgumentException("只支持 JPG, PNG, GIF, WEBP 格式的图片");
        }

        // 验证文件大小（限制为5MB）
        long fileSize = image.getSize();
        long maxSize = 5 * 1024 * 1024; // 5MB
        if (fileSize > maxSize) {
            throw new IllegalArgumentException("图片大小不能超过5MB");
        }

        // 创建唯一文件名
        String extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        String filename = UUID.randomUUID().toString() + extension;

        // 确保上传目录存在
        Path uploadPath = Paths.get(UPLOAD_DIR);
        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }

        // 保存文件
        Path filePath = uploadPath.resolve(filename);
        Files.copy(image.getInputStream(), filePath);

        // 返回相对路径
        return "/uploads/reviews/" + filename;
    }

    /**
     * 详情页立即支付
     */
    @PostMapping("/detail-pay/{orderId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> detailPagePayOrder(
            @PathVariable Long orderId,
            @RequestBody Map<String, String> request,
            HttpSession session) {

        // 创建PayOrderRequest对象
        PayOrderRequest payRequest = new PayOrderRequest();
        payRequest.setOrderId(orderId);

        String paymentMethod = request.get("paymentMethod");
        if (paymentMethod == null || paymentMethod.trim().isEmpty()) {
            paymentMethod = "wechatPay";
        }
        payRequest.setPaymentMethod(paymentMethod);

        return payOrder(payRequest, session);
    }

    /**
     * 检查支付方式是否启用
     */
    private boolean isPaymentMethodEnabled(String paymentMethod) {
        try {
            Map<String, Boolean> enabledMethods = getEnabledPaymentMethods();
            String settingKey = mapPaymentMethodToSettingKey(paymentMethod);

            if (settingKey == null) {
                logger.warn("未知的支付方式: {}", paymentMethod);
                return false;  // 未知方式不可用
            }

            boolean enabled = Boolean.TRUE.equals(enabledMethods.get(settingKey));

            logger.info("支付方式检查 - 前端传值: {}, 数据库键: {}, 是否启用: {}",
                    paymentMethod, settingKey, enabled);

            // ✅ 直接返回启用状态
            return enabled;

        } catch (Exception e) {
            logger.error("检查支付方式失败: {}", e.getMessage(), e);
            return false; // 出错时默认不可用
        }
    }

    /**
     * 映射前端支付方式到数据库设置键
     */
    private String mapPaymentMethodToSettingKey(String paymentMethod) {
        if (paymentMethod == null) return null;

        String lowerCaseMethod = paymentMethod.toLowerCase();
        switch (lowerCaseMethod) {
            case "wechat":
            case "wechatpay":
                return "wechatPay";
            case "alipay":
                return "alipay";
            case "bank":
            case "bankcard":
                return "bankCard";
            case "cod":
                return "cod";
            case "qcoin":
            case "qqcoin":
                return "qcoin";  // 对应数据库中的payment.qcoin字段
            default:
                return null;
        }
    }

    /**
     * 获取启用的支付方式接口
     */
    private Map<String, Boolean> getEnabledPaymentMethods() {
        Map<String, Boolean> result = new HashMap<>();

        try {
            // 从SystemSettingService获取支付设置
            Map<String, Object> paymentSettings = systemSettingService.getPaymentSettings();

            if (paymentSettings == null || paymentSettings.isEmpty()) {
                logger.warn("支付设置为空，使用默认设置");
                paymentSettings = new HashMap<>();
            }

            logger.info("数据库支付设置: {}", paymentSettings);

            // 检查并返回启用的支付方式
            result.put("wechatPay", isPaymentEnabled(paymentSettings, "wechatPay"));
            result.put("alipay", isPaymentEnabled(paymentSettings, "alipay"));
            result.put("bankCard", isPaymentEnabled(paymentSettings, "bankCard"));
            result.put("cod", isPaymentEnabled(paymentSettings, "cod"));

            // 处理Q币设置 - 同时检查 qcoin 和 qqCoin 字段
            boolean qcoinEnabled = isPaymentEnabled(paymentSettings, "qcoin");
            if (!qcoinEnabled) {
                // 如果qcoin没找到，检查qqCoin字段
                qcoinEnabled = isPaymentEnabled(paymentSettings, "qqCoin");
            }
            result.put("qcoin", qcoinEnabled);

            logger.info("启用的支付方式: {}", result);

        } catch (Exception e) {
            logger.error("获取支付方式失败，使用默认设置", e);
            // 出错时默认设置
            result.put("wechatPay", true);
            result.put("alipay", true);
            result.put("bankCard", false);
            result.put("cod", true);
            result.put("qcoin", false);
        }

        return result;
    }

    /**
     * 辅助方法：检查支付方式是否启用
     */
    private boolean isPaymentEnabled(Map<String, Object> settings, String key) {
        if (settings == null) return false;

        Object value = settings.get(key);
        return isPaymentEnabledValue(value);
    }

    /**
     * 通用的支付启用检查
     */
    private boolean isPaymentEnabledValue(Object value) {
        if (value == null) return false;

        // 处理各种可能的类型
        if (value instanceof Boolean) {
            return (Boolean) value;
        } else if (value instanceof String) {
            String strValue = (String) value;
            return "true".equalsIgnoreCase(strValue) ||
                    "1".equals(strValue) ||
                    "yes".equalsIgnoreCase(strValue) ||
                    "on".equalsIgnoreCase(strValue);
        } else if (value instanceof Number) {
            return ((Number) value).intValue() == 1;
        }

        return false;
    }


    /**
     * 处理支付成功
     */
    private void handlePaymentSuccess(String orderNumber, String transactionId, String paymentMethod) {
        try {
            // 根据订单号查找订单
            Optional<Order> orderOpt = orderRepository.findByOrderNumber(orderNumber);
            if (!orderOpt.isPresent()) {
                logger.error("订单不存在: {}", orderNumber);
                return;
            }

            Order order = orderOpt.get();

            // 更新订单状态
            order.setStatus("已支付");
            order.setPaymentStatus("已支付");
            order.setPaymentMethod(paymentMethod);
            order.setUpdatedTime(LocalDateTime.now());

            orderRepository.save(order);

            logger.info("✅ 支付回调处理成功 - 订单号: {}, 交易号: {}", orderNumber, transactionId);

        } catch (Exception e) {
            logger.error("处理支付成功失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 获取可用的支付方式
     */
    @GetMapping("/payment-methods")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getAvailablePaymentMethods(HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            // 获取启用的支付方式
            Map<String, Boolean> enabledMethods = getEnabledPaymentMethods();

            // 构建返回数据
            List<Map<String, Object>> availableMethods = new ArrayList<>();

            for (Map.Entry<String, Boolean> entry : enabledMethods.entrySet()) {
                if (entry.getValue()) {  // 只返回启用的
                    Map<String, Object> method = new HashMap<>();
                    method.put("code", entry.getKey());
                    method.put("name", getPaymentMethodName(entry.getKey()));
                    availableMethods.add(method);
                }
            }

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("paymentMethods", availableMethods);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("获取支付方式失败: {}", e.getMessage(), e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "获取支付方式失败");
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 获取支付方式描述
     */
    private String getPaymentMethodDescription(String methodCode) {
        switch (methodCode) {
            case "wechatPay":
                return "使用微信支付快速付款";
            case "alipay":
                return "使用支付宝安全支付";
            case "bankCard":
                return "支持各大银行卡支付";
            case "cod":
                return "货到付款，收货时支付";
            case "qcoin":
                return "使用Q币支付";
            default:
                return "";
        }
    }

    /**
     * 获取支付方式图标
     */
    private String getPaymentMethodIcon(String methodCode) {
        switch (methodCode) {
            case "wechatPay":
                return "wechat-icon";
            case "alipay":
                return "alipay-icon";
            case "bankCard":
                return "bank-icon";
            case "cod":
                return "delivery-icon";
            case "qcoin":
                return "qcoin-icon";
            default:
                return "payment-icon";
        }
    }
    /**
     * 构建错误响应
     */
    private Map<String, Object> buildErrorResponse(String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("success", false);
        response.put("message", message);
        return response;
    }

    /**
     * 构建成功响应
     */
    private Map<String, Object> buildSuccessResponse(String message, Object data) {
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", message);
        if (data != null) {
            response.put("data", data);
        }
        return response;
    }

    /**
     * 获取可取消的订单状态列表
     */
    @GetMapping("/cancel-eligible-status")
    @ResponseBody
    public Map<String, Object> getCancelEligibleStatus() {
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);

        // 可以取消订单的状态列表：待支付、已支付（商家未发货前）
        List<String> eligibleStatus = Arrays.asList("待支付", "已支付");
        result.put("eligibleStatus", eligibleStatus);

        // 取消原因选项
        List<CancelReasonOption> reasons = Arrays.asList(
                new CancelReasonOption("我不想买了", "order_change_mind"),
                new CancelReasonOption("信息填写错误", "order_info_error"),
                new CancelReasonOption("重新下单", "order_reorder"),
                new CancelReasonOption("商品价格不合适", "order_price"),
                new CancelReasonOption("其他原因", "order_other")
        );
        result.put("reasons", reasons);

        return result;
    }

    /**
     * 取消原因选项类
     */
    @Setter
    @Getter
    public static class CancelReasonOption {
        // getters and setters
        private String name;
        private String value;

        public CancelReasonOption(String name, String value) {
            this.name = name;
            this.value = value;
        }

    }

    /**
     * 取消订单接口
     */
    @PostMapping("/cancel-with-reason")
    @ResponseBody
    public Map<String, Object> cancelOrderWithReason(@RequestBody Map<String, Object> requestData) {
        Map<String, Object> result = new HashMap<>();

        try {
            Long orderId = Long.parseLong(requestData.get("orderId").toString());
            String reason = (String) requestData.get("reason");
            String details = (String) requestData.get("details");
            String cancelledBy = (String) requestData.get("cancelledBy"); // 可选，默认为user

            if (cancelledBy == null || cancelledBy.trim().isEmpty()) {
                cancelledBy = "user";
            }

            // 1. 获取订单
            Order order = orderService.getOrderById(orderId);
            if (order == null) {
                result.put("success", false);
                result.put("message", "订单不存在");
                return result;
            }

            // 2. 检查当前用户是否有权限取消此订单
            // TODO: 根据cancelledBy检查权限
            // 如果是user，检查是否是自己的订单
            // 如果是admin，检查是否是管理员

            // 3. 检查订单状态是否可以取消
            List<String> cancelableStatus = Arrays.asList("待支付", "已支付");
            if (!cancelableStatus.contains(order.getStatus())) {
                result.put("success", false);
                result.put("message", "当前订单状态无法取消");
                return result;
            }

            // 4. 组合取消原因
            String cancelReason = reason;
            if (details != null && !details.trim().isEmpty()) {
                cancelReason += " - " + details;
            }

            // 5. 调用Service取消订单（使用三个参数的方法）
            boolean success = orderService.cancelOrder(orderId, cancelReason, cancelledBy);

            if (success) {
                logger.info("订单取消成功，订单ID: {}, 原因: {}, 操作人: {}", orderId, reason, cancelledBy);
                result.put("success", true);
                result.put("message", "订单取消成功");
            } else {
                result.put("success", false);
                result.put("message", "订单取消失败");
            }

        } catch (Exception e) {
            logger.error("取消订单失败", e);
            result.put("success", false);
            result.put("message", "取消订单失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 获取订单是否可以取消的状态
     */
    @GetMapping("/{orderId}/cancel-status")
    @ResponseBody
    public Map<String, Object> getOrderCancelStatus(@PathVariable Long orderId) {
        Map<String, Object> result = new HashMap<>();

        try {
            Order order = orderService.getOrderById(orderId);
            if (order == null) {
                result.put("success", false);
                result.put("message", "订单不存在");
                return result;
            }

            // 检查订单是否可以取消
            boolean canCancel = canOrderBeCanceled(order);
            result.put("success", true);
            result.put("canCancel", canCancel);

            if (canCancel) {
                result.put("message", "可以取消订单");
                result.put("currentStatus", order.getStatus());
            } else {
                result.put("message", "当前订单状态无法取消");
            }

        } catch (Exception e) {
            logger.error("获取订单取消状态失败", e);
            result.put("success", false);
            result.put("message", "获取状态失败");
        }

        return result;
    }

    /**
     * 判断订单是否可以取消
     */
    private boolean canOrderBeCanceled(Order order) {
        // 可以取消的状态
        List<String> cancelableStatus = Arrays.asList("待支付", "已支付");

        if (!cancelableStatus.contains(order.getStatus())) {
            return false;
        }

        // 如果是已支付状态，检查是否已发货
        if ("已支付".equals(order.getStatus())) {
            // TODO: 这里添加检查是否已发货的逻辑
            // 如果没有发货表，可以通过订单状态判断
            // 如果已经有"已发货"状态，则不能取消
            return true;
        }

        return true;
    }

    /**
     * 获取可取消的订单状态和原因选项
     */
    @GetMapping("/cancel-options")
    public Map<String, Object> getCancelOptions() {
        Map<String, Object> result = new HashMap<>();

        try {
            List<String> eligibleStatus = orderService.getCancelableStatuses();
            List<Map<String, String>> reasons = orderService.getCancelReasonOptions();

            result.put("success", true);
            result.put("eligibleStatus", eligibleStatus);
            result.put("reasons", reasons);

        } catch (Exception e) {
            logger.error("获取取消选项失败", e);
            result.put("success", false);
            result.put("message", "获取失败");
        }

        return result;
    }

    /**
     * 检查订单是否可以取消
     */
    @GetMapping("/{orderId}/cancel-check")
    public Map<String, Object> checkOrderCancelable(@PathVariable Long orderId, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        try {
            // 从session获取当前用户ID
            Object userObj = session.getAttribute("user");
            if (userObj == null) {
                result.put("success", false);
                result.put("message", "请先登录");
                return result;
            }

            // 获取用户ID（根据您的用户对象结构调整）
            Long userId = null;
            if (userObj instanceof Map) {
                Map<?, ?> userMap = (Map<?, ?>) userObj;
                userId = ((Number) userMap.get("id")).longValue();
            } else {
                // 尝试反射获取ID
                try {
                    userId = (Long) userObj.getClass().getMethod("getId").invoke(userObj);
                } catch (Exception e) {
                    result.put("success", false);
                    result.put("message", "用户信息错误");
                    return result;
                }
            }

            if (userId == null) {
                result.put("success", false);
                result.put("message", "用户信息错误");
                return result;
            }

            return orderService.checkOrderCancelable(orderId, userId);

        } catch (Exception e) {
            logger.error("检查订单可取消状态失败", e);
            result.put("success", false);
            result.put("message", "检查失败: " + e.getMessage());
        }

        return result;
    }


    /**
     * 管理员取消订单
     */
    @PostMapping("/admin/cancel")
    public Map<String, Object> cancelOrderByAdmin(@RequestBody Map<String, Object> requestData) {
        Map<String, Object> result = new HashMap<>();

        try {
            // 解析请求参数
            Long orderId = Long.parseLong(requestData.get("orderId").toString());
            String reason = (String) requestData.get("reason");
            String reasonName = (String) requestData.get("reasonName");
            String details = (String) requestData.get("details");

            // TODO: 验证管理员权限
            // boolean isAdmin = checkAdminPermission();
            // if (!isAdmin) {
            //     result.put("success", false);
            //     result.put("message", "无权限操作");
            //     return result;
            // }

            // 验证必填字段
            if (reason == null || reason.trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "请填写取消原因");
                return result;
            }

            // 管理员取消订单时，用户ID可以为空或使用系统用户ID
            Long adminUserId = 0L; // 系统管理员ID或从session获取

            // 调用Service层取消订单
            return orderService.cancelOrderWithReason(orderId, reason, reasonName, details, adminUserId, "admin");

        } catch (NumberFormatException e) {
            result.put("success", false);
            result.put("message", "订单ID格式错误");
        } catch (Exception e) {
            logger.error("管理员取消订单失败", e);
            result.put("success", false);
            result.put("message", "取消订单失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 获取订单的取消原因
     */
    @GetMapping("/{orderId}/cancel-reason")
    public Map<String, Object> getCancelReason(@PathVariable Long orderId) {
        Map<String, Object> result = new HashMap<>();

        try {
            OrderCancelReason cancelReason = orderService.getCancelReasonByOrderId(orderId);

            if (cancelReason != null) {
                result.put("success", true);
                result.put("hasCancelReason", true);
                result.put("cancelReason", cancelReason);
            } else {
                result.put("success", true);
                result.put("hasCancelReason", false);
            }

        } catch (Exception e) {
            logger.error("获取取消原因失败", e);
            result.put("success", false);
            result.put("message", "获取失败");
        }

        return result;
    }


    @PostMapping("/cancelOrder")
    @ResponseBody
    public Map<String, Object> cancelOrderForFrontend(@RequestBody Map<String, Object> params, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        try {
            // 提取参数
            Object orderIdObj = params.get("orderId");
            Object reasonIdObj = params.get("reasonId");
            Object reasonTextObj = params.get("reasonText");
            Object detailsObj = params.get("details");

            Long orderId = null;
            if (orderIdObj instanceof Integer) {
                orderId = ((Integer) orderIdObj).longValue();
            } else if (orderIdObj instanceof Long) {
                orderId = (Long) orderIdObj;
            } else if (orderIdObj instanceof String) {
                try {
                    orderId = Long.parseLong((String) orderIdObj);
                } catch (NumberFormatException e) {
                    logger.error("订单ID格式错误: {}", orderIdObj);
                }
            }

            if (orderId == null) {
                result.put("success", false);
                result.put("message", "订单ID格式错误");
                return result;
            }

            String reasonText = reasonTextObj != null ? reasonTextObj.toString() : "用户取消";
            String details = detailsObj != null ? detailsObj.toString() : "";

            // 组合取消原因
            StringBuilder cancelReason = new StringBuilder();
            cancelReason.append(reasonText);
            if (!details.isEmpty()) {
                cancelReason.append(" - ").append(details);
            }

            // 检查用户权限
            Long userId = (Long) session.getAttribute("userId");
            if (userId == null) {
                result.put("success", false);
                result.put("message", "请先登录");
                return result;
            }

            // 执行取消操作
            boolean success = orderService.cancelOrder(orderId, cancelReason.toString());

            if (success) {
                result.put("success", true);
                result.put("message", "订单取消成功");
            } else {
                result.put("success", false);
                result.put("message", "订单取消失败");
            }

        } catch (Exception e) {
            logger.error("取消订单失败", e);
            result.put("success", false);
            result.put("message", "系统错误");
        }

        return result;
    }

    /**
     * 取消订单
     */
    @PostMapping("/cancel-simple")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> cancelOrderSimple(
            @RequestBody Map<String, Object> request, HttpSession session) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            // 安全地获取 orderId
            Object orderIdObj = request.get("orderId");
            Long orderId = null;

            if (orderIdObj instanceof Integer) {
                orderId = ((Integer) orderIdObj).longValue();
            } else if (orderIdObj instanceof Long) {
                orderId = (Long) orderIdObj;
            } else if (orderIdObj instanceof String) {
                try {
                    orderId = Long.parseLong((String) orderIdObj);
                } catch (NumberFormatException e) {
                    logger.error("订单ID格式错误: {}", orderIdObj);
                }
            }

            if (orderId == null) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "订单ID格式错误");
                return ResponseEntity.badRequest().body(response);
            }

            String reason = (String) request.get("reason");
            if (reason == null || reason.trim().isEmpty()) {
                reason = "用户取消";
            }

            // 验证订单所有权
            Order order = orderService.getOrderById(orderId);
            if (order == null) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "订单不存在");
                return ResponseEntity.badRequest().body(response);
            }

            if (!order.getUserId().equals(user.getId())) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "无权取消此订单");
                return ResponseEntity.status(403).body(response);
            }

            // ✅ 修复：调用Service取消订单，传递三个参数
            boolean result = orderService.cancelOrder(orderId, reason, "user");

            Map<String, Object> response = new HashMap<>();
            response.put("success", result);
            response.put("message", result ? "订单取消成功，库存已恢复" : "订单取消失败");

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
     * 获取订单取消原因
     */
    @GetMapping("/cancel-reason/{orderId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getCancelReason(@PathVariable Long orderId, HttpSession session) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            // 验证订单属于该用户
            Order order = orderService.getOrderById(orderId);
            if (order == null || !order.getUserId().equals(user.getId())) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "无权访问此订单");
                return ResponseEntity.status(403).body(response);
            }

            OrderCancelReason cancelReason = orderService.getCancelReasonByOrderId(orderId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("hasCancelReason", cancelReason != null);
            response.put("cancelReason", cancelReason);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("获取取消原因失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "获取失败");
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 获取取消原因选项
     */
    @GetMapping("/cancel-reason-options")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getCancelReasonOptions() {

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);

        // 简单的取消原因选项
        List<Map<String, String>> reasons = new ArrayList<>();

        String[][] reasonOptions = {
                {"我不想买了", "change_mind"},
                {"信息填写错误", "info_error"},
                {"重新下单", "reorder"},
                {"商品价格不合适", "price_issue"},
                {"配送时间不合适", "delivery_time"},
                {"其他原因", "other"}
        };

        for (String[] option : reasonOptions) {
            Map<String, String> reason = new HashMap<>();
            reason.put("name", option[0]);
            reason.put("value", option[1]);
            reasons.add(reason);
        }

        response.put("reasons", reasons);
        return ResponseEntity.ok(response);
    }

    /**
     * 管理员取消订单接口
     */
    @PostMapping("/admin/cancel-order")
    @ResponseBody
    public Map<String, Object> adminCancelOrder(@RequestBody Map<String, Object> requestData, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        try {
            User user = (User) session.getAttribute("user");
            if (user == null) {
                result.put("success", false);
                result.put("message", "请先登录");
                return result;
            }

            Long orderId = Long.parseLong(requestData.get("orderId").toString());
            String reason = (String) requestData.get("reason");
            String details = (String) requestData.get("details");

            // 组合取消原因
            String cancelReason = "管理员取消: " + reason;
            if (details != null && !details.trim().isEmpty()) {
                cancelReason += " - " + details;
            }

            // 调用Service取消订单（管理员操作）- 使用三个参数
            boolean success = orderService.cancelOrder(orderId, cancelReason, "admin");

            if (success) {
                result.put("success", true);
                result.put("message", "订单取消成功");
            } else {
                result.put("success", false);
                result.put("message", "订单取消失败");
            }

        } catch (Exception e) {
            logger.error("管理员取消订单失败", e);
            result.put("success", false);
            result.put("message", "取消订单失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 用户取消订单接口
     */
    @PostMapping("/user/cancel-order")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> userCancelOrder(
            @RequestBody Map<String, Object> request, HttpSession session) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Long orderId = Long.parseLong(request.get("orderId").toString());
            String reason = (String) request.get("reason");
            String details = (String) request.get("details");

            // 检查订单是否属于该用户
            Order order = orderService.getOrderById(orderId);
            if (order == null || !order.getUserId().equals(user.getId())) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "订单不存在或无权限");
                return ResponseEntity.status(403).body(response);
            }

            // 组合取消原因
            String cancelReason = reason;
            if (details != null && !details.trim().isEmpty()) {
                cancelReason += " - " + details;
            }

            // 调用Service取消订单（用户操作）- 使用三个参数
            boolean success = orderService.cancelOrder(orderId, cancelReason, "user");

            Map<String, Object> response = new HashMap<>();
            if (success) {
                response.put("success", true);
                response.put("message", "订单取消成功");
            } else {
                response.put("success", false);
                response.put("message", "订单取消失败");
            }

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("用户取消订单失败", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "取消订单失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     *取消订单
     */
    @PostMapping("/cancel-with-details")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> cancelOrderWithDetails(
            @RequestBody Map<String, Object> request, HttpSession session) {

        User user = (User) session.getAttribute("user");
        if (user == null) {
            return ResponseEntity.status(401).body(buildErrorResponse("请先登录"));
        }

        try {
            Long orderId = Long.parseLong(request.get("orderId").toString());
            String cancelReason = (String) request.get("cancelReason");
            String cancelledBy = (String) request.get("cancelledBy");
            String details = (String) request.get("details");

            // 验证必填参数
            if (cancelReason == null || cancelReason.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(buildErrorResponse("请填写取消原因"));
            }

            if (cancelledBy == null || cancelledBy.trim().isEmpty()) {
                cancelledBy = "user"; // 默认操作人
            }

            // 组合完整的取消原因
            String fullReason = cancelReason;
            if (details != null && !details.trim().isEmpty()) {
                fullReason += " - " + details;
            }

            // 调用Service的三个参数方法
            boolean result = orderService.cancelOrder(orderId, fullReason, cancelledBy);

            if (result) {
                logger.info("订单取消成功 - 订单ID: {}, 操作人: {}, 原因: {}",
                        orderId, cancelledBy, cancelReason);
                return ResponseEntity.ok(buildSuccessResponse("订单取消成功", null));
            } else {
                return ResponseEntity.badRequest().body(buildErrorResponse("订单取消失败"));
            }

        } catch (Exception e) {
            logger.error("取消订单失败", e);
            return ResponseEntity.badRequest().body(buildErrorResponse("取消订单失败: " + e.getMessage()));
        }
    }

    @PostMapping("/cancel")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> cancelOrder(@RequestBody Map<String, Object> requestData,
                                                           HttpServletRequest request) {
        try {
            Long orderId = Long.parseLong(requestData.get("orderId").toString());
            String reason = requestData.getOrDefault("reason", "用户取消").toString();

            // 获取当前登录用户
            HttpSession session = request.getSession(false);
            User currentUser = null;
            String operator = "anonymous";

            if (session != null) {
                currentUser = (User) session.getAttribute("user");
                if (currentUser != null) {
                    operator = currentUser.getUsername();
                }
            }

            // 如果有传递操作人信息，使用传递的信息
            if (requestData.containsKey("operator")) {
                operator = requestData.get("operator").toString();
            }

            // 添加操作人类型（user或admin）
            String operatorType = requestData.getOrDefault("operatorType", "user").toString();

            logger.info("用户 {} 取消订单 - 订单ID: {}, 取消原因: {}, 操作人类型: {}",
                    currentUser != null ? currentUser.getUsername() : "anonymous",
                    orderId, reason, operatorType);

            boolean result = orderService.cancelOrder(orderId, reason, operator);

            Map<String, Object> response = new HashMap<>();
            response.put("success", result);
            response.put("message", result ? "订单取消成功" : "订单取消失败");
            response.put("operator", operator);
            response.put("operatorType", operatorType);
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
     * 检查订单是否为预订订单
     */
    @GetMapping("/isReservation/{orderId}")
    public Map<String, Object> isReservationOrder(@PathVariable Long orderId) {
        Map<String, Object> result = new HashMap<>();
        try {
            Order order = orderService.getOrderById(orderId);
            result.put("isReservation", orderService.isReservationOrder(order));
            result.put("success", true);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 检查预订订单是否可以确认收货
     */
    @GetMapping("/checkReservationReceipt/{orderId}")
    public Map<String, Object> checkReservationReceipt(@PathVariable Long orderId) {
        Map<String, Object> result = new HashMap<>();
        try {
            Order order = orderService.getOrderById(orderId);

            if (!orderService.isReservationOrder(order)) {
                result.put("canConfirm", true);
                result.put("message", "普通订单可以直接确认收货");
                return result;
            }

            boolean canConfirm = orderService.canConfirmReservationOrder(order);
            result.put("canConfirm", canConfirm);

            // 获取预订信息
            List<Reservation> reservations = orderService.getReservationsByOrderId(orderId);
            if (!reservations.isEmpty()) {
                Reservation reservation = reservations.get(0);
                if (reservation.getReservationDate() != null && reservation.getReservationTime() != null) {
                    String deliveryTime = reservation.getReservationDate().toString() + " " + reservation.getReservationTime();
                    result.put("deliveryTime", deliveryTime);
                }
            }

            result.put("success", true);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 预订订单支付
     */
    @PostMapping("/payReservation")
    public Map<String, Object> payReservationOrder(@RequestBody Map<String, Object> params) {
        Map<String, Object> result = new HashMap<>();
        try {
            Long orderId = Long.valueOf(params.get("orderId").toString());
            String paymentMethod = (String) params.get("paymentMethod");

            orderService.payOrder(orderId, paymentMethod);

            result.put("success", true);
            result.put("message", "预订订单支付成功");
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }


}