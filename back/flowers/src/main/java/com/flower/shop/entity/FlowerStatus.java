package com.flower.shop.entity;

import lombok.Getter;

@Getter
public enum FlowerStatus {
    AVAILABLE("AVAILABLE", "在售"),
    SOLD_OUT("SOLD_OUT", "售罄"),
    DISCONTINUED("DISCONTINUED", "下架");

    private final String dbValue;
    private final String displayName;

    FlowerStatus(String dbValue, String displayName) {
        this.dbValue = dbValue;
        this.displayName = displayName;
    }

    public static FlowerStatus fromDbValue(String dbValue) {
        for (FlowerStatus status : values()) {
            if (status.dbValue.equals(dbValue)) {
                return status;
            }
        }
        // 如果找不到匹配的枚举值，尝试使用默认值
        if ("在售".equals(dbValue)) return AVAILABLE;
        if ("售罄".equals(dbValue)) return SOLD_OUT;
        if ("下架".equals(dbValue)) return DISCONTINUED;

        throw new IllegalArgumentException("未知的状态: " + dbValue);
    }

    public static FlowerStatus fromDisplayName(String displayName) {
        for (FlowerStatus status : values()) {
            if (status.displayName.equals(displayName)) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知的状态: " + displayName);
    }
}