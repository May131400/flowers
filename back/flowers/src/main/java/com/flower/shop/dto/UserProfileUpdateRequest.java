package com.flower.shop.dto;

import lombok.Data;

@Data
public class UserProfileUpdateRequest {
    private String username;
    private String email;
    private String phone;
    private String bio;
}