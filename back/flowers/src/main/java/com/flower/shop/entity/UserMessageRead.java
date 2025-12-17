package com.flower.shop.entity;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Setter
@Getter
@Table(name = "user_message_read", 
       uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "message_id", "message_type"}))
public class UserMessageRead {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "user_id", nullable = false)
    private Long userId;
    
    @Column(name = "message_id", nullable = false)
    private Long messageId;
    
    @Column(name = "message_type", nullable = false, length = 50)
    private String messageType = "announcement"; // announcement, order, system
    
    @Column(name = "read_time")
    private LocalDateTime readTime;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @PrePersist
    protected void onCreate() {
        readTime = LocalDateTime.now();
        createdAt = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        readTime = LocalDateTime.now();
    }
    
    // 构造函数
    public UserMessageRead() {}
    
    public UserMessageRead(Long userId, Long messageId, String messageType) {
        this.userId = userId;
        this.messageId = messageId;
        this.messageType = messageType;
    }
}