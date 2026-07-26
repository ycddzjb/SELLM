package com.sellm.modelregistry;

import org.springframework.stereotype.Repository;
import java.util.Map;

@Repository
public class ModelUsageRepository {

    private final ModelUsageMapper mapper;

    public ModelUsageRepository(ModelUsageMapper mapper) {
        this.mapper = mapper;
    }

    /** 记录一次调用(幂等建行后累加)。 */
    public void record(Long modelId, boolean success, long latencyMs) {
        mapper.ensureRow(modelId);
        mapper.accumulate(modelId, success, Math.max(0, latencyMs));
    }

    /** 取统计;含派生 successRate / avgLatencyMs。无记录返回 null。 */
    public Map<String, Object> findById(Long modelId) {
        Map<String, Object> row = mapper.findById(modelId);
        if (row == null) return null;
        long calls = num(row.get("calls"));
        long successes = num(row.get("successes"));
        long totalLatency = num(row.get("totalLatencyMs"));
        row.put("successRate", calls == 0 ? 0.0 : (double) successes / calls);
        row.put("avgLatencyMs", calls == 0 ? 0 : totalLatency / calls);
        return row;
    }

    private long num(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }
}
