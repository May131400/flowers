package com.flower.shop.service;

import com.flower.shop.dto.ReservationRequest;
import com.flower.shop.entity.*;
import com.flower.shop.repository.ReservationRepository;
import com.flower.shop.repository.FlowerRepository;
import com.flower.shop.repository.OrderRepository;
import com.flower.shop.repository.OrderItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
@Transactional
public class ReservationService {

    private static final Logger logger = LoggerFactory.getLogger(ReservationService.class);

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private FlowerRepository flowerRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    /**
     * 检查是否在配送时间内
     */
    public boolean isWithinDeliveryTime(Reservation reservation) {
        try {
            LocalDate reservationDate = reservation.getReservationDate();
            String timeRange = reservation.getReservationTime();

            if (reservationDate == null || timeRange == null || !timeRange.contains("-")) {
                logger.warn("📅 预订时间信息不完整 - 日期: {}, 时间: {}", reservationDate, timeRange);
                return false;
            }

            String[] timeParts = timeRange.split("-");
            String startTimeStr = timeParts[0].trim();
            String endTimeStr = timeParts[1].trim();

            LocalDateTime deliveryStart = LocalDateTime.of(reservationDate, LocalTime.parse(startTimeStr));
            LocalDateTime deliveryEnd = LocalDateTime.of(reservationDate, LocalTime.parse(endTimeStr));
            LocalDateTime now = LocalDateTime.now();

            // 当前时间在配送开始和结束之间（包括开始时间）
            boolean isWithin = !now.isBefore(deliveryStart) && !now.isAfter(deliveryEnd);

            logger.info("🕐 配送时间检查 - 预订ID: {}, 开始: {}, 结束: {}, 现在: {}, 在配送时间内: {}",
                    reservation.getId(), deliveryStart, deliveryEnd, now, isWithin);

            return isWithin;
        } catch (Exception e) {
            logger.error("判断是否在配送时间内失败 - 预订ID: {}", reservation.getId(), e);
            return false;
        }
    }

    /**
     * 检查是否超过配送时间
     */
    public boolean isPastDeliveryTime(Reservation reservation) {
        try {
            LocalDate reservationDate = reservation.getReservationDate();
            String timeRange = reservation.getReservationTime();

            if (reservationDate == null || timeRange == null || !timeRange.contains("-")) {
                logger.warn("📅 预订时间信息不完整 - 日期: {}, 时间: {}", reservationDate, timeRange);
                return false;
            }

            String[] timeParts = timeRange.split("-");
            String endTimeStr = timeParts[1].trim();

            LocalDateTime deliveryEnd = LocalDateTime.of(reservationDate, LocalTime.parse(endTimeStr));
            LocalDateTime now = LocalDateTime.now();

            // 当前时间超过配送结束时间
            boolean isPast = now.isAfter(deliveryEnd);

            logger.info("🕐 配送时间检查 - 预订ID: {}, 结束: {}, 现在: {}, 已超过配送时间: {}",
                    reservation.getId(), deliveryEnd, now, isPast);

            return isPast;
        } catch (Exception e) {
            logger.error("判断是否超过配送时间失败 - 预订ID: {}", reservation.getId(), e);
            return false;
        }
    }

    /**
     * 创建预订记录 - 修复预订ID生成
     */
    public Reservation createReservation(ReservationRequest request) {
        Reservation reservation = new Reservation();

        // 生成预订ID
        String reservationId = "RES" + System.currentTimeMillis() + String.format("%03d", new Random().nextInt(1000));

        // 设置其他字段
        reservation.setUserId(request.getUserId());
        reservation.setFlowerId(request.getFlowerId());
        reservation.setFlowerName(request.getFlowerName());
        reservation.setQuantity(request.getQuantity());
        reservation.setUnitPrice(request.getUnitPrice());
        reservation.setTotalPrice(request.getTotalPrice());
        reservation.setRecipientName(request.getRecipientName());
        reservation.setRecipientPhone(request.getRecipientPhone());
        reservation.setProvince(request.getProvince());
        reservation.setCity(request.getCity());
        reservation.setDistrict(request.getDistrict());
        reservation.setDetailAddress(request.getDetailAddress());
        reservation.setFullAddress(request.getFullAddress());
        reservation.setReservationDate(request.getReservationDate());
        reservation.setReservationTime(request.getReservationTime());

        // ✅ 修改：使用中文状态
        reservation.setStatus("待处理");

        // 设置备注包含预订ID
        String note = "预订ID: " + reservationId;
        if (request.getNote() != null && !request.getNote().isEmpty()) {
            note = request.getNote() + " | " + note;
        }
        reservation.setNote(note);

        Reservation savedReservation = reservationRepository.save(reservation);
        logger.info("创建预订记录成功 - 预订ID: {}, 用户ID: {}, 鲜花: {}, 数量: {}",
                reservationId, request.getUserId(), request.getFlowerName(), request.getQuantity());

        return savedReservation;
    }

    /**
     * 从预订创建订单 - 修复预订ID传递
     */
    public Order createOrderFromReservation(Reservation reservation) {
        Order order = new Order();
        order.setOrderNumber(generateOrderNumber());
        order.setUserId(reservation.getUserId());
        order.setTotalAmount(reservation.getTotalPrice());
        order.setStatus("待支付");
        order.setPaymentStatus("未支付");
        order.setShippingAddress(reservation.getFullAddress());
        order.setRecipientName(reservation.getRecipientName());
        order.setRecipientPhone(reservation.getRecipientPhone());

        // 从预订备注中提取预订ID
        String reservationId = extractReservationIdFromNote(reservation);
        if (reservationId == null) {
            reservationId = "RES" + reservation.getId();
        }

        String reservationInfo = String.format("预订订单 - %s %s | 预订ID: %s",
                reservation.getReservationDate(),
                reservation.getReservationTime(),
                reservationId);
        order.setNote(reservationInfo);

        // 设置预订单ID
        order.setPreorderId(reservationId);

        Order savedOrder = orderRepository.save(order);

        // 创建订单项
        OrderItem orderItem = new OrderItem(
                savedOrder.getId(),
                reservation.getFlowerId(),
                reservation.getFlowerName(),
                getFlowerImage(reservation.getFlowerId()),
                reservation.getQuantity(),
                reservation.getUnitPrice()
        );
        orderItemRepository.save(orderItem);

        // 更新预订记录的订单ID和状态
        reservation.setOrderId(savedOrder.getId());
        // ✅ 修改：预订状态改为"已确认"
        reservation.setStatus("已确认");
        reservationRepository.save(reservation);

        logger.info("从预订创建订单成功 - 订单ID: {}, 预订ID: {}", savedOrder.getId(), reservationId);

        return savedOrder;
    }

    /**
     * 取消预订
     */
    @Transactional
    public void cancelReservation(Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("预订不存在"));

        // ✅ 修改：检查中文状态
        if (!"待处理".equals(reservation.getStatus()) && !"已确认".equals(reservation.getStatus())) {
            throw new RuntimeException("只能取消待处理或已确认的预订");
        }

        // 恢复库存
        Flower flower = flowerRepository.findById(reservation.getFlowerId())
                .orElseThrow(() -> new RuntimeException("鲜花不存在"));
        flower.setStock(flower.getStock() + reservation.getQuantity());
        flowerRepository.save(flower);

        // ✅ 修改：更新预订状态为中文
        reservation.setStatus("已取消");
        reservationRepository.save(reservation);

        // 更新关联订单状态
        if (reservation.getOrderId() != null) {
            Order order = orderRepository.findById(reservation.getOrderId())
                    .orElseThrow(() -> new RuntimeException("关联订单不存在"));
            order.setStatus("已取消");
            orderRepository.save(order);
        }

        logger.info("取消预订成功 - 预订ID: {}, 恢复库存: {}", reservationId, reservation.getQuantity());
    }

    /**
     * 完成预订（配送完成）
     */
    @Transactional
    public void completeReservation(Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("预订不存在"));

        // ✅ 修改：更新预订状态为中文
        reservation.setStatus("已完成");
        reservationRepository.save(reservation);

        // 更新关联订单状态
        if (reservation.getOrderId() != null) {
            Order order = orderRepository.findById(reservation.getOrderId())
                    .orElseThrow(() -> new RuntimeException("关联订单不存在"));
            order.setStatus("已完成");
            orderRepository.save(order);
        }

        logger.info("完成预订配送 - 预订ID: {}", reservationId);
    }

    /**
     * 确认预订（管理员操作）
     */
    @Transactional
    public void confirmReservation(Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("预订不存在"));

        // ✅ 修改：检查中文状态
        if (!"待处理".equals(reservation.getStatus())) {
            throw new RuntimeException("只能确认待处理的预订");
        }

        // ✅ 修改：更新预订状态为中文
        reservation.setStatus("已确认");
        reservationRepository.save(reservation);

        // 更新关联订单状态
        if (reservation.getOrderId() != null) {
            Order order = orderRepository.findById(reservation.getOrderId())
                    .orElseThrow(() -> new RuntimeException("关联订单不存在"));
            order.setStatus("已支付");
            orderRepository.save(order);
        }

        logger.info("确认预订成功 - 预订ID: {}", reservationId);
    }

    /**
     * 获取用户预订统计
     */
    public Map<String, Long> getUserReservationStats(Long userId) {
        Map<String, Long> stats = new HashMap<>();

        List<Reservation> allReservations = reservationRepository.findByUserIdOrderByCreatedTimeDesc(userId);

        long totalCount = allReservations.size();
        long pendingCount = allReservations.stream()
                .filter(r -> "待处理".equals(r.getStatus()))
                .count();
        long confirmedCount = allReservations.stream()
                .filter(r -> "已确认".equals(r.getStatus()))
                .count();
        long shippedCount = allReservations.stream()
                .filter(r -> "已发货".equals(r.getStatus()))
                .count();
        long completedCount = allReservations.stream()
                .filter(r -> "已完成".equals(r.getStatus()))
                .count();
        long cancelledCount = allReservations.stream()
                .filter(r -> "已取消".equals(r.getStatus()))
                .count();

        stats.put("total", totalCount);
        stats.put("pending", pendingCount);
        stats.put("confirmed", confirmedCount);
        stats.put("shipped", shippedCount);
        stats.put("completed", completedCount);
        stats.put("cancelled", cancelledCount);

        return stats;
    }

    /**
     * 获取鲜花图片
     */
    private String getFlowerImage(Long flowerId) {
        Optional<Flower> flower = flowerRepository.findById(flowerId);
        return flower.map(Flower::getImageUrl).orElse("");
    }

    /**
     * 生成订单号
     */
    private String generateOrderNumber() {
        return "RES" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    /**
     * 根据用户ID获取预订列表
     */
    public List<Reservation> getUserReservations(Long userId) {
        return reservationRepository.findByUserIdOrderByCreatedTimeDesc(userId);
    }

    /**
     * 根据ID获取预订
     */
    public Optional<Reservation> getReservationById(Long id) {
        return reservationRepository.findById(id);
    }

    /**
     * 检查日期库存
     */
    public boolean checkDateAvailability(Long flowerId, LocalDate date, Integer quantity) {
        // 获取该鲜花当天的总预订量
        Integer totalReserved = reservationRepository.sumReservedQuantityByFlowerAndDate(flowerId, date);

        // 获取鲜花总库存
        Flower flower = flowerRepository.findById(flowerId)
                .orElseThrow(() -> new RuntimeException("鲜花不存在"));

        // 检查剩余库存
        long availableStock = flower.getStock() - (totalReserved != null ? totalReserved : 0);
        return availableStock >= quantity;
    }

    /**
     * 获取鲜花的可用预订日期
     */
    public List<LocalDate> getAvailableDates(Long flowerId, Integer quantity) {
        List<LocalDate> availableDates = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (int i = 1; i <= 7; i++) {
            LocalDate date = today.plusDays(i);
            if (checkDateAvailability(flowerId, date, quantity)) {
                availableDates.add(date);
            }
        }

        return availableDates;
    }

    /**
     * 修复预订记录的预订ID - 为null的记录生成新的预订ID
     */
    @Transactional
    public void fixNullReservationIds() {
        List<Reservation> allReservations = reservationRepository.findAll();
        int fixedCount = 0;

        for (Reservation reservation : allReservations) {
            boolean needsFix = false;
            String currentNote = reservation.getNote();
            String newNote = currentNote;
            String reservationId = null;

            // 检查备注中是否包含预订ID
            if (currentNote == null || !currentNote.contains("预订ID:")) {
                needsFix = true;
                reservationId = "RES" + reservation.getId() + System.currentTimeMillis();
                if (currentNote == null) {
                    newNote = "预订ID: " + reservationId;
                } else {
                    newNote = currentNote + " | 预订ID: " + reservationId;
                }
            } else if (currentNote.contains("预订ID: null")) {
                needsFix = true;
                reservationId = "RES" + reservation.getId() + System.currentTimeMillis();
                newNote = currentNote.replace("预订ID: null", "预订ID: " + reservationId);
            }

            if (needsFix) {
                reservation.setNote(newNote);
                reservationRepository.save(reservation);
                fixedCount++;

                // 同时更新关联订单的备注
                if (reservation.getOrderId() != null && reservationId != null) {
                    Order order = orderRepository.findById(reservation.getOrderId()).orElse(null);
                    if (order != null && order.getNote() != null && order.getNote().contains("预订ID: null")) {
                        String orderNewNote = order.getNote().replace("预订ID: null", "预订ID: " + reservationId);
                        order.setNote(orderNewNote);
                        orderRepository.save(order);
                    }
                }
            }
        }

        logger.info("修复了 {} 条预订记录的预订ID", fixedCount);
    }

    /**
     * 从预订备注中提取预订ID
     */
    public String extractReservationIdFromNote(Reservation reservation) {
        if (reservation.getNote() == null) {
            return null;
        }

        String note = reservation.getNote();
        if (note.contains("预订ID: ")) {
            String[] parts = note.split("预订ID: ");
            if (parts.length > 1) {
                String reservationIdPart = parts[1].trim();
                // 提取直到下一个分隔符或结束
                if (reservationIdPart.contains(" | ")) {
                    return reservationIdPart.split(" \\| ")[0];
                }
                return reservationIdPart;
            }
        }
        return null;
    }

    /**
     * 获取预订的显示ID（从备注中提取或生成）
     */
    public String getDisplayReservationId(Reservation reservation) {
        String reservationId = extractReservationIdFromNote(reservation);
        if (reservationId != null && !reservationId.equals("null")) {
            return reservationId;
        }
        // 如果没有找到，生成一个基于ID的
        return "RES" + reservation.getId();
    }

    /**
     * 创建预订记录（从购物车）
     */
    @Transactional
    public void createReservationFromCart(Order order, List<CartItem> cartItems, String note) {
        try {
            logger.info("从购物车创建预订记录 - 订单ID: {}, 商品数量: {}", order.getId(), cartItems.size());

            for (CartItem cartItem : cartItems) {
                Flower flower = flowerRepository.findById(cartItem.getFlowerId())
                        .orElseThrow(() -> new RuntimeException("商品不存在: " + cartItem.getFlowerId()));

                Reservation reservation = new Reservation();
                reservation.setUserId(order.getUserId());
                reservation.setOrderId(order.getId());
                reservation.setFlowerId(cartItem.getFlowerId());
                reservation.setFlowerName(cartItem.getFlowerName());
                reservation.setQuantity(cartItem.getQuantity());
                reservation.setUnitPrice(cartItem.getUnitPrice());
                reservation.setTotalPrice(cartItem.getTotalPrice());
                reservation.setRecipientName(order.getRecipientName());
                reservation.setRecipientPhone(order.getRecipientPhone());
                reservation.setFullAddress(order.getShippingAddress());
                reservation.setReservationDate(LocalDate.now().plusDays(1)); // 默认明天
                reservation.setReservationTime("11:00-13:00"); // 默认时间段
                reservation.setStatus("待处理");

                // 生成预订ID并设置到备注中
                String reservationId = "RES" + System.currentTimeMillis() + String.format("%03d", new Random().nextInt(1000));
                String reservationNote = note + " | 预订ID: " + reservationId;
                reservation.setNote(reservationNote);

                Reservation savedReservation = reservationRepository.save(reservation);
                logger.info("创建预订记录成功 - 预订ID: {}, 订单ID: {}, 商品: {}",
                        reservationId, order.getId(), cartItem.getFlowerName());
            }

        } catch (Exception e) {
            logger.error("从购物车创建预订记录失败: {}", e.getMessage(), e);
            throw new RuntimeException("创建预订记录失败: " + e.getMessage());
        }
    }

    /**
     * 直接保存预订实体对象
     */
    public Reservation saveReservation(Reservation reservation) {
        // 生成预订ID并设置到备注中
        String reservationId = "RES" + System.currentTimeMillis() + String.format("%03d", new Random().nextInt(1000));

        String currentNote = reservation.getNote();
        String newNote = currentNote;

        if (currentNote == null || !currentNote.contains("预订ID:")) {
            if (currentNote == null) {
                newNote = "预订ID: " + reservationId;
            } else {
                newNote = currentNote + " | 预订ID: " + reservationId;
            }
        }
        reservation.setNote(newNote);

        Reservation savedReservation = reservationRepository.save(reservation);
        logger.info("保存预订记录成功 - 预订ID: {}, 用户ID: {}, 鲜花: {}, 数量: {}",
                reservationId, reservation.getUserId(), reservation.getFlowerName(), reservation.getQuantity());

        return savedReservation;
    }

    /**
     * 根据订单ID获取预订记录
     */
    public List<Reservation> getReservationsByOrderId(Long orderId) {
        return reservationRepository.findByOrderId(orderId);
    }

    /**
     * 获取今天需要处理的预订
     */
    public List<Reservation> getTodayReservations() {
        return reservationRepository.findTodayReservations(LocalDate.now());
    }

    /**
     * 获取即将到期的预订
     */
    public List<Reservation> getUpcomingReservations() {
        LocalDate today = LocalDate.now();
        LocalDate threeDaysLater = today.plusDays(3);

        return reservationRepository.findByReservationDateBetweenAndStatus(
                today, threeDaysLater, "已确认");
    }

    /**
     * 发货预订订单
     */
    @Transactional
    public void shipReservation(Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("预订不存在"));

        // 检查中文状态
        if (!"已确认".equals(reservation.getStatus())) {
            throw new RuntimeException("只能发货已确认的预订");
        }

        // 更新预订状态为中文
        reservation.setStatus("已发货");
        reservationRepository.save(reservation);

        // 更新关联订单状态
        if (reservation.getOrderId() != null) {
            Order order = orderRepository.findById(reservation.getOrderId())
                    .orElseThrow(() -> new RuntimeException("关联订单不存在"));
            order.setStatus("已发货");
            orderRepository.save(order);
        }

        logger.info("发货预订成功 - 预订ID: {}", reservationId);
    }

    /**
     * 修改预订配送时间
     */
    @Transactional
    public boolean updateReservationDeliveryTime(Long reservationId, String newDeliveryTime) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("预订不存在"));

        // 检查是否可以修改（只有待处理和已确认状态可以修改）
        String status = reservation.getStatus();
        if (!"待处理".equals(status) && !"已确认".equals(status)) {
            throw new RuntimeException("预订已发货，无法修改配送时间");
        }

        // 解析新的配送时间
        String[] parts = newDeliveryTime.split(" ");
        if (parts.length < 2) {
            throw new RuntimeException("配送时间格式错误，请使用'日期 时间'格式，如：2025-12-15 14:00-16:00");
        }

        String dateStr = parts[0];
        String timeStr = parts[1];

        try {
            LocalDate newDate = LocalDate.parse(dateStr);
            String newTime = timeStr;

            // 修复：检查时间格式是否正确
            if (!newTime.contains("-")) {
                throw new RuntimeException("时间格式错误，请使用'开始时间-结束时间'格式，如：14:00-16:00");
            }

            // 解析时间范围
            String[] timeParts = newTime.split("-");
            if (timeParts.length != 2) {
                throw new RuntimeException("时间格式错误，请使用'开始时间-结束时间'格式");
            }

            String startTimeStr = timeParts[0].trim();
            String endTimeStr = timeParts[1].trim();

            LocalTime startTime;
            LocalTime endTime;
            try {
                startTime = LocalTime.parse(startTimeStr);
                endTime = LocalTime.parse(endTimeStr);
            } catch (Exception e) {
                throw new RuntimeException("时间格式错误，请使用24小时制时间，如：14:00");
            }

            // 检查结束时间是否晚于开始时间
            if (!endTime.isAfter(startTime)) {
                throw new RuntimeException("结束时间必须晚于开始时间");
            }

            LocalDateTime now = LocalDateTime.now();
            LocalDateTime newDeliveryStartTime = LocalDateTime.of(newDate, startTime);

            // 修复：严格的时间检查
            // 1. 不能选择今天之前的日子
            if (newDate.isBefore(LocalDate.now())) {
                throw new RuntimeException("不能选择过去的日期");
            }

            // 2. 如果是今天，开始时间必须晚于当前时间至少30分钟
            if (newDate.equals(LocalDate.now())) {
                LocalTime currentTime = LocalTime.now();
                LocalTime minStartTime = currentTime.plusMinutes(30); // 至少30分钟后

                if (startTime.isBefore(minStartTime)) {
                    long minutesNeeded = java.time.Duration.between(startTime, minStartTime).toMinutes();
                    throw new RuntimeException("今天的选择时间必须在当前时间至少30分钟后，请选择 " +
                            minStartTime + " 之后的时间");
                }
            }

            // 3. 检查是否在预订日期的3小时前（允许修改）
            // 如果需要3小时限制，可以在这里添加

            logger.info("🕐 时间验证通过 - 新配送时间: {} {}, 当前时间: {}",
                    newDate, newTime, now);

            // 更新预订时间
            reservation.setReservationDate(newDate);
            reservation.setReservationTime(newTime);
            reservation.setUpdatedTime(LocalDateTime.now());

            // 更新备注中的配送时间信息
            String currentNote = reservation.getNote();
            String deliveryInfo = newDate + " " + newTime;

            String newNote;
            if (currentNote != null && currentNote.contains("|")) {
                // 保留预订ID部分，更新配送时间部分
                String[] noteParts = currentNote.split("\\|");
                if (noteParts.length >= 2) {
                    String reservationIdPart = noteParts[1].trim(); // 预订ID部分
                    newNote = "预订订单 - " + deliveryInfo + " | " + reservationIdPart;
                } else {
                    newNote = "预订订单 - " + deliveryInfo + currentNote;
                }
            } else {
                newNote = "预订订单 - " + deliveryInfo + (currentNote != null ? " | " + currentNote : "");
            }

            reservation.setNote(newNote);
            reservationRepository.save(reservation);

            // 同时更新关联订单的备注和配送时间
            if (reservation.getOrderId() != null) {
                Order order = orderRepository.findById(reservation.getOrderId()).orElse(null);
                if (order != null) {
                    // 更新订单备注
                    String orderNote = order.getNote();
                    if (orderNote != null && orderNote.contains("预订订单 - ")) {
                        String[] orderNoteParts = orderNote.split("预订订单 - ");
                        if (orderNoteParts.length >= 2) {
                            String remainingNote = orderNoteParts[1];
                            String updatedOrderNote = "预订订单 - " + deliveryInfo;

                            // 保留预订ID部分
                            if (remainingNote.contains("预订ID:")) {
                                String[] remainingParts = remainingNote.split("预订ID:");
                                if (remainingParts.length >= 2) {
                                    updatedOrderNote += " | 预订ID:" + remainingParts[1];
                                }
                            }

                            order.setNote(updatedOrderNote);
                            order.setDeliveryTime(deliveryInfo);
                            order.setUpdatedTime(LocalDateTime.now());
                            orderRepository.save(order);

                            logger.info("✅ 同时更新了关联订单 {} 的配送时间", order.getId());
                        }
                    }
                }
            }

            logger.info("✅ 预订配送时间修改成功 - 预订ID: {}, 新时间: {}", reservationId, newDeliveryTime);
            return true;

        } catch (DateTimeParseException e) {
            throw new RuntimeException("日期或时间格式错误，请使用正确的格式：YYYY-MM-DD HH:mm-HH:mm");
        } catch (Exception e) {
            logger.error("❌ 修改配送时间失败: {}", e.getMessage());
            throw new RuntimeException("修改配送时间失败: " + e.getMessage());
        }
    }
}