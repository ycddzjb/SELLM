package com.sellm.clazz.dto;

/** 名册中的学生行(班级管理页,管理员视角可见真实姓名)。 */
public class RosterStudentResponse {
    private final Long childId;
    private final String name;
    private final String disorderType;
    private final String disorderLevel;

    public RosterStudentResponse(Long childId, String name, String disorderType, String disorderLevel) {
        this.childId = childId;
        this.name = name;
        this.disorderType = disorderType;
        this.disorderLevel = disorderLevel;
    }

    public Long getChildId() { return childId; }
    public String getName() { return name; }
    public String getDisorderType() { return disorderType; }
    public String getDisorderLevel() { return disorderLevel; }
}
