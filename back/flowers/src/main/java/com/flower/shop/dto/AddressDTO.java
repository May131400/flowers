package com.flower.shop.dto;

import com.flower.shop.entity.Address;
import groovy.lang.GrabExclude;
import jdk.nashorn.internal.objects.annotations.Getter;
import jdk.nashorn.internal.objects.annotations.Setter;
import lombok.Data;

@Data
public class AddressDTO {
    // 确保所有字段都有getter方法
    private Long id;
    private String recipientName;
    private String recipientPhone;
    private String province;
    private String city;
    private String district;
    private String detailAddress;
    private String fullAddress;
    private Boolean isDefault;

    public AddressDTO(Address address) {
        this.id = address.getId();
        this.recipientName = address.getRecipientName();
        this.recipientPhone = address.getRecipientPhone();
        this.province = address.getProvince();
        this.city = address.getCity();
        this.district = address.getDistrict();
        this.detailAddress = address.getDetailAddress();
        this.fullAddress = address.getFullAddress();
        this.isDefault = address.getIsDefault();
    }


    public void setFullAddress(String fullAddress) {
        this.fullAddress = fullAddress;
    }

    public Boolean getDefault() {
        return isDefault;
    }

    public void setDefault(Boolean aDefault) {
        isDefault = aDefault;
    }
}