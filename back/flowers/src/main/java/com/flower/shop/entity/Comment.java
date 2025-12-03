package com.flower.shop.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "comments")
@JsonInclude(JsonInclude.Include.NON_NULL) // 忽略 null 值
public class Comment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "flower_id", nullable = false)
    private Long flowerId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_name")
    private String userName;

    @Column(nullable = false, length = 500)
    private String content;

    @Column(nullable = true)
    private Integer rating;

    @Column(name = "like_count")
    private Integer likeCount = 0;

    @Column(name = "dislike_count")
    private Integer dislikeCount = 0;

    @Column(name = "create_time", nullable = false)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    // 父评论ID，用于回复功能
    @Column(name = "parent_id")
    private Long parentId;

    // 回复的用户ID
    @Column(name = "reply_to_user_id")
    private Long replyToUserId;

    // 回复的用户名
    @Column(name = "reply_to_user_name")
    private String replyToUserName;

    // 点赞用户ID列表（JSON格式存储）
    @Column(name = "liked_users", length = 2000)
    @JsonIgnore // 不序列化到前端
    private String likedUsers = "[]";

    // 点踩用户ID列表（JSON格式存储）
    @Column(name = "disliked_users", length = 2000)
    @JsonIgnore // 不序列化到前端
    private String dislikedUsers = "[]";

    // 构造函数
    public Comment() {
        this.createTime = LocalDateTime.now();
        this.likeCount = 0;
        this.dislikeCount = 0;
        this.likedUsers = "[]";
        this.dislikedUsers = "[]";
    }

    // 主评论构造函数
    public Comment(Long flowerId, Long userId, String userName, String content, Integer rating) {
        this();
        this.flowerId = flowerId;
        this.userId = userId;
        this.userName = userName;
        this.content = content;
        this.rating = rating;
    }

    // 回复评论构造函数
    public Comment(Long flowerId, Long userId, String userName, String content,
                   Long parentId, Long replyToUserId, String replyToUserName) {
        this();
        this.flowerId = flowerId;
        this.userId = userId;
        this.userName = userName;
        this.content = content;
        this.parentId = parentId;
        this.replyToUserId = replyToUserId;
        this.replyToUserName = replyToUserName;
        this.rating = null; // 回复没有评分
    }

    // getter 和 setter 方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFlowerId() { return flowerId; }
    public void setFlowerId(Long flowerId) { this.flowerId = flowerId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }

    public Integer getLikeCount() { return likeCount; }
    public void setLikeCount(Integer likeCount) { this.likeCount = likeCount; }

    public Integer getDislikeCount() { return dislikeCount; }
    public void setDislikeCount(Integer dislikeCount) { this.dislikeCount = dislikeCount; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public Long getReplyToUserId() { return replyToUserId; }
    public void setReplyToUserId(Long replyToUserId) { this.replyToUserId = replyToUserId; }

    public String getReplyToUserName() { return replyToUserName; }
    public void setReplyToUserName(String replyToUserName) { this.replyToUserName = replyToUserName; }

    public String getLikedUsers() { return likedUsers; }
    public void setLikedUsers(String likedUsers) { this.likedUsers = likedUsers; }

    public String getDislikedUsers() { return dislikedUsers; }
    public void setDislikedUsers(String dislikedUsers) { this.dislikedUsers = dislikedUsers; }

    // 业务方法
    public void incrementLikeCount() {
        this.likeCount = (this.likeCount == null ? 0 : this.likeCount) + 1;
    }

    public void decrementLikeCount() {
        this.likeCount = Math.max(0, (this.likeCount == null ? 0 : this.likeCount) - 1);
    }

    public void incrementDislikeCount() {
        this.dislikeCount = (this.dislikeCount == null ? 0 : this.dislikeCount) + 1;
    }

    public void decrementDislikeCount() {
        this.dislikeCount = Math.max(0, (this.dislikeCount == null ? 0 : this.dislikeCount) - 1);
    }

    // 判断是否是回复
    public boolean isReply() {
        return parentId != null && parentId > 0;
    }
}