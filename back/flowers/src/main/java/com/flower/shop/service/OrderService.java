package com.flower.shop.service;

import com.flower.shop.dto.*;
import com.flower.shop.entity.*;
import com.flower.shop.repository.*;
import com.flower.shop.service.*;
import groovy.util.logging.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;
import javax.persistence.EntityNotFoundException;
import javax.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final Logger logger = LoggerFactory.getLogger(OrderService.class);

    // 订单状态常量
    private static final String STATUS_PENDING = "待支付";
    private static final String STATUS_PAID = "已支付";
    private static final String STATUS_SHIPPED = "已发货";
    private static final String STATUS_RECEIVED = "已收货";
    private static final String STATUS_COMPLETED = "已完成";
    private static final String STATUS_CANCELLED = "已取消";

    // 预订状态
    private static final String RESERVATION_PENDING = "待支付";
    private static final String RESERVATION_CONFIRMED = "已确认";
    private static final String RESERVATION_SHIPPED = "已发货";
    private static final String RESERVATION_CANCELLED = "已取消";



    @Autowired
    private ReservationService reservationService;
    @Autowired
    private CartService cartService;
    @Autowired
    private OrderValidationService orderValidationService;
    @Autowired
    private SystemSettingService systemSettingService;

    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private OrderCancelReasonRepository orderCancelReasonRepository;
    @Autowired
    private OrderItemRepository orderItemRepository;
    @Autowired
    private FlowerRepository flowerRepository;
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ReservationRepository reservationRepository;


    @PersistenceContext
    private EntityManager entityManager;

    // ==================== 基础查询方法 ====================

    // 获取订单详情
    public Order getOrderDetail(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);
        order.setOrderItems(orderItems);

        return order;
    }

    // 根据ID获取订单
    public Order getOrderById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));
    }

    // 根据订单ID获取订单项
    public List<OrderItem> getOrderItemsByOrderId(Long orderId) {
        return orderItemRepository.findByOrderId(orderId);
    }

    // 根据用户ID和订单ID获取订单
    public Optional<Order> findByIdAndUserId(Long orderId, Long userId) {
        return orderRepository.findByIdAndUserId(orderId, userId);
    }

    // 获取最近订单
    public List<Order> getRecentOrders(Long userId, int limit) {
        try {
            // ✅ 使用正确的方法名
            Pageable pageable = PageRequest.of(0, limit, Sort.by(Sort.Order.desc("createdTime")));
            Page<Order> orderPage = orderRepository.findByUserId(userId, pageable);
            return orderPage.getContent();
        } catch (Exception e) {
            logger.error("获取最近订单失败: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    // 统计用户订单总数
    public Long getUserOrderCount(Long userId) {
        return orderRepository.countByUserId(userId);
    }

    // ==================== 订单状态管理 ====================

    public void updateOrderStatus(Long orderId, String status) {
        logger.info("更新订单状态 - 订单ID: {}, 新状态: {}", orderId, status);

        Order order = getOrderById(orderId);
        String oldStatus = order.getStatus();
        String chineseStatus = convertToChineseStatus(status);

        order.setStatus(chineseStatus);
        order.setUpdatedTime(LocalDateTime.now());

        // 记录各状态时间
        updateStatusTimestamps(order, chineseStatus);

        orderRepository.save(order);

        logger.info("订单状态更新完成 - 订单ID: {}, 旧状态: {}, 新状态: {}",
                orderId, oldStatus, chineseStatus);
    }

    // 状态转换方法
    private String convertToChineseStatus(String status) {
        if (status == null) return STATUS_PENDING;

        switch (status.toLowerCase()) {
            case "pending":
            case "待支付":
                return STATUS_PENDING;
            case "paid":
            case "已支付":
                return STATUS_PAID;
            case "shipped":
            case "已发货":
                return STATUS_SHIPPED;
            case "received":
            case "已收货":
                return STATUS_RECEIVED;
            case "completed":
            case "已完成":
                return STATUS_COMPLETED;
            case "cancelled":
            case "已取消":
                return STATUS_CANCELLED;
            default:
                // 如果已经是中文状态，直接返回
                if (status.contains("支付") || status.contains("发货") ||
                        status.contains("收货") || status.contains("完成") ||
                        status.contains("取消")) {
                    return status;
                }
                return STATUS_PENDING;
        }
    }

    private void updateStatusTimestamps(Order order, String status) {
        switch (status) {
            case STATUS_RECEIVED:
                order.setReceivedTime(LocalDateTime.now());
                break;
            case STATUS_SHIPPED:
                order.setShippedTime(LocalDateTime.now());
                break;
            case STATUS_CANCELLED:
                order.setCancelledTime(LocalDateTime.now());
                break;
        }
    }

    // ==================== 订单支付 ====================

    private void clearEntityManagerCache() {
        try {
            if (entityManager != null) {
                entityManager.flush();
                entityManager.clear();
                logger.info("✅ 已清理EntityManager缓存");
            }
        } catch (Exception e) {
            logger.warn("清理EntityManager缓存失败: {}", e.getMessage());
        }
    }

    private void validateOrderItemsForPayment(List<OrderItem> orderItems) {
        if (orderItems.isEmpty()) {
            throw new RuntimeException("订单没有商品项");
        }
    }

    private void logOrderItemsDetails(List<OrderItem> orderItems) {
        logger.info("📋 订单项详细信息 =====");
        for (OrderItem item : orderItems) {
            logger.info("商品ID: {}, 商品名: {}, 数量: {}, 订单ID: {}",
                    item.getFlowerId(), item.getFlowerName(), item.getQuantity(), item.getOrderId());
        }
        logger.info("===== 共 {} 个商品 =====", orderItems.size());
    }

    private void handleRegularOrderPayment(List<OrderItem> orderItems) {
        for (OrderItem item : orderItems) {
            Flower flower = flowerRepository.findById(item.getFlowerId())
                    .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

            long stock = flower.getStock();
            long quantity = item.getQuantity();

            if (stock < quantity) {
                throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + stock + "，需求数量: " + quantity);
            }

            long newStock = stock - quantity;
            flower.setStock(newStock);
            flowerRepository.save(flower);

            logger.info("普通订单支付扣减库存 - 商品: {}, 商品ID: {}, 原库存: {}, 购买数量: {}, 新库存: {}",
                    flower.getName(), flower.getId(), stock, quantity, newStock);
        }
    }


    // ==================== 订单取消 ====================

    /**
     * 更新预订记录状态为已取消
     */
    private void updateReservationStatusForCancellation(Long orderId) {
        try {
            List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
            for (Reservation reservation : reservations) {
                reservation.setStatus("已取消");
                reservationRepository.save(reservation);
                logger.info("更新预订记录状态为已取消 - 预订ID: {}, 订单ID: {}", reservation.getId(), orderId);
            }
        } catch (Exception e) {
            logger.error("更新预订记录状态失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 获取订单取消原因
     */
    public OrderCancelReason getCancelReasonByOrderId(Long orderId) {
        try {
            return orderCancelReasonRepository.findByOrderId(orderId).orElse(null);
        } catch (Exception e) {
            logger.error("获取取消原因失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 专门处理预订订单的取消
     */
    @Transactional
    public void cancelReservationOrder(Long orderId, String cancelReason) {
        logger.info("开始取消预订订单 - 订单ID: {}, 原因: {}", orderId, cancelReason);

        Order order = getOrderById(orderId);
        validateReservationOrder(order);

        List<Reservation> reservations = getReservationsByOrderId(orderId);
        if (reservations.isEmpty()) {
            logger.info("没有找到预订记录，按普通订单处理");
            cancelOrder(orderId, cancelReason, "user");
            return;
        }

        validateReservationsForCancellation(reservations);
        validateOrderStatusForCancellation(order);

        try {
            // 使用三个参数的方法
            cancelOrder(orderId, cancelReason, "user");

        } catch (Exception e) {
            logger.error("取消预订订单失败: {}", e.getMessage(), e);
            throw new RuntimeException("取消预订订单失败: " + e.getMessage());
        }
    }

    /**
     * 专门处理普通订单的取消
     */
    @Transactional
    public void cancelRegularOrder(Long orderId, String cancelReason) {
        logger.info("开始取消普通订单 - 订单ID: {}, 原因: {}", orderId, cancelReason);

        Order order = getOrderById(orderId);
        validateOrderStatusForCancellation(order);

        try {
            // 使用三个参数的方法
            cancelOrder(orderId, cancelReason, "user");

        } catch (Exception e) {
            logger.error("取消普通订单失败: {}", e.getMessage(), e);
            throw new RuntimeException("取消普通订单失败: " + e.getMessage());
        }
    }

    // 管理员取消订单
    @Transactional
    public boolean cancelOrderByAdmin(Long orderId, String cancelReason) {
        logger.info("管理员取消订单 - 订单ID: {}, 原因: {}", orderId, cancelReason);
        return cancelOrder(orderId, cancelReason, "admin");
    }

    /**
     * 保存管理员取消原因
     */
    private void saveAdminCancelReason(Order order, String cancelReason) {
        try {
            OrderCancelReason cancelReasonEntity = new OrderCancelReason();
            cancelReasonEntity.setOrderId(order.getId());
            cancelReasonEntity.setUserId(order.getUserId());
            cancelReasonEntity.setReason(cancelReason);
            cancelReasonEntity.setReasonName("管理员取消");
            cancelReasonEntity.setDetails(cancelReason);
            cancelReasonEntity.setCancelledBy("admin");

            orderCancelReasonRepository.save(cancelReasonEntity);
            logger.info("保存管理员取消原因成功 - 订单ID: {}", order.getId());

        } catch (Exception e) {
            logger.error("保存管理员取消原因失败: {}", e.getMessage());
        }
    }

    // 用户取消订单
    @Transactional
    public void cancelOrderByUser(Long orderId, String cancelReason) {
        logger.info("用户取消订单 - 订单ID: {}, 原因: {}", orderId, cancelReason);
        cancelOrder(orderId, cancelReason, "user");
    }

    // 系统自动取消订单
    @Transactional
    public void cancelOrderBySystem(Long orderId) {
        logger.info("系统自动取消订单 - 订单ID: {}", orderId);
        cancelOrder(orderId, "超时未支付自动取消", "system");
    }

    private void validateReservationOrder(Order order) {
        if (!isReservationOrder(order)) {
            throw new RuntimeException("这不是一个预订订单");
        }
    }

    private void validateReservationsForCancellation(List<Reservation> reservations) {
        for (Reservation reservation : reservations) {
            logger.info("预订记录 {} 状态: {}", reservation.getId(), reservation.getStatus());
            if (!RESERVATION_PENDING.equals(reservation.getStatus())) {
                throw new RuntimeException("预订已确认，无法取消");
            }
        }
    }

    private void validateOrderStatusForCancellation(Order order) {
        String status = order.getStatus();
        boolean canCancel = STATUS_PENDING.equals(status) || STATUS_PAID.equals(status) || STATUS_SHIPPED.equals(status);
        if (!canCancel) {
            throw new RuntimeException("订单无法取消，当前状态: " + status + "。只有待支付、已支付或已发货的订单可以取消。");
        }
    }

    private void updateOrderToCancelled(Order order, String cancelReason) {
        order.setStatus(STATUS_CANCELLED);
        order.setCancelReason(cancelReason);
        order.setCancelledBy("user");
        order.setCancelledTime(LocalDateTime.now());
        order.setUpdatedTime(LocalDateTime.now());

        // 如果已支付，设置退款状态
        if ("已支付".equals(order.getPaymentStatus())) {
            order.setPaymentStatus("退款中");
            logger.info("订单已支付，开始退款流程");
        }

        orderRepository.save(order);
    }


    // ==================== 订单创建 ====================

    // 预订订单处理
    @Transactional
    public Order createOrderFromCart(Long userId, String shippingAddress, String recipientName,
                                     String recipientPhone, String note, Boolean needPay, String paymentMethod) {
        logger.info("🛒 开始创建订单 - 用户ID: {}, 备注: {}", userId, note);

        List<CartItem> cartItems = cartService.getSelectedCartItems(userId);
        validateCartItems(cartItems);

        boolean isReservationOrder = isReservationOrderByNote(note);
        logger.info("创建订单 - 用户ID: {}, 是否为预订订单: {}, 备注: {}", userId, isReservationOrder, note);

        // ✅ 统一处理：所有订单创建时都锁定库存
        lockStockOnOrderCreation(cartItems, isReservationOrder);

        // 创建订单
        Order order = buildOrder(userId, shippingAddress, recipientName, recipientPhone, note, isReservationOrder);

        // 设置支付方式
        if (paymentMethod != null && !paymentMethod.isEmpty()) {
            order.setPaymentMethod(paymentMethod);
        } else {
            // 默认支付方式
            order.setPaymentMethod("wechatPay");
        }

        order.setTotalAmount(calculateTotalAmount(cartItems));

        Order savedOrder = orderRepository.save(order);

        // ✅ 修复：所有订单都使用统一的方法创建订单项
        createOrderItems(savedOrder, cartItems);

        // 如果是预订订单，创建预订记录
        if (isReservationOrder) {
            createReservationRecords(savedOrder, cartItems, note);
        }

        logger.info("订单创建成功 - 订单ID: {}, 订单号: {}, 是否预订订单: {}, 库存状态: 已锁定",
                savedOrder.getId(), savedOrder.getOrderNumber(), isReservationOrder);

        return savedOrder;
    }


    @Transactional
    public Order createDirectOrder(Long userId, Long flowerId, Integer quantity, String shippingAddress,
                                   String recipientName, String recipientPhone, String note, Boolean needPay, String paymentMethod) {

        logger.info("🛒 立即购买创建订单 - 用户ID: {}, 鲜花ID: {}, 数量: {}, 备注: {}",
                userId, flowerId, quantity, note);

        clearEntityManagerCache();

        Flower flower = flowerRepository.findById(flowerId)
                .orElseThrow(() -> new RuntimeException("商品不存在"));

        // 验证参数
        if (quantity == null || quantity <= 0) {
            throw new RuntimeException("商品数量无效: " + quantity);
        }

        boolean isReservationOrder = isReservationOrderByNote(note);
        logger.info("是否为预订订单: {}", isReservationOrder);

        // ✅ 修复：创建临时购物车项
        CartItem tempCartItem = createTempCartItem(flower, quantity);

        // ✅ 修复：下单时立即锁定库存
        lockStockOnOrderCreation(Arrays.asList(tempCartItem), isReservationOrder);

        // 创建订单
        Order order = buildOrder(userId, shippingAddress, recipientName, recipientPhone, note, isReservationOrder);

        // 设置支付方式
        if (paymentMethod != null && !paymentMethod.isEmpty()) {
            order.setPaymentMethod(paymentMethod);
        } else {
            // 默认支付方式
            order.setPaymentMethod("wechatPay");
        }

        order.setTotalAmount(calculateSingleProductAmount(flower, quantity));

        Order savedOrder = orderRepository.save(order);
        clearEntityManagerCache();

        // 清理异常订单项（如果有）
        cleanupExistingOrderItems(savedOrder.getId());

        // ✅ 修复：调用统一的 createSingleOrderItem 方法
        createSingleOrderItem(savedOrder, flower, quantity);

        // 验证订单项
        validateCreatedOrderItems(savedOrder.getId(), flowerId, quantity);

        // 获取并设置订单项
        List<OrderItem> orderItems = orderItemRepository.findByOrderId(savedOrder.getId());
        if (!orderItems.isEmpty()) {
            savedOrder.setOrderItems(orderItems);
        }

        if (isReservationOrder) {
            createReservationRecords(savedOrder, Arrays.asList(tempCartItem), note);
        }

        logger.info("✅ 立即购买订单创建完成 - 订单ID: {}, 订单号: {}, 商品: {}, 数量: {}, 是否预订订单: {}, 库存状态: 已锁定",
                savedOrder.getId(), savedOrder.getOrderNumber(), flower.getName(), quantity, isReservationOrder);

        return savedOrder;
    }

    // 立即购买
    private void validateCartItems(List<CartItem> cartItems) {
        if (cartItems.isEmpty()) {
            throw new RuntimeException("请先选择要购买的商品");
        }
    }

    private boolean isReservationOrderByNote(String note) {
        return note != null && note.contains("预订订单");
    }

    private void validateStockForCartItems(List<CartItem> cartItems) {
        for (CartItem item : cartItems) {
            Flower flower = flowerRepository.findById(item.getFlowerId())
                    .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

            long stock = flower.getStock();
            int quantity = item.getQuantity();

            logger.info("验证库存 - 商品: {} (ID: {}), 当前库存: {}, 需求数量: {}",
                    flower.getName(), flower.getId(), stock, quantity);

            if (stock < quantity) {
                throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + stock + "，需求数量: " + quantity);
            }
        }
    }

    private Order buildOrder(Long userId, String shippingAddress, String recipientName,
                             String recipientPhone, String note, boolean isReservationOrder) {
        Order order = new Order();
        order.setOrderNumber(generateOrderNumber());
        order.setUserId(userId);
        order.setShippingAddress(shippingAddress);
        order.setRecipientName(recipientName);
        order.setRecipientPhone(recipientPhone);
        order.setNote(note);
        order.setStatus(STATUS_PENDING);
        order.setPaymentStatus("未支付");
        order.setPaymentMethod(null);

        if (isReservationOrder) {
            String preorderId = generatePreorderId();
            order.setPreorderId(preorderId);

            if (note.contains("预订订单 - ")) {
                String deliveryTime = note.replace("预订订单 - ", "").trim();
                if (deliveryTime.contains("|")) {
                    deliveryTime = deliveryTime.substring(0, deliveryTime.indexOf("|")).trim();
                }
                order.setDeliveryTime(deliveryTime);
                logger.info("设置配送时间: {}", deliveryTime);
            } else {
                order.setDeliveryTime("尽快配送");
            }

            String updatedNote = note;
            if (!updatedNote.contains("预订ID:")) {
                updatedNote += " | 预订ID: " + preorderId;
            }
            order.setNote(updatedNote);

            logger.info("预订订单详情 - 用户ID: {}, 预订单ID: {}, 配送时间: {}, 完整备注: {}",
                    userId, preorderId, order.getDeliveryTime(), updatedNote);
        }

        return order;
    }

    private BigDecimal calculateTotalAmount(List<CartItem> cartItems) {
        return cartItems.stream()
                .map(CartItem::getTotalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal calculateSingleProductAmount(Flower flower, Integer quantity) {
        return BigDecimal.valueOf(flower.getPrice()).multiply(BigDecimal.valueOf(quantity));
    }

    private void cleanupExistingOrderItems(Long orderId) {
        logger.info("🔍 检查订单项表是否存在异常数据...");
        List<OrderItem> existingItems = orderItemRepository.findByOrderId(orderId);
        if (!existingItems.isEmpty()) {
            logger.error("❌ 严重错误：新订单 {} 已经有 {} 个订单项，应该为0！进行清理",
                    orderId, existingItems.size());

            for (OrderItem item : existingItems) {
                logger.error("  异常订单项 - ID: {}, 商品ID: {}, 商品名: {}, 数量: {}",
                        item.getId(), item.getFlowerId(), item.getFlowerName(), item.getQuantity());
            }

            try {
                orderItemRepository.deleteAll(existingItems);
                logger.info("✅ 已清理 {} 个异常订单项", existingItems.size());

                if (entityManager != null) {
                    entityManager.flush();
                    entityManager.clear();
                }
            } catch (Exception e) {
                logger.error("清理异常订单项失败: {}", e.getMessage(), e);
            }
        }
    }

    private void validateCreatedOrderItems(Long orderId, Long expectedFlowerId, int expectedQuantity) {
        List<OrderItem> savedItems = orderItemRepository.findByOrderId(orderId);
        logger.info("🔄 验证订单项 - 订单ID: {}, 订单项数量: {}",
                orderId, savedItems.size());

        if (savedItems.size() != 1) {
            logger.error("❌ 验证失败：订单 {} 应该有1个订单项，实际有 {} 个！",
                    orderId, savedItems.size());
            for (OrderItem item : savedItems) {
                logger.error("  订单项 - ID: {}, 商品ID: {}, 商品名: {}, 数量: {}",
                        item.getId(), item.getFlowerId(), item.getFlowerName(), item.getQuantity());
            }
            throw new RuntimeException("订单创建异常：检测到订单项数量错误");
        }

        OrderItem firstItem = savedItems.get(0);
        if (!firstItem.getFlowerId().equals(expectedFlowerId)) {
            logger.error("❌ 验证失败：订单项商品ID不匹配！期望: {}, 实际: {}",
                    expectedFlowerId, firstItem.getFlowerId());
            throw new RuntimeException("订单创建异常：商品ID不匹配");
        }
    }

    private CartItem createTempCartItem(Flower flower, Integer quantity) {
        // 使用具体地实现类，而不是匿名内部类
        CartItem cartItem = new CartItem();

        // 设置所有必要的字段
        cartItem.setFlowerId(flower.getId());
        cartItem.setFlowerName(flower.getName());
        cartItem.setQuantity(quantity != null ? quantity : 1);  // 防止null
        cartItem.setUnitPrice(BigDecimal.valueOf(flower.getPrice()));
        cartItem.setTotalPrice(BigDecimal.valueOf(flower.getPrice()).multiply(
                BigDecimal.valueOf(quantity != null ? quantity : 1)));

        return cartItem;
    }

    private void validateSingleProductStock(Flower flower, int quantity) {
        long stock = flower.getStock();
        logger.info("验证单品库存 - 商品: {} (ID: {}), 当前库存: {}, 需求数量: {}",
                flower.getName(), flower.getId(), stock, quantity);

        if (stock < quantity) {
            throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + stock + "，需求数量: " + quantity);
        }
    }

    // ==================== 预订记录管理 ====================

    /**
     * 创建预订记录
     */
    private void createReservationRecords(Order order, List<CartItem> cartItems, String note) {
        try {
            logger.info("📝 开始创建预订记录 - 订单ID: {}, 预订单ID: {}", order.getId(), order.getPreorderId());

            // 解析配送时间
            LocalDate reservationDate;
            String reservationTime;

            if (order.getDeliveryTime() != null && !order.getDeliveryTime().isEmpty()) {
                String[] timeInfo = parseDeliveryTime(order.getDeliveryTime());
                reservationDate = timeInfo[0] != null ? LocalDate.parse(timeInfo[0]) : LocalDate.now().plusDays(1);
                reservationTime = timeInfo[1];
            } else {
                reservationDate = LocalDate.now().plusDays(1);
                reservationTime = "11:00-13:00";
            }

            logger.info("预订时间设置 - 日期: {}, 时间段: {}", reservationDate, reservationTime);

            // 解析地址信息
            String[] addressParts = parseAddress(order.getShippingAddress());

            // 为每个商品创建预订记录
            for (CartItem cartItem : cartItems) {
                Flower flower = flowerRepository.findById(cartItem.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + cartItem.getFlowerId()));

                Reservation reservation = buildReservation(order, cartItem, reservationDate, reservationTime, addressParts);
                reservationRepository.save(reservation);

                logger.info("预订记录保存完成 - 订单ID: {}, 商品: {}, 数量: {}",
                        order.getId(), cartItem.getFlowerName(), cartItem.getQuantity());
            }

        } catch (Exception e) {
            logger.error("❌ 创建预订记录失败: {}", e.getMessage(), e);
            throw new RuntimeException("创建预订记录失败: " + e.getMessage());
        }
    }

    private String[] parseDeliveryTime(String deliveryTime) {
        String date = null;
        String time = "11:00-13:00";

        if (deliveryTime.contains(" ")) {
            String[] parts = deliveryTime.split(" ");
            if (parts.length >= 2) {
                try {
                    date = parts[0];
                    time = parts[1];
                } catch (Exception e) {
                    logger.warn("解析配送时间失败: {}, 使用默认时间", deliveryTime);
                    date = LocalDate.now().plusDays(1).toString();
                }
            }
        } else {
            try {
                date = deliveryTime;
            } catch (Exception e) {
                date = LocalDate.now().plusDays(1).toString();
            }
        }

        return new String[]{date, time};
    }

    /**
     * 解析地址信息
     */
    private String[] parseAddress(String fullAddress) {
        String province = "广东省";
        String city = "广州市";
        String district = "天河区";
        String detailAddress = fullAddress;

        if (fullAddress != null) {
            if (fullAddress.contains("广东省")) province = "广东省";
            if (fullAddress.contains("广州市")) city = "广州市";
            if (fullAddress.contains("天河区")) district = "天河区";

            detailAddress = fullAddress.replace(province, "")
                    .replace(city, "")
                    .replace(district, "")
                    .trim();
        }

        return new String[]{province, city, district, detailAddress};
    }

    private Reservation buildReservation(Order order, CartItem cartItem, LocalDate reservationDate,
                                         String reservationTime, String[] addressParts) {
        Reservation reservation = new Reservation();
        reservation.setUserId(order.getUserId());
        reservation.setFlowerId(cartItem.getFlowerId());
        reservation.setFlowerName(cartItem.getFlowerName());
        reservation.setQuantity(cartItem.getQuantity());
        reservation.setUnitPrice(cartItem.getUnitPrice());
        reservation.setTotalPrice(cartItem.getTotalPrice());
        reservation.setRecipientName(order.getRecipientName());
        reservation.setRecipientPhone(order.getRecipientPhone());
        reservation.setProvince(addressParts[0]);
        reservation.setCity(addressParts[1]);
        reservation.setDistrict(addressParts[2]);
        reservation.setDetailAddress(addressParts[3]);
        reservation.setFullAddress(order.getShippingAddress());
        reservation.setReservationDate(reservationDate);
        reservation.setReservationTime(reservationTime);
        reservation.setStatus("待处理");

        String reservationNote = order.getNote();
        if (order.getPreorderId() != null && !order.getPreorderId().isEmpty()) {
            if (!reservationNote.contains("预订ID:")) {
                reservationNote += " | 预订ID: " + order.getPreorderId();
            }
        } else {
            logger.warn("⚠️ 订单预订单ID为空，订单ID: {}", order.getId());
            String reservationId = "RES" + System.currentTimeMillis() + String.format("%03d", new Random().nextInt(1000));
            reservationNote += " | 预订ID: " + reservationId;
        }
        reservation.setNote(reservationNote);

        reservation.setOrder(order);
        return reservation;
    }

    // ==================== 订单查询 ====================

    /**
     * 获取用户订单（支持预订订单筛选）
     */
    public Map<String, Object> getUserOrdersWithPagination(Long userId, String status, Boolean isReservation, int page, int size) {
        Map<String, Object> result = new HashMap<>();

        try {
            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Order.desc("createdTime")));
            Page<Order> orderPage;

            // ✅ 核心修改：根据 isReservation 参数决定查询方式
            if (isReservation != null) {
                if (isReservation) {
                    // 查询预订订单（通过 note 字段筛选）
                    logger.info("查询预订订单 - 用户ID: {}, 状态: {}", userId, status);

                    if (status == null || status.isEmpty() || "all".equals(status)) {
                        // 查询所有预订订单
                        orderPage = orderRepository.findByUserIdAndNoteContaining(
                                userId, "预订订单", pageable);
                    } else {
                        // 查询指定状态的预订订单
                        String chineseStatus = mapStatusToChinese(status);
                        orderPage = orderRepository.findByUserIdAndStatusAndNoteContaining(
                                userId, chineseStatus, "预订订单", pageable);
                    }
                } else {
                    // 查询非预订订单
                    logger.info("查询非预订订单 - 用户ID: {}, 状态: {}", userId, status);

                    if (status == null || status.isEmpty() || "all".equals(status)) {
                        // 查询所有非预订订单
                        orderPage = orderRepository.findByUserIdAndNoteNotContaining(
                                userId, "预订订单", pageable);
                    } else {
                        // 查询指定状态的非预订订单
                        String chineseStatus = mapStatusToChinese(status);
                        orderPage = orderRepository.findByUserIdAndStatusAndNoteNotContaining(
                                userId, chineseStatus, "预订订单", pageable);
                    }
                }
            } else {
                // 普通查询（不区分是否预订）
                logger.info("查询所有订单 - 用户ID: {}, 状态: {}", userId, status);

                if (status == null || status.isEmpty() || "all".equals(status)) {
                    orderPage = orderRepository.findByUserId(userId, pageable);
                } else if ("completed".equals(status)) {
                    orderPage = orderRepository.findByUserIdAndStatusIn(userId,
                            Arrays.asList("已完成", "已评价"), pageable);
                } else {
                    String chineseStatus = mapStatusToChinese(status);
                    orderPage = orderRepository.findByUserIdAndStatus(userId, chineseStatus, pageable);
                }
            }

            List<Order> orders = orderPage.getContent();

            // 为每个订单加载订单项
            for (Order order : orders) {
                List<OrderItem> items = orderItemRepository.findByOrderId(order.getId());
                order.setOrderItems(items);
            }

            result.put("orders", orders);
            result.put("totalCount", orderPage.getTotalElements());
            result.put("totalPages", orderPage.getTotalPages());
            result.put("currentPage", page);
            result.put("pageSize", size);

            logger.info("获取用户 {} 订单列表 - 状态: {}, 是否预订: {}, 总数: {}",
                    userId, status, isReservation, orderPage.getTotalElements());

        } catch (Exception e) {
            logger.error("获取用户订单列表失败: {}", e.getMessage(), e);
            result.put("orders", new ArrayList<>());
            result.put("totalCount", 0L);
            result.put("totalPages", 0);
            result.put("currentPage", page);
            result.put("pageSize", size);
        }

        return result;
    }

    /**
     * 映射前端状态到中文状态
     */
    private String mapStatusToChinese(String status) {
        if (status == null) return null;

        switch (status.toLowerCase()) {
            case "pending":
                return "待支付";
            case "paid":
                return "已支付";
            case "shipped":
                return "已发货";
            case "received":
                return "已收货";
            case "completed":
            case "finished":
                return "已完成";
            case "cancelled":
            case "canceled":
                return "已取消";
            case "reviewed":
                return "已评价";
            default:
                // 如果已经是中文状态，直接返回
                if (status.contains("支付") || status.contains("发货") ||
                        status.contains("收货") || status.contains("完成") ||
                        status.contains("取消") || status.contains("评价")) {
                    return status;
                }
                return status;
        }
    }

    private void loadOrderItems(List<Order> orders) {
        for (Order order : orders) {
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(order.getId());
            order.setOrderItems(orderItems);
        }
    }

    /**
     * 根据订单ID获取预订记录
     */
    public List<Reservation> getReservationsByOrderId(Long orderId) {
        try {
            // 这里调用您的reservationRepository
            return reservationRepository.findByOrderId(orderId);
        } catch (Exception e) {
            logger.error("获取订单预订记录失败: {}", e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    // ==================== 库存管理常量 ====================

    // 库存锁定状态
    private static final String STOCK_LOCKED = "LOCKED";     // 已锁定
    private static final String STOCK_DEDUCTED = "DEDUCTED"; // 已扣除
    private static final String STOCK_RESTORED = "RESTORED"; // 已恢复

// ==================== 库存管理方法 ====================

    /**
     * 下单时锁定库存（所有类型订单）
     */
    public void lockStockOnOrderCreation(List<CartItem> cartItems, boolean isReservationOrder) {
        logger.info("🔒 开始锁定库存 - 商品数量: {}, 是否预订订单: {}", cartItems.size(), isReservationOrder);

        for (CartItem cartItem : cartItems) {
            Flower flower = flowerRepository.findById(cartItem.getFlowerId())
                    .orElseThrow(() -> new RuntimeException("商品不存在: " + cartItem.getFlowerId()));

            long stock = flower.getStock();
            int quantity = cartItem.getQuantity();

            // 检查库存是否足够
            if (stock < quantity) {
                throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + stock + "，需求数量: " + quantity);
            }

            // 扣减库存（锁定）
            long newStock = stock - quantity;
            flower.setStock(newStock);
            flowerRepository.save(flower);

            logger.info("✅ 下单锁定库存 - 商品: {} (ID: {}), 数量: {}, 原库存: {}, 新库存: {}, 订单类型: {}",
                    flower.getName(), flower.getId(), quantity, stock, newStock,
                    isReservationOrder ? "预订订单" : "普通订单");
        }
    }

    /**
     * 发货时确认库存扣除（正式占用）
     */
    private void confirmStockDeductionOnShipping(Long orderId) {
        logger.info("🚚 发货确认库存扣除 - 订单ID: {}", orderId);

        List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);

        for (OrderItem item : orderItems) {
            Flower flower = flowerRepository.findById(item.getFlowerId()).orElse(null);
            if (flower != null) {
                // 记录日志，库存已经在上一步锁定，这里只是确认
                logger.info("📦 发货确认库存 - 商品: {} (ID: {}), 数量: {}, 当前库存: {}",
                        flower.getName(), flower.getId(), item.getQuantity(), flower.getStock());
            }
        }
    }

    /**
     * 取消订单时恢复库存
     */
    private void restoreStockOnCancellation(Long orderId) {
        try {
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);

            if (orderItems.isEmpty()) {
                logger.warn("订单 {} 没有订单项，无需恢复库存", orderId);
                return;
            }

            logger.info("开始为订单 {} 恢复库存，包含 {} 个商品", orderId, orderItems.size());

            for (OrderItem item : orderItems) {
                try {
                    Flower flower = flowerRepository.findById(item.getFlowerId()).orElse(null);
                    if (flower != null) {
                        long currentStock = flower.getStock();
                        int itemQuantity = item.getQuantity();
                        long newStock = currentStock + itemQuantity;

                        flower.setStock(newStock);
                        flowerRepository.save(flower);

                        logger.info("✅ 恢复库存成功 - 商品: {} (ID: {}), 数量: {}, 原库存: {}, 新库存: {}",
                                item.getFlowerName(), item.getFlowerId(), itemQuantity, currentStock, newStock);
                    } else {
                        logger.warn("商品 {} 不存在，无法恢复库存", item.getFlowerId());
                    }
                } catch (Exception e) {
                    logger.error("恢复商品 {} 库存失败: {}", item.getFlowerName(), e.getMessage(), e);
                    // 继续恢复其他商品，不中断整个流程
                }
            }

            logger.info("✅ 订单 {} 库存恢复完成", orderId);
        } catch (Exception e) {
            logger.error("恢复订单库存失败: {}", e.getMessage(), e);
            // 即使库存恢复失败，也不影响订单取消的主要流程
            throw new RuntimeException("库存恢复失败，但订单已取消");
        }
    }

// ==================== 统一的订单项创建方法 ====================

    /**
     * 创建订单项（统一处理，不包含库存逻辑）
     */
    private void createOrderItems(Order order, List<CartItem> cartItems) {
        List<OrderItem> orderItems = cartItems.stream().map(cartItem -> {
            OrderItem orderItem = new OrderItem(
                    order.getId(),
                    cartItem.getFlowerId(),
                    cartItem.getFlowerName(),
                    cartItem.getImageUrl(),
                    cartItem.getQuantity(),
                    cartItem.getUnitPrice()
            );
            return orderItemRepository.save(orderItem);
        }).collect(Collectors.toList());

        order.setOrderItems(orderItems);
    }

    /**
     * 创建单个订单项（统一处理，不包含库存逻辑）
     */
    private void createSingleOrderItem(Order order, Flower flower, Integer quantity) {
        OrderItem orderItem = new OrderItem(
                order.getId(),
                flower.getId(),
                flower.getName(),
                flower.getImageUrl(),
                quantity,
                BigDecimal.valueOf(flower.getPrice())
        );

        OrderItem savedOrderItem = orderItemRepository.save(orderItem);

        logger.info("✅ 订单项保存成功 - 订单项ID: {}, 商品: {}, 数量: {}",
                savedOrderItem.getId(), flower.getName(), quantity);
    }

    // ==================== 清理预订订单异常订单项 ====================

    private void cleanupInvalidReservationItems(Long orderId, List<OrderItem> orderItems) {
        List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
        if (!reservations.isEmpty()) {
            Set<Long> reservationFlowerIds = reservations.stream()
                    .map(Reservation::getFlowerId)
                    .collect(Collectors.toSet());

            Set<Long> orderItemFlowerIds = orderItems.stream()
                    .map(OrderItem::getFlowerId)
                    .collect(Collectors.toSet());

            logger.info("预订商品IDs: {}, 订单项商品IDs: {}",
                    reservationFlowerIds, orderItemFlowerIds);

            boolean hasInvalidItems = false;
            for (OrderItem item : orderItems) {
                if (!reservationFlowerIds.contains(item.getFlowerId())) {
                    logger.warn("⚠️ 发现不属于预订的订单项: {} (ID: {})",
                            item.getFlowerName(), item.getFlowerId());
                    hasInvalidItems = true;
                    // 清理这个异常订单项
                    orderItemRepository.delete(item);
                    logger.info("✅ 已清理异常订单项: {}", item.getFlowerName());
                }
            }

            if (hasInvalidItems) {
                // 重新获取清理后的订单项
                orderItems = orderItemRepository.findByOrderId(orderId);
                logger.info("清理后订单项数量: {}", orderItems.size());
            }
        }
    }

    private void updateReservationStatus(Long orderId, String status) {
        List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
        for (Reservation reservation : reservations) {
            reservation.setStatus(status);
            reservationRepository.save(reservation);
            logger.info("更新预订记录状态为{} - 预订ID: {}, 订单ID: {}", status, reservation.getId(), orderId);
        }
    }

    // ==================== 订单操作 ====================

    /**
     * 支付订单方法 - 添加支付方式验证
     */
    public void payOrder(Long orderId, String paymentMethod) {
        logger.info("💰 开始支付订单 - 订单ID: {}, 支付方式: {}", orderId, paymentMethod);

        // 1. 验证支付方式是否可用
        if (!isPaymentMethodEnabled(paymentMethod)) {
            logger.error("❌ 支付方式不可用 - 订单ID: {}, 支付方式: {}", orderId, paymentMethod);
            throw new RuntimeException("该支付方式暂不可用");
        }

        // 2. 获取订单
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        logger.info("订单详情 - 订单ID: {}, 状态: {}, 金额: {}, 是否预订订单: {}",
                orderId, order.getStatus(), order.getTotalAmount(), isReservationOrder(order));

        // 3. 检查订单状态
        if (!"待支付".equals(order.getStatus())) {
            logger.error("❌ 订单状态不允许支付 - 订单ID: {}, 状态: {}", orderId, order.getStatus());
            throw new RuntimeException("订单状态不允许支付，当前状态：" + order.getStatus());
        }

        // 4. 获取订单项（验证库存是否还足够）
        List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);
        if (orderItems.isEmpty()) {
            throw new RuntimeException("订单没有商品项");
        }

        // 5. 更新订单状态和支付方式
        order.setStatus("已支付");
        order.setPaymentMethod(paymentMethod);
        order.setPaymentStatus("已支付");
        order.setUpdatedTime(LocalDateTime.now());

        // 保存订单
        orderRepository.save(order);

        // 6. 如果是普通订单，清空购物车
        if (!isReservationOrder(order)) {
            clearCartAfterPayment(order, orderItems);
        }

        logger.info("✅ 支付成功 - 订单ID: {}, 支付方式: {}, 库存状态: 已锁定",
                orderId, paymentMethod);
    }

    public Optional<Order> findById(Long orderId) {
        return orderRepository.findById(orderId);
    }

    /**
     * 保存订单
     */
    public Order saveOrder(Order order) {
        try {
            if (order.getCreatedTime() == null) {
                order.setCreatedTime(LocalDateTime.now());
            }
            order.setUpdatedTime(LocalDateTime.now());

            Order savedOrder = orderRepository.save(order);
            logger.info("保存订单成功 - 订单ID: {}, 订单号: {}, 状态: {}",
                    savedOrder.getId(), savedOrder.getOrderNumber(), savedOrder.getStatus());
            return savedOrder;
        } catch (Exception e) {
            logger.error("保存订单失败: {}", e.getMessage(), e);
            throw new RuntimeException("保存订单失败: " + e.getMessage());
        }
    }

    /**
     * 保存订单项
     */
    public OrderItem saveOrderItem(OrderItem orderItem) {
        try {
            OrderItem savedOrderItem = orderItemRepository.save(orderItem);
            logger.info("保存订单项成功 - 订单项ID: {}, 订单ID: {}, 商品: {}",
                    savedOrderItem.getId(), savedOrderItem.getOrderId(), savedOrderItem.getFlowerName());
            return savedOrderItem;
        } catch (Exception e) {
            logger.error("保存订单项失败: {}", e.getMessage(), e);
            throw new RuntimeException("保存订单项失败: " + e.getMessage());
        }
    }

    // ==================== 订单收货相关 ====================

    public boolean canReviewOrder(Order order) {
        return orderValidationService.canReviewOrder(order);
    }


    /**
     * 修复订单状态同步方法 - 支持中英文状态
     */
    @Transactional
    public void syncOrderStatusFromReservation(Long orderId) {
        try {
            Order order = getOrderById(orderId);

            if (!isReservationOrder(order)) {
                logger.info("订单 {} 不是预订订单，无需同步", orderId);
                return;
            }

            // 检查订单当前状态
            String currentStatus = order.getStatus();
            if (STATUS_RECEIVED.equals(currentStatus) || STATUS_COMPLETED.equals(currentStatus)) {
                logger.info("订单 {} 当前状态为 {}，已确认收货，无需同步", orderId, currentStatus);
                return;
            }

            // 获取预订记录
            List<Reservation> reservations = reservationService.getReservationsByOrderId(orderId);
            if (reservations.isEmpty()) {
                logger.info("订单 {} 没有预订记录", orderId);
                return;
            }

            // ✅ 修复：检查预订记录状态（中英文兼容）
            boolean hasShippedReservation = reservations.stream()
                    .anyMatch(res -> RESERVATION_SHIPPED.equals(res.getStatus()) || "shipped".equals(res.getStatus()));

            // ✅ 修复：检查预订记录是否已确认（中英文兼容）
            boolean hasConfirmedReservation = reservations.stream()
                    .anyMatch(res -> RESERVATION_CONFIRMED.equals(res.getStatus()) || "confirmed".equals(res.getStatus()));

            // 如果预订记录已发货，但订单状态是"已支付"，则同步更新
            if (hasShippedReservation && STATUS_PAID.equals(order.getStatus())) {
                String oldStatus = order.getStatus();
                order.setStatus(STATUS_SHIPPED);
                order.setUpdatedTime(LocalDateTime.now());
                orderRepository.save(order);

                logger.info("✅ 已同步订单状态：订单ID {} 从 {} 更新为 已发货",
                        orderId, oldStatus);
            } else if (hasConfirmedReservation && !hasShippedReservation) {
                logger.info("预订记录已确认但未发货，订单 {} 保持已支付状态", orderId);
            } else {
                logger.info("订单状态无需同步 - 订单ID: {}, 当前状态: {}, 预订记录状态: {}",
                        orderId, order.getStatus(), reservations.get(0).getStatus());
            }

        } catch (Exception e) {
            logger.error("同步订单状态失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 解析配送结束时间
     */
    private LocalDateTime parseDeliveryEndTime(LocalDate reservationDate, String reservationTime) {
        try {
            // 处理各种时间格式
            if (reservationTime == null || reservationTime.trim().isEmpty()) {
                // 默认返回预订日期的23:59
                return LocalDateTime.of(reservationDate, LocalTime.of(23, 59));
            }

            String timeStr = reservationTime.trim();

            // 处理格式如 "11:00-13:00" 或 "2025-12-13 11:00-13:00"
            if (timeStr.contains("-")) {
                String[] parts = timeStr.split("-");

                // 如果包含空格，可能是"日期 时间-时间"格式
                if (timeStr.contains(" ")) {
                    String[] dateTimeParts = timeStr.split(" ");
                    if (dateTimeParts.length >= 2) {
                        String timePart = dateTimeParts[1];
                        String[] timeParts = timePart.split("-");
                        if (timeParts.length == 2) {
                            String endTimeStr = timeParts[1].trim();
                            return parseTimeString(reservationDate, endTimeStr);
                        }
                    }
                } else if (parts.length == 2) {
                    // 纯时间格式 "11:00-13:00"
                    String endTimeStr = parts[1].trim();
                    return parseTimeString(reservationDate, endTimeStr);
                }
            }

            // 尝试直接解析时间
            return parseTimeString(reservationDate, timeStr);

        } catch (Exception e) {
            logger.error("解析配送时间失败: {}, 错误: {}", reservationTime, e.getMessage());
            // 默认返回预订日期的23:59
            return LocalDateTime.of(reservationDate, LocalTime.of(23, 59));
        }
    }

    /**
     * 解析时间字符串为LocalDateTime
     */
    private LocalDateTime parseTimeString(LocalDate date, String timeStr) {
        try {
            // 去除可能的日期部分
            String cleanTime = timeStr;
            if (cleanTime.contains(" ")) {
                String[] parts = cleanTime.split(" ");
                cleanTime = parts[parts.length - 1]; // 取最后一个部分
            }

            // 支持多种时间格式
            DateTimeFormatter[] formatters = {
                    DateTimeFormatter.ofPattern("HH:mm"),
                    DateTimeFormatter.ofPattern("HH:mm:ss"),
                    DateTimeFormatter.ofPattern("H:mm"),
                    DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
            };

            for (DateTimeFormatter formatter : formatters) {
                try {
                    LocalTime time = LocalTime.parse(cleanTime, formatter);
                    return LocalDateTime.of(date, time);
                } catch (Exception e) {
                    // 继续尝试下一个格式
                }
            }

            // 如果都无法解析，尝试处理常见的特殊格式
            if (cleanTime.matches("\\d{1,2}")) {
                // 只有小时，没有分钟
                int hour = Integer.parseInt(cleanTime);
                return LocalDateTime.of(date, LocalTime.of(hour, 0));
            }

        } catch (Exception e) {
            logger.error("解析时间字符串失败: {}", timeStr, e);
        }

        // 默认返回指定日期的23:59
        return LocalDateTime.of(date, LocalTime.of(23, 59));
    }

    // ==================== 订单发货 ====================

    /**
     * 管理员发货订单（带物流信息）
     */
    @Transactional
    public void shipOrder(Long orderId, String shippingCompany, String shippingNumber) {
        Order order = getOrderById(orderId);

        logger.info("开始发货订单 - 订单ID: {}, 当前状态: {}, 预订单ID: {}",
                orderId, order.getStatus(), order.getPreorderId());

        // 检查订单状态是否可以发货
        if (!STATUS_PAID.equals(order.getStatus())) {
            throw new RuntimeException("只有已支付的订单可以发货。当前状态: " + order.getStatus());
        }

        // ✅ 修复：发货时确认库存扣除
        confirmStockDeductionOnShipping(orderId);

        // 设置发货信息
        order.setStatus(STATUS_SHIPPED);
        order.setShippingCompany(shippingCompany);
        order.setShippingNumber(shippingNumber);
        order.setShippedTime(LocalDateTime.now());  // 设置发货时间
        order.setUpdatedTime(LocalDateTime.now());

        orderRepository.save(order);

        logger.info("订单发货成功 - 订单ID: {}, 订单号: {}, 物流公司: {}, 物流单号: {}, 发货时间: {}",
                orderId, order.getOrderNumber(), shippingCompany, shippingNumber, order.getShippedTime());
    }

    /**
     * 管理员发货订单（默认物流信息）
     */
    @Transactional
    public void shipOrder(Long orderId) {
        shipOrder(orderId, "未填写", "未填写");
    }

    // ==================== 确认收货 ====================

    /**
     * 确认收货（用户端）
     */
    @Transactional
    public void confirmReceipt(Long orderId, Long userId) {
        Order order = getOrderByIdAndUserId(orderId, userId);

        logger.info("用户确认收货 - 订单ID: {}, 当前状态: {}, 预订单ID: {}",
                orderId, order.getStatus(), order.getPreorderId());

        // 检查订单状态是否可以确认收货
        if (!STATUS_SHIPPED.equals(order.getStatus())) {
            throw new RuntimeException("只有已发货的订单可以确认收货。当前状态: " + order.getStatus());
        }

        // 对于预订订单，需要检查是否可以确认收货
        if (isReservationOrder(order)) {
            if (!canConfirmReservationOrder(order)) {
                throw new RuntimeException("还未到配送时间，暂时无法确认收货");
            }
        }

        // ✅ 关键修改：确认收货后直接标记为已完成（不再是已收货）
        order.setStatus(STATUS_COMPLETED);  // 改为已完成
        order.setReceivedTime(LocalDateTime.now());
        order.setUpdatedTime(LocalDateTime.now());

        orderRepository.save(order);

        logger.info("✅ 确认收货成功 - 订单ID: {}, 订单号: {}, 新状态: 已完成, 收货时间: {}",
                orderId, order.getOrderNumber(), order.getReceivedTime());
    }

    /**
     * 确认收货（管理员端）
     */
    @Transactional
    public void confirmReceipt(Long orderId) {
        Order order = getOrderById(orderId);

        logger.info("确认收货 - 订单ID: {}, 当前状态: {}, 预订单ID: {}",
                orderId, order.getStatus(), order.getPreorderId());

        // 检查订单状态是否可以确认收货
        if (!STATUS_SHIPPED.equals(order.getStatus())) {
            throw new RuntimeException("只有已发货的订单可以确认收货。当前状态: " + order.getStatus());
        }

        // 对于预订订单，需要检查是否可以确认收货
        if (isReservationOrder(order)) {
            if (!canConfirmReservationOrder(order)) {
                throw new RuntimeException("还未到配送时间，暂时无法确认收货");
            }
        }

        // ✅ 关键修改：确认收货后直接标记为已完成
        order.setStatus(STATUS_COMPLETED);  // 改为已完成
        order.setReceivedTime(LocalDateTime.now());
        order.setUpdatedTime(LocalDateTime.now());

        orderRepository.save(order);

        logger.info("✅ 确认收货成功 - 订单ID: {}, 订单号: {}, 新状态: 已完成, 收货时间: {}",
                orderId, order.getOrderNumber(), order.getReceivedTime());
    }


    // ==================== 订单删除 ====================

    // 删除订单（完全删除数据库记录）- 用户端
    @Transactional
    public void deleteOrder(Long orderId, Long userId) {
        // 先验证订单存在且属于该用户
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new RuntimeException("订单不存在或无权操作"));

        try {
            // 1. 先删除取消原因记录（避免外键约束）
            // 使用正确的方法 - 如果Repository有findAllByOrderId方法，使用它
            // 如果没有，使用deleteByOrderId方法
            try {
                // 尝试使用删除方法
                orderCancelReasonRepository.deleteByOrderId(orderId);
                logger.info("删除取消原因记录，订单ID: {}", orderId);
            } catch (Exception e) {
                // 如果没有deleteByOrderId方法，尝试其他方式
                logger.warn("使用deleteByOrderId失败，尝试其他方法: {}", e.getMessage());

                // 方法1：先查找再删除
                List<OrderCancelReason> cancelReasons = new ArrayList<>();
                Optional<OrderCancelReason> cancelReasonOpt = orderCancelReasonRepository.findByOrderId(orderId);
                if (cancelReasonOpt.isPresent()) {
                    cancelReasons.add(cancelReasonOpt.get());
                    orderCancelReasonRepository.deleteAll(cancelReasons);
                    logger.info("删除取消原因记录: {} 条，订单ID: {}", cancelReasons.size(), orderId);
                }
            }

            // 2. 删除预订记录（如果存在）
            List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
            if (!reservations.isEmpty()) {
                reservationRepository.deleteAll(reservations);
                logger.info("删除预订记录: {} 条，订单ID: {}", reservations.size(), orderId);
            }

            // 3. 先删除订单项（外键关联的数据）
            orderItemRepository.deleteByOrderId(orderId);

            // 4. 再删除订单本身
            orderRepository.deleteById(orderId);

            logger.info("订单删除成功，订单ID: {}, 用户ID: {}", orderId, userId);
        } catch (Exception e) {
            logger.error("删除订单失败: {}", e.getMessage());
            throw new RuntimeException("删除订单失败: " + e.getMessage());
        }
    }

    // 管理员删除订单
    @Transactional
    public void deleteOrderByAdmin(Long orderId) {
        Order order = getOrderById(orderId);

        try {
            // 先删除预订记录（如果存在）
            List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
            if (!reservations.isEmpty()) {
                reservationRepository.deleteAll(reservations);
                logger.info("管理员删除预订记录: {} 条，订单ID: {}", reservations.size(), orderId);
            }

            // 先删除订单项
            orderItemRepository.deleteByOrderId(orderId);

            // 再删除订单本身
            orderRepository.deleteById(orderId);

            logger.info("管理员删除订单成功，订单ID: {}", orderId);
        } catch (Exception e) {
            logger.error("管理员删除订单失败: {}", e.getMessage());
            throw new RuntimeException("删除订单失败: " + e.getMessage());
        }
    }

    // ==================== 管理员功能 ====================

    /**
     * 获取待发货订单列表
     */
    public Map<String, Object> getPendingShipmentOrders(int page, int size) {
        Map<String, Object> result = new HashMap<>();

        try {
            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.ASC, "createdTime"));
            List<Order> orders = orderRepository.findByStatusWithPagination(STATUS_PAID, pageable);
            long totalCount = orderRepository.countByStatus(STATUS_PAID);

            int totalPages = (int) Math.ceil((double) totalCount / size);

            result.put("orders", orders);
            result.put("totalCount", totalCount);
            result.put("totalPages", totalPages);

        } catch (Exception e) {
            logger.error("获取待发货订单列表失败", e);
            result.put("orders", new ArrayList<>());
            result.put("totalCount", 0L);
            result.put("totalPages", 0);
        }

        return result;
    }

    /**
     * 获取所有预订订单（管理员）
     */
    public Map<String, Object> getAllReservationsWithPagination(String status, int page, int size) {
        Map<String, Object> result = new HashMap<>();

        try {
            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdTime"));
            List<Reservation> reservations;
            long totalCount;

            if (status != null && !status.isEmpty()) {
                reservations = reservationRepository.findByStatusWithPagination(status, pageable);
                totalCount = reservationRepository.countByStatus(status);
            } else {
                reservations = reservationRepository.findAllWithPagination(pageable);
                totalCount = reservationRepository.count();
            }

            // 加载关联的订单信息
            for (Reservation reservation : reservations) {
                if (reservation.getOrderId() != null) {
                    Order order = orderRepository.findById(reservation.getOrderId()).orElse(null);
                    reservation.setOrder(order);
                }
            }

            int totalPages = (int) Math.ceil((double) totalCount / size);

            result.put("reservations", reservations);
            result.put("totalCount", totalCount);
            result.put("totalPages", totalPages);

        } catch (Exception e) {
            logger.error("管理员获取预订订单列表失败", e);
            result.put("reservations", new ArrayList<>());
            result.put("totalCount", 0L);
            result.put("totalPages", 0);
        }

        return result;
    }

    /**
     * 获取所有订单（管理员）- 支持分页、状态筛选和关键词搜索
     */
    public Map<String, Object> getAllOrdersWithPagination(String status, String keyword, int page, int size) {
        Map<String, Object> result = new HashMap<>();

        try {
            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdTime"));
            List<Order> orders;
            long totalCount;

            if (status != null && !status.isEmpty() && keyword != null && !keyword.isEmpty()) {
                orders = orderRepository.findAllByStatusAndKeywordWithPagination(status, keyword, pageable);
                totalCount = orderRepository.countAllByStatusAndKeyword(status, keyword);
            } else if (status != null && !status.isEmpty()) {
                orders = orderRepository.findAllByStatusWithPagination(status, pageable);
                totalCount = orderRepository.countAllByStatus(status);
            } else if (keyword != null && !keyword.isEmpty()) {
                orders = orderRepository.findAllByKeywordWithPagination(keyword, pageable);
                totalCount = orderRepository.countAllByKeyword(keyword);
            } else {
                orders = orderRepository.findAllWithPagination(pageable);
                totalCount = orderRepository.count();
            }

            // 为每个订单加载订单项和用户信息
            loadOrderItemsAndUserInfo(orders);

            int totalPages = (int) Math.ceil((double) totalCount / size);

            result.put("orders", orders);
            result.put("totalCount", totalCount);
            result.put("totalPages", totalPages);

        } catch (Exception e) {
            logger.error("管理员获取订单列表失败", e);
            result.put("orders", new ArrayList<>());
            result.put("totalCount", 0L);
            result.put("totalPages", 0);
        }

        return result;
    }

    private void loadOrderItemsAndUserInfo(List<Order> orders) {
        for (Order order : orders) {
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(order.getId());
            order.setOrderItems(orderItems);

            if (order.getUserId() != null) {
                User user = userRepository.findById(order.getUserId()).orElse(null);
                if (user != null) {
                    order.setUser(user);
                }
            }
        }
    }

    /**
     * 获取管理员订单统计
     */
    public OrderStatsDTO getAdminOrderStats() {
        OrderStatsDTO stats = new OrderStatsDTO();

        try {
            stats.setTotalOrders(orderRepository.count());
            stats.setTodayOrders(orderRepository.countTodayOrders());

            // 待处理订单数 = 已支付的订单数（等待发货）
            stats.setPendingOrders(orderRepository.countByStatus(STATUS_PAID));

            // 统计各状态订单数
            stats.setPendingPaymentOrders(orderRepository.countByStatus(STATUS_PENDING));
            stats.setPaidOrders(orderRepository.countByStatus(STATUS_PAID));
            stats.setShippedOrders(orderRepository.countByStatus(STATUS_SHIPPED));
            stats.setReceivedOrders(orderRepository.countByStatus(STATUS_RECEIVED));
            stats.setCompletedOrders(orderRepository.countByStatus(STATUS_COMPLETED));
            stats.setCancelledOrders(orderRepository.countByStatus(STATUS_CANCELLED));

            // 预订订单数
            stats.setReservationOrders(orderRepository.countByNoteContaining("预订订单"));

            // 今日收入
            double todayRevenue = orderRepository.sumTodayRevenue();
            stats.setTodayRevenue(todayRevenue);

            // 总收入
            double totalRevenue = orderRepository.sumTotalRevenue();
            stats.setTotalRevenue(totalRevenue);

            logger.info("管理员订单统计完成 - 总订单: {}, 今日订单: {}, 待发货: {}, 总收入: {}, 今日收入: {}",
                    stats.getTotalOrders(), stats.getTodayOrders(), stats.getPendingOrders(),
                    stats.getTotalRevenue(), stats.getTodayRevenue());

        } catch (Exception e) {
            logger.error("获取管理员订单统计失败", e);
            // 设置默认值
            stats.setTotalOrders(0L);
            stats.setTodayOrders(0L);
            stats.setPendingOrders(0L);
            stats.setPendingPaymentOrders(0L);
            stats.setPaidOrders(0L);
            stats.setShippedOrders(0L);
            stats.setReceivedOrders(0L);
            stats.setCompletedOrders(0L);
            stats.setCancelledOrders(0L);
            stats.setReservationOrders(0L);
            stats.setTodayRevenue(0.0);
            stats.setTotalRevenue(0.0);
        }

        return stats;
    }

    /**
     * 根据多个条件筛选订单（用于导出）
     */
    public List<Order> getOrdersForExport(String status, String keyword, String paymentStatus,
                                          String startDate, String endDate) {
        try {
            Map<String, Object> result = getAllOrdersWithPagination(status, keyword, 1, Integer.MAX_VALUE);
            @SuppressWarnings("unchecked")
            List<Order> allOrders = (List<Order>) result.get("orders");

            // 日期筛选
            if (startDate != null && !startDate.isEmpty() && endDate != null && !endDate.isEmpty()) {
                LocalDateTime start = LocalDateTime.parse(startDate + "T00:00:00");
                LocalDateTime end = LocalDateTime.parse(endDate + "T23:59:59");

                allOrders = allOrders.stream()
                        .filter(order -> {
                            if (order.getCreatedTime() == null) return false;
                            return !order.getCreatedTime().isBefore(start) && !order.getCreatedTime().isAfter(end);
                        })
                        .collect(Collectors.toList());
            }

            return allOrders;
        } catch (Exception e) {
            logger.error("获取导出订单数据失败", e);
            return new ArrayList<>();
        }
    }

    /**
     * 获取总订单数
     */
    public Long getTotalOrders() {
        return orderRepository.count();
    }

    /**
     * 获取今日订单数
     */
    public Long countTodayOrders() {
        return orderRepository.countTodayOrders();
    }

    /**
     * 获取总收入
     */
    public Double getTotalRevenue() {
        Double revenue = orderRepository.sumTotalRevenue();
        return revenue != null ? revenue : 0.0;
    }

    /**
     * 获取今日收入
     */
    public Double getTodayRevenue() {
        Double revenue = orderRepository.sumTodayRevenue();
        return revenue != null ? revenue : 0.0;
    }

    /**
     * 获取销售图表数据
     */
    public Map<String, Object> getSalesChartData(String timeRange) {
        Map<String, Object> result = new HashMap<>();

        try {
            LocalDate now = LocalDate.now();
            List<Map<String, Object>> data = new ArrayList<>();
            DateTimeFormatter formatter;

            switch (timeRange.toLowerCase()) {
                case "week":
                    // 获取最近7天的数据
                    formatter = DateTimeFormatter.ofPattern("MM-dd");
                    for (int i = 6; i >= 0; i--) {
                        LocalDate date = now.minusDays(i);
                        String dateStr = date.format(formatter);

                        // 查询当天的订单数和销售额
                        Long count = orderRepository.countByDate(date);
                        Double revenue = orderRepository.sumRevenueByDate(date);

                        Map<String, Object> dayData = new HashMap<>();
                        dayData.put("date", dateStr);
                        dayData.put("orders", count != null ? count : 0);
                        dayData.put("revenue", revenue != null ? revenue : 0.0);
                        data.add(dayData);
                    }
                    break;

                case "month":
                    // 获取最近30天的数据
                    formatter = DateTimeFormatter.ofPattern("MM-dd");
                    for (int i = 29; i >= 0; i--) {
                        LocalDate date = now.minusDays(i);
                        String dateStr = date.format(formatter);

                        Long count = orderRepository.countByDate(date);
                        Double revenue = orderRepository.sumRevenueByDate(date);

                        Map<String, Object> dayData = new HashMap<>();
                        dayData.put("date", dateStr);
                        dayData.put("orders", count != null ? count : 0);
                        dayData.put("revenue", revenue != null ? revenue : 0.0);
                        data.add(dayData);
                    }
                    break;

                case "year":
                    // 获取最近12个月的数据
                    formatter = DateTimeFormatter.ofPattern("yyyy-MM");
                    for (int i = 11; i >= 0; i--) {
                        LocalDate date = now.minusMonths(i);
                        String monthStr = date.format(formatter);

                        // 查询当月的订单数和销售额
                        Long count = orderRepository.countByMonth(date.getYear(), date.getMonthValue());
                        Double revenue = orderRepository.sumRevenueByMonth(date.getYear(), date.getMonthValue());

                        Map<String, Object> monthData = new HashMap<>();
                        monthData.put("date", monthStr);
                        monthData.put("orders", count != null ? count : 0);
                        monthData.put("revenue", revenue != null ? revenue : 0.0);
                        data.add(monthData);
                    }
                    break;

                default:
                    // 默认为最近7天
                    formatter = DateTimeFormatter.ofPattern("MM-dd");
                    for (int i = 6; i >= 0; i--) {
                        LocalDate date = now.minusDays(i);
                        String dateStr = date.format(formatter);

                        Map<String, Object> dayData = new HashMap<>();
                        dayData.put("date", dateStr);
                        dayData.put("orders", 0);
                        dayData.put("revenue", 0.0);
                        data.add(dayData);
                    }
            }

            result.put("success", true);
            result.put("data", data);

        } catch (Exception e) {
            logger.error("获取销售图表数据失败: {}", e.getMessage(), e);
            result.put("success", false);
            result.put("message", "获取数据失败");
        }

        return result;
    }

    /**
     * 获取按时间范围的订单统计
     */
    public OrderStatsDTO getOrderStatsByRange(String type, String range) {
        OrderStatsDTO stats = new OrderStatsDTO();

        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime startTime = null;

            // 根据时间范围计算开始时间
            switch (range.toLowerCase()) {
                case "today":
                    startTime = now.toLocalDate().atStartOfDay();
                    break;
                case "yesterday":
                    startTime = now.minusDays(1).toLocalDate().atStartOfDay();
                    break;
                case "week":
                    startTime = now.minusWeeks(1);
                    break;
                case "month":
                    startTime = now.minusMonths(1);
                    break;
                case "all":
                default:
                    startTime = null;
                    break;
            }

            // 根据统计类型获取数据
            switch (type.toLowerCase()) {
                case "totalorders":
                    if (startTime != null) {
                        stats.setTotalOrders(orderRepository.countByDateRange(startTime, now));
                    } else {
                        stats.setTotalOrders(orderRepository.count());
                    }
                    break;

                case "todayorders":
                    LocalDate today = LocalDate.now();
                    stats.setTodayOrders(orderRepository.countByDate(today));
                    break;

                case "pendingorders":
                    if (startTime != null) {
                        stats.setPendingOrders(orderRepository.countPaidOrdersByDateRange(startTime, now));
                    } else {
                        stats.setPendingOrders(orderRepository.countByStatus(STATUS_PAID));
                    }
                    break;

                case "totalrevenue":
                    if (startTime != null) {
                        Double revenue = orderRepository.sumRevenueByDateRange(startTime, now);
                        stats.setTotalRevenue(revenue != null ? revenue : 0.0);
                    } else {
                        Double revenue = orderRepository.sumTotalRevenue();
                        stats.setTotalRevenue(revenue != null ? revenue : 0.0);
                    }
                    break;

                default:
                    // 默认返回总统计
                    stats.setTotalOrders(orderRepository.count());
                    stats.setTodayOrders(orderRepository.countTodayOrders());
                    stats.setPendingOrders(orderRepository.countByStatus(STATUS_PAID));
                    Double revenue = orderRepository.sumTotalRevenue();
                    stats.setTotalRevenue(revenue != null ? revenue : 0.0);
            }

        } catch (Exception e) {
            logger.error("获取时间范围统计失败", e);
            // 设置默认值
            stats.setTotalOrders(0L);
            stats.setTodayOrders(0L);
            stats.setPendingOrders(0L);
            stats.setTotalRevenue(0.0);
        }

        return stats;
    }

    /**
     * 清理预订单的异常订单项 - 防止数据污染
     */
    @Transactional
    public void cleanupReservationOrderItems(Long orderId) {
        logger.info("🔧 开始清理预订单异常订单项 - 订单ID: {}", orderId);

        Order order = getOrderById(orderId);
        if (!isReservationOrder(order)) {
            logger.info("这不是预订订单，无需清理");
            return;
        }

        // 获取预订记录
        List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
        if (reservations.isEmpty()) {
            logger.warn("预订订单没有预订记录");
            return;
        }

        // 获取预订的商品ID集合
        Set<Long> reservationFlowerIds = reservations.stream()
                .map(Reservation::getFlowerId)
                .collect(Collectors.toSet());

        // 获取订单项
        List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);

        int cleanedCount = 0;
        List<OrderItem> itemsToDelete = new ArrayList<>();

        for (OrderItem item : orderItems) {
            // 如果订单项的商品ID不在预订商品ID中，删除它
            if (!reservationFlowerIds.contains(item.getFlowerId())) {
                logger.warn("发现异常订单项: ID={}, 商品ID={}, 商品名={}",
                        item.getId(), item.getFlowerId(), item.getFlowerName());
                itemsToDelete.add(item);
                cleanedCount++;
            }
        }

        // 批量删除异常订单项
        for (OrderItem item : itemsToDelete) {
            orderItemRepository.delete(item);
        }

        if (cleanedCount > 0) {
            logger.info("✅ 清理完成，删除了 {} 个异常订单项", cleanedCount);

            // 重新计算订单总金额
            List<OrderItem> remainingItems = orderItemRepository.findByOrderId(orderId);
            BigDecimal totalAmount = remainingItems.stream()
                    .map(OrderItem::getTotalPrice)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            order.setTotalAmount(totalAmount);
            orderRepository.save(order);

            logger.info("✅ 订单总金额已更新为: {}", totalAmount);
        } else {
            logger.info("✅ 没有发现异常订单项");
        }
    }

    /**
     * 获取订单状态流转说明
     */
    public String getStatusFlowDescription(String status) {
        switch (status) {
            case STATUS_PENDING:
                return "待支付 → 等待用户完成支付";
            case STATUS_PAID:
                return "已支付 → 等待商家发货";
            case STATUS_SHIPPED:
                return "已发货 → 用户确认收货后可完成订单";
            case STATUS_RECEIVED:
                return "已收货 → 用户可以评价商品";
            case STATUS_COMPLETED:
                return "已完成 → 订单流程结束";
            case STATUS_CANCELLED:
                return "已取消 → 订单已取消";
            default:
                return "未知状态";
        }
    }

    /**
     * 获取订单的下一个状态
     */
    public String getNextStatus(String currentStatus) {
        Map<String, String> nextStatusMap = new HashMap<>();
        nextStatusMap.put(STATUS_PENDING, STATUS_PAID);
        nextStatusMap.put(STATUS_PAID, STATUS_SHIPPED);
        nextStatusMap.put(STATUS_SHIPPED, STATUS_RECEIVED);
        nextStatusMap.put(STATUS_RECEIVED, STATUS_COMPLETED);

        return nextStatusMap.get(currentStatus);
    }

    /**
     * 获取订单操作按钮状态
     */
    public Map<String, Object> getOrderActionStatus(Order order, Long userId) {
        Map<String, Object> actionStatus = new HashMap<>();

        boolean isOwner = order.getUserId().equals(userId);
        String status = order.getStatus();

        // 默认按钮状态
        actionStatus.put("canPay", isOwner && STATUS_PENDING.equals(status));
        actionStatus.put("canCancel", isOwner &&
                (STATUS_PENDING.equals(status) || STATUS_PAID.equals(status) || STATUS_SHIPPED.equals(status)));
        actionStatus.put("canConfirmReceipt", isOwner && STATUS_SHIPPED.equals(status));
        actionStatus.put("canReview", isOwner && STATUS_RECEIVED.equals(status));
        actionStatus.put("canReorder", STATUS_COMPLETED.equals(status) || STATUS_CANCELLED.equals(status));
        actionStatus.put("canDelete", STATUS_CANCELLED.equals(status));

        return actionStatus;
    }

    /**
     * 生成订单号
     */
    private String generateOrderNumber() {
        return "ORD" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    /**
     * 生成预订单号 - 专门用于预订订单
     */
    private String generatePreorderId() {
        return "RES" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

// ==================== 公共辅助方法 ====================

    /**
     * 检查订单是否为预订订单
     */
    public boolean isReservationOrder(Order order) {
        return order.getNote() != null && order.getNote().contains("预订订单");
    }

    /**
     * 获取用户订单统计（不同状态的数量）
     */
    public Map<String, Long> getUserOrderStats(Long userId) {
        Map<String, Long> stats = new HashMap<>();

        try {
            // 总订单数
            Long total = orderRepository.countByUserId(userId);
            stats.put("total", total != null ? total : 0L);

            // 预订订单数
            Long reserved = orderRepository.countByUserIdAndNoteContaining(userId, "预订订单");
            stats.put("reserved", reserved != null ? reserved : 0L);

            // 普通订单数 = 总订单数 - 预订订单数
            stats.put("regular", total - reserved);

            // ✅ 使用专门的统计方法
            stats.put("pending", orderRepository.countPendingByUserId(userId) != null ? orderRepository.countPendingByUserId(userId) : 0L);
            stats.put("paid", orderRepository.countPaidByUserId(userId) != null ? orderRepository.countPaidByUserId(userId) : 0L);
            stats.put("shipped", orderRepository.countShippedByUserId(userId) != null ? orderRepository.countShippedByUserId(userId) : 0L);
            stats.put("received", orderRepository.countReceivedByUserId(userId) != null ? orderRepository.countReceivedByUserId(userId) : 0L);

            // ✅ 已完成（包含已评价）
            Long completed = orderRepository.countCompletedByUserId(userId) != null ? orderRepository.countCompletedByUserId(userId) : 0L;
            Long reviewed = orderRepository.countReviewedByUserId(userId) != null ? orderRepository.countReviewedByUserId(userId) : 0L;
            stats.put("completed", completed + reviewed);
            stats.put("reviewed", reviewed); // 单独统计已评价

            stats.put("cancelled", orderRepository.countCancelledByUserId(userId) != null ? orderRepository.countCancelledByUserId(userId) : 0L);


            logger.info("📊 用户 {} 订单统计 - 总订单: {}, 待支付: {}, 已支付: {}, 已发货: {}, 已收货: {}, 已完成: {} (含已评价 {}), 已取消: {}, 预订: {}",
                    userId, stats.get("total"), stats.get("pending"), stats.get("paid"),
                    stats.get("shipped"), stats.get("received"), stats.get("completed"),
                    stats.get("reviewed"), stats.get("cancelled"), stats.get("reserved"));

        } catch (Exception e) {
            logger.error("获取订单统计失败: {}", e.getMessage(), e);
            // 返回默认值
            stats.put("total", 0L);
            stats.put("pending", 0L);
            stats.put("paid", 0L);
            stats.put("shipped", 0L);
            stats.put("received", 0L);
            stats.put("completed", 0L);
            stats.put("reviewed", 0L);
            stats.put("cancelled", 0L);
            stats.put("reserved", 0L);
        }

        return stats;
    }

    /**
     * 根据用户ID和订单ID获取订单（权限验证）
     */
    public Order getOrderByIdAndUserId(Long orderId, Long userId) {
        return orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new RuntimeException("订单不存在或无权操作"));
    }

    /**
     * 更新预订记录
     */
    @Transactional
    public void updateReservation(Reservation reservation) {
        try {
            Reservation existingReservation = reservationRepository.findById(reservation.getId())
                    .orElseThrow(() -> new RuntimeException("预订记录不存在"));

            // 更新可修改的字段
            if (reservation.getRecipientName() != null) {
                existingReservation.setRecipientName(reservation.getRecipientName());
            }
            if (reservation.getRecipientPhone() != null) {
                existingReservation.setRecipientPhone(reservation.getRecipientPhone());
            }
            if (reservation.getProvince() != null) {
                existingReservation.setProvince(reservation.getProvince());
            }
            if (reservation.getCity() != null) {
                existingReservation.setCity(reservation.getCity());
            }
            if (reservation.getDistrict() != null) {
                existingReservation.setDistrict(reservation.getDistrict());
            }
            if (reservation.getDetailAddress() != null) {
                existingReservation.setDetailAddress(reservation.getDetailAddress());
            }
            if (reservation.getFullAddress() != null) {
                existingReservation.setFullAddress(reservation.getFullAddress());
            }
            if (reservation.getReservationDate() != null) {
                existingReservation.setReservationDate(reservation.getReservationDate());
            }
            if (reservation.getReservationTime() != null) {
                existingReservation.setReservationTime(reservation.getReservationTime());
            }
            if (reservation.getStatus() != null) {
                existingReservation.setStatus(reservation.getStatus());
            }
            if (reservation.getNote() != null) {
                existingReservation.setNote(reservation.getNote());
            }

            existingReservation.setUpdatedTime(LocalDateTime.now());
            reservationRepository.save(existingReservation);

            logger.info("预订记录更新成功 - 预订ID: {}, 订单ID: {}",
                    existingReservation.getId(), existingReservation.getOrderId());

        } catch (Exception e) {
            logger.error("更新预订记录失败: {}", e.getMessage(), e);
            throw new RuntimeException("更新预订记录失败: " + e.getMessage());
        }
    }

    /**
     * 清空购物车（支付成功后）
     */
    private void clearCartAfterPayment(Order order, List<OrderItem> orderItems) {
        if (orderItems.size() > 0) {
            List<Long> flowerIds = orderItems.stream()
                    .map(OrderItem::getFlowerId)
                    .collect(Collectors.toList());
            cartService.removeSelectedItems(order.getUserId(), flowerIds);
        }
    }

    // 获取默认支付设置
    private Map<String, Boolean> getDefaultPaymentSettings() {
        Map<String, Boolean> defaults = new HashMap<>();
        defaults.put("wechat", true);
        defaults.put("alipay", true);
        defaults.put("bankCard", true);
        defaults.put("cod", true);
        return defaults;
    }


    /**
     * 检查支付方式是否启用
     */
    private boolean isPaymentMethodEnabled(String paymentMethod) {
        try {
            // 从SystemSettingService获取支付设置
            Map<String, Object> paymentSettings = systemSettingService.getPaymentSettings();

            // 将支付方式映射到设置键
            String settingKey = mapPaymentMethodToSettingKey(paymentMethod);
            if (settingKey == null) {
                return false;
            }

            // 检查是否启用
            Object enabledObj = paymentSettings.get(settingKey);
            boolean enabled = Boolean.TRUE.equals(enabledObj) ||
                    "true".equalsIgnoreCase(String.valueOf(enabledObj));

            logger.info("🔍 支付方式检查 - 方式: {}, 键: {}, 启用: {}",
                    paymentMethod, settingKey, enabled);

            return enabled;

        } catch (Exception e) {
            logger.error("❌ 检查支付方式异常: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 映射支付方式到设置键
     */
    private String mapPaymentMethodToSettingKey(String paymentMethod) {
        switch (paymentMethod) {
            case "wechatPay":
            case "wechat":
                return "wechatPay";
            case "alipay":
                return "alipay";
            case "bankCard":
            case "bank":
                return "bankCard";
            case "cod":
                return "cod";
            default:
                logger.warn("⚠️ 未知的支付方式: {}", paymentMethod);
                return null;
        }
    }

    /**
     * 创建支付日志
     */
    private void createPaymentLog(Long orderId, String paymentMethod) {
        try {
            // 这里可以记录支付日志到数据库
            logger.info("📝 记录支付日志 - 订单ID: {}, 支付方式: {}", orderId, paymentMethod);

            // 实际实现时，可以保存到支付日志表
            // paymentLogRepository.save(new PaymentLog(orderId, paymentMethod, LocalDateTime.now()));

        } catch (Exception e) {
            logger.error("记录支付日志失败: {}", e.getMessage());
        }
    }

    // OrderService.java - 在适当位置添加以下方法

    /**
     * 检查是否可以确认预订订单的收货
     */
    public boolean canConfirmReservationOrder(Order order) {
        if (!isReservationOrder(order)) {
            return true; // 非预订订单按照正常流程处理
        }

        List<Reservation> reservations = getReservationsByOrderId(order.getId());
        if (reservations.isEmpty()) {
            logger.warn("预订订单 {} 没有找到预订记录", order.getId());
            return true; // 如果没有预订记录，允许确认
        }

        Reservation reservation = reservations.get(0);

        try {
            // 检查预订配送时间
            LocalDate reservationDate = reservation.getReservationDate();
            String reservationTime = reservation.getReservationTime();

            if (reservationDate == null || reservationTime == null) {
                logger.warn("预订订单 {} 没有设置配送时间", order.getId());
                return true; // 没有时间限制，允许确认
            }

            // 解析配送时间
            if (!reservationTime.contains("-")) {
                logger.warn("预订订单 {} 的配送时间格式不正确: {}", order.getId(), reservationTime);
                return true; // 格式错误，允许确认
            }

            String startTimeStr = reservationTime.split("-")[0];
            LocalDateTime deliveryStartTime = LocalDateTime.of(
                    reservationDate,
                    LocalTime.parse(startTimeStr)
            );

            LocalDateTime now = LocalDateTime.now();

            // 只有到达或超过配送时间才能确认收货
            boolean canConfirm = now.isAfter(deliveryStartTime) || now.isEqual(deliveryStartTime);

            if (canConfirm) {
                logger.info("✅ 预订订单 {} 可以确认收货，配送时间: {}，当前时间: {}",
                        order.getId(), deliveryStartTime, now);
            } else {
                long minutesUntilDelivery = java.time.Duration.between(now, deliveryStartTime).toMinutes();
                long hours = minutesUntilDelivery / 60;
                long minutes = minutesUntilDelivery % 60;
                logger.info("⏳ 预订订单 {} 还未到配送时间，还需等待 {}小时{}分钟",
                        order.getId(), hours, minutes);
            }

            return canConfirm;

        } catch (Exception e) {
            logger.error("检查预订订单配送时间失败: {}", e.getMessage(), e);
            return true; // 出错时允许确认
        }
    }

    /**
     * 检查是否在预订配送时间内
     */
    public boolean isWithinReservationDeliveryTime(Order order) {
        if (!isReservationOrder(order)) {
            return false;
        }

        List<Reservation> reservations = getReservationsByOrderId(order.getId());
        if (reservations.isEmpty()) {
            return false;
        }

        Reservation reservation = reservations.get(0);
        return isWithinReservationDeliveryTime(reservation);
    }

    /**
     * 检查是否在预订配送时间内（基于Reservation）
     */
    private boolean isWithinReservationDeliveryTime(Reservation reservation) {
        try {
            LocalDate reservationDate = reservation.getReservationDate();
            String reservationTime = reservation.getReservationTime();

            if (reservationDate == null || reservationTime == null || !reservationTime.contains("-")) {
                return false;
            }

            String startTimeStr = reservationTime.split("-")[0];
            String endTimeStr = reservationTime.split("-")[1];

            LocalDateTime deliveryStartTime = LocalDateTime.of(
                    reservationDate,
                    LocalTime.parse(startTimeStr)
            );
            LocalDateTime deliveryEndTime = LocalDateTime.of(
                    reservationDate,
                    LocalTime.parse(endTimeStr)
            );

            LocalDateTime now = LocalDateTime.now();

            boolean withinTime = !now.isBefore(deliveryStartTime) && !now.isAfter(deliveryEndTime);

            logger.info("📅 预订配送时间检查 - 开始: {}, 结束: {}, 现在: {}, 是否在时间内: {}",
                    deliveryStartTime, deliveryEndTime, now, withinTime);

            return withinTime;
        } catch (Exception e) {
            logger.error("检查预订配送时间失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 检查是否超过预订配送时间
     */
    public boolean isPastReservationDeliveryTime(Order order) {
        if (!isReservationOrder(order)) {
            return false;
        }

        List<Reservation> reservations = getReservationsByOrderId(order.getId());
        if (reservations.isEmpty()) {
            return false;
        }

        Reservation reservation = reservations.get(0);
        return isPastReservationDeliveryTime(reservation);
    }

    /**
     * 检查是否超过预订配送时间（基于Reservation）
     */
    private boolean isPastReservationDeliveryTime(Reservation reservation) {
        try {
            LocalDate reservationDate = reservation.getReservationDate();
            String reservationTime = reservation.getReservationTime();

            if (reservationDate == null || reservationTime == null || !reservationTime.contains("-")) {
                return false;
            }

            String endTimeStr = reservationTime.split("-")[1];
            LocalDateTime deliveryEndTime = LocalDateTime.of(
                    reservationDate,
                    LocalTime.parse(endTimeStr)
            );

            LocalDateTime now = LocalDateTime.now();

            boolean pastTime = now.isAfter(deliveryEndTime);

            logger.info("📅 预订配送时间检查 - 结束时间: {}, 现在: {}, 是否已超过: {}",
                    deliveryEndTime, now, pastTime);

            return pastTime;
        } catch (Exception e) {
            logger.error("检查是否超过预订配送时间失败: {}", e.getMessage(), e);
            return false;
        }
    }

    // ==================== 取消订单相关方法 ====================

    /**
     * 判断订单是否可以取消
     */
    public boolean canOrderBeCanceled(Order order) {
        // 可以取消的状态：待支付、已支付、已发货（未配送完成前）
        List<String> cancelableStatus = Arrays.asList("待支付", "已支付", "已发货");

        if (!cancelableStatus.contains(order.getStatus())) {
            return false;
        }

        // 如果是预订订单，检查是否在配送时间内
        if (isReservationOrder(order)) {
            return canCancelReservationOrder(order);
        }

        return true;
    }

    /**
     * 判断预订订单是否可以取消
     */
    private boolean canCancelReservationOrder(Order order) {
        // 获取预订记录
        List<Reservation> reservations = getReservationsByOrderId(order.getId());
        if (reservations.isEmpty()) {
            return true; // 没有预订记录，按普通订单处理
        }

        Reservation reservation = reservations.get(0);

        try {
            // 检查预订状态
            if (!"待支付".equals(reservation.getStatus()) && !"已确认".equals(reservation.getStatus())) {
                return false; // 已发货或完成的预订不能取消
            }

            // 检查预订时间
            LocalDate reservationDate = reservation.getReservationDate();
            String reservationTime = reservation.getReservationTime();

            if (reservationDate == null || reservationTime == null) {
                return true; // 没有时间限制
            }

            // 解析配送时间
            if (!reservationTime.contains("-")) {
                return true; // 时间格式不正确，允许取消
            }

            String startTimeStr = reservationTime.split("-")[0];
            LocalDateTime deliveryStartTime = LocalDateTime.of(
                    reservationDate,
                    LocalTime.parse(startTimeStr)
            );

            LocalDateTime now = LocalDateTime.now();

            // 检查是否超过配送开始时间（提前3小时可以取消）
            LocalDateTime cancelDeadline = deliveryStartTime.minusHours(3);
            boolean canCancel = now.isBefore(cancelDeadline);

            if (canCancel) {
                logger.info("✅ 预订订单 {} 可以取消，配送时间: {}，取消截止时间: {}",
                        order.getId(), deliveryStartTime, cancelDeadline);
            } else {
                long minutesUntilDelivery = java.time.Duration.between(now, deliveryStartTime).toMinutes();
                long hours = minutesUntilDelivery / 60;
                long minutes = minutesUntilDelivery % 60;
                logger.info("⏳ 预订订单 {} 超过取消时间，距离配送还有 {}小时{}分钟",
                        order.getId(), hours, minutes);
            }

            return canCancel;

        } catch (Exception e) {
            logger.error("检查预订订单取消条件失败: {}", e.getMessage(), e);
            return true; // 出错时允许取消
        }
    }

    /**
     * 取消订单（带原因）- 统一方法
     */
    @Transactional
    public Map<String, Object> cancelOrderWithReason(Long orderId, String reason, String reasonName,
                                                     String details, Long userId, String cancelledBy) {
        Map<String, Object> result = new HashMap<>();

        try {
            logger.info("开始取消订单 - 订单ID: {}, 用户ID: {}, 原因: {}, 操作人: {}",
                    orderId, userId, reason, cancelledBy);

            // 1. 获取订单
            Order order = getOrderById(orderId);
            if (order == null) {
                result.put("success", false);
                result.put("message", "订单不存在");
                return result;
            }

            // 2. 检查用户权限（管理员除外）
            if (!"admin".equals(cancelledBy) && !order.getUserId().equals(userId)) {
                result.put("success", false);
                result.put("message", "您无权取消此订单");
                return result;
            }

            // 3. 检查订单是否可以取消
            if (!canOrderBeCanceled(order)) {
                String message = "订单当前状态无法取消";
                if (isReservationOrder(order)) {
                    message += "，预订订单需在配送前3小时取消";
                }
                result.put("success", false);
                result.put("message", message);
                return result;
            }

            // 4. 组合取消原因
            String cancelReason = reason;
            if (details != null && !details.trim().isEmpty()) {
                cancelReason = reason + "：" + details;
            }

            // 5. 调用三个参数的cancelOrder方法
            boolean success = cancelOrder(orderId, cancelReason, cancelledBy);

            // 6. 返回成功结果
            result.put("success", success);
            result.put("message", success ? "订单取消成功" : "订单取消失败");
            result.put("orderId", orderId);
            result.put("newStatus", "已取消");

            logger.info("取消订单{} - 订单ID: {}, 原状态: {}, 原因: {}",
                    success ? "成功" : "失败", orderId, order.getStatus(), reason);

        } catch (Exception e) {
            logger.error("取消订单失败: {}", e.getMessage(), e);
            result.put("success", false);
            result.put("message", "取消订单失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 保存取消原因
     */
    private void saveCancelReason(Order order, String cancelReason, String cancelledBy) {
        try {
            OrderCancelReason cancelReasonEntity = new OrderCancelReason();
            cancelReasonEntity.setOrderId(order.getId());
            cancelReasonEntity.setUserId(order.getUserId());
            cancelReasonEntity.setReason(cancelReason);

            // 设置原因名称（根据操作人类型）
            if ("admin".equals(cancelledBy)) {
                cancelReasonEntity.setReasonName("管理员取消");
            } else if ("system".equals(cancelledBy)) {
                cancelReasonEntity.setReasonName("系统自动取消");
            } else {
                cancelReasonEntity.setReasonName("用户取消");
            }

            cancelReasonEntity.setDetails(cancelReason);
            cancelReasonEntity.setCancelledBy(cancelledBy);

            orderCancelReasonRepository.save(cancelReasonEntity);
            logger.info("保存取消原因成功 - 订单ID: {}, 操作人: {}", order.getId(), cancelledBy);

        } catch (Exception e) {
            logger.error("保存取消原因失败: {}", e.getMessage());
        }
    }


    /**
     * 获取可取消的订单状态列表
     */
    public List<String> getCancelableStatuses() {
        return Arrays.asList("待支付", "已支付", "已发货");
    }

    /**
     * 获取取消原因选项列表
     */
    public List<Map<String, String>> getCancelReasonOptions() {
        List<Map<String, String>> reasons = new ArrayList<>();

        String[][] reasonData = {
                {"我不想买了", "change_mind", "fas fa-times-circle"},
                {"信息填写错误", "info_error", "fas fa-edit"},
                {"重新下单", "reorder", "fas fa-redo"},
                {"商品价格不合适", "price_issue", "fas fa-tag"},
                {"配送时间不合适", "delivery_time", "fas fa-clock"},
                {"找到更好的选择", "found_better", "fas fa-thumbs-up"},
                {"支付遇到问题", "payment_issue", "fas fa-credit-card"},
                {"其他原因", "other", "fas fa-ellipsis-h"}
        };

        for (String[] data : reasonData) {
            Map<String, String> reason = new HashMap<>();
            reason.put("name", data[0]);
            reason.put("value", data[1]);
            reason.put("icon", data[2]);
            reasons.add(reason);
        }

        return reasons;
    }

    /**
     * 检查订单是否可以取消（对外接口）
     */
    public Map<String, Object> checkOrderCancelable(Long orderId, Long userId) {
        Map<String, Object> result = new HashMap<>();

        try {
            Order order = getOrderById(orderId);
            if (order == null) {
                result.put("success", false);
                result.put("message", "订单不存在");
                return result;
            }

            // 检查用户权限
            if (!order.getUserId().equals(userId)) {
                result.put("success", false);
                result.put("message", "您无权操作此订单");
                return result;
            }

            boolean canCancel = canOrderBeCanceled(order);
            result.put("success", true);
            result.put("canCancel", canCancel);
            result.put("currentStatus", order.getStatus());

            if (canCancel) {
                result.put("message", "可以取消订单");

                // 如果是预订订单，提供取消截止时间
                if (isReservationOrder(order)) {
                    List<Reservation> reservations = getReservationsByOrderId(orderId);
                    if (!reservations.isEmpty()) {
                        Reservation reservation = reservations.get(0);
                        LocalDate reservationDate = reservation.getReservationDate();
                        String reservationTime = reservation.getReservationTime();

                        if (reservationDate != null && reservationTime != null && reservationTime.contains("-")) {
                            try {
                                String startTimeStr = reservationTime.split("-")[0];
                                LocalDateTime deliveryStartTime = LocalDateTime.of(
                                        reservationDate,
                                        LocalTime.parse(startTimeStr)
                                );
                                LocalDateTime cancelDeadline = deliveryStartTime.minusHours(3);

                                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM月dd日 HH:mm");
                                result.put("cancelDeadline", cancelDeadline.format(formatter));
                                result.put("deliveryTime", deliveryStartTime.format(formatter));
                            } catch (Exception e) {
                                // 忽略时间解析错误
                            }
                        }
                    }
                }
            } else {
                result.put("message", "当前订单状态无法取消");
            }

        } catch (Exception e) {
            logger.error("检查订单可取消状态失败: {}", e.getMessage(), e);
            result.put("success", false);
            result.put("message", "检查失败");
        }

        return result;
    }

    public void updateOrder(Order order) {
        orderRepository.save(order);
    }

    public void releaseReservationResources(Long orderId) {
        // 实现预订资源释放逻辑
    }


    /**
     * 取消订单（带操作人）
     */
    @Transactional
    public boolean cancelOrder(Long orderId, String reason, String operator) {
        logger.info("取消订单 - 订单ID: {}, 原因: {}, 操作人: {}", orderId, reason, operator);

        try {
            Order order = orderRepository.findById(orderId)
                    .orElseThrow(() -> new EntityNotFoundException("订单不存在: " + orderId));

            String oldStatus = order.getStatus();

            // ✅ 修复：只有未发货的订单才恢复库存
            // 已发货的订单不能取消（或者需要特殊处理）
            boolean canRestoreStock = STATUS_PENDING.equals(oldStatus) ||
                    STATUS_PAID.equals(oldStatus);

            if (STATUS_SHIPPED.equals(oldStatus) || STATUS_RECEIVED.equals(oldStatus) ||
                    STATUS_COMPLETED.equals(oldStatus)) {
                logger.warn("订单 {} 当前状态为 {}，已发货或已完成，无法取消", orderId, oldStatus);
                throw new RuntimeException("订单已发货或已完成，无法取消");
            }

            logger.info("订单原状态: {}, 是否可以恢复库存: {}", oldStatus, canRestoreStock);

            // ✅ 修复：直接使用前端传递的中文原因
            String reasonName = reason;

            // 保存取消原因
            OrderCancelReason cancelReason = new OrderCancelReason();
            cancelReason.setOrderId(orderId);
            cancelReason.setReason(reasonName);
            cancelReason.setDetails("操作人: " + operator + ", 时间: " + LocalDateTime.now());
            cancelReason.setCancelledBy(operator);
            cancelReason.setReasonName(reasonName);

            // 设置用户ID
            if (order.getUser() != null) {
                cancelReason.setUserId(order.getUser().getId());
            } else {
                cancelReason.setUserId(order.getUserId());
            }

            cancelReason.setCreatedTime(LocalDateTime.now());

            orderCancelReasonRepository.save(cancelReason);

            // 更新订单状态
            order.setStatus(STATUS_CANCELLED);
            order.setCancelReason(reasonName);
            order.setCancelledBy(operator);
            order.setCancelledTime(LocalDateTime.now());
            order.setUpdatedTime(LocalDateTime.now());

            // ✅ 关键修复：如果允许恢复库存，执行库存恢复
            if (canRestoreStock) {
                logger.info("开始恢复订单 {} 的库存...", orderId);
                restoreStockOnCancellation(orderId);
            } else {
                logger.info("订单状态为 {}，无法恢复库存", oldStatus);
            }

            orderRepository.save(order);

            logger.info("订单取消成功 - 订单ID: {}, 操作人: {}, 取消时间: {}, 取消原因: {}, 是否已恢复库存: {}",
                    orderId, operator, LocalDateTime.now(), reasonName, canRestoreStock);

            return true;
        } catch (Exception e) {
            logger.error("取消订单失败 - 订单ID: {}, 错误: {}", orderId, e.getMessage(), e);
            return false;
        }
    }

    public boolean cancelOrder(Long orderId, String cancelReason) {
        return cancelOrder(orderId, cancelReason, "user");
    }

    /**
     * 专门处理订单取消的库存恢复
     */
    @Transactional
    public void restoreStockForOrder(Long orderId) {
        try {
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);

            if (orderItems.isEmpty()) {
                logger.warn("订单 {} 没有订单项，无需恢复库存", orderId);
                return;
            }

            logger.info("开始为订单 {} 恢复库存，包含 {} 个商品", orderId, orderItems.size());

            for (OrderItem item : orderItems) {
                try {
                    Flower flower = flowerRepository.findById(item.getFlowerId()).orElse(null);
                    if (flower != null) {
                        long currentStock = flower.getStock();
                        int itemQuantity = item.getQuantity();
                        long newStock = currentStock + itemQuantity;

                        flower.setStock(newStock);
                        flowerRepository.save(flower);

                        logger.info("✅ 恢复库存成功 - 商品: {}, 商品ID: {}, 数量: {}, 原库存: {}, 新库存: {}",
                                item.getFlowerName(), item.getFlowerId(), itemQuantity, currentStock, newStock);
                    } else {
                        logger.warn("商品 {} 不存在，无法恢复库存", item.getFlowerId());
                    }
                } catch (Exception e) {
                    logger.error("恢复商品 {} 库存失败: {}", item.getFlowerName(), e.getMessage(), e);
                    // 继续恢复其他商品，不中断整个流程
                }
            }

            logger.info("✅ 订单 {} 库存恢复完成", orderId);
        } catch (Exception e) {
            logger.error("恢复订单库存失败: {}", e.getMessage(), e);
            // 即使库存恢复失败，也不影响订单取消的主要流程
            throw new RuntimeException("库存恢复失败，但订单已取消");
        }
    }

    /**
     * 获取前端显示的状态（用于HTML页面）
     */
    public String getDisplayStatus(Order order) {
        if (order == null) return "未知状态";

        String status = order.getStatus();
        if (status == null) return "未知状态";

        // 映射状态到前端显示的中文
        switch (status) {
            case "pending":
            case "待支付":
                return "待支付";
            case "paid":
            case "已支付":
                return "已支付";
            case "shipped":
            case "已发货":
                return "已发货";
            case "received":
            case "已收货":
                return "已收货";
            case "completed":
            case "已完成":
                return "已完成";
            case "cancelled":
            case "已取消":
                return "已取消";
            case "已评价":
                return "已评价";
            default:
                return status;
        }
    }


    /**
     * 检查是否为预订订单并获取预订信息
     */
    public Map<String, Object> getReservationOrderInfo(Order order) {
        Map<String, Object> info = new HashMap<>();
        info.put("isReservation", isReservationOrder(order));

        if (isReservationOrder(order)) {
            info.put("deliveryTime", order.getDeliveryTime());
            info.put("preorderId", order.getPreorderId());

            // 尝试从预订记录获取更多信息
            List<Reservation> reservations = getReservationsByOrderId(order.getId());
            if (!reservations.isEmpty()) {
                Reservation reservation = reservations.get(0);
                info.put("reservationDate", reservation.getReservationDate());
                info.put("reservationTime", reservation.getReservationTime());
            }
        }

        return info;
    }


    /**
     * 同步预订订单状态
     */
    @Transactional
    public void syncReservationOrderStatus(Long orderId) {
        try {
            Order order = getOrderById(orderId);

            if (!isReservationOrder(order)) {
                return;
            }

            List<Reservation> reservations = getReservationsByOrderId(orderId);
            if (reservations.isEmpty()) {
                return;
            }

            // 检查预订记录状态
            Reservation reservation = reservations.get(0);
            String reservationStatus = reservation.getStatus();
            String orderStatus = order.getStatus();

            // 状态同步逻辑
            if ("已发货".equals(reservationStatus) && "已支付".equals(orderStatus)) {
                order.setStatus("已发货");
                order.setUpdatedTime(LocalDateTime.now());
                orderRepository.save(order);
                logger.info("同步预订订单状态：订单 {} 从 {} 更新为 已发货", orderId, orderStatus);
            } else if ("已完成".equals(reservationStatus) && "已发货".equals(orderStatus)) {
                order.setStatus("已完成");
                order.setReceivedTime(LocalDateTime.now());
                order.setUpdatedTime(LocalDateTime.now());
                orderRepository.save(order);
                logger.info("同步预订订单状态：订单 {} 从 {} 更新为 已完成", orderId, orderStatus);
            }
        } catch (Exception e) {
            logger.error("同步预订订单状态失败：{}", e.getMessage(), e);
        }
    }

    /**
     * 获取用户订单（支持预订订单筛选）- 重载方法
     */
    public Map<String, Object> getUserOrdersWithPagination(Long userId, String status, int page, int size) {
        // 调用新版本的方法，默认 isReservation 为 null
        return getUserOrdersWithPagination(userId, status, null, page, size);
    }

}