package com.flower.shop.entity;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Setter
@Getter
@Table(name = "announcements")
public class Announcement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "publish_time")
    private LocalDateTime publishTime;

    private String publisher;

    private Integer priority = 0; // 改为整数类型：0=低, 1=中, 2=高

    @Column(name = "status", nullable = false, columnDefinition = "varchar(20) default '已发布'")
    private String status = "已发布";

    @Column(name = "update_time")
    private LocalDateTime updateTime;

    // 构造函数
    public Announcement() {
        this.publishTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    public Announcement(String title, String content, String publisher) {
        this();
        this.title = title;
        this.content = content;
        this.publisher = publisher;
    }

    public void setStatus(String status) {
        this.status = status;
        this.updateTime = LocalDateTime.now();
    }

}