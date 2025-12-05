package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class OrderStatsDTO {
    private Long totalOrders;
    private Long pendingOrders;  // 待处理订单 = paid订单数
    private Long paidOrders;
    private Long shippedOrders;
    private Long receivedOrders;
    private Long completedOrders;
    private Long cancelledOrders;
    private Long pendingPaymentOrders;  // 待支付订单 = pending订单数
    private Long reservationOrders;
    private Long todayOrders;
    private Double totalRevenue;
    private Double todayRevenue;

    // 添加getter/setter（Lombok会自动生成）
}