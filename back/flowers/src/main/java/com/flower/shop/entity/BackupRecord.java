package com.flower.shop.entity;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "backup_records")
public class BackupRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "backup_name", nullable = false, length = 200)
    private String backupName;
    
    @Column(name = "file_path", length = 500)
    private String filePath;
    
    @Column(name = "file_size")
    private Long fileSize;
    
    @Column(name = "backup_type", length = 20)
    private String backupType; // FULL, INCREMENTAL
    
    @Column(name = "status", length = 20)
    private String status; // SUCCESS, FAILED, PROCESSING
    
    @Column(name = "description")
    private String description;
    
    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;
    
    // 构造函数
    public BackupRecord() {
        this.createTime = LocalDateTime.now();
        this.status = "SUCCESS";
    }
    
    public BackupRecord(String backupName, String filePath, Long fileSize, String backupType) {
        this();
        this.backupName = backupName;
        this.filePath = filePath;
        this.fileSize = fileSize;
        this.backupType = backupType;
    }
    
    // Getter 和 Setter 方法
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getBackupName() {
        return backupName;
    }
    
    public void setBackupName(String backupName) {
        this.backupName = backupName;
    }
    
    public String getFilePath() {
        return filePath;
    }
    
    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }
    
    public Long getFileSize() {
        return fileSize;
    }
    
    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }
    
    public String getBackupType() {
        return backupType;
    }
    
    public void setBackupType(String backupType) {
        this.backupType = backupType;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }
    
    public String getDescription() {
        return description;
    }
    
    public void setDescription(String description) {
        this.description = description;
    }
    
    public LocalDateTime getCreateTime() {
        return createTime;
    }
    
    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}