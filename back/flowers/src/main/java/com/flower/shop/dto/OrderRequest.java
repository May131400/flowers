package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class OrderRequest {
    private String shippingAddress;
    private String recipientName;
    private String recipientPhone;
    private String note;
    private Boolean needPay = true; // 默认需要支付
    private String paymentMethod;

    public OrderRequest() {}
}