package com.sellm.teaching.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellm.teaching.TeachingContent;
import java.util.List;

/** 教学内容响应。 */
public class ContentResponse {
    private Long id;
    private Long ownerId;
    private String contentType;
    private String title;
    private String status;
    private String aiDraft;
    private String content;
    private String options;
    private Long sourceId;
    private Integer deleted;
    private List<TextbookSource> textbookSources;

    private static final ObjectMapper JSON = new ObjectMapper();

    public static ContentResponse of(TeachingContent c) {
        ContentResponse r = new ContentResponse();
        r.id = c.getId();
        r.ownerId = c.getOwnerId();
        r.contentType = c.getContentType();
        r.title = c.getTitle();
        r.status = c.getStatus();
        r.aiDraft = c.getAiDraft();
        r.content = c.getContent();
        r.options = c.getOptions();
        r.sourceId = c.getSourceId();
        r.deleted = c.getDeleted();

        // 解析 textbookSources JSON → List<TextbookSource>
        if (c.getTextbookSources() != null && !c.getTextbookSources().isBlank()) {
            try {
                r.textbookSources = JSON.readValue(c.getTextbookSources(),
                    new TypeReference<List<TextbookSource>>() {});
            } catch (Exception ignored) {
                r.textbookSources = null;
            }
        }

        return r;
    }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public String getContentType() { return contentType; }
    public String getTitle() { return title; }
    public String getStatus() { return status; }
    public String getAiDraft() { return aiDraft; }
    public String getContent() { return content; }
    public String getOptions() { return options; }
    public Long getSourceId() { return sourceId; }
    public Integer getDeleted() { return deleted; }
    public List<TextbookSource> getTextbookSources() { return textbookSources; }

    public static class TextbookSource {
        private String source;
        private String content;
        private Double score;

        public String getSource() { return source; }
        public void setSource(String source) { this.source = source; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public Double getScore() { return score; }
        public void setScore(Double score) { this.score = score; }
    }
}
