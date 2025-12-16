// PayOrderRequest.java
package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class PayOrderRequest {
    private Long orderId;
    private String paymentMethod;
    // 无参构造函数
    public PayOrderRequest() {}

    public PayOrderRequest(Long orderId, String paymentMethod) {
        this.orderId = orderId;
        this.paymentMethod = paymentMethod;
    }

    @Override
    public String toString() {
        return "PayOrderRequest{" +
                "orderId=" + orderId +
                ", paymentMethod='" + paymentMethod + '\'' +
                '}';
    }
}