package com.flower.shop.entity;

import javax.persistence.*;
import java.time.LocalDateTime;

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
    
    // Getter 和 Setter 方法
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getLevel() {
        return level;
    }
    
    public void setLevel(String level) {
        this.level = level;
    }
    
    public String getMessage() {
        return message;
    }
    
    public void setMessage(String message) {
        this.message = message;
    }
    
    public String getModule() {
        return module;
    }
    
    public void setModule(String module) {
        this.module = module;
    }
    
    public String getOperator() {
        return operator;
    }
    
    public void setOperator(String operator) {
        this.operator = operator;
    }
    
    public String getIpAddress() {
        return ipAddress;
    }
    
    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }
    
    public LocalDateTime getCreateTime() {
        return createTime;
    }
    
    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}