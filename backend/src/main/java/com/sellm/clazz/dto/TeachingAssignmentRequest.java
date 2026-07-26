package com.sellm.clazz.dto;

/** 新建任课安排入参:某教师教某班某学科(学年/学期可空)。 */
public class TeachingAssignmentRequest {
    private Long teacherUserId;
    private Long classId;
    private String subject;
    private String schoolYear;
    private String semester;

    public Long getTeacherUserId() { return teacherUserId; }
    public void setTeacherUserId(Long teacherUserId) { this.teacherUserId = teacherUserId; }
    public Long getClassId() { return classId; }
    public void setClassId(Long classId) { this.classId = classId; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getSchoolYear() { return schoolYear; }
    public void setSchoolYear(String schoolYear) { this.schoolYear = schoolYear; }
    public String getSemester() { return semester; }
    public void setSemester(String semester) { this.semester = semester; }
}
