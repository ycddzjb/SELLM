package com.sellm.clazz;

import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class TeachingAssignmentRepository {

    private final TeachingAssignmentMapper mapper;

    public TeachingAssignmentRepository(TeachingAssignmentMapper mapper) {
        this.mapper = mapper;
    }

    public TeachingAssignment save(TeachingAssignment a) {
        Map<String, Object> row = new HashMap<>();
        row.put("teacherUserId", a.getTeacherUserId());
        row.put("classId", a.getClassId());
        row.put("subject", a.getSubject());
        row.put("schoolYear", a.getSchoolYear());
        row.put("semester", a.getSemester());
        row.put("orgId", a.getOrgId());
        mapper.insert(row);
        a.setId(((Number) row.get("id")).longValue());
        return a;
    }

    public TeachingAssignment findById(Long id) {
        Map<String, Object> row = mapper.findById(id);
        return row == null ? null : toEntity(row);
    }

    /** 按教师查任课安排,subject/schoolYear/semester 传 null 则不过滤该维度。 */
    public List<TeachingAssignment> findByTeacher(Long teacherUserId, String subject,
                                                  String schoolYear, String semester) {
        List<TeachingAssignment> list = new ArrayList<>();
        for (Map<String, Object> row : mapper.findByTeacher(teacherUserId, subject, schoolYear, semester)) {
            list.add(toEntity(row));
        }
        return list;
    }

    /** 按班级查全部任课安排。 */
    public List<TeachingAssignment> findByClass(Long classId) {
        List<TeachingAssignment> list = new ArrayList<>();
        for (Map<String, Object> row : mapper.findByClass(classId)) {
            list.add(toEntity(row));
        }
        return list;
    }

    public boolean deleteById(Long id) {
        if (mapper.findById(id) == null) {
            return false;
        }
        mapper.deleteById(id);
        return true;
    }

    private TeachingAssignment toEntity(Map<String, Object> row) {
        return new TeachingAssignment(
            ((Number) row.get("id")).longValue(),
            num(row.get("teacherUserId")),
            num(row.get("classId")),
            (String) row.get("subject"),
            (String) row.get("schoolYear"),
            (String) row.get("semester"),
            num(row.get("orgId")));
    }

    private Long num(Object v) {
        return v == null ? null : ((Number) v).longValue();
    }
}
