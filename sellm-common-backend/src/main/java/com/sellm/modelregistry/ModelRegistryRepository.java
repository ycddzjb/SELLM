package com.sellm.modelregistry;

import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ModelRegistryRepository {

    private final ModelRegistryMapper mapper;

    public ModelRegistryRepository(ModelRegistryMapper mapper) {
        this.mapper = mapper;
    }

    public ModelRegistryEntry save(ModelRegistryEntry e) {
        Map<String, Object> row = toRow(e);
        mapper.insert(row);
        e.setId(((Number) row.get("id")).longValue());
        return e;
    }

    public ModelRegistryEntry findById(Long id) {
        return fromRow(mapper.findById(id));
    }

    public List<ModelRegistryEntry> findAll() {
        return mapList(mapper.findAll());
    }

    public List<ModelRegistryEntry> findEnabled() {
        return mapList(mapper.findEnabled());
    }

    public void update(ModelRegistryEntry e) {
        mapper.update(toRow(e));
    }

    public void setEnabled(Long id, boolean enabled) {
        mapper.updateEnabled(id, enabled);
    }

    public void deleteById(Long id) {
        mapper.deleteById(id);
    }

    private List<ModelRegistryEntry> mapList(List<Map<String, Object>> rows) {
        List<ModelRegistryEntry> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            out.add(fromRow(row));
        }
        return out;
    }

    private Map<String, Object> toRow(ModelRegistryEntry e) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", e.getId());
        row.put("name", e.getName());
        row.put("modality", e.getModality());
        row.put("tier", e.getTier());
        row.put("provider", e.getProvider());
        row.put("baseUrl", e.getBaseUrl());
        row.put("modelId", e.getModelId());
        row.put("apiKeyRef", e.getApiKeyRef());
        row.put("enabled", e.getEnabled());
        row.put("priority", e.getPriority());
        row.put("costPer1k", e.getCostPer1k());
        row.put("avgLatencyMs", e.getAvgLatencyMs());
        row.put("capabilityJson", e.getCapabilityJson());
        return row;
    }

    private ModelRegistryEntry fromRow(Map<String, Object> row) {
        if (row == null) return null;
        ModelRegistryEntry e = new ModelRegistryEntry();
        e.setId(((Number) row.get("id")).longValue());
        e.setName((String) row.get("name"));
        e.setModality((String) row.get("modality"));
        e.setTier((String) row.get("tier"));
        e.setProvider((String) row.get("provider"));
        e.setBaseUrl((String) row.get("baseUrl"));
        e.setModelId((String) row.get("modelId"));
        e.setApiKeyRef((String) row.get("apiKeyRef"));
        Object en = row.get("enabled");
        e.setEnabled(en == null ? null : (en instanceof Boolean ? (Boolean) en : Boolean.parseBoolean(en.toString())));
        Object p = row.get("priority");
        e.setPriority(p == null ? null : ((Number) p).intValue());
        Object c = row.get("costPer1k");
        e.setCostPer1k(c == null ? null : (c instanceof BigDecimal ? (BigDecimal) c : new BigDecimal(c.toString())));
        Object l = row.get("avgLatencyMs");
        e.setAvgLatencyMs(l == null ? null : ((Number) l).intValue());
        e.setCapabilityJson((String) row.get("capabilityJson"));
        return e;
    }
}
