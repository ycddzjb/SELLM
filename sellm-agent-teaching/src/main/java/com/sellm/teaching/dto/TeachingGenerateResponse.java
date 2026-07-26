package com.sellm.teaching.dto;

import java.util.List;

/** Python teaching agent 返回结构:content + 可选的 textbookSources。 */
public class TeachingGenerateResponse {
    private String content;
    private List<TextbookSource> textbookSources;

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public List<TextbookSource> getTextbookSources() { return textbookSources; }
    public void setTextbookSources(List<TextbookSource> textbookSources) { this.textbookSources = textbookSources; }

    public static class TextbookSource {
        private String source;   // 如:"3年级上册 第1单元 第1课"
        private String content;  // 教材摘录(前300字)
        private Double score;    // 相关度分数 0~1

        public String getSource() { return source; }
        public void setSource(String source) { this.source = source; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public Double getScore() { return score; }
        public void setScore(Double score) { this.score = score; }
    }
}
