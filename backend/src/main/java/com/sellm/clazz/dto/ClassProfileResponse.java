package com.sellm.clazz.dto;

import com.sellm.child.dto.ChildAnonProfileResponse;

import java.util.List;

/**
 * 班级学情快照(脱敏聚合)—— 供教案生成自动带入班级学情。
 *
 * <p>隐私红线:students 列表内均为已脱敏画像(subjectRef 占位,无明文姓名);
 * composition 为人数聚合。整体不含可定位 PII。
 */
public class ClassProfileResponse {
    private final Long classId;
    private final String className;
    private final String schoolYear;
    private final String semester;
    private final Composition composition;
    private final List<ChildAnonProfileResponse> students;

    public ClassProfileResponse(Long classId, String className, String schoolYear, String semester,
                                Composition composition, List<ChildAnonProfileResponse> students) {
        this.classId = classId;
        this.className = className;
        this.schoolYear = schoolYear;
        this.semester = semester;
        this.composition = composition;
        this.students = students;
    }

    public Long getClassId() { return classId; }
    public String getClassName() { return className; }
    public String getSchoolYear() { return schoolYear; }
    public String getSemester() { return semester; }
    public Composition getComposition() { return composition; }
    public List<ChildAnonProfileResponse> getStudents() { return students; }

    /** 人数构成:总数 + 按障碍等级分档(重/中/轻/其它未知)。 */
    public static class Composition {
        private final int total;
        private final int severe;
        private final int moderate;
        private final int mild;
        private final int other;

        public Composition(int total, int severe, int moderate, int mild, int other) {
            this.total = total;
            this.severe = severe;
            this.moderate = moderate;
            this.mild = mild;
            this.other = other;
        }

        public int getTotal() { return total; }
        public int getSevere() { return severe; }
        public int getModerate() { return moderate; }
        public int getMild() { return mild; }
        public int getOther() { return other; }
    }
}
