package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CancelOrderRequest {
    private Long orderId;
    private String reasonId;      // 原因ID
    private String reasonText;    // 原因文本
    private String details;       // 详细说明
    private Boolean isReservation; // 是否为预订订单

    public CancelOrderRequest() {}

    public CancelOrderRequest(Long orderId, String reasonText) {
        this.orderId = orderId;
        this.reasonText = reasonText;
    }

    // 获取完整的取消原因
    public String getCancelReason() {
        if (details != null && !details.trim().isEmpty()) {
            return reasonText + "：" + details;
        }
        return reasonText;
    }
}