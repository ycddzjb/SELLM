package com.sellm.teaching;

import org.springframework.stereotype.Repository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class TeachingContentRepository {
    private final TeachingContentMapper mapper;
    public TeachingContentRepository(TeachingContentMapper mapper) { this.mapper = mapper; }

    public TeachingContent save(TeachingContent c) {
        Map<String, Object> row = new HashMap<>();
        row.put("ownerId", c.getOwnerId());
        row.put("contentType", c.getContentType());
        row.put("title", c.getTitle());
        row.put("options", c.getOptions());
        row.put("aiDraft", c.getAiDraft());
        row.put("content", c.getContent());
        row.put("status", c.getStatus());
        row.put("sourceId", c.getSourceId());
        row.put("textbookSources", c.getTextbookSources());
        mapper.insert(row);
        c.setId(((Number) row.get("id")).longValue());
        return c;
    }

    public TeachingContent findById(Long id) {
        Map<String, Object> row = mapper.findById(id);
        return row == null ? null : fromRow(row);
    }

    /** 不过滤 deleted:供超管硬删已软删档案。 */
    public TeachingContent findByIdAny(Long id) {
        Map<String, Object> row = mapper.findByIdAny(id);
        return row == null ? null : fromRow(row);
    }

    public List<TeachingContent> listByOwnerAndType(Long ownerId, String contentType) {
        List<TeachingContent> out = new ArrayList<>();
        for (Map<String, Object> row : mapper.findByOwnerAndType(ownerId, contentType)) out.add(fromRow(row));
        return out;
    }

    /** 超管:全平台某类型未删内容。 */
    public List<TeachingContent> listAllByType(String contentType) {
        List<TeachingContent> out = new ArrayList<>();
        for (Map<String, Object> row : mapper.findAllByType(contentType)) out.add(fromRow(row));
        return out;
    }

    public void update(TeachingContent c) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", c.getId());
        row.put("title", c.getTitle());
        row.put("aiDraft", c.getAiDraft());
        row.put("content", c.getContent());
        row.put("status", c.getStatus());
        row.put("textbookSources", c.getTextbookSources());
        mapper.update(row);
    }

    public void softDelete(Long id) {
        mapper.softDelete(id);
    }

    public void hardDelete(Long id) {
        mapper.hardDelete(id);
    }

    private TeachingContent fromRow(Map<String, Object> row) {
        TeachingContent c = new TeachingContent();
        c.setId(((Number) row.get("id")).longValue());
        c.setOwnerId(((Number) row.get("ownerId")).longValue());
        c.setContentType((String) row.get("contentType"));
        c.setTitle((String) row.get("title"));
        c.setOptions((String) row.get("options"));
        c.setAiDraft((String) row.get("aiDraft"));
        c.setContent((String) row.get("content"));
        c.setStatus((String) row.get("status"));
        if (row.get("sourceId") != null) c.setSourceId(((Number) row.get("sourceId")).longValue());
        c.setDeleted(row.get("deleted") == null ? 0 : ((Number) row.get("deleted")).intValue());
        c.setTextbookSources((String) row.get("textbookSources"));
        return c;
    }
}
