package com.flower.shop.entity;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;

@Setter
@Getter
@Entity
@Table(name = "addresses")
public class Address {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @Column(name = "recipient_name", nullable = false, length = 100)
    private String recipientName;

    @Column(name = "recipient_phone", nullable = false, length = 20)
    private String recipientPhone;

    // 新增字段
    @Column(name = "province", nullable = false, length = 50)
    private String province;

    @Column(name = "city", nullable = false, length = 50)
    private String city;

    @Column(name = "district", length = 50)
    private String district;

    @Column(name = "detail_address", nullable = false, length = 200)
    private String detailAddress;

    @Column(name = "full_address", nullable = false, length = 500)
    private String fullAddress;

    @Column(name = "is_default")
    private Boolean isDefault = false;

    @Column(name = "created_time")
    private LocalDateTime createdTime = LocalDateTime.now();

    @Column(name = "updated_time")
    private LocalDateTime updatedTime = LocalDateTime.now();

    // 构造方法
    public Address() {}

    // 更新构造方法
    public Address(Long userId, String recipientName, String recipientPhone,
                   String province, String city, String district,
                   String detailAddress, Boolean isDefault) {
        this.userId = userId;
        this.recipientName = recipientName;
        this.recipientPhone = recipientPhone;
        this.province = province;
        this.city = city;
        this.district = district;
        this.detailAddress = detailAddress;
        this.isDefault = isDefault;
        // 自动生成完整地址
        this.fullAddress = generateFullAddress();
    }

    // 生成完整地址的方法
    private String generateFullAddress() {
        StringBuilder address = new StringBuilder();
        address.append(province).append(" ");
        address.append(city).append(" ");
        if (district != null && !district.isEmpty()) {
            address.append(district).append(" ");
        }
        address.append(detailAddress);
        return address.toString();
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedTime = LocalDateTime.now();
        // 更新时重新生成完整地址
        this.fullAddress = generateFullAddress();
    }

    @PrePersist
    public void prePersist() {
        // 保存时生成完整地址
        if (this.fullAddress == null) {
            this.fullAddress = generateFullAddress();
        }
    }
}