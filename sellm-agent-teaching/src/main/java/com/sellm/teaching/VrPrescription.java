package com.sellm.teaching;

import java.time.LocalDateTime;

public class VrPrescription {
    private Long id;
    private Long childId;
    private String disorderType;
    private String trainGoal;
    private String sceneId;
    private String sessionPlan;
    private String sensoryParams;
    private String aiDraft;
    private String status;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private boolean deleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getChildId() { return childId; }
    public void setChildId(Long childId) { this.childId = childId; }
    public String getDisorderType() { return disorderType; }
    public void setDisorderType(String disorderType) { this.disorderType = disorderType; }
    public String getTrainGoal() { return trainGoal; }
    public void setTrainGoal(String trainGoal) { this.trainGoal = trainGoal; }
    public String getSceneId() { return sceneId; }
    public void setSceneId(String sceneId) { this.sceneId = sceneId; }
    public String getSessionPlan() { return sessionPlan; }
    public void setSessionPlan(String sessionPlan) { this.sessionPlan = sessionPlan; }
    public String getSensoryParams() { return sensoryParams; }
    public void setSensoryParams(String sensoryParams) { this.sensoryParams = sensoryParams; }
    public String getAiDraft() { return aiDraft; }
    public void setAiDraft(String aiDraft) { this.aiDraft = aiDraft; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }
}
