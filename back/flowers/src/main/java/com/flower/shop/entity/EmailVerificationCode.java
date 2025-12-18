package com.flower.shop.entity;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.Random;

@Setter
@Getter
@Entity
@Table(name = "email_verification_codes")
public class EmailVerificationCode {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private String email;
    
    @Column(nullable = false)
    private String code;
    
    @Column(nullable = false)
    private String type; // reset_password, register, etc.
    
    @Column(nullable = false)
    private LocalDateTime expiryTime;
    
    @Column(nullable = false)
    private boolean used = false;
    
    @Column(name = "created_time", insertable = false, updatable = false)
    private LocalDateTime createdTime;
    
    // 构造函数
    public EmailVerificationCode() {
        this.code = generateRandomCode();
        this.expiryTime = LocalDateTime.now().plusMinutes(15); // 15分钟有效期
    }
    
    public EmailVerificationCode(String email, String type) {
        this();
        this.email = email;
        this.type = type;
    }
    
    // 生成6位随机数字验证码
    private String generateRandomCode() {
        Random random = new Random();
        return String.format("%06d", random.nextInt(1000000));
    }
    
    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expiryTime);
    }
    
    public boolean isValid() {
        return !used && !isExpired();
    }
}