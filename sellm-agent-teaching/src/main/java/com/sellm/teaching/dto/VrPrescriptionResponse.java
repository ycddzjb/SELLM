package com.sellm.teaching.dto;

import com.sellm.teaching.VrPrescription;

public class VrPrescriptionResponse {
    private Long id;
    private Long childId;
    private String disorderType;
    private String trainGoal;
    private String sceneId;
    private String sessionPlan;
    private String sensoryParams;
    private String aiDraft;
    private String status;

    public static VrPrescriptionResponse of(VrPrescription p) {
        VrPrescriptionResponse r = new VrPrescriptionResponse();
        r.id = p.getId();
        r.childId = p.getChildId();
        r.disorderType = p.getDisorderType();
        r.trainGoal = p.getTrainGoal();
        r.sceneId = p.getSceneId();
        r.sessionPlan = p.getSessionPlan();
        r.sensoryParams = p.getSensoryParams();
        r.aiDraft = p.getAiDraft();
        r.status = p.getStatus();
        return r;
    }

    public Long getId() { return id; }
    public Long getChildId() { return childId; }
    public String getDisorderType() { return disorderType; }
    public String getTrainGoal() { return trainGoal; }
    public String getSceneId() { return sceneId; }
    public String getSessionPlan() { return sessionPlan; }
    public String getSensoryParams() { return sensoryParams; }
    public String getAiDraft() { return aiDraft; }
    public String getStatus() { return status; }
}
