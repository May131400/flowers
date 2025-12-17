package com.flower.shop.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageStatusDTO {
    private Long messageId;
    private Boolean isRead;
    private LocalDateTime readTime;
}
