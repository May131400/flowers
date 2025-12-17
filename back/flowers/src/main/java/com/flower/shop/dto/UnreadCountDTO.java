package com.flower.shop.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UnreadCountDTO {
    private Integer totalUnread;
    private Integer announcementUnread;
    private Integer orderUnread;
    private Integer systemUnread;


}