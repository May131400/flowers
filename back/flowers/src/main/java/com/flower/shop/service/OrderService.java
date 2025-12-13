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
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

import javax.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final Logger logger = LoggerFactory.getLogger(OrderService.class);

    // 订单状态常量
    private static final String STATUS_PENDING = "pending";
    private static final String STATUS_PAID = "paid";
    private static final String STATUS_SHIPPED = "shipped";
    private static final String STATUS_RECEIVED = "received";
    private static final String STATUS_COMPLETED = "completed";
    private static final String STATUS_CANCELLED = "cancelled";

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private CartService cartService;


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
                return "待支付";
            case "paid":
                return "已支付";
            case "shipped":
                return "已发货";
            case "received":
                return "已收货";
            case "completed":
                return "已完成";
            case "cancelled":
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

    // 验证状态转换是否有效
    private boolean isValidStatusTransition(String currentStatus, String newStatus) {
        Map<String, List<String>> validTransitions = new HashMap<>();

        validTransitions.put(STATUS_PENDING, Arrays.asList(STATUS_PAID, STATUS_CANCELLED));
        validTransitions.put(STATUS_PAID, Arrays.asList(STATUS_SHIPPED, STATUS_CANCELLED));
        validTransitions.put(STATUS_SHIPPED, Arrays.asList(STATUS_RECEIVED, STATUS_CANCELLED));  // shipped -> received ✅
        validTransitions.put(STATUS_RECEIVED, Arrays.asList(STATUS_COMPLETED));
        validTransitions.put(STATUS_COMPLETED, Arrays.asList());
        validTransitions.put(STATUS_CANCELLED, Arrays.asList());

        List<String> allowedTransitions = validTransitions.getOrDefault(currentStatus, new ArrayList<>());
        return allowedTransitions.contains(newStatus);
    }

    // 支付订单 -
    @Transactional
    public void payOrder(Long orderId, String paymentMethod) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        logger.info("支付订单 - 订单ID: {}, 当前状态: {}, 预订单ID: {}",
                orderId, order.getStatus(), order.getPreorderId());

        // 检查订单状态是否可以支付
        if (!STATUS_PENDING.equals(order.getStatus())) {
            throw new RuntimeException("订单状态异常，无法支付。当前状态: " + order.getStatus());
        }

        // 获取订单项
        List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);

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

                if (flower.getStock() < item.getQuantity()) {
                    throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + flower.getStock() + "，需求数量: " + item.getQuantity());
                }

                long newStock = flower.getStock() - item.getQuantity();
                flower.setStock(newStock);
                flowerRepository.save(flower);

                logger.info("普通订单支付扣减库存 - 商品: {}, 原库存: {}, 购买数量: {}, 新库存: {}",
                        flower.getName(), (flower.getStock() + item.getQuantity()),
                        item.getQuantity(), newStock);
            }
        } else {
            // 预订订单：只检查库存是否足够，不重复扣减
            for (OrderItem item : orderItems) {
                Flower flower = flowerRepository.findById(item.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

                if (flower.getStock() < item.getQuantity()) {
                    throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + flower.getStock() + "，需求数量: " + item.getQuantity());
                }

                logger.info("预订订单支付库存检查 - 商品: {}, 当前库存: {}, 预订数量: {}, 库存充足",
                        flower.getName(), flower.getStock(), item.getQuantity());
            }

            // 更新预订记录状态为已确认
            List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
            for (Reservation reservation : reservations) {
                reservation.setStatus("confirmed");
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
        order.setStatus(STATUS_PAID);
        order.setPaymentMethod(paymentMethod);
        order.setPaymentStatus("paid");
        orderRepository.save(order);

        logger.info("订单支付成功 - 订单号: {}, 支付方式: {}, 订单类型: {}",
                order.getOrderNumber(), paymentMethod, isReservationOrder ? "预订订单" : "普通订单");
    }

    // 取消订单 - 用户端
    @Transactional
    public void cancelOrder(Long orderId, String cancelReason, String cancelledBy) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        logger.info("开始取消订单 - 订单ID: {}, 当前状态: {}, 取消原因: {}, 取消人: {}",
                orderId, order.getStatus(), cancelReason, cancelledBy);

        // 检查订单状态是否可以取消
        boolean canCancel = STATUS_PENDING.equals(order.getStatus()) ||
                STATUS_PAID.equals(order.getStatus()) ||
                STATUS_SHIPPED.equals(order.getStatus());

        if (!canCancel) {
            String errorMsg = String.format("订单无法取消，当前状态: %s。只有待支付、已支付或已发货的订单可以取消。", order.getStatus());
            logger.error(errorMsg);
            throw new RuntimeException(errorMsg);
        }

        // 检查是否为预订订单
        boolean isReservationOrder = isReservationOrder(order);
        logger.info("订单类型检查 - 是否为预订订单: {}, 预订单ID: {}", isReservationOrder, order.getPreorderId());

        // 恢复库存逻辑
        if (STATUS_PAID.equals(order.getStatus())) {
            // 已支付的订单取消，需要恢复库存
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);
            for (OrderItem item : orderItems) {
                Flower flower = flowerRepository.findById(item.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

                long originalStock = flower.getStock();
                long newStock = originalStock + item.getQuantity();
                flower.setStock(newStock);
                flowerRepository.save(flower);

                logger.info("取消订单恢复库存 - 商品: {}, 原库存: {}, 恢复数量: {}, 新库存: {}",
                        flower.getName(), originalStock, item.getQuantity(), newStock);
            }
        } else if (isReservationOrder && STATUS_PENDING.equals(order.getStatus())) {
            // 未支付的预订订单取消，恢复预订占用的库存
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);
            for (OrderItem item : orderItems) {
                Flower flower = flowerRepository.findById(item.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

                long originalStock = flower.getStock();
                long newStock = originalStock + item.getQuantity();
                flower.setStock(newStock);
                flowerRepository.save(flower);

                logger.info("取消预订订单恢复库存 - 商品: {}, 原库存: {}, 恢复数量: {}, 新库存: {}",
                        flower.getName(), originalStock, item.getQuantity(), newStock);
            }
        }

        // 更新预订记录状态为已取消
        if (isReservationOrder) {
            List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
            for (Reservation reservation : reservations) {
                reservation.setStatus("cancelled");
                reservationRepository.save(reservation);
                logger.info("更新预订记录状态为已取消 - 预订ID: {}, 订单ID: {}", reservation.getId(), orderId);
            }
        }

        // 关键修复：确保取消信息被正确保存
        LocalDateTime now = LocalDateTime.now();

        order.setStatus(STATUS_CANCELLED);
        order.setPaymentStatus("refunded"); // 如果已支付，标记为已退款
        order.setCancelReason(cancelReason); // 保存取消原因
        order.setCancelledBy(cancelledBy);   // 保存取消人
        order.setCancelledTime(now);         // 保存取消时间
        order.setUpdatedTime(now);           // 更新时间

        // 保存到数据库
        Order savedOrder = orderRepository.save(order);

        logger.info("订单取消成功 - 订单ID: {}, 订单号: {}, 取消原因: {}, 取消人: {}, 取消时间: {}, 订单类型: {}",
                orderId, savedOrder.getOrderNumber(), cancelReason, cancelledBy, now,
                isReservationOrder ? "预订订单" : "普通订单");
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
        cancelOrder(orderId, cancelReason, "user");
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
    public List<Object> getRecentOrders(Long userId, int limit) {
        try {
            List<Order> orders = orderRepository.findByUserIdOrderByCreatedTimeDesc(userId);
            if (orders.size() > limit) {
                orders = orders.subList(0, limit);
            }
            return orders.stream().map(order -> (Object) order).collect(Collectors.toList());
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

            if (flower.getStock() < item.getQuantity()) {
                throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + flower.getStock() + "，需求数量: " + item.getQuantity());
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
        order.setStatus(STATUS_PENDING);
        order.setPaymentStatus("unpaid");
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
                long newStock = flower.getStock() - cartItem.getQuantity();
                flower.setStock(newStock);
                flowerRepository.save(flower);

                logger.info("预订订单创建扣减库存 - 商品: {}, 原库存: {}, 预订数量: {}, 新库存: {}",
                        flower.getName(), (flower.getStock() + cartItem.getQuantity()),
                        cartItem.getQuantity(), newStock);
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
                reservation.setStatus("pending");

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
        Flower flower = flowerRepository.findById(flowerId)
                .orElseThrow(() -> new RuntimeException("商品不存在"));

        if (flower.getStock() < quantity) {
            throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + flower.getStock() + "，需求数量: " + quantity);
        }

        boolean isReservationOrder = note != null && note.contains("预订订单");
        logger.info("立即购买创建订单 - 用户ID: {}, 是否为预订订单: {}, 备注: {}", userId, isReservationOrder, note);

        // 创建订单
        Order order = new Order();
        order.setOrderNumber(generateOrderNumber());
        order.setUserId(userId);
        order.setShippingAddress(shippingAddress);
        order.setRecipientName(recipientName);
        order.setRecipientPhone(recipientPhone);
        order.setNote(note);
        order.setStatus(STATUS_PENDING);
        order.setPaymentStatus("unpaid");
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

        OrderItem orderItem = new OrderItem(
                savedOrder.getId(),
                flowerId,
                flower.getName(),
                flower.getImageUrl(),
                quantity,
                BigDecimal.valueOf(flower.getPrice())
        );

        if (isReservationOrder) {
            long newStock = flower.getStock() - quantity;
            flower.setStock(newStock);
            flowerRepository.save(flower);

            logger.info("立即购买预订订单扣减库存 - 商品: {}, 原库存: {}, 预订数量: {}, 新库存: {}",
                    flower.getName(), (flower.getStock() + quantity), quantity, newStock);
        }

        OrderItem savedOrderItem = orderItemRepository.save(orderItem);
        savedOrder.setOrderItems(Arrays.asList(savedOrderItem));

        if (isReservationOrder) {
            createReservationRecords(savedOrder, Arrays.asList(
                    new CartItem() {{
                        setFlowerId(flowerId);
                        setFlowerName(flower.getName());
                        setQuantity(quantity);
                        setUnitPrice(BigDecimal.valueOf(flower.getPrice()));
                        setTotalPrice(BigDecimal.valueOf(flower.getPrice()).multiply(BigDecimal.valueOf(quantity)));
                    }}
            ), note);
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
                    orders = orderRepository.findByUserIdAndStatusWithPagination(userId, STATUS_CANCELLED, pageable);
                    totalCount = orderRepository.countByUserIdAndStatus(userId, STATUS_CANCELLED);
                    break;
                default:
                    orders = orderRepository.findByUserIdAndStatusWithPagination(userId, status, pageable);
                    totalCount = orderRepository.countByUserIdAndStatus(userId, status);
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
        stats.put("pending", orderRepository.countByUserIdAndStatus(userId, STATUS_PENDING));
        stats.put("paid", orderRepository.countByUserIdAndStatus(userId, STATUS_PAID));
        stats.put("shipped", orderRepository.countByUserIdAndStatus(userId, STATUS_SHIPPED));
        stats.put("received", orderRepository.countByUserIdAndStatus(userId, STATUS_RECEIVED));
        stats.put("completed", orderRepository.countByUserIdAndStatus(userId, STATUS_COMPLETED));
        stats.put("cancelled", orderRepository.countByUserIdAndStatus(userId, STATUS_CANCELLED));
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

    public boolean isReservationOrder(Order order) {
        return orderValidationService.isReservationOrder(order);
    }

    public boolean canConfirmReservationOrder(Order order) {
        return orderValidationService.canConfirmReservationOrder(order);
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
        if (!STATUS_SHIPPED.equals(order.getStatus())) {
            throw new RuntimeException("只有已发货的订单可以确认收货。当前状态: " + order.getStatus());
        }

        // 对于预订订单，需要检查是否可以确认收货
        if (isReservationOrder(order)) {
            if (!canConfirmReservationOrder(order)) {
                throw new RuntimeException("还未到配送时间，暂时无法确认收货");
            }
        }

        // 更新订单状态为已收货
        order.setStatus(STATUS_RECEIVED);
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
        dto.setDeliveryTime(order.getDeliveryTime());
        dto.setCreatedTime(order.getCreatedTime());
        dto.setUpdatedTime(order.getUpdatedTime());
        dto.setShippingNumber(order.getShippingNumber());
        dto.setShippingCompany(order.getShippingCompany());

        // 设置取消相关字段
        dto.setCancelReason(order.getCancelReason());
        dto.setCancelledBy(order.getCancelledBy());
        dto.setCancelledTime(order.getCancelledTime());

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
     * 取消订单（简化版本，使用默认的取消原因）
     */
    @Transactional
    public void cancelOrder(Long orderId) {
        // 调用已有的cancelOrder方法，提供默认的取消原因和取消人
        cancelOrder(orderId, "用户取消", "user");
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
     * 管理员发货订单（带物流信息）
     */
    @Transactional
    public void shipOrder(Long orderId, String shippingCompany, String shippingNumber) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        logger.info("开始发货订单 - 订单ID: {}, 当前状态: {}, 预订单ID: {}",
                orderId, order.getStatus(), order.getPreorderId());

        // 检查订单状态是否可以发货
        if (!STATUS_PAID.equals(order.getStatus())) {
            throw new RuntimeException("只有已支付的订单可以发货。当前状态: " + order.getStatus());
        }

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
     * 确认收货（管理员端，用户端统一使用）
     */
    @Transactional
    public void confirmReceipt(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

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

        // 更新订单状态为已收货
        order.setStatus(STATUS_RECEIVED);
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
        if (!STATUS_RECEIVED.equals(order.getStatus())) {
            throw new RuntimeException("只有已收货的订单可以完成。当前状态: " + order.getStatus());
        }

        // 更新订单状态为已完成
        order.setStatus(STATUS_COMPLETED);
        order.setUpdatedTime(LocalDateTime.now());

        orderRepository.save(order);

        logger.info("订单完成 - 订单ID: {}, 订单号: {}", orderId, order.getOrderNumber());
    }

}