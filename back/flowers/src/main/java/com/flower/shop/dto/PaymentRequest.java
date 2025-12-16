// PaymentRequest.java
package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class PaymentRequest {
    private String paymentMethod;
    private Double amount; // 可选，用于显示金额
    private String orderNumber; // 可选

    @Override
    public String toString() {
        return "PaymentRequest{" +
                "paymentMethod='" + paymentMethod + '\'' +
                '}';
    }
}