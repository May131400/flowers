package com.flower.shop.dto;

// DashboardStats.java
public class DashboardStats {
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

    // getter 和 setter 方法
    public Long getTotalUsers() { return totalUsers; }
    public void setTotalUsers(Long totalUsers) { this.totalUsers = totalUsers; }
    
    public Long getTodayRegistrations() { return todayRegistrations; }
    public void setTodayRegistrations(Long todayRegistrations) { this.todayRegistrations = todayRegistrations; }
    
    public Long getTotalFlowers() { return totalFlowers; }
    public void setTotalFlowers(Long totalFlowers) { this.totalFlowers = totalFlowers; }
    
    public Long getActiveFlowers() { return activeFlowers; }
    public void setActiveFlowers(Long activeFlowers) { this.activeFlowers = activeFlowers; }
    
    public Long getTotalOrders() { return totalOrders; }
    public void setTotalOrders(Long totalOrders) { this.totalOrders = totalOrders; }
    
    public Long getTodayOrders() { return todayOrders; }
    public void setTodayOrders(Long todayOrders) { this.todayOrders = todayOrders; }
    
    public Double getTotalRevenue() { return totalRevenue; }
    public void setTotalRevenue(Double totalRevenue) { this.totalRevenue = totalRevenue; }
    
    public Double getTodayRevenue() { return todayRevenue; }
    public void setTodayRevenue(Double todayRevenue) { this.todayRevenue = todayRevenue; }
}