package com.flower.shop.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageDTO {
    private Long id;
    private String title;
    private String content;
    
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime publishTime;
    
    private Integer priority;
    private String messageType = "announcement"; // announcement, order, system
    private Boolean isRead = false;
    
    // 扩展字段
    private String publisher;
    private String formattedTime; // 格式化后的时间（如"3分钟前"）
    
    // 用于下拉列表显示的内容摘要
    private String contentPreview;
}

