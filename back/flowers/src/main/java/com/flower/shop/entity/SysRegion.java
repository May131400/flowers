package com.flower.shop.entity;

import lombok.Data;

import java.util.Date;

// entity/SysRegion.java
@Data
public class SysRegion {
    private Long id;
    private String code;
    private String name;
    private String parentCode;
    private Integer level;
    private String fullName;
    private Date createdTime;

    // 构造函数
    public SysRegion() {}

    public SysRegion(String code, String name, String parentCode, Integer level) {
        this.code = code;
        this.name = name;
        this.parentCode = parentCode;
        this.level = level;
        this.createdTime = new Date();
    }
}