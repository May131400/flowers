package com.flower.shop.entity;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;

@Setter
@Getter
@Entity
@Table(name = "backup_records")
public class BackupRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "backup_name", nullable = false, length = 200)
    private String backupName;

    @Column(name = "backup_type", length = 50)
    private String backupType; // full, incremental, etc.

    @Column(name = "file_path", length = 500)
    private String filePath;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "status", length = 20)
    private String status; // success, failed, processing

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "create_time")
    private LocalDateTime createTime = LocalDateTime.now();

}