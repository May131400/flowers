package com.flower.shop.dto;

public class OrderStatsDTO {
    private Long totalOrders;
    private Long pendingOrders;
    private Long paidOrders;
    private Long shippedOrders;
    private Long completedOrders;
    private Long cancelledOrders;
    private Long reservationOrders;
    private Long todayOrders;
    private Double totalRevenue;
    private Double todayRevenue;

    // Getters and Setters
    public Long getTotalOrders() { return totalOrders; }
    public void setTotalOrders(Long totalOrders) { this.totalOrders = totalOrders; }
    
    public Long getPendingOrders() { return pendingOrders; }
    public void setPendingOrders(Long pendingOrders) { this.pendingOrders = pendingOrders; }
    
    public Long getPaidOrders() { return paidOrders; }
    public void setPaidOrders(Long paidOrders) { this.paidOrders = paidOrders; }
    
    public Long getShippedOrders() { return shippedOrders; }
    public void setShippedOrders(Long shippedOrders) { this.shippedOrders = shippedOrders; }
    
    public Long getCompletedOrders() { return completedOrders; }
    public void setCompletedOrders(Long completedOrders) { this.completedOrders = completedOrders; }
    
    public Long getCancelledOrders() { return cancelledOrders; }
    public void setCancelledOrders(Long cancelledOrders) { this.cancelledOrders = cancelledOrders; }
    
    public Long getReservationOrders() { return reservationOrders; }
    public void setReservationOrders(Long reservationOrders) { this.reservationOrders = reservationOrders; }
    
    public Long getTodayOrders() { return todayOrders; }
    public void setTodayOrders(Long todayOrders) { this.todayOrders = todayOrders; }
    
    public Double getTotalRevenue() { return totalRevenue; }
    public void setTotalRevenue(Double totalRevenue) { this.totalRevenue = totalRevenue; }
    
    public Double getTodayRevenue() { return todayRevenue; }
    public void setTodayRevenue(Double todayRevenue) { this.todayRevenue = todayRevenue; }
}