package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

// DashboardStats.java
@Setter
@Getter
public class DashboardStats {
    // getter 和 setter 方法
    private Long totalUsers;
    private Long todayRegistrations;
    private Long totalFlowers;
    private Long activeFlowers;
    private Long totalOrders;
    private Long todayOrders;
    private Double totalRevenue;
    private Double todayRevenue;

    // 构造函数
    public DashboardStats() {}

}