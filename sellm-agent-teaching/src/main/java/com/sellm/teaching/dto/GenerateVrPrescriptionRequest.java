package com.sellm.teaching.dto;

/** 生成 VR 训练处方草案入参。anonProfile 为脱敏画像(不含姓名/身份),出网只见脱敏文本。 */
public class GenerateVrPrescriptionRequest {
    private Long childId;
    private String disorderType;   // ASD/智力障碍
    private String trainGoal;      // 社交沟通/生活技能
    private String sceneId;        // 可选
    private String anonProfile;    // 可选:脱敏画像文本

    public Long getChildId() { return childId; }
    public void setChildId(Long childId) { this.childId = childId; }
    public String getDisorderType() { return disorderType; }
    public void setDisorderType(String disorderType) { this.disorderType = disorderType; }
    public String getTrainGoal() { return trainGoal; }
    public void setTrainGoal(String trainGoal) { this.trainGoal = trainGoal; }
    public String getSceneId() { return sceneId; }
    public void setSceneId(String sceneId) { this.sceneId = sceneId; }
    public String getAnonProfile() { return anonProfile; }
    public void setAnonProfile(String anonProfile) { this.anonProfile = anonProfile; }
}
