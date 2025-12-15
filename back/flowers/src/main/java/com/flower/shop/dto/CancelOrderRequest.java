package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CancelOrderRequest {
    private Long orderId;
    private String cancelReason;

    // 默认构造函数
    public CancelOrderRequest() {}

    // 全参数构造函数
    public CancelOrderRequest(Long orderId, String cancelReason) {
        this.orderId = orderId;
        this.cancelReason = cancelReason;
    }
}