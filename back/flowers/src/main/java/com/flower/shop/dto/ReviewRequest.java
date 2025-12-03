package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Setter
@Getter
public class ReviewRequest {
    // Getter 和 Setter
    private Long orderId;
        private List<ReviewItem> items;

        // 构造函数
        public ReviewRequest() {}

        public ReviewRequest(Long orderId, List<ReviewItem> items) {
                this.orderId = orderId;
                this.items = items;
        }

    // 内部类 - 评价项
        public static class ReviewItem {
                private Long itemId;
                private Long flowerId;
                private String flowerName;
                private Integer rating;
                private String content;
                private List<String> images;

                // 构造函数
                public ReviewItem() {}

                public ReviewItem(Long itemId, Long flowerId, String flowerName, Integer rating, String content, List<String> images) {
                        this.itemId = itemId;
                        this.flowerId = flowerId;
                        this.flowerName = flowerName;
                        this.rating = rating;
                        this.content = content;
                        this.images = images;
                }

                // Getter 和 Setter
                public Long getItemId() { return itemId; }
                public void setItemId(Long itemId) { this.itemId = itemId; }

                public Long getFlowerId() { return flowerId; }
                public void setFlowerId(Long flowerId) { this.flowerId = flowerId; }

                public String getFlowerName() { return flowerName; }
                public void setFlowerName(String flowerName) { this.flowerName = flowerName; }

                public Integer getRating() { return rating; }
                public void setRating(Integer rating) { this.rating = rating; }

                public String getContent() { return content; }
                public void setContent(String content) { this.content = content; }

                public List<String> getImages() { return images; }
                public void setImages(List<String> images) { this.images = images; }

                @Override
                public String toString() {
                        return "ReviewItem{" +
                                "itemId=" + itemId +
                                ", flowerId=" + flowerId +
                                ", flowerName='" + flowerName + '\'' +
                                ", rating=" + rating +
                                ", content='" + content + '\'' +
                                ", images=" + images +
                                '}';
                }
        }

        @Override
        public String toString() {
                return "ReviewRequest{" +
                        "orderId=" + orderId +
                        ", items=" + items +
                        '}';
        }
}