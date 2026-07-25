package com.sellm.clazz.dto;

/** 任课安排出参:某教师本学期教某班某学科(含班级名,供前端下拉展示)。 */
public class TeachingAssignmentResponse {
    private final Long id;
    private final Long classId;
    private final String className;
    private final String subject;
    private final String schoolYear;
    private final String semester;

    public TeachingAssignmentResponse(Long id, Long classId, String className,
                                      String subject, String schoolYear, String semester) {
        this.id = id;
        this.classId = classId;
        this.className = className;
        this.subject = subject;
        this.schoolYear = schoolYear;
        this.semester = semester;
    }

    public Long getId() { return id; }
    public Long getClassId() { return classId; }
    public String getClassName() { return className; }
    public String getSubject() { return subject; }
    public String getSchoolYear() { return schoolYear; }
    public String getSemester() { return semester; }
}
