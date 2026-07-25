package com.sellm.clazz;

/** 任课安排:某教师本学年某学期教某班某学科。teacher_class 只表达归属,此表加学科+学期粒度。 */
public class TeachingAssignment {
    private Long id;
    private Long teacherUserId;
    private Long classId;
    private String subject;      // 学科(如 生活语文)
    private String schoolYear;   // 学年(如 2026)
    private String semester;     // 学期(上/下)
    private Long orgId;

    public TeachingAssignment() {
    }

    public TeachingAssignment(Long id, Long teacherUserId, Long classId, String subject,
                              String schoolYear, String semester, Long orgId) {
        this.id = id;
        this.teacherUserId = teacherUserId;
        this.classId = classId;
        this.subject = subject;
        this.schoolYear = schoolYear;
        this.semester = semester;
        this.orgId = orgId;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public Long getOrgId() { return orgId; }
    public void setOrgId(Long orgId) { this.orgId = orgId; }
}
