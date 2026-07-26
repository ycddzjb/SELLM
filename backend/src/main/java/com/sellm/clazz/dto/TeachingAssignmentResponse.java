package com.sellm.clazz.dto;

/** 任课安排出参:某教师本学期教某班某学科(含班级名,供前端下拉展示)。 */
public class TeachingAssignmentResponse {
    private final Long id;
    private final Long classId;
    private final String className;
    private final Long teacherUserId;
    private final String teacherName;
    private final String subject;
    private final String schoolYear;
    private final String semester;

    /** /mine 用:当前教师视角,不带教师名。 */
    public TeachingAssignmentResponse(Long id, Long classId, String className,
                                      String subject, String schoolYear, String semester) {
        this(id, classId, className, null, null, subject, schoolYear, semester);
    }

    /** 班级管理页用:带教师 id + 名。 */
    public TeachingAssignmentResponse(Long id, Long classId, String className,
                                      Long teacherUserId, String teacherName,
                                      String subject, String schoolYear, String semester) {
        this.id = id;
        this.classId = classId;
        this.className = className;
        this.teacherUserId = teacherUserId;
        this.teacherName = teacherName;
        this.subject = subject;
        this.schoolYear = schoolYear;
        this.semester = semester;
    }

    public Long getId() { return id; }
    public Long getClassId() { return classId; }
    public String getClassName() { return className; }
    public Long getTeacherUserId() { return teacherUserId; }
    public String getTeacherName() { return teacherName; }
    public String getSubject() { return subject; }
    public String getSchoolYear() { return schoolYear; }
    public String getSemester() { return semester; }
}
