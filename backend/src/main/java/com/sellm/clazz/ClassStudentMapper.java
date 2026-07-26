package com.sellm.clazz;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 班级花名册(class_student):班级↔学生归属,带学年/学期。 */
@Mapper
public interface ClassStudentMapper {

    void insert(@Param("classId") Long classId, @Param("childId") Long childId,
                @Param("schoolYear") String schoolYear, @Param("semester") String semester);

    /** 按班级查学生 id 列表,可选按学年/学期过滤(null 不过滤)。 */
    List<Long> findChildIdsByClass(@Param("classId") Long classId,
                                   @Param("schoolYear") String schoolYear,
                                   @Param("semester") String semester);

    /** 幂等判重:该班该学年学期是否已含此学生。 */
    int existsInClass(@Param("classId") Long classId, @Param("childId") Long childId,
                      @Param("schoolYear") String schoolYear, @Param("semester") String semester);

    /** 移除单个学生(按班级+学生,可选学年学期过滤)。 */
    void deleteOne(@Param("classId") Long classId, @Param("childId") Long childId,
                   @Param("schoolYear") String schoolYear, @Param("semester") String semester);

    void deleteByClass(@Param("classId") Long classId);
}
