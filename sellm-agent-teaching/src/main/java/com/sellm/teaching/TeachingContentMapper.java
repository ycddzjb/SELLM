package com.sellm.teaching;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;
import java.util.Map;

@Mapper
public interface TeachingContentMapper {
    void insert(Map<String, Object> row);
    Map<String, Object> findById(Long id);
    /** 不过滤 deleted:供超管硬删已软删档案的存在性校验。 */
    Map<String, Object> findByIdAny(Long id);
    List<Map<String, Object>> findByOwnerAndType(@Param("ownerId") Long ownerId, @Param("contentType") String contentType);
    void update(Map<String, Object> row);
    void softDelete(@Param("id") Long id);
    void hardDelete(@Param("id") Long id);
    /** 超管:全平台某类型未删内容。 */
    List<Map<String, Object>> findAllByType(@Param("contentType") String contentType);
}
