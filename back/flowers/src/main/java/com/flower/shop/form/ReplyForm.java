package com.flower.shop.form;

public class ReplyForm {
    private Long flowerId;
    private Long parentId;
    private Long replyToUserId;
    private String replyToUserName;
    private String content;

    // getters and setters
    public Long getFlowerId() { return flowerId; }
    public void setFlowerId(Long flowerId) { this.flowerId = flowerId; }
    
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    
    public Long getReplyToUserId() { return replyToUserId; }
    public void setReplyToUserId(Long replyToUserId) { this.replyToUserId = replyToUserId; }
    
    public String getReplyToUserName() { return replyToUserName; }
    public void setReplyToUserName(String replyToUserName) { this.replyToUserName = replyToUserName; }
    
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
}