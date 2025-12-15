package com.flower.shop.service;

import com.flower.shop.dto.OrderItemDTO;
import com.flower.shop.dto.OrderResponseDTO;
import com.flower.shop.dto.OrderStatsDTO;
import com.flower.shop.entity.*;
import com.flower.shop.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private CartService cartService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private FlowerRepository flowerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private OrderValidationService orderValidationService;

    // 获取订单详情
    public Order getOrderDetail(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        // 获取订单项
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

    public void updateOrderStatus(Long orderId, String status) {
        logger.info("更新订单状态 - 订单ID: {}, 新状态: {}", orderId, status);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        String oldStatus = order.getStatus();

        // 统一转换为中文状态
        String chineseStatus = convertToChineseStatus(status);

        order.setStatus(chineseStatus);
        order.setUpdatedTime(LocalDateTime.now());

        // 记录收货时间
        if ("已收货".equals(chineseStatus)) {
            order.setReceivedTime(LocalDateTime.now());
        }
        // 记录发货时间
        else if ("已发货".equals(chineseStatus)) {
            order.setShippedTime(LocalDateTime.now());
        }
        // 记录取消时间
        else if ("已取消".equals(chineseStatus)) {
            order.setCancelledTime(LocalDateTime.now());
        }

        orderRepository.save(order);

        logger.info("订单状态更新完成 - 订单ID: {}, 旧状态: {}, 新状态: {}",
                orderId, oldStatus, chineseStatus);
    }

    // 状态转换方法
    private String convertToChineseStatus(String status) {
        if (status == null) return "待支付";

        switch (status.toLowerCase()) {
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
            default:
                // 如果已经是中文状态，直接返回
                if (status.contains("支付") || status.contains("发货") ||
                        status.contains("收货") || status.contains("完成") ||
                        status.contains("取消")) {
                    return status;
                }
                return "待支付";
        }
    }

    // 支付订单
    @Transactional
    public void payOrder(Long orderId, String paymentMethod) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        logger.info("支付订单 - 订单ID: {}, 当前状态: {}, 预订单ID: {}",
                orderId, order.getStatus(), order.getPreorderId());

        // 获取订单项
        List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);

        // 添加详细日志
        logger.info("===== 订单项详细信息 =====");
        for (OrderItem item : orderItems) {
            logger.info("商品ID: {}, 商品名: {}, 数量: {}",
                    item.getFlowerId(), item.getFlowerName(), item.getQuantity());
        }
        logger.info("===== 共 {} 个商品 =====", orderItems.size());

        // 检查是否为预订订单
        boolean isReservationOrder = isReservationOrder(order);
        logger.info("订单类型检查 - 是否为预订订单: {}, 预订单ID: {}, 备注: {}",
                isReservationOrder, order.getPreorderId(), order.getNote());

        // 扣减库存逻辑
        if (!isReservationOrder) {
            // 普通订单：检查库存并扣减
            for (OrderItem item : orderItems) {
                Flower flower = flowerRepository.findById(item.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

                // 修复：使用 long 类型比较
                long stock = flower.getStock();
                long quantity = item.getQuantity();
                if (stock < quantity) {
                    throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + stock + "，需求数量: " + quantity);
                }

                long newStock = stock - quantity;
                flower.setStock(newStock);
                flowerRepository.save(flower);

                logger.info("普通订单支付扣减库存 - 商品: {}, 原库存: {}, 购买数量: {}, 新库存: {}",
                        flower.getName(), (flower.getStock() + quantity),
                        quantity, newStock);
            }
        } else {
            // 预订订单：只检查库存是否足够，不重复扣减
            for (OrderItem item : orderItems) {
                Flower flower = flowerRepository.findById(item.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

                long stock = flower.getStock();
                long quantity = item.getQuantity();
                if (stock < quantity) {
                    throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + stock + "，需求数量: " + quantity);
                }

                logger.info("预订订单支付库存检查 - 商品: {}, 当前库存: {}, 预订数量: {}, 库存充足",
                        flower.getName(), stock, quantity);
            }

            // 更新预订记录状态为已确认
            List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
            for (Reservation reservation : reservations) {
                reservation.setStatus("已确认");
                reservationRepository.save(reservation);
                logger.info("更新预订记录状态为已确认 - 预订ID: {}, 订单ID: {}", reservation.getId(), orderId);
            }
        }

        // 如果是购物车订单，支付成功后清空购物车
        if (orderItems.size() > 1 || orderItems.size() == 1) {
            List<Long> flowerIds = orderItems.stream()
                    .map(OrderItem::getFlowerId)
                    .collect(Collectors.toList());
            cartService.removeSelectedItems(order.getUserId(), flowerIds);
        }

        // 更新订单状态和支付信息
        order.setStatus("已支付");
        order.setPaymentMethod(paymentMethod);
        order.setPaymentStatus("已支付");
        orderRepository.save(order);

        logger.info("订单支付成功 - 订单号: {}, 支付方式: {}, 订单类型: {}",
                order.getOrderNumber(), paymentMethod, isReservationOrder ? "预订订单" : "普通订单");
    }

    /**
     * 取消订单 - 统一方法，根据订单类型自动调用对应方法
     */
    @Transactional
    public void cancelOrder(Long orderId, String cancelReason, String cancelledBy) {
        logger.info("开始取消订单 - 订单ID: {}, 取消原因: {}, 取消人: {}", orderId, cancelReason, cancelledBy);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        logger.info("订单当前状态: {}, 支付状态: {}, 预订单ID: {}",
                order.getStatus(), order.getPaymentStatus(), order.getPreorderId());

        // 检查是否已是取消状态
        if ("已取消".equals(order.getStatus())) {
            logger.info("订单已是取消状态");
            return;
        }

        // 根据订单类型调用不同的取消方法
        if (isReservationOrder(order)) {
            cancelReservationOrder(orderId, cancelReason);
        } else {
            cancelRegularOrder(orderId, cancelReason);
        }

        logger.info("订单取消成功 - 订单ID: {}, 取消人: {}", orderId, cancelledBy);
    }

    /**
     * 新增：专门处理预订订单的取消
     */
    @Transactional
    public void cancelReservationOrder(Long orderId, String cancelReason) {
        logger.info("开始取消预订订单 - 订单ID: {}, 原因: {}", orderId, cancelReason);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        // 验证是否为预订订单
        if (!isReservationOrder(order)) {
            throw new RuntimeException("这不是一个预订订单");
        }

        logger.info("预订订单详情 - 状态: {}, 预订单ID: {}, 备注: {}",
                order.getStatus(), order.getPreorderId(), order.getNote());

        // 检查预订记录状态
        List<Reservation> reservations = getReservationsByOrderId(orderId);
        if (reservations.isEmpty()) {
            logger.info("没有找到预订记录，按普通订单处理");
            cancelRegularOrder(orderId, cancelReason);
            return;
        }

        // 检查所有预订记录是否都是pending状态
        boolean canCancel = true;
        for (Reservation reservation : reservations) {
            logger.info("预订记录 {} 状态: {}", reservation.getId(), reservation.getStatus());

            // 只有pending状态的预订可以取消
            if (!"pending".equals(reservation.getStatus())) {
                canCancel = false;
                break;
            }
        }

        if (!canCancel) {
            throw new RuntimeException("预订已确认，无法取消");
        }

        // 检查订单状态是否可以取消
        if (!"待支付".equals(order.getStatus()) && !"已支付".equals(order.getStatus()) && !"已发货".equals(order.getStatus())) {
            throw new RuntimeException("预订订单当前状态无法取消。当前状态: " + order.getStatus() + "。只有待支付、已支付或已发货的预订订单可以取消。");
        }

        try {
            // 更新订单状态
            order.setStatus("已取消");
            order.setCancelReason(cancelReason);
            order.setCancelledBy("user");
            order.setCancelledTime(LocalDateTime.now());
            order.setUpdatedTime(LocalDateTime.now());

            // 如果已支付，设置退款状态
            if ("已支付".equals(order.getPaymentStatus())) {
                order.setPaymentStatus("退款中");
                logger.info("预订订单已支付，开始退款流程");
            }

            orderRepository.save(order);

            // 更新所有预订记录状态为cancelled
            for (Reservation reservation : reservations) {
                reservation.setStatus("cancelled");
                reservationRepository.save(reservation);

                // 恢复库存 - 修复类型转换问题
                Flower flower = flowerRepository.findById(reservation.getFlowerId()).orElse(null);
                if (flower != null) {
                    long currentStock = flower.getStock();
                    int reservationQuantity = reservation.getQuantity(); // int类型
                    long newStock = currentStock + reservationQuantity; // 自动提升为long
                    flower.setStock(newStock);
                    flowerRepository.save(flower);
                    logger.info("恢复预订订单库存 - 商品: {}, 数量: {}, 新库存: {}",
                            reservation.getFlowerName(), reservationQuantity, newStock);
                }
            }

            logger.info("预订订单取消成功 - 订单ID: {}, 原状态: {}, 预订记录数: {}",
                    orderId, order.getStatus(), reservations.size());

        } catch (Exception e) {
            logger.error("取消预订订单失败: {}", e.getMessage(), e);
            throw new RuntimeException("取消预订订单失败: " + e.getMessage());
        }
    }

    /**
     * 新增：专门处理普通订单的取消
     */
    @Transactional
    public void cancelRegularOrder(Long orderId, String cancelReason) {
        logger.info("开始取消普通订单 - 订单ID: {}, 原因: {}", orderId, cancelReason);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        logger.info("普通订单详情 - 状态: {}, 支付状态: {}",
                order.getStatus(), order.getPaymentStatus());

        // 检查订单状态是否可以取消
        if (!"待支付".equals(order.getStatus()) && !"已支付".equals(order.getStatus()) && !"已发货".equals(order.getStatus())) {
            throw new RuntimeException("订单无法取消，当前状态: " + order.getStatus() + "。只有待支付、已支付或已发货的订单可以取消。");
        }

        try {
            // 更新订单状态
            order.setStatus("已取消");
            order.setCancelReason(cancelReason);
            order.setCancelledBy("user");
            order.setCancelledTime(LocalDateTime.now());
            order.setUpdatedTime(LocalDateTime.now());

            // 如果已支付，设置退款状态
            if ("已支付".equals(order.getPaymentStatus())) {
                order.setPaymentStatus("退款中");
                logger.info("普通订单已支付，开始退款流程");
            }

            orderRepository.save(order);

            // 恢复库存（如果是已支付的普通订单）
            if ("已支付".equals(order.getPaymentStatus())) {
                List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);
                for (OrderItem item : orderItems) {
                    Flower flower = flowerRepository.findById(item.getFlowerId()).orElse(null);
                    if (flower != null) {
                        long currentStock = flower.getStock();
                        int itemQuantity = item.getQuantity(); // int类型
                        long newStock = currentStock + itemQuantity; // 自动提升为long
                        flower.setStock(newStock);
                        flowerRepository.save(flower);
                        logger.info("恢复普通订单库存 - 商品: {}, 数量: {}, 新库存: {}",
                                item.getFlowerName(), itemQuantity, newStock);
                    }
                }
            }

            logger.info("普通订单取消成功 - 订单ID: {}, 原状态: {}",
                    orderId, order.getStatus());

        } catch (Exception e) {
            logger.error("取消普通订单失败: {}", e.getMessage(), e);
            throw new RuntimeException("取消普通订单失败: " + e.getMessage());
        }
    }

    // 管理员取消订单
    @Transactional
    public void cancelOrderByAdmin(Long orderId, String cancelReason) {
        logger.info("管理员开始取消订单 - 订单ID: {}, 取消原因: {}", orderId, cancelReason);

        // 直接调用cancelOrder方法，但确保传递正确的取消人和信息
        cancelOrder(orderId, cancelReason, "admin");

        logger.info("管理员取消订单完成 - 订单ID: {}", orderId);
    }

    // 用户取消订单
    @Transactional
    public void cancelOrderByUser(Long orderId, String cancelReason) {
        logger.info("用户取消订单 - 订单ID: {}, 原因: {}", orderId, cancelReason);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        // 根据订单类型调用不同的取消方法
        if (isReservationOrder(order)) {
            cancelReservationOrder(orderId, cancelReason);
        } else {
            cancelRegularOrder(orderId, cancelReason);
        }
    }

    // 系统自动取消订单（超时未支付）
    @Transactional
    public void cancelOrderBySystem(Long orderId) {
        cancelOrder(orderId, "超时未支付自动取消", "system");
    }

    // 删除订单（完全删除数据库记录）- 用户端
    @Transactional
    public void deleteOrder(Long orderId, Long userId) {
        // 先验证订单存在且属于该用户
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new RuntimeException("订单不存在或无权操作"));

        try {
            // 先删除预订记录（如果存在）
            List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
            if (!reservations.isEmpty()) {
                reservationRepository.deleteAll(reservations);
                logger.info("删除预订记录: {} 条，订单ID: {}", reservations.size(), orderId);
            }

            // 先删除订单项（外键关联的数据）
            orderItemRepository.deleteByOrderId(orderId);

            // 再删除订单本身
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
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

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

    // 生成订单号
    private String generateOrderNumber() {
        return "ORD" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    // 生成预订单号 - 专门用于预订订单
    private String generatePreorderId() {
        return "RES" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    // 获取最近订单
    public List<Order> getRecentOrders(Long userId, int limit) {
        try {
            List<Order> orders = orderRepository.findByUserIdOrderByCreatedTimeDesc(userId);
            if (orders.size() > limit) {
                orders = orders.subList(0, limit);
            }
            return orders;
        } catch (Exception e) {
            logger.error("获取最近订单失败: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    // 统计用户订单总数
    public Long getUserOrderCount(Long userId) {
        return orderRepository.countByUserId(userId);
    }

    // 预订订单处理 - 修复预订单ID问题和库存处理
    @Transactional
    public Order createOrderFromCart(Long userId, String shippingAddress, String recipientName,
                                     String recipientPhone, String note, Boolean needPay) {
        logger.info("🛒 开始创建订单 - 用户ID: {}, 备注: {}", userId, note);

        // 获取选中的购物车商品
        List<CartItem> cartItems = cartService.getSelectedCartItems(userId);

        if (cartItems.isEmpty()) {
            throw new RuntimeException("请先选择要购买的商品");
        }

        // 检查是否为预订订单
        boolean isReservationOrder = note != null && note.contains("预订订单");
        logger.info("创建订单 - 用户ID: {}, 是否为预订订单: {}, 备注: {}", userId, isReservationOrder, note);

        // 检查库存
        for (CartItem item : cartItems) {
            Flower flower = flowerRepository.findById(item.getFlowerId())
                    .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

            long stock = flower.getStock();
            int quantity = item.getQuantity();
            if (stock < quantity) {
                throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + stock + "，需求数量: " + quantity);
            }
        }

        // 创建订单
        Order order = new Order();
        order.setOrderNumber(generateOrderNumber());
        order.setUserId(userId);
        order.setShippingAddress(shippingAddress);
        order.setRecipientName(recipientName);
        order.setRecipientPhone(recipientPhone);
        order.setNote(note);
        order.setStatus("待支付");
        order.setPaymentStatus("未支付");
        order.setPaymentMethod(null);

        // 处理预订订单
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

            // 确保备注中包含预订ID
            String updatedNote = note;
            if (!updatedNote.contains("预订ID:")) {
                updatedNote += " | 预订ID: " + preorderId;
            }
            order.setNote(updatedNote);

            logger.info("预订订单详情 - 用户ID: {}, 预订单ID: {}, 配送时间: {}, 完整备注: {}",
                    userId, preorderId, order.getDeliveryTime(), updatedNote);
        }

        // 计算总金额
        BigDecimal totalAmount = cartItems.stream()
                .map(CartItem::getTotalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        order.setTotalAmount(totalAmount);

        // 保存订单
        Order savedOrder = orderRepository.save(order);

        // 创建订单项
        List<OrderItem> orderItems = cartItems.stream().map(cartItem -> {
            Flower flower = flowerRepository.findById(cartItem.getFlowerId())
                    .orElseThrow(() -> new RuntimeException("商品不存在: " + cartItem.getFlowerId()));

            // 预订订单在创建时扣减库存
            if (isReservationOrder) {
                long stock = flower.getStock();
                int quantity = cartItem.getQuantity();
                long newStock = stock - quantity;
                flower.setStock(newStock);
                flowerRepository.save(flower);

                logger.info("预订订单创建扣减库存 - 商品: {}, 原库存: {}, 预订数量: {}, 新库存: {}",
                        flower.getName(), (stock + quantity),
                        quantity, newStock);
            }

            OrderItem orderItem = new OrderItem(
                    savedOrder.getId(),
                    cartItem.getFlowerId(),
                    cartItem.getFlowerName(),
                    cartItem.getImageUrl(),
                    cartItem.getQuantity(),
                    cartItem.getUnitPrice()
            );
            return orderItemRepository.save(orderItem);
        }).collect(Collectors.toList());

        savedOrder.setOrderItems(orderItems);

        // 如果是预订订单，创建预订记录
        if (isReservationOrder) {
            createReservationRecords(savedOrder, cartItems, note);
        }

        logger.info("订单创建成功 - 订单ID: {}, 订单号: {}, 是否预订订单: {}",
                savedOrder.getId(), savedOrder.getOrderNumber(), isReservationOrder);

        return savedOrder;
    }

    /**
     * 创建预订记录 - 修复预订单ID传递问题
     */
    private void createReservationRecords(Order order, List<CartItem> cartItems, String note) {
        try {
            logger.info("📝 开始创建预订记录 - 订单ID: {}, 预订单ID: {}", order.getId(), order.getPreorderId());

            // 解析配送时间
            String deliveryTime = order.getDeliveryTime();
            LocalDate reservationDate = null;
            String reservationTime = "";

            if (deliveryTime != null && !deliveryTime.isEmpty()) {
                if (deliveryTime.contains(" ")) {
                    String[] parts = deliveryTime.split(" ");
                    if (parts.length >= 2) {
                        try {
                            reservationDate = LocalDate.parse(parts[0]);
                            reservationTime = parts[1];
                        } catch (Exception e) {
                            logger.warn("解析配送时间失败: {}, 使用默认时间", deliveryTime);
                            reservationDate = LocalDate.now().plusDays(1);
                            reservationTime = "11:00-13:00";
                        }
                    }
                } else {
                    try {
                        reservationDate = LocalDate.parse(deliveryTime);
                        reservationTime = "11:00-13:00";
                    } catch (Exception e) {
                        reservationDate = LocalDate.now().plusDays(1);
                        reservationTime = "11:00-13:00";
                    }
                }
            } else {
                reservationDate = LocalDate.now().plusDays(1);
                reservationTime = "11:00-13:00";
            }

            logger.info("预订时间设置 - 日期: {}, 时间段: {}", reservationDate, reservationTime);

            // 解析地址信息
            String[] addressParts = parseAddress(order.getShippingAddress());
            String province = addressParts[0];
            String city = addressParts[1];
            String district = addressParts[2];
            String detailAddress = addressParts[3];

            // 为每个商品创建预订记录
            for (CartItem cartItem : cartItems) {
                Flower flower = flowerRepository.findById(cartItem.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + cartItem.getFlowerId()));

                Reservation reservation = new Reservation();
                reservation.setUserId(order.getUserId());
                reservation.setFlowerId(cartItem.getFlowerId());
                reservation.setFlowerName(cartItem.getFlowerName());
                reservation.setQuantity(cartItem.getQuantity());
                reservation.setUnitPrice(cartItem.getUnitPrice());
                reservation.setTotalPrice(cartItem.getTotalPrice());
                reservation.setRecipientName(order.getRecipientName());
                reservation.setRecipientPhone(order.getRecipientPhone());
                reservation.setProvince(province);
                reservation.setCity(city);
                reservation.setDistrict(district);
                reservation.setDetailAddress(detailAddress);
                reservation.setFullAddress(order.getShippingAddress());
                reservation.setReservationDate(reservationDate);
                reservation.setReservationTime(reservationTime);
                reservation.setStatus("待处理");

                // 生成预订ID并存储在备注中
                String reservationId = "RES" + System.currentTimeMillis() + String.format("%03d", new Random().nextInt(1000));

                String reservationNote = order.getNote();
                if (order.getPreorderId() != null && !order.getPreorderId().isEmpty()) {
                    if (!reservationNote.contains("预订ID:")) {
                        reservationNote += " | 预订ID: " + order.getPreorderId();
                    }
                } else {
                    logger.warn("⚠️ 订单预订单ID为空，订单ID: {}", order.getId());
                    reservationNote += " | 预订ID: " + reservationId;
                }
                reservation.setNote(reservationNote);

                reservation.setOrder(order);
                reservationRepository.save(reservation);

                logger.info("预订记录保存完成 - 预订ID: {}, 订单ID: {}, 商品: {}, 数量: {}",
                        reservationId, order.getId(), cartItem.getFlowerName(), cartItem.getQuantity());
            }

        } catch (Exception e) {
            logger.error("❌ 创建预订记录失败: {}", e.getMessage(), e);
            throw new RuntimeException("创建预订记录失败: " + e.getMessage());
        }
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

    // 立即购买
    @Transactional
    public Order createDirectOrder(Long userId, Long flowerId, Integer quantity, String shippingAddress,
                                   String recipientName, String recipientPhone, String note, Boolean needPay) {

        // 添加参数验证日志
        logger.info("立即购买创建订单 - 用户ID: {}, 鲜花ID: {}, 数量: {}, 备注: {}",
                userId, flowerId, quantity, note);

        Flower flower = flowerRepository.findById(flowerId)
                .orElseThrow(() -> new RuntimeException("商品不存在"));

        long stock = flower.getStock();
        int qty = quantity;
        if (stock < qty) {
            throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + stock + "，需求数量: " + qty);
        }

        boolean isReservationOrder = note != null && note.contains("预订订单");
        logger.info("是否为预订订单: {}", isReservationOrder);

        // 创建订单
        Order order = new Order();
        order.setOrderNumber(generateOrderNumber());
        order.setUserId(userId);
        order.setShippingAddress(shippingAddress);
        order.setRecipientName(recipientName);
        order.setRecipientPhone(recipientPhone);
        order.setNote(note);
        order.setStatus("待支付");
        order.setPaymentStatus("未支付");
        order.setPaymentMethod(null);

        if (isReservationOrder) {
            String preorderId = generatePreorderId();
            order.setPreorderId(preorderId);

            if (note.contains("预订订单 - ")) {
                String deliveryTime = note.replace("预订订单 - ", "").trim();
                order.setDeliveryTime(deliveryTime);
            } else {
                order.setDeliveryTime("尽快配送");
            }

            logger.info("立即购买预订订单 - 用户ID: {}, 预订单ID: {}", userId, preorderId);
        }

        BigDecimal totalAmount = BigDecimal.valueOf(flower.getPrice()).multiply(BigDecimal.valueOf(quantity));
        order.setTotalAmount(totalAmount);

        Order savedOrder = orderRepository.save(order);

        // 创建订单项前，先清理可能存在的异常订单项
        logger.info("检查订单项表是否存在异常数据...");
        List<OrderItem> existingItems = orderItemRepository.findByOrderId(savedOrder.getId());
        if (!existingItems.isEmpty()) {
            logger.warn("⚠️ 发现异常：订单 {} 已经有 {} 个订单项，进行清理",
                    savedOrder.getId(), existingItems.size());
            for (OrderItem item : existingItems) {
                logger.warn("  异常订单项 - ID: {}, 商品ID: {}, 商品名: {}",
                        item.getId(), item.getFlowerId(), item.getFlowerName());
            }
            // 清理异常订单项
            orderItemRepository.deleteByOrderId(savedOrder.getId());
            logger.info("清理完成，重新创建订单项");
        }

        // 创建订单项（黑玫瑰）
        OrderItem orderItem = new OrderItem(
                savedOrder.getId(),
                flowerId,
                flower.getName(),
                flower.getImageUrl(),
                quantity,
                BigDecimal.valueOf(flower.getPrice())
        );

        if (isReservationOrder) {
            long newStock = stock - quantity;
            flower.setStock(newStock);
            flowerRepository.save(flower);

            logger.info("立即购买预订订单扣减库存 - 商品: {}, 原库存: {}, 预订数量: {}, 新库存: {}",
                    flower.getName(), (stock + quantity), quantity, newStock);
        }

        OrderItem savedOrderItem = orderItemRepository.save(orderItem);
        savedOrder.setOrderItems(Arrays.asList(savedOrderItem));

        // 保存订单项后立即查询验证
        List<OrderItem> savedItems = orderItemRepository.findByOrderId(savedOrder.getId());
        logger.info("订单创建后验证 - 订单ID: {}, 订单项数量: {}",
                savedOrder.getId(), savedItems.size());

        if (savedItems.size() > 1) {
            logger.error("❌ 严重错误：订单 {} 创建后发现有 {} 个订单项，应该只有1个！",
                    savedOrder.getId(), savedItems.size());
            for (OrderItem item : savedItems) {
                logger.error("  订单项 - ID: {}, 商品ID: {}, 商品名: {}, 数量: {}",
                        item.getId(), item.getFlowerId(), item.getFlowerName(), item.getQuantity());
            }
            throw new RuntimeException("订单创建异常：检测到多余订单项");
        }

        for (OrderItem item : savedItems) {
            logger.info("  商品ID: {}, 商品名: {}, 数量: {}",
                    item.getFlowerId(), item.getFlowerName(), item.getQuantity());
        }

        if (isReservationOrder) {
            // 创建一个临时CartItem对象
            CartItem tempCartItem = new CartItem() {{
                setFlowerId(flowerId);
                setFlowerName(flower.getName());
                setQuantity(quantity);
                setUnitPrice(BigDecimal.valueOf(flower.getPrice()));
                setTotalPrice(BigDecimal.valueOf(flower.getPrice()).multiply(BigDecimal.valueOf(quantity)));
            }};

            createReservationRecords(savedOrder, Arrays.asList(tempCartItem), note);
        }

        return savedOrder;
    }

    /**
     * 获取用户的所有订单（包括普通订单和预订订单）
     */
    public Map<String, Object> getUserOrdersWithPagination(Long userId, String status, int page, int size) {
        Map<String, Object> result = new HashMap<>();

        List<Order> orders;
        long totalCount;
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdTime"));

        if (status != null && !status.isEmpty()) {
            switch (status) {
                case "reserved":
                    orders = orderRepository.findReservationOrdersByUserIdWithPagination(userId, pageable);
                    totalCount = orderRepository.countReservationOrdersByUserId(userId);
                    break;
                case "cancelled":
                    orders = orderRepository.findByUserIdAndStatusWithPagination(userId, "已取消", pageable);
                    totalCount = orderRepository.countByUserIdAndStatus(userId, "已取消");
                    break;
                default:
                    String chineseStatus = convertToChineseStatus(status);
                    orders = orderRepository.findByUserIdAndStatusWithPagination(userId, chineseStatus, pageable);
                    totalCount = orderRepository.countByUserIdAndStatus(userId, chineseStatus);
                    break;
            }
        } else {
            orders = orderRepository.findByUserIdWithPagination(userId, pageable);
            totalCount = orderRepository.countByUserId(userId);
        }

        // 为每个订单加载订单项
        for (Order order : orders) {
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(order.getId());
            order.setOrderItems(orderItems);
        }

        int totalPages = (int) Math.ceil((double) totalCount / size);

        result.put("orders", orders);
        result.put("totalCount", totalCount);
        result.put("totalPages", totalPages);

        return result;
    }

    /**
     * 统计各种状态的订单数量
     */
    public Map<String, Long> getUserOrderStats(Long userId) {
        Map<String, Long> stats = new HashMap<>();

        stats.put("total", orderRepository.countByUserId(userId));
        stats.put("pending", orderRepository.countByUserIdAndStatus(userId, "待支付"));
        stats.put("paid", orderRepository.countByUserIdAndStatus(userId, "已支付"));
        stats.put("shipped", orderRepository.countByUserIdAndStatus(userId, "已发货"));
        stats.put("received", orderRepository.countByUserIdAndStatus(userId, "已收货"));
        stats.put("completed", orderRepository.countByUserIdAndStatus(userId, "已完成"));
        stats.put("cancelled", orderRepository.countByUserIdAndStatus(userId, "已取消"));
        stats.put("reserved", orderRepository.countReservationOrdersByUserId(userId));

        return stats;
    }

    public Optional<Order> findById(Long orderId) {
        return orderRepository.findById(orderId);
    }

    /**
     * 根据订单ID获取预订记录
     */
    public List<Reservation> getReservationsByOrderId(Long orderId) {
        return reservationRepository.findByOrderId(orderId);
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

    /**
     * 根据用户ID和订单ID获取订单（用于验证权限）
     */
    public Optional<Order> findByIdAndUserId(Long orderId, Long userId) {
        return orderRepository.findByIdAndUserId(orderId, userId);
    }

    public boolean canReviewOrder(Order order) {
        return orderValidationService.canReviewOrder(order);
    }

    /**
     * 检查预订订单是否可以确认收货 - 修复兼容性
     */
    public boolean canConfirmReservationOrder(Order order) {
        if (!isReservationOrder(order)) {
            return false;
        }

        // 1. 检查订单状态是否为"已发货"
        if (!"已发货".equals(order.getStatus())) {
            logger.info("订单 {} 状态不是已发货，无法确认收货", order.getId());
            return false;
        }

        // 2. 检查预订记录
        List<Reservation> reservations = reservationService.getReservationsByOrderId(order.getId());
        if (reservations.isEmpty()) {
            logger.info("订单 {} 没有预订记录", order.getId());
            return false;
        }

        // 3. 检查预订记录状态（中英文状态兼容）
        Reservation reservation = reservations.get(0);
        String reservationStatus = reservation.getStatus();

        // ✅ 修复：兼容中英文状态
        boolean isShipped = "已发货".equals(reservationStatus) || "shipped".equals(reservationStatus);
        if (!isShipped) {
            logger.info("订单 {} 关联的预订记录状态不是已发货: {}", order.getId(), reservationStatus);
            return false;
        }

        // 4. 检查配送时间是否已到达
        LocalDate reservationDate = reservation.getReservationDate();
        String reservationTime = reservation.getReservationTime();

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime deliveryEndTime = parseDeliveryEndTime(reservationDate, reservationTime);

        boolean canConfirm = now.isAfter(deliveryEndTime);
        logger.info("订单 {} 预订时间检查: 现在={}, 配送结束时间={}, 可以确认收货={}",
                order.getId(), now, deliveryEndTime, canConfirm);

        return canConfirm;
    }

    /**
     * 修复订单状态同步方法 - 支持中英文状态
     */
    @Transactional
    public void syncOrderStatusFromReservation(Long orderId) {
        try {
            Order order = orderRepository.findById(orderId)
                    .orElseThrow(() -> new RuntimeException("订单不存在"));

            if (!isReservationOrder(order)) {
                logger.info("订单 {} 不是预订订单，无需同步", orderId);
                return;
            }

            // 检查订单当前状态
            String currentStatus = order.getStatus();
            if ("已收货".equals(currentStatus) || "已完成".equals(currentStatus)) {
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
                    .anyMatch(res -> "已发货".equals(res.getStatus()) || "shipped".equals(res.getStatus()));

            // ✅ 修复：检查预订记录是否已确认（中英文兼容）
            boolean hasConfirmedReservation = reservations.stream()
                    .anyMatch(res -> "已确认".equals(res.getStatus()) || "confirmed".equals(res.getStatus()));

            // 如果预订记录已发货，但订单状态是"已支付"，则同步更新
            if (hasShippedReservation && "已支付".equals(order.getStatus())) {
                String oldStatus = order.getStatus();
                order.setStatus("已发货");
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

    /**
     * 检查订单是否为预订订单
     */
    public boolean isReservationOrder(Order order) {
        return order.getNote() != null && order.getNote().contains("预订订单");
    }

    /**
     * 取消订单（旧方法，兼容性）- 使用默认取消原因
     */
    @Deprecated
    public void cancelOrder(Long orderId) {
        logger.warn("使用旧的cancelOrder方法，请使用cancelOrderByUser或cancelReservationOrder");
        cancelOrderByUser(orderId, "用户取消");
    }

    /**
     * 管理员发货订单（带物流信息）
     */
    @Transactional
    public void shipOrder(Long orderId) {
        shipOrder(orderId, "未填写", "未填写");
    }

    /**
     * 确认收货（用户端）
     */
    @Transactional
    public void confirmReceipt(Long orderId, Long userId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        // 验证订单属于该用户
        if (!order.getUserId().equals(userId)) {
            throw new RuntimeException("无权操作此订单");
        }

        logger.info("用户确认收货 - 订单ID: {}, 当前状态: {}, 预订单ID: {}",
                orderId, order.getStatus(), order.getPreorderId());

        // 检查订单状态是否可以确认收货
        if (!"已发货".equals(order.getStatus())) {
            throw new RuntimeException("只有已发货的订单可以确认收货。当前状态: " + order.getStatus());
        }

        // 对于预订订单，需要检查是否可以确认收货
        if (isReservationOrder(order)) {
            if (!canConfirmReservationOrder(order)) {
                throw new RuntimeException("还未到配送时间，暂时无法确认收货");
            }
        }

        // 更新订单状态为已收货
        order.setStatus("已收货");
        order.setReceivedTime(LocalDateTime.now());  // 设置收货时间
        order.setUpdatedTime(LocalDateTime.now());

        orderRepository.save(order);

        logger.info("确认收货成功 - 订单ID: {}, 订单号: {}, 收货时间: {}",
                orderId, order.getOrderNumber(), order.getReceivedTime());
    }

    /**
     * 获取待发货订单列表
     */
    public Map<String, Object> getPendingShipmentOrders(int page, int size) {
        Map<String, Object> result = new HashMap<>();

        try {
            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.ASC, "createdTime"));
            List<Order> orders = orderRepository.findByStatusWithPagination("已支付", pageable);
            long totalCount = orderRepository.countByStatus("已支付");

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

    /**
     * 获取管理员订单统计
     */
    public OrderStatsDTO getAdminOrderStats() {
        OrderStatsDTO stats = new OrderStatsDTO();

        try {
            stats.setTotalOrders(orderRepository.count());
            stats.setTodayOrders(orderRepository.countTodayOrders());

            // 待处理订单数 = 已支付的订单数（等待发货）
            stats.setPendingOrders(orderRepository.countByStatus("已支付"));

            // 统计各状态订单数
            stats.setPendingPaymentOrders(orderRepository.countByStatus("待支付"));
            stats.setPaidOrders(orderRepository.countByStatus("已支付"));
            stats.setShippedOrders(orderRepository.countByStatus("已发货"));
            stats.setReceivedOrders(orderRepository.countByStatus("已收货"));
            stats.setCompletedOrders(orderRepository.countByStatus("已完成"));
            stats.setCancelledOrders(orderRepository.countByStatus("已取消"));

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

    public OrderResponseDTO convertToResponseDTO(Order order) {
        OrderResponseDTO dto = new OrderResponseDTO();
        dto.setId(order.getId());
        dto.setOrderNumber(order.getOrderNumber());
        dto.setUserId(order.getUserId());
        dto.setPreorderId(order.getPreorderId());
        dto.setTotalAmount(order.getTotalAmount());
        dto.setStatus(order.getStatus());
        dto.setPaymentMethod(order.getPaymentMethod());
        dto.setPaymentStatus(order.getPaymentStatus());
        dto.setShippingAddress(order.getShippingAddress());
        dto.setRecipientName(order.getRecipientName());
        dto.setRecipientPhone(order.getRecipientPhone());
        dto.setNote(order.getNote());
        dto.setCancelReason(order.getCancelReason());
        dto.setCancelledBy(order.getCancelledBy());
        dto.setCancelledTime(order.getCancelledTime());
        dto.setDeliveryTime(order.getDeliveryTime());
        dto.setCreatedTime(order.getCreatedTime());
        dto.setUpdatedTime(order.getUpdatedTime());
        dto.setShippingNumber(order.getShippingNumber());
        dto.setShippingCompany(order.getShippingCompany());

        // 转换订单项
        List<OrderItemDTO> itemDTOs = order.getOrderItems().stream()
                .map(this::convertItemToDTO)
                .collect(Collectors.toList());
        dto.setOrderItems(itemDTOs);

        return dto;
    }

    private OrderItemDTO convertItemToDTO(OrderItem item) {
        OrderItemDTO dto = new OrderItemDTO();
        dto.setId(item.getId());
        dto.setOrderId(item.getOrderId());
        dto.setFlowerId(item.getFlowerId());
        dto.setFlowerName(item.getFlowerName());
        dto.setFlowerImage(item.getFlowerImage());
        dto.setQuantity(item.getQuantity());
        dto.setUnitPrice(item.getUnitPrice());
        dto.setTotalPrice(item.getTotalPrice());
        return dto;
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
                        stats.setPendingOrders(orderRepository.countByStatus("已支付"));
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
                    stats.setPendingOrders(orderRepository.countByStatus("已支付"));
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
     * 获取订单状态流转说明
     */
    public String getStatusFlowDescription(String status) {
        switch (status) {
            case "待支付":
                return "待支付 → 等待用户完成支付";
            case "已支付":
                return "已支付 → 等待商家发货";
            case "已发货":
                return "已发货 → 用户确认收货后可完成订单";
            case "已收货":
                return "已收货 → 用户可以评价商品";
            case "已完成":
                return "已完成 → 订单流程结束";
            case "已取消":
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
        nextStatusMap.put("待支付", "已支付");
        nextStatusMap.put("已支付", "已发货");
        nextStatusMap.put("已发货", "已收货");
        nextStatusMap.put("已收货", "已完成");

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
        actionStatus.put("canPay", isOwner && "待支付".equals(status));
        actionStatus.put("canCancel", isOwner &&
                ("待支付".equals(status) || "已支付".equals(status) || "已发货".equals(status)));
        actionStatus.put("canConfirmReceipt", isOwner && "已发货".equals(status));
        actionStatus.put("canReview", isOwner && "已收货".equals(status));
        actionStatus.put("canReorder", "已完成".equals(status) || "已取消".equals(status));
        actionStatus.put("canDelete", "已取消".equals(status));

        return actionStatus;
    }

    /**
     * 管理员发货订单（带物流信息）
     */
    @Transactional
    public void shipOrder(Long orderId, String shippingCompany, String shippingNumber) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        logger.info("开始发货订单 - 订单ID: {}, 当前状态: {}, 预订单ID: {}",
                orderId, order.getStatus(), order.getPreorderId());

        // 检查订单状态是否可以发货
        if (!"已支付".equals(order.getStatus())) {
            throw new RuntimeException("只有已支付的订单可以发货。当前状态: " + order.getStatus());
        }

        // 设置发货信息
        order.setStatus("已发货");
        order.setShippingCompany(shippingCompany);
        order.setShippingNumber(shippingNumber);
        order.setShippedTime(LocalDateTime.now());  // 设置发货时间
        order.setUpdatedTime(LocalDateTime.now());

        orderRepository.save(order);

        logger.info("订单发货成功 - 订单ID: {}, 订单号: {}, 物流公司: {}, 物流单号: {}, 发货时间: {}",
                orderId, order.getOrderNumber(), shippingCompany, shippingNumber, order.getShippedTime());
    }

    /**
     * 确认收货（管理员端，用户端统一使用）
     */
    @Transactional
    public void confirmReceipt(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        logger.info("确认收货 - 订单ID: {}, 当前状态: {}, 预订单ID: {}",
                orderId, order.getStatus(), order.getPreorderId());

        // 检查订单状态是否可以确认收货
        if (!"已发货".equals(order.getStatus())) {
            throw new RuntimeException("只有已发货的订单可以确认收货。当前状态: " + order.getStatus());
        }

        // 对于预订订单，需要检查是否可以确认收货
        if (isReservationOrder(order)) {
            if (!canConfirmReservationOrder(order)) {
                throw new RuntimeException("还未到配送时间，暂时无法确认收货");
            }
        }

        // 更新订单状态为已收货
        order.setStatus("已收货");
        order.setReceivedTime(LocalDateTime.now());  // 设置收货时间
        order.setUpdatedTime(LocalDateTime.now());

        orderRepository.save(order);

        logger.info("确认收货成功 - 订单ID: {}, 订单号: {}, 收货时间: {}",
                orderId, order.getOrderNumber(), order.getReceivedTime());
    }

    /**
     * 完成订单
     */
    @Transactional
    public void completeOrder(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        logger.info("完成订单 - 订单ID: {}, 当前状态: {}", orderId, order.getStatus());

        // 检查订单状态是否可以完成
        if (!"已收货".equals(order.getStatus())) {
            throw new RuntimeException("只有已收货的订单可以完成。当前状态: " + order.getStatus());
        }

        // 更新订单状态为已完成
        order.setStatus("已完成");
        order.setUpdatedTime(LocalDateTime.now());

        orderRepository.save(order);

        logger.info("订单完成 - 订单ID: {}, 订单号: {}", orderId, order.getOrderNumber());
    }


}