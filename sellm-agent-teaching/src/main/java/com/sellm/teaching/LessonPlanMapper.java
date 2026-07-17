package com.sellm.teaching;

import org.apache.ibatis.annotations.Mapper;
import java.util.List;
import java.util.Map;

@Mapper
public interface LessonPlanMapper {
    void insert(Map<String, Object> row);
    Map<String, Object> findById(Long id);
    List<Map<String, Object>> findByOwnerId(Long ownerId);
    List<Map<String, Object>> findAll();
    void update(Map<String, Object> row);
    void softDelete(Long id);
    void hardDelete(Long id);
}
