package com.flower.shop.entity;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Setter
@Getter
@Entity
@Table(name = "users")
public class User {
    // Getter 和 Setter 方法
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(nullable = false)
    private String password;

    @Setter
    @Getter
    @Column(name = "bio", length = 200)
    private String bio; // 个人简介

    private String email;
    private String phone;

    // 新增省市区字段的 getter 和 setter
    @Column(name = "province")
    private String province;
    @Column(name = "city")
    private String city;
    @Column(name = "district")
    private String district;
    @Column(name = "address")
    private String address;

    // 添加头像字段
    private String avatar;

    // 角色字段 - 确保正确映射到数据库列
    @Column(name = "role", length = 10)
    private String role;

    // 添加状态字段
    @Column(name = "status", length = 10)
    private String status = "active"; // active: 启用, disabled: 禁用

    @Column(name = "created_time", insertable = false, updatable = false)
    private LocalDateTime createdTime;

    @Column(name = "updated_time", insertable = false, updatable = false)
    private LocalDateTime updatedTime;

    // 在保存前验证头像URL长度
    @PrePersist
    @PreUpdate
    public void validateAvatar() {
        if (avatar != null && avatar.length() > 500) {
            // 截断过长的头像URL
            this.avatar = avatar.substring(0, 500);
        }
    }

    // 构造函数
    public User() {}

    // 获取完整地址的方法
    public String getFullAddress() {
        StringBuilder fullAddress = new StringBuilder();
        if (province != null && !province.isEmpty()) {
            fullAddress.append(province);
        }
        if (city != null && !city.isEmpty()) {
            if (fullAddress.length() > 0) fullAddress.append(" ");
            fullAddress.append(city);
        }
        if (district != null && !district.isEmpty()) {
            if (fullAddress.length() > 0) fullAddress.append(" ");
            fullAddress.append(district);
        }
        if (address != null && !address.isEmpty()) {
            if (fullAddress.length() > 0) fullAddress.append(" ");
            fullAddress.append(address);
        }
        return fullAddress.toString();
    }

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Getter
    @Setter
    private List<PasswordResetToken> passwordResetTokens = new ArrayList<>();
}