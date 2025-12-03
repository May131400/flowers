package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class ReservationRequest {
    // getter 和 setter 方法
    private Long userId;
    private Long flowerId;
    private String flowerName;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal totalPrice;
    private String recipientName;
    private String recipientPhone;
    private String province;
    private String city;
    private String district;
    private String detailAddress;
    private String fullAddress;
    private LocalDate reservationDate;
    private String reservationTime;
    private String note;

}