package com.sellm.teaching;

/** 教学模块统一内容(教案/课件/案例/习题);contentType 区分,options 存 JSON 选项。 */
public class TeachingContent {
    private Long id;
    private Long ownerId;
    private String contentType;   // PLAN/LESSON/COURSEWARE/EXERCISE
    private String title;
    private String options;       // JSON 字符串
    private String aiDraft;
    private String content;
    private String status;        // DRAFT/FINALIZED
    private Long sourceId;        // 课件关联来源教案 id(可空)
    private Integer deleted;      // 软删标记 0=正常 1=已软删(超管视图可见)
    private String textbookSources; // JSON 数组:教材来源 [{source,content,score}]

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getOptions() { return options; }
    public void setOptions(String options) { this.options = options; }
    public String getAiDraft() { return aiDraft; }
    public void setAiDraft(String aiDraft) { this.aiDraft = aiDraft; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Integer getDeleted() { return deleted; }
    public void setDeleted(Integer deleted) { this.deleted = deleted; }
    public String getTextbookSources() { return textbookSources; }
    public void setTextbookSources(String textbookSources) { this.textbookSources = textbookSources; }
}
