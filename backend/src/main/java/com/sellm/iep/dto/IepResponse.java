package com.sellm.iep.dto;

public class IepResponse {
    private final Long id;
    private final String draft;
    private final String finalizedContent;
    private final String status;
    private final Long childId;
    private final Long diagnosisId;
    private final Long reportId;
    private final Long cycleId;

    public IepResponse(Long id, String draft, String finalizedContent, String status) {
        this(id, draft, finalizedContent, status, null, null, null, null);
    }

    public IepResponse(Long id, String draft, String finalizedContent, String status,
                       Long childId, Long diagnosisId, Long reportId, Long cycleId) {
        this.id = id;
        this.draft = draft;
        this.finalizedContent = finalizedContent;
        this.status = status;
        this.childId = childId;
        this.diagnosisId = diagnosisId;
        this.reportId = reportId;
        this.cycleId = cycleId;
    }

    public Long getId() { return id; }
    public String getDraft() { return draft; }
    public String getFinalizedContent() { return finalizedContent; }
    public String getStatus() { return status; }
    public Long getChildId() { return childId; }
    public Long getDiagnosisId() { return diagnosisId; }
    public Long getReportId() { return reportId; }
    public Long getCycleId() { return cycleId; }
}
