package com.sellm.scale;

import java.util.List;

public class Scale {
    private final String scaleId;
    private final String name;     // 如 CARS
    private final String version;
    private final String disorderType; // 障碍品类(对应 DisorderType 枚举名 CSV),可为 null
    private final String description;  // 量表简介,可为 null
    // 选表方法学维度(均可为 null,表示未标注)
    private final String purpose;         // AssessmentPurpose 枚举名 CSV(可多值)
    private final Integer ageMinMonths;   // 适用最小月龄(含),null=不限
    private final Integer ageMaxMonths;   // 适用最大月龄(含),null=不限
    private final String adminCost;       // 施测成本 LOW/MEDIUM/HIGH
    private final Boolean hasLocalNorm;   // 是否有本土常模
    private final String psychometricNotes; // 信效度/常模说明
    private final List<ScaleItem> items;
    private final ScoringRule scoringRule; // 可为 null,表示规则缺失

    public Scale(String scaleId, String name, String version,
                 List<ScaleItem> items, ScoringRule scoringRule) {
        this(scaleId, name, version, null, null, items, scoringRule);
    }

    public Scale(String scaleId, String name, String version,
                 String disorderType, String description,
                 List<ScaleItem> items, ScoringRule scoringRule) {
        this(scaleId, name, version, disorderType, description,
            null, null, null, null, null, null, items, scoringRule);
    }

    public Scale(String scaleId, String name, String version,
                 String disorderType, String description,
                 String purpose, Integer ageMinMonths, Integer ageMaxMonths,
                 String adminCost, Boolean hasLocalNorm, String psychometricNotes,
                 List<ScaleItem> items, ScoringRule scoringRule) {
        this.scaleId = scaleId;
        this.name = name;
        this.version = version;
        this.disorderType = disorderType;
        this.description = description;
        this.purpose = purpose;
        this.ageMinMonths = ageMinMonths;
        this.ageMaxMonths = ageMaxMonths;
        this.adminCost = adminCost;
        this.hasLocalNorm = hasLocalNorm;
        this.psychometricNotes = psychometricNotes;
        this.items = items;
        this.scoringRule = scoringRule;
    }

    public String getScaleId() { return scaleId; }
    public String getName() { return name; }
    public String getVersion() { return version; }
    public String getDisorderType() { return disorderType; }
    public String getDescription() { return description; }
    public String getPurpose() { return purpose; }
    public Integer getAgeMinMonths() { return ageMinMonths; }
    public Integer getAgeMaxMonths() { return ageMaxMonths; }
    public String getAdminCost() { return adminCost; }
    public Boolean getHasLocalNorm() { return hasLocalNorm; }
    public String getPsychometricNotes() { return psychometricNotes; }
    public List<ScaleItem> getItems() { return items; }
    public ScoringRule getScoringRule() { return scoringRule; }
}
