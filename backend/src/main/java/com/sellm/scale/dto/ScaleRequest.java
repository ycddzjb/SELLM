package com.sellm.scale.dto;

import java.util.List;

/** 创建/更新量表请求(整体提交:头 + 题目 + 分段)。 */
public class ScaleRequest {
    private String scaleId;   // 创建时必填;更新时以路径 {scaleId} 为准
    private String name;
    private String version;
    private String disorderType;
    private String description;
    private String purpose;            // AssessmentPurpose CSV(可多值)
    private Integer ageMinMonths;
    private Integer ageMaxMonths;
    private String adminCost;          // LOW/MEDIUM/HIGH
    private Boolean hasLocalNorm;
    private String psychometricNotes;
    private List<ScaleItemDto> items;
    private List<ScoreBandDto> bands;

    public String getScaleId() { return scaleId; }
    public void setScaleId(String scaleId) { this.scaleId = scaleId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getDisorderType() { return disorderType; }
    public void setDisorderType(String disorderType) { this.disorderType = disorderType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public Integer getAgeMinMonths() { return ageMinMonths; }
    public void setAgeMinMonths(Integer ageMinMonths) { this.ageMinMonths = ageMinMonths; }
    public Integer getAgeMaxMonths() { return ageMaxMonths; }
    public void setAgeMaxMonths(Integer ageMaxMonths) { this.ageMaxMonths = ageMaxMonths; }
    public String getAdminCost() { return adminCost; }
    public void setAdminCost(String adminCost) { this.adminCost = adminCost; }
    public Boolean getHasLocalNorm() { return hasLocalNorm; }
    public void setHasLocalNorm(Boolean hasLocalNorm) { this.hasLocalNorm = hasLocalNorm; }
    public String getPsychometricNotes() { return psychometricNotes; }
    public void setPsychometricNotes(String psychometricNotes) { this.psychometricNotes = psychometricNotes; }
    public List<ScaleItemDto> getItems() { return items; }
    public void setItems(List<ScaleItemDto> items) { this.items = items; }
    public List<ScoreBandDto> getBands() { return bands; }
    public void setBands(List<ScoreBandDto> bands) { this.bands = bands; }
}
