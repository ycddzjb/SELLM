package com.sellm.child.dto;

/**
 * 儿童脱敏画像 —— 跨服务(供 teaching/aids 等 Agent 取上下文)的**唯一**合法出参。
 *
 * <p>隐私红线:**不含**明文姓名、监护人、机构等可定位 PII。仅含障碍类型 + 已脱敏的业务概要
 * (基线/年度IEP/月度目标/干预进度,自由文本经 Anonymizer 用本档案姓名擦洗为 [儿童N] 占位)。
 * 占位标识 {@code subjectRef} 形如 {@code [儿童123]},供下游引用而不泄露身份。
 *
 * <p>明文还原永不出 assessment 服务。见迁移设计 2026-06-28-assessment-agent-platform-integration 接缝 C。
 */
public class ChildAnonProfileResponse {
    private final String subjectRef;          // 占位标识,如 [儿童123]
    private final String disorderType;        // 障碍类型(非 PII)
    private final String disorderLevel;       // 障碍等级(非 PII)
    private final String baselineSummary;     // 已脱敏
    private final String annualIepSummary;    // 已脱敏
    private final String monthlyGoal;         // 已脱敏
    private final String interventionProgress;// 已脱敏
    private final String dimensions;          // 已脱敏:最新诊断结构化维度 JSON(能力等级|障碍|缺陷)

    public ChildAnonProfileResponse(String subjectRef, String disorderType, String disorderLevel,
                                    String baselineSummary, String annualIepSummary,
                                    String monthlyGoal, String interventionProgress,
                                    String dimensions) {
        this.subjectRef = subjectRef;
        this.disorderType = disorderType;
        this.disorderLevel = disorderLevel;
        this.baselineSummary = baselineSummary;
        this.annualIepSummary = annualIepSummary;
        this.monthlyGoal = monthlyGoal;
        this.interventionProgress = interventionProgress;
        this.dimensions = dimensions;
    }

    public String getSubjectRef() { return subjectRef; }
    public String getDisorderType() { return disorderType; }
    public String getDisorderLevel() { return disorderLevel; }
    public String getBaselineSummary() { return baselineSummary; }
    public String getAnnualIepSummary() { return annualIepSummary; }
    public String getMonthlyGoal() { return monthlyGoal; }
    public String getInterventionProgress() { return interventionProgress; }
    public String getDimensions() { return dimensions; }
}
