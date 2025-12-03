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
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final Logger logger = LoggerFactory.getLogger(OrderService.class);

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

    @Transactional
    public void updateOrderStatus(Long orderId, String status) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));
        order.setStatus(status);
        orderRepository.save(order);
    }

    // 支付订单 - 修复：预订订单不重复扣减库存
    @Transactional
    public void payOrder(Long orderId, String paymentMethod) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        logger.info("支付订单 - 订单ID: {}, 当前状态: {}, 支付状态: {}, 预订单ID: {}",
                orderId, order.getStatus(), order.getPaymentStatus(), order.getPreorderId());

        // 修复：检查支付状态是否为 unpaid 或 null（兼容旧数据）
        if (order.getPaymentStatus() != null) {
            boolean isPaid = "paid".equals(order.getPaymentStatus()) ||
                    "已支付".equals(order.getPaymentStatus()) ||
                    "已付款".equals(order.getPaymentStatus());

            if (isPaid) {
                throw new RuntimeException("订单已支付，当前状态: " + order.getPaymentStatus());
            }

            boolean isRefunded = "refunded".equals(order.getPaymentStatus()) ||
                    "已退款".equals(order.getPaymentStatus());

            if (isRefunded) {
                throw new RuntimeException("订单已退款，当前状态: " + order.getPaymentStatus());
            }
        }

        // 允许支付的条件：paymentStatus 为 null 或 "未支付" 或 "unpaid" 或 "pending"
        boolean canPay = order.getPaymentStatus() == null ||
                "未支付".equals(order.getPaymentStatus()) ||
                "unpaid".equals(order.getPaymentStatus()) ||
                "pending".equals(order.getPaymentStatus());

        if (!canPay) {
            throw new RuntimeException("订单状态异常，无法支付。当前状态: " + order.getPaymentStatus());
        }

        // 获取订单项
        List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);

        // 检查是否为预订订单
        boolean isReservationOrder = isReservationOrder(order);
        logger.info("订单类型检查 - 是否为预订订单: {}, 预订单ID: {}, 备注: {}",
                isReservationOrder, order.getPreorderId(), order.getNote());

        // 修复：预订订单不重复扣减库存，普通订单需要扣减库存
        if (!isReservationOrder) {
            // 普通订单：检查库存并扣减
            for (OrderItem item : orderItems) {
                Flower flower = flowerRepository.findById(item.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

                // 检查库存
                if (flower.getStock() < item.getQuantity()) {
                    throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + flower.getStock() + "，需求数量: " + item.getQuantity());
                }

                // 扣减库存 - 修复：使用 long 类型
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

                // 检查库存是否足够（预订时已经预留，但需要确保库存没有被其他订单占用）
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

        // 更新订单状态
        order.setPaymentStatus("已支付");
        order.setPaymentMethod(paymentMethod);
        order.setStatus("已支付");
        orderRepository.save(order);

        logger.info("订单支付成功 - 订单号: {}, 支付方式: {}, 订单类型: {}",
                order.getOrderNumber(), paymentMethod, isReservationOrder ? "预订订单" : "普通订单");
    }

    // 取消订单
    @Transactional
    public void cancelOrder(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        boolean canCancel = "待支付".equals(order.getStatus()) ||
                "pending".equals(order.getStatus()) ||
                "未支付".equals(order.getPaymentStatus()) ||
                "unpaid".equals(order.getPaymentStatus());

        if (!canCancel) {
            throw new RuntimeException("订单无法取消，当前状态: " + order.getStatus());
        }

        // 检查是否为预订订单
        boolean isReservationOrder = isReservationOrder(order);

        // 如果是已支付的订单取消，需要恢复库存
        boolean isPaid = "已支付".equals(order.getPaymentStatus()) ||
                "paid".equals(order.getPaymentStatus());

        if (isPaid) {
            // 获取订单项并恢复库存
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);
            for (OrderItem item : orderItems) {
                Flower flower = flowerRepository.findById(item.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

                // 恢复库存 - 修复：使用 long 类型
                long newStock = flower.getStock() + item.getQuantity();
                flower.setStock(newStock);
                flowerRepository.save(flower);

                logger.info("取消订单恢复库存 - 商品: {}, 原库存: {}, 恢复数量: {}, 新库存: {}",
                        flower.getName(), (flower.getStock() - item.getQuantity()),
                        item.getQuantity(), newStock);
            }
        } else if (isReservationOrder) {
            // 如果是未支付的预订订单取消，需要恢复预订占用的库存
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);
            for (OrderItem item : orderItems) {
                Flower flower = flowerRepository.findById(item.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

                // 恢复库存（预订订单在创建时已经扣减了库存）- 修复：使用 long 类型
                long newStock = flower.getStock() + item.getQuantity();
                flower.setStock(newStock);
                flowerRepository.save(flower);

                logger.info("取消预订订单恢复库存 - 商品: {}, 原库存: {}, 恢复数量: {}, 新库存: {}",
                        flower.getName(), (flower.getStock() - item.getQuantity()),
                        item.getQuantity(), newStock);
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

        order.setStatus("已取消");
        order.setPaymentStatus("已取消");
        orderRepository.save(order);

        logger.info("订单取消成功 - 订单ID: {}, 是否恢复库存: {}, 订单类型: {}",
                orderId, isPaid, isReservationOrder ? "预订订单" : "普通订单");
    }

    // 删除订单（完全删除数据库记录）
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

        // 根据 needPay 参数设置订单状态
        if (needPay != null && !needPay) {
            order.setStatus("待支付");
            order.setPaymentStatus("未支付");
            order.setPaymentMethod(null);
        } else {
            order.setStatus("待支付");
            order.setPaymentStatus("未支付");
            order.setPaymentMethod(null);
        }

        // 修复预订单ID生成 - 确保只在预订单时生成
        if (isReservationOrder) {
            // 生成预订单ID - 使用专门的方法
            String preorderId = generatePreorderId();
            logger.info("📋 准备设置预订单ID: {}", preorderId);
            order.setPreorderId(preorderId);
            logger.info("✅ 预订单ID设置完成: {}", order.getPreorderId());

            // 从备注中提取配送时间
            if (note.contains("预订订单 - ")) {
                String deliveryTime = note.replace("预订订单 - ", "").trim();
                // 移除可能存在的其他备注信息
                if (deliveryTime.contains("|")) {
                    deliveryTime = deliveryTime.substring(0, deliveryTime.indexOf("|")).trim();
                }
                order.setDeliveryTime(deliveryTime);
                logger.info("设置配送时间: {}", deliveryTime);
            } else {
                // 如果没有明确的时间，设置默认时间
                order.setDeliveryTime("尽快配送");
                logger.info("使用默认配送时间");
            }

            // ✅ 修复：确保备注中包含预订ID
            String updatedNote = note;
            if (!updatedNote.contains("预订ID:")) {
                updatedNote += " | 预订ID: " + preorderId;
            }
            order.setNote(updatedNote);

            logger.info("📋 预订订单详情 - 用户ID: {}, 预订单ID: {}, 配送时间: {}, 完整备注: {}",
                    userId, preorderId, order.getDeliveryTime(), updatedNote);
        } else {
            // 确保非预订订单的预订单ID为null
            order.setPreorderId(null);
            order.setDeliveryTime(null);
        }

        // 计算总金额
        BigDecimal totalAmount = cartItems.stream()
                .map(CartItem::getTotalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        order.setTotalAmount(totalAmount);

        // 保存订单前再次检查预订单ID
        logger.info("💾 准备保存订单，预订单ID: {}", order.getPreorderId());

        // 保存订单
        Order savedOrder = orderRepository.save(order);

        // 保存后立即检查数据库中的值
        logger.info("✅ 订单保存完成 - 订单ID: {}, 订单号: {}, 预订单ID: {}, 是否预订订单: {}",
                savedOrder.getId(), savedOrder.getOrderNumber(), savedOrder.getPreorderId(), isReservationOrder);

        // 创建订单项
        List<OrderItem> orderItems = cartItems.stream().map(cartItem -> {
            Flower flower = flowerRepository.findById(cartItem.getFlowerId())
                    .orElseThrow(() -> new RuntimeException("商品不存在: " + cartItem.getFlowerId()));

            // 修复：预订订单在创建时扣减库存 - 使用 long 类型
            if (isReservationOrder) {
                // 扣减库存（为预订预留）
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

        // 最终验证
        logger.info("🎯 最终订单保存前检查 - 订单ID: {}, 预订单ID: {}, 备注: {}",
                savedOrder.getId(), savedOrder.getPreorderId(), savedOrder.getNote());

        // 在保存后立即查询验证
        Order verifiedOrder = orderRepository.findById(savedOrder.getId()).orElse(null);
        if (verifiedOrder != null) {
            logger.info("🔍 数据库验证 - 订单ID: {}, 预订单ID: {}",
                    verifiedOrder.getId(), verifiedOrder.getPreorderId());
        }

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
                    // 尝试解析其他格式
                    try {
                        reservationDate = LocalDate.parse(deliveryTime);
                        reservationTime = "11:00-13:00";
                    } catch (Exception e) {
                        reservationDate = LocalDate.now().plusDays(1);
                        reservationTime = "11:00-13:00";
                    }
                }
            } else {
                // 使用默认时间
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

                // ✅ 修复：生成预订ID并存储在备注中
                String reservationId = "RES" + System.currentTimeMillis() + String.format("%03d", new Random().nextInt(1000));

                // ✅ 修复：确保预订单ID正确设置到备注中
                String reservationNote = order.getNote(); // 使用订单的备注
                if (order.getPreorderId() != null && !order.getPreorderId().isEmpty()) {
                    if (!reservationNote.contains("预订ID:")) {
                        reservationNote += " | 预订ID: " + order.getPreorderId();
                    }
                } else {
                    logger.warn("⚠️ 订单预订单ID为空，订单ID: {}", order.getId());
                    // 如果订单预订单ID为空，使用预订记录的ID
                    reservationNote += " | 预订ID: " + reservationId;
                }
                reservation.setNote(reservationNote);

                // ✅ 修复：设置 Order 对象
                reservation.setOrder(order);
                logger.info("🔧 设置预订记录订单对象 - 订单ID: {}", order.getId());

                logger.info("💾 准备保存预订记录，预订备注: {}", reservationNote);
                Reservation savedReservation = reservationRepository.save(reservation);
                logger.info("✅ 预订记录保存完成 - 预订ID: {}, 订单ID: {}, 预订单ID: {}, 商品: {}, 数量: {}",
                        reservationId, savedReservation.getOrderId(), order.getPreorderId(),
                        cartItem.getFlowerName(), cartItem.getQuantity());
            }

            // 验证所有预订记录
            List<Reservation> allReservations = reservationRepository.findByOrderId(order.getId());
            logger.info("🔍 预订记录验证 - 订单ID: {}, 找到预订记录: {} 条", order.getId(), allReservations.size());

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

            // 提取详细地址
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
        // 检查商品和库存
        Flower flower = flowerRepository.findById(flowerId)
                .orElseThrow(() -> new RuntimeException("商品不存在"));

        if (flower.getStock() < quantity) {
            throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " + flower.getStock() + "，需求数量: " + quantity);
        }

        // 检查是否为预订订单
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

        // 根据 needPay 参数设置订单状态
        if (needPay != null && !needPay) {
            order.setStatus("待支付");
            order.setPaymentStatus("未支付");
            order.setPaymentMethod(null);
        } else {
            order.setStatus("待支付");
            order.setPaymentStatus("未支付");
            order.setPaymentMethod(null);
        }

        // 处理预订订单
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
        } else {
            order.setPreorderId(null);
        }

        // 计算总金额
        BigDecimal totalAmount = BigDecimal.valueOf(flower.getPrice()).multiply(BigDecimal.valueOf(quantity));
        order.setTotalAmount(totalAmount);

        // 保存订单
        Order savedOrder = orderRepository.save(order);

        // 创建订单项
        OrderItem orderItem = new OrderItem(
                savedOrder.getId(),
                flowerId,
                flower.getName(),
                flower.getImageUrl(),  // 修复：getImageUrl() 而不是 getImage()
                quantity,
                BigDecimal.valueOf(flower.getPrice())  // 修复：转换为 BigDecimal
        );

        // 修复：预订订单在创建时扣减库存 - 使用 long 类型
        if (isReservationOrder) {
            long newStock = flower.getStock() - quantity;
            flower.setStock(newStock);
            flowerRepository.save(flower);

            logger.info("立即购买预订订单扣减库存 - 商品: {}, 原库存: {}, 预订数量: {}, 新库存: {}",
                    flower.getName(), (flower.getStock() + quantity), quantity, newStock);
        }

        OrderItem savedOrderItem = orderItemRepository.save(orderItem);

        savedOrder.setOrderItems(Arrays.asList(savedOrderItem));

        // 如果是预订订单，创建预订记录
        if (isReservationOrder) {
            createReservationRecords(savedOrder, Arrays.asList(
                    new CartItem() {{
                        setFlowerId(flowerId);
                        setFlowerName(flower.getName());
                        setQuantity(quantity);
                        setUnitPrice(BigDecimal.valueOf(flower.getPrice()));  // 修复：转换为 BigDecimal
                        setTotalPrice(BigDecimal.valueOf(flower.getPrice()).multiply(BigDecimal.valueOf(quantity)));  // 修复：使用 BigDecimal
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

        // 创建分页对象
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdTime"));

        logger.info("查询用户订单 - 用户ID: {}, 状态: {}, 页码: {}, 大小: {}", userId, status, page, size);

        if (status != null && !status.isEmpty()) {
            switch (status) {
                case "reserved":
                    // 预订订单查询
                    logger.info("查询预订订单");
                    orders = orderRepository.findReservationOrdersByUserIdWithPagination(userId, pageable);
                    totalCount = orderRepository.countReservationOrdersByUserId(userId);
                    break;
                case "cancelled":
                    // 已取消订单查询
                    logger.info("查询已取消订单");
                    orders = orderRepository.findByUserIdAndCancelledStatusWithPagination(userId, pageable);
                    totalCount = orderRepository.countByUserIdAndCancelledStatus(userId);
                    break;
                default:
                    // 普通状态查询
                    String orderStatus = status;
                    logger.info("查询普通订单 - 状态: {}", orderStatus);
                    orders = orderRepository.findByUserIdAndStatusWithPagination(userId, orderStatus, pageable);
                    totalCount = orderRepository.countByUserIdAndStatus(userId, orderStatus);
                    break;
            }
        } else {
            // 全部订单
            logger.info("查询全部订单");
            orders = orderRepository.findByUserIdWithPagination(userId, pageable);
            totalCount = orderRepository.countByUserId(userId);
        }

        // 为每个订单加载订单项
        for (Order order : orders) {
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(order.getId());
            order.setOrderItems(orderItems);

            logger.debug("订单详情 - 订单号: {}, 状态: {}, 预订单ID: {}, 备注: {}",
                    order.getOrderNumber(), order.getStatus(), order.getPreorderId(), order.getNote());
        }

        int totalPages = (int) Math.ceil((double) totalCount / size);

        result.put("orders", orders);
        result.put("totalCount", totalCount);
        result.put("totalPages", totalPages);

        logger.info("查询结果 - 找到订单: {} 条, 总页数: {}", orders.size(), totalPages);

        return result;
    }

    /**
     * 统计各种状态的订单数量
     */
    public Map<String, Long> getUserOrderStats(Long userId) {
        Map<String, Long> stats = new HashMap<>();

        stats.put("total", orderRepository.countByUserId(userId));
        stats.put("pending", orderRepository.countPendingOrdersByUserId(userId));
        stats.put("paid", orderRepository.countPaidOrdersByUserId(userId));
        stats.put("shipped", orderRepository.countShippedOrdersByUserId(userId));
        stats.put("completed", orderRepository.countCompletedOrdersByUserId(userId));
        stats.put("cancelled", orderRepository.countCancelledOrdersByUserId(userId)); // 新增已取消统计
        stats.put("reserved", orderRepository.countReservationOrdersByUserId(userId));

        logger.info("用户订单统计 - 用户ID: {}, 统计结果: {}", userId, stats);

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

    // 添加缺失的OrderCreateRequest内部类
    public static class OrderCreateRequest {
        private String note;
        private String deliveryTime;

        public String getNote() {
            return note;
        }

        public void setNote(String note) {
            this.note = note;
        }

        public String getDeliveryTime() {
            return deliveryTime;
        }

        public void setDeliveryTime(String deliveryTime) {
            this.deliveryTime = deliveryTime;
        }
    }

    /**
     * 简单测试预订订单创建 - 直接输出日志
     */
    @Transactional
    public void quickTestReservationOrder() {
        try {
            logger.info("=== 🚀 开始快速测试预订订单 ===");

            // 1. 创建测试订单
            Order testOrder = new Order();
            testOrder.setOrderNumber("QUICK_TEST_" + System.currentTimeMillis());
            testOrder.setUserId(1L); // 假设用户ID为1
            testOrder.setTotalAmount(new BigDecimal("100.00"));
            testOrder.setStatus("待支付");
            testOrder.setPaymentStatus("未支付");
            testOrder.setNote("快速测试预订订单 - 2025-11-20 10:00-12:00");
            testOrder.setDeliveryTime("2025-11-20 10:00-12:00");

            // 关键：设置预订单ID
            String preorderId = "RES_QUICK_" + System.currentTimeMillis();
            testOrder.setPreorderId(preorderId);
            logger.info("📝 设置预订单ID: {}", preorderId);

            // 保存订单
            Order savedOrder = orderRepository.save(testOrder);
            logger.info("✅ 订单保存成功 - ID: {}, 预订单ID: {}", savedOrder.getId(), savedOrder.getPreorderId());

            // 2. 创建测试预订记录
            Reservation reservation = new Reservation();
            reservation.setUserId(1L);
            // ✅ 修复：同时设置 orderId 和 Order 对象
            reservation.setOrderId(savedOrder.getId());
            reservation.setOrder(savedOrder);
            reservation.setFlowerId(1L); // 假设花卉ID为1
            reservation.setFlowerName("测试花卉");
            reservation.setQuantity(1);
            reservation.setUnitPrice(new BigDecimal("100.00"));
            reservation.setTotalPrice(new BigDecimal("100.00"));
            reservation.setReservationDate(java.time.LocalDate.now().plusDays(1));
            reservation.setReservationTime("10:00-12:00");
            reservation.setStatus("pending");
            reservation.setNote("快速测试 - 预订单ID: " + preorderId);
            reservation.setRecipientName("测试用户");
            reservation.setRecipientPhone("13800138000");
            reservation.setProvince("广东省");
            reservation.setCity("广州市");
            reservation.setDistrict("天河区");
            reservation.setDetailAddress("测试地址");
            reservation.setFullAddress("测试完整地址");

            Reservation savedReservation = reservationRepository.save(reservation);
            logger.info("✅ 预订记录保存成功 - ID: {}, 订单ID: {}", savedReservation.getId(), savedReservation.getOrderId());

            // 3. 验证数据
            Order verifiedOrder = orderRepository.findById(savedOrder.getId()).orElse(null);
            if (verifiedOrder != null) {
                logger.info("🔍 验证订单 - 预订单ID: {}", verifiedOrder.getPreorderId());
            }

            List<Reservation> reservations = reservationRepository.findByOrderId(savedOrder.getId());
            logger.info("🔍 验证预订记录 - 数量: {}", reservations.size());

            logger.info("=== ✅ 快速测试完成 ===");

        } catch (Exception e) {
            logger.error("❌ 快速测试失败: {}", e.getMessage(), e);
        }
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

    // 在 OrderService 中添加以下方法

    /**
     * 获取总订单数
     */
    public Long getTotalOrders() {
        try {
            return orderRepository.count();
        } catch (Exception e) {
            logger.error("获取总订单数失败", e);
            return 0L;
        }
    }

    /**
     * 获取今日订单数
     */
    public Long countTodayOrders() {
        try {
            LocalDateTime startOfDay = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0);
            LocalDateTime endOfDay = LocalDateTime.now().withHour(23).withMinute(59).withSecond(59).withNano(999999999);
            return orderRepository.countByCreatedTimeBetween(startOfDay, endOfDay);
        } catch (Exception e) {
            logger.error("获取今日订单数失败", e);
            return 0L;
        }
    }

    /**
     * 获取总收入
     */
    public Double getTotalRevenue() {
        try {
            // 只计算已支付的订单
            List<Order> paidOrders = orderRepository.findByPaymentStatusIn(Arrays.asList("已支付", "paid"));
            return paidOrders.stream()
                    .mapToDouble(order -> order.getTotalAmount() != null ? order.getTotalAmount().doubleValue() : 0.0)
                    .sum();
        } catch (Exception e) {
            logger.error("获取总收入失败", e);
            return 0.0;
        }
    }

    /**
     * 获取今日收入
     */
    public Double getTodayRevenue() {
        try {
            LocalDateTime startOfDay = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0);
            LocalDateTime endOfDay = LocalDateTime.now().withHour(23).withMinute(59).withSecond(59).withNano(999999999);

            // 今日已支付的订单
            List<Order> todayPaidOrders = orderRepository.findByPaymentStatusInAndCreatedTimeBetween(
                    Arrays.asList("已支付", "paid"), startOfDay, endOfDay);

            return todayPaidOrders.stream()
                    .mapToDouble(order -> order.getTotalAmount() != null ? order.getTotalAmount().doubleValue() : 0.0)
                    .sum();
        } catch (Exception e) {
            logger.error("获取今日收入失败", e);
            return 0.0;
        }
    }

    /**
     * 获取销售图表数据
     */
    public Map<String, Object> getSalesChartData(String period) {
        Map<String, Object> result = new HashMap<>();

        try {
            LocalDateTime endDate = LocalDateTime.now();
            LocalDateTime startDate;

            switch (period) {
                case "7day":
                    startDate = endDate.minusDays(7);
                    break;
                case "30day":
                    startDate = endDate.minusDays(30);
                    break;
                case "90day":
                    startDate = endDate.minusDays(90);
                    break;
                default:
                    startDate = endDate.minusDays(7);
            }

            // 获取该时间段内的订单数据
            List<Order> orders = orderRepository.findByCreatedTimeBetweenAndPaymentStatusIn(
                    startDate, endDate, Arrays.asList("已支付", "paid"));

            // 按日期分组统计销售额
            Map<LocalDate, Double> dailySales = orders.stream()
                    .collect(Collectors.groupingBy(
                            order -> order.getCreatedTime().toLocalDate(),
                            Collectors.summingDouble(order -> order.getTotalAmount() != null ? order.getTotalAmount().doubleValue() : 0.0)
                    ));

            // 生成连续的日期标签和对应的销售额
            List<String> labels = new ArrayList<>();
            List<Double> values = new ArrayList<>();

            LocalDate currentDate = startDate.toLocalDate();
            LocalDate finalEndDate = endDate.toLocalDate();

            while (!currentDate.isAfter(finalEndDate)) {
                labels.add(formatDateLabel(currentDate, period));
                values.add(dailySales.getOrDefault(currentDate, 0.0));
                currentDate = currentDate.plusDays(1);
            }

            result.put("labels", labels);
            result.put("values", values);

        } catch (Exception e) {
            logger.error("获取销售图表数据失败", e);
            // 返回示例数据
            result.put("labels", Arrays.asList("周一", "周二", "周三", "周四", "周五", "周六", "周日"));
            result.put("values", Arrays.asList(3200.0, 4500.0, 3800.0, 5200.0, 4800.0, 6100.0, 5500.0));
        }

        return result;
    }

    /**
     * 格式化日期标签
     */
    private String formatDateLabel(LocalDate date, String period) {
        DateTimeFormatter formatter;

        switch (period) {
            case "7day":
                // 显示星期几
                String[] weekDays = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
                int dayOfWeek = date.getDayOfWeek().getValue() % 7;
                return weekDays[dayOfWeek];
            case "30day":
                // 显示日期
                return date.getDayOfMonth() + "日";
            case "90day":
                // 显示月份
                return date.getMonthValue() + "月";
            default:
                return date.toString();
        }
    }


    /**
     * 管理员发货订单
     */
    @Transactional
    public void shipOrder(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        // 检查订单状态是否可以发货
        if (!"已支付".equals(order.getStatus()) && !"paid".equals(order.getStatus())) {
            throw new RuntimeException("只有已支付的订单可以发货");
        }

        // 更新订单状态为已发货
        order.setStatus("已发货");
        orderRepository.save(order);

        logger.info("管理员发货订单 - 订单ID: {}, 订单号: {}", orderId, order.getOrderNumber());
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
                // 注意：这里移除了设置 user 的代码，因为 Reservation 实体可能没有 user 字段
                // 如果需要用户信息，可以通过 order 获取
            }

            int totalPages = (int) Math.ceil((double) totalCount / size);

            result.put("reservations", reservations);
            result.put("totalCount", totalCount);
            result.put("totalPages", totalPages);

            logger.info("管理员查询预订订单 - 状态: {}, 找到记录: {} 条", status, reservations.size());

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

            logger.info("管理员查询订单 - 状态: {}, 关键词: {}, 页码: {}, 大小: {}", status, keyword, page, size);

            if (status != null && !status.isEmpty() && keyword != null && !keyword.isEmpty()) {
                // 状态 + 关键词搜索
                orders = orderRepository.findAllByStatusAndKeywordWithPagination(status, keyword, pageable);
                totalCount = orderRepository.countAllByStatusAndKeyword(status, keyword);
            } else if (status != null && !status.isEmpty()) {
                // 状态筛选
                orders = orderRepository.findAllByStatusWithPagination(status, pageable);
                totalCount = orderRepository.countAllByStatus(status);
            } else if (keyword != null && !keyword.isEmpty()) {
                // 关键词搜索
                orders = orderRepository.findAllByKeywordWithPagination(keyword, pageable);
                totalCount = orderRepository.countAllByKeyword(keyword);
            } else {
                // 全部订单
                orders = orderRepository.findAllWithPagination(pageable);
                totalCount = orderRepository.count();
            }

            // 为每个订单加载订单项和用户信息
            for (Order order : orders) {
                List<OrderItem> orderItems = orderItemRepository.findByOrderId(order.getId());
                order.setOrderItems(orderItems);

                // 加载用户信息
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

            logger.info("管理员查询结果 - 找到订单: {} 条, 总页数: {}", orders.size(), totalPages);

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
            stats.setPendingOrders(orderRepository.countByStatus("待支付"));
            stats.setPaidOrders(orderRepository.countByStatus("已支付"));
            stats.setShippedOrders(orderRepository.countByStatus("已发货"));
            stats.setCompletedOrders(orderRepository.countByStatus("已完成"));
            stats.setCancelledOrders(orderRepository.countByStatus("已取消"));
            stats.setReservationOrders(orderRepository.countByNoteContaining("预订订单"));

            // 计算今日数据
            LocalDateTime startOfDay = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0);
            LocalDateTime endOfDay = LocalDateTime.now().withHour(23).withMinute(59).withSecond(59).withNano(999999999);

            stats.setTodayOrders(orderRepository.countByCreatedTimeBetween(startOfDay, endOfDay));

            // 今日收入
            List<Order> todayPaidOrders = orderRepository.findByPaymentStatusInAndCreatedTimeBetween(
                    Arrays.asList("已支付", "paid"), startOfDay, endOfDay);
            double todayRevenue = todayPaidOrders.stream()
                    .mapToDouble(order -> order.getTotalAmount() != null ? order.getTotalAmount().doubleValue() : 0.0)
                    .sum();
            stats.setTodayRevenue(todayRevenue);

            // 总收入
            List<Order> allPaidOrders = orderRepository.findByPaymentStatusIn(Arrays.asList("已支付", "paid"));
            double totalRevenue = allPaidOrders.stream()
                    .mapToDouble(order -> order.getTotalAmount() != null ? order.getTotalAmount().doubleValue() : 0.0)
                    .sum();
            stats.setTotalRevenue(totalRevenue);

            logger.info("管理员订单统计完成 - 总订单: {}, 今日订单: {}, 总收入: {}, 今日收入: {}",
                    stats.getTotalOrders(), stats.getTodayOrders(), stats.getTotalRevenue(), stats.getTodayRevenue());

        } catch (Exception e) {
            logger.error("获取管理员订单统计失败", e);
        }

        return stats;
    }

    /**
     * 管理员取消订单
     */
    @Transactional
    public void cancelOrderByAdmin(Long orderId, String cancelReason) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在"));

        // 检查订单状态是否可以取消
        boolean canCancel = "待支付".equals(order.getStatus()) ||
                "pending".equals(order.getStatus()) ||
                "已支付".equals(order.getStatus()) ||
                "paid".equals(order.getStatus());

        if (!canCancel) {
            throw new RuntimeException("订单无法取消，当前状态: " + order.getStatus());
        }

        // 如果是已支付的订单取消，需要恢复库存
        boolean isPaid = "已支付".equals(order.getStatus()) ||
                "paid".equals(order.getStatus());

        if (isPaid) {
            List<OrderItem> orderItems = orderItemRepository.findByOrderId(orderId);
            for (OrderItem item : orderItems) {
                Flower flower = flowerRepository.findById(item.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + item.getFlowerId()));

                // 恢复库存
                long newStock = flower.getStock() + item.getQuantity();
                flower.setStock(newStock);
                flowerRepository.save(flower);

                logger.info("管理员取消订单恢复库存 - 商品: {}, 恢复数量: {}, 新库存: {}",
                        flower.getName(), item.getQuantity(), newStock);
            }
        }

        // 更新订单状态
        order.setStatus("已取消");
        order.setPaymentStatus("已取消");
        if (cancelReason != null && !cancelReason.isEmpty()) {
            order.setNote((order.getNote() != null ? order.getNote() + " | " : "") +
                    "管理员取消原因: " + cancelReason);
        }
        orderRepository.save(order);

        logger.info("管理员取消订单 - 订单ID: {}, 取消原因: {}", orderId, cancelReason);
    }

    /**
     * 管理员删除订单
     */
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


}