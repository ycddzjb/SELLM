package com.sellm.assessment.dto;

/** 按功能域(量表 dimension)聚合的得分:得分和/满分和/达标率。附加信息,不影响总分主链。 */
public class DomainScoreDto {
    private final String dimension;
    private final double score;
    private final double maxScore;
    private final double rate;      // score / maxScore,0~1;maxScore=0 时为 0

    public DomainScoreDto(String dimension, double score, double maxScore, double rate) {
        this.dimension = dimension;
        this.score = score;
        this.maxScore = maxScore;
        this.rate = rate;
    }

    public String getDimension() { return dimension; }
    public double getScore() { return score; }
    public double getMaxScore() { return maxScore; }
    public double getRate() { return rate; }
}
