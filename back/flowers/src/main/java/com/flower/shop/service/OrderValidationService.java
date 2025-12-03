package com.flower.shop.service;

import com.flower.shop.entity.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class OrderValidationService {

    private static final Logger logger = LoggerFactory.getLogger(OrderValidationService.class);

    /**
     * 检查订单是否可以评价
     */
    public boolean canReviewOrder(Order order) {
        if (order == null) {
            return false;
        }

        // 订单状态必须是已完成
        if (!"已完成".equals(order.getStatus()) && !"completed".equals(order.getStatus())) {
            return false;
        }

        // 无论是普通订单还是预订订单，只要状态是已完成就可以评价
        return true;
    }

    /**
     * 检查订单是否为预订订单
     */
    public boolean isReservationOrder(Order order) {
        return order != null &&
                (order.getPreorderId() != null && !order.getPreorderId().isEmpty()) ||
                (order.getNote() != null && order.getNote().contains("预订订单"));
    }

    /**
     * 检查预订单是否可以确认收货
     */
    public boolean canConfirmReservationOrder(Order order) {
        if (!isReservationOrder(order)) {
            return true; // 普通订单可以直接确认收货
        }

        // 获取配送时间
        String deliveryTime = order.getDeliveryTime();
        if (deliveryTime == null || deliveryTime.isEmpty()) {
            return true; // 如果没有设置配送时间，允许确认收货
        }

        try {
            // 解析配送时间，格式如：2025-11-19 09:00-11:00
            if (deliveryTime.contains("-")) {
                String datePart = deliveryTime.split(" ")[0];
                String timeRange = deliveryTime.split(" ")[1];
                String startTimeStr = timeRange.split("-")[0];

                // 构建配送开始时间
                LocalDateTime deliveryStart = LocalDateTime.parse(
                        datePart + " " + startTimeStr + ":00",
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                );

                // 获取当前时间
                LocalDateTime now = LocalDateTime.now();

                // 如果当前时间已经超过配送开始时间，允许确认收货
                return now.isAfter(deliveryStart) || now.isEqual(deliveryStart);
            }
        } catch (Exception e) {
            logger.warn("解析配送时间失败: {}", deliveryTime, e);
            // 如果解析失败，允许确认收货
            return true;
        }

        return true;
    }
}