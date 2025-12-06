package com.flower.shop.entity;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;

@Setter
@Getter
@Entity
@Table(name = "system_logs")
public class SystemLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "level", length = 20, nullable = false)
    private String level; // INFO, WARNING, ERROR
    
    @Column(name = "message", columnDefinition = "TEXT", nullable = false)
    private String message;
    
    @Column(name = "module", length = 50)
    private String module; // 模块名称
    
    @Column(name = "operator")
    private String operator; // 操作者
    
    @Column(name = "ip_address", length = 45)
    private String ipAddress;
    
    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;
    
    // 构造函数
    public SystemLog() {
        this.createTime = LocalDateTime.now();
    }
    
    public SystemLog(String level, String message, String module, String operator) {
        this();
        this.level = level;
        this.message = message;
        this.module = module;
        this.operator = operator;
    }

}