package com.flower.shop.dto;

public class CancelOrderRequest {
    private Long orderId;
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
}