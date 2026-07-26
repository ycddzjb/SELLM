package com.sellm.modelregistry;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;
import java.util.Map;

@Mapper
public interface ModelRegistryMapper {
    void insert(Map<String, Object> row);
    Map<String, Object> findById(@Param("id") Long id);
    List<Map<String, Object>> findAll();
    List<Map<String, Object>> findEnabled();
    void update(Map<String, Object> row);
    void updateEnabled(@Param("id") Long id, @Param("enabled") boolean enabled);
    void deleteById(@Param("id") Long id);
}
