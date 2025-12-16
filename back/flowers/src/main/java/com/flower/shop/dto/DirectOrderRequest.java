// DirectOrderRequest.java
package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class DirectOrderRequest {
    private Long flowerId;
    private Integer quantity;
    private String shippingAddress;
    private String recipientName;
    private String recipientPhone;
    private String note;
    private Boolean needPay = true;
    private String paymentMethod;   //支付方式

}