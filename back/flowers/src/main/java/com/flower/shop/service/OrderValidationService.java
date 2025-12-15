package com.flower.shop.service;

import com.flower.shop.entity.Order;
import com.flower.shop.entity.Reservation;
import com.flower.shop.repository.ReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
public class OrderValidationService {

    private static final Logger logger = LoggerFactory.getLogger(OrderValidationService.class);

    @Autowired
    private ReservationRepository reservationRepository;

    /**
     * 检查订单是否可以评价
     */
    public boolean canReviewOrder(Order order) {
        if (order == null) {
            return false;
        }

        // 订单状态必须是已收货或已完成才能评价
        String status = order.getStatus();
        return "已收货".equals(status) || "已完成".equals(status) ||
                "received".equalsIgnoreCase(status) || "completed".equalsIgnoreCase(status);
    }

    /**
     * 检查订单是否为预订订单
     */
    public boolean isReservationOrder(Order order) {
        if (order == null) {
            return false;
        }

        // 检查预订单ID
        if (order.getPreorderId() != null && !order.getPreorderId().isEmpty()) {
            return true;
        }

        // 检查备注
        if (order.getNote() != null && order.getNote().contains("预订")) {
            return true;
        }

        // 检查是否有预订记录
        return hasReservationRecords(order.getId());
    }

    /**
     * 检查是否有预订记录
     */
    private boolean hasReservationRecords(Long orderId) {
        try {
            List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
            return reservations != null && !reservations.isEmpty();
        } catch (Exception e) {
            logger.warn("检查预订记录失败 - 订单ID: {}", orderId, e);
            return false;
        }
    }

    /**
     * 检查预订订单是否可以确认收货 - 强制从预订记录表读取
     */
    public boolean canConfirmReservationOrder(Order order) {
        if (!isReservationOrder(order)) {
            logger.info("普通订单 {} 可以确认收货", order != null ? order.getId() : "null");
            return true; // 普通订单可以直接确认收货
        }

        logger.info("🔍 检查预订订单是否可以确认收货 - 订单ID: {}, 预订单ID: {}",
                order.getId(), order.getPreorderId());

        try {
            // 强制从预订记录表读取时间
            List<Reservation> reservations = reservationRepository.findByOrderId(order.getId());
            if (reservations.isEmpty()) {
                logger.info("订单 {} 没有预订记录，允许确认收货", order.getId());
                return true;
            }

            // 使用预订记录中的时间
            return checkReservationTimeForConfirmation(reservations);

        } catch (Exception e) {
            logger.error("❌ 检查预订订单是否可以确认收货失败 - 订单ID: {}", order.getId(), e);
            // 发生异常时，为了用户体验，允许确认收货
            return true;
        }
    }

    /**
     * 根据预订记录检查是否可以确认收货
     */
    private boolean checkReservationTimeForConfirmation(List<Reservation> reservations) {
        if (reservations.isEmpty()) {
            return true;
        }

        // 使用第一个预订记录（假设所有预订记录的时间相同）
        Reservation reservation = reservations.get(0);
        LocalDate reservationDate = reservation.getReservationDate();
        String reservationTime = reservation.getReservationTime();
        String reservationStatus = reservation.getStatus();

        logger.info("📅 预订记录详情 - 日期: {}, 时间段: {}, 状态: {}",
                reservationDate, reservationTime, reservationStatus);

        // 如果预订状态是 cancelled，允许确认收货
        if ("cancelled".equals(reservationStatus)) {
            logger.info("预订已取消，允许确认收货");
            return true;
        }

        if (reservationDate == null) {
            logger.warn("⚠️ 预订记录没有日期，允许确认收货");
            return true;
        }

        LocalDate today = LocalDate.now();

        // 1. 如果预订日期是未来，不允许确认收货
        if (reservationDate.isAfter(today)) {
            logger.info("⏳ 预订日期 {} 还未到（今天: {}），不允许确认收货", reservationDate, today);
            return false;
        }

        // 2. 如果预订日期是过去，允许确认收货
        if (reservationDate.isBefore(today)) {
            logger.info("✅ 预订日期 {} 已经过去（今天: {}），允许确认收货", reservationDate, today);
            return true;
        }

        // 3. 如果是今天，检查时间段
        logger.info("📅 今天是预订日期，检查时间段: {}", reservationTime);

        // 如果没有时间段信息，允许确认收货
        if (reservationTime == null || reservationTime.trim().isEmpty()) {
            logger.info("✅ 今日预订但无时间段信息，允许确认收货");
            return true;
        }

        // 检查时间段
        boolean canConfirm = checkIfCurrentTimeAfterReservationTime(reservationTime);
        logger.info("🕒 时间段检查结果 - 时间段: {}, 当前时间: {}, 允许确认收货: {}",
                reservationTime, LocalTime.now(), canConfirm);

        return canConfirm;
    }

    /**
     * 检查当前时间是否在预订时间段之后
     */
    private boolean checkIfCurrentTimeAfterReservationTime(String reservationTime) {
        try {
            LocalTime now = LocalTime.now();
            LocalTime startTime = parseReservationStartTime(reservationTime);

            if (startTime == null) {
                logger.warn("⚠️ 无法解析预订时间段: {}，允许确认收货", reservationTime);
                return true;
            }

            // 如果当前时间晚于或等于预订开始时间，允许确认收货
            return !now.isBefore(startTime);

        } catch (Exception e) {
            logger.warn("⚠️ 解析预订时间段失败: {}，允许确认收货", reservationTime, e);
            return true;
        }
    }

    /**
     * 解析预订开始时间
     */
    private LocalTime parseReservationStartTime(String timeRange) {
        if (timeRange == null || timeRange.trim().isEmpty()) {
            return null;
        }

        try {
            String timeStr = timeRange.trim();

            // 处理格式：20:00-23:59
            if (timeStr.contains("-")) {
                String[] parts = timeStr.split("-");
                if (parts.length > 0) {
                    timeStr = parts[0].trim(); // 取开始时间
                }
            }

            // 处理格式：20:00
            if (timeStr.contains(":")) {
                String[] timeParts = timeStr.split(":");
                if (timeParts.length >= 2) {
                    int hour = Integer.parseInt(timeParts[0]);
                    int minute = Integer.parseInt(timeParts[1]);
                    return LocalTime.of(hour, minute);
                }
            }

            // 处理纯数字格式：2000 表示 20:00
            if (timeStr.matches("\\d{3,4}")) {
                int timeInt = Integer.parseInt(timeStr);
                int hour = timeInt / 100;
                int minute = timeInt % 100;
                return LocalTime.of(hour, minute);
            }

        } catch (Exception e) {
            logger.warn("解析时间失败: {}", timeRange, e);
        }

        return null;
    }
}