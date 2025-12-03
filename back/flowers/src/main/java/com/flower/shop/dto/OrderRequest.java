package com.flower.shop.dto;

public class OrderRequest {
    private String shippingAddress;
    private String recipientName;
    private String recipientPhone;
    private String note;
    private Boolean needPay = true; // 新增字段，默认需要支付

    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }
    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }
    public String getRecipientPhone() { return recipientPhone; }
    public void setRecipientPhone(String recipientPhone) { this.recipientPhone = recipientPhone; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Boolean getNeedPay() { return needPay; }
    public void setNeedPay(Boolean needPay) { this.needPay = needPay; }
}