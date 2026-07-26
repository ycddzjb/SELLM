package com.sellm.assessment.dto;

import java.util.List;

public class AssessmentResponse {
    private final Long id;
    private final double totalScore;
    private final String bandLabel;
    private final String interpretation;
    private final List<DomainScoreDto> domainScores;   // 按功能域聚合得分(可空,附加信息)

    public AssessmentResponse(Long id, double totalScore, String bandLabel, String interpretation) {
        this(id, totalScore, bandLabel, interpretation, null);
    }

    public AssessmentResponse(Long id, double totalScore, String bandLabel, String interpretation,
                              List<DomainScoreDto> domainScores) {
        this.id = id;
        this.totalScore = totalScore;
        this.bandLabel = bandLabel;
        this.interpretation = interpretation;
        this.domainScores = domainScores;
    }

    public Long getId() { return id; }
    public double getTotalScore() { return totalScore; }
    public String getBandLabel() { return bandLabel; }
    public String getInterpretation() { return interpretation; }
    public List<DomainScoreDto> getDomainScores() { return domainScores; }
}
