package com.sellm.modelregistry;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Map;

@Mapper
public interface ModelUsageMapper {
    /** 不存在则插入一行零值(幂等)。 */
    void ensureRow(@Param("modelId") Long modelId);
    /** 累加一次调用(success 累加到 successes,延迟累加到 total)。 */
    void accumulate(@Param("modelId") Long modelId,
                    @Param("success") boolean success,
                    @Param("latencyMs") long latencyMs);
    Map<String, Object> findById(@Param("modelId") Long modelId);
}
