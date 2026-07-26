package com.sellm.clazz;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/** 任课安排(teaching_assignment)。 */
@Mapper
public interface TeachingAssignmentMapper {

    void insert(Map<String, Object> row);

    Map<String, Object> findById(@Param("id") Long id);

    /** 按教师查任课安排,可选按学科/学年/学期过滤(null 参数不过滤)。 */
    List<Map<String, Object>> findByTeacher(@Param("teacherUserId") Long teacherUserId,
                                            @Param("subject") String subject,
                                            @Param("schoolYear") String schoolYear,
                                            @Param("semester") String semester);

    /** 按班级查全部任课安排(班级管理页维护用)。 */
    List<Map<String, Object>> findByClass(@Param("classId") Long classId);

    void deleteById(@Param("id") Long id);
}
