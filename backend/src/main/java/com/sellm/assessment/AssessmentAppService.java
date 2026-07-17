package com.sellm.assessment;

import com.sellm.child.Child;
import com.sellm.child.ChildRepository;
import com.sellm.common.BusinessException;
import com.sellm.common.ErrorCode;
import com.sellm.scale.*;
import com.sellm.security.AccessGuard;
import com.sellm.security.CurrentUser;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AssessmentAppService {

    private final ChildRepository childRepository;
    private final ScaleRepository scaleRepository;
    private final ScoringEngine scoringEngine;
    private final AssessmentRepository assessmentRepository;
    private final AssessmentAnalysisService analysisService;
    private final CurrentUser currentUser;
    private final AccessGuard accessGuard;

    public AssessmentAppService(ChildRepository childRepository, ScaleRepository scaleRepository,
                                ScoringEngine scoringEngine, AssessmentRepository assessmentRepository,
                                AssessmentAnalysisService analysisService,
                                CurrentUser currentUser, AccessGuard accessGuard) {
        this.childRepository = childRepository;
        this.scaleRepository = scaleRepository;
        this.scoringEngine = scoringEngine;
        this.assessmentRepository = assessmentRepository;
        this.analysisService = analysisService;
        this.currentUser = currentUser;
        this.accessGuard = accessGuard;
    }

    public Assessment submit(Long childId, String scaleId, List<Answer> answers) {
        Child child = childRepository.findById(childId);
        if (child == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "儿童档案不存在");
        }
        accessGuard.checkChildAccess(currentUser.require(), child);   // 行级权限:越权→403
        Scale scale = scaleRepository.findById(scaleId);
        if (scale == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "量表不存在");
        }
        AssessmentResult result = scoringEngine.score(scale, answers); // 校验失败抛 ScoringException(全局 advice 转 400)
        Assessment saved = assessmentRepository.save(new Assessment(null, childId, scaleId,
            result.getTotalScore(), result.getBandLabel(), result.getInterpretation()));
        // 写回"上次评估后的基线数据"(供训练方案按学生ID自动带出)
        child.setLastAssessmentBaseline(String.format("最近评估(%s):总分%.1f·%s;%s",
            scale.getName(), result.getTotalScore(), result.getBandLabel(),
            result.getInterpretation() == null ? "" : result.getInterpretation()));
        childRepository.update(child);
        return saved;
    }

    public List<Assessment> listByChild(Long childId) {
        Child child = childRepository.findById(childId);
        accessGuard.checkChildAccess(currentUser.require(), child); // child 为 null → canAccess false → 403
        return assessmentRepository.listByChild(childId);
    }

    /**
     * 按功能域(量表 item 的 dimension)聚合得分:纯 Java,不出网,不影响总分主链。
     * 供诊断评估「按功能域分析」用。无 dimension 的题归"综合"。
     */
    public List<com.sellm.assessment.dto.DomainScoreDto> computeDomainScores(String scaleId, List<Answer> answers) {
        Scale scale = scaleRepository.findById(scaleId);
        if (scale == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "量表不存在");
        }
        java.util.Map<String, Double> scoreByItem = new java.util.HashMap<>();
        if (answers != null) {
            for (Answer a : answers) scoreByItem.put(a.getItemId(), a.getScore());
        }
        // dimension → [得分和, 满分和],保序
        java.util.Map<String, double[]> agg = new java.util.LinkedHashMap<>();
        for (ScaleItem it : scale.getItems()) {
            String dim = (it.getDimension() == null || it.getDimension().isBlank()) ? "综合" : it.getDimension();
            double[] sum = agg.computeIfAbsent(dim, k -> new double[2]);
            Double s = scoreByItem.get(it.getItemId());
            sum[0] += (s == null ? 0 : s);
            sum[1] += it.getMaxScore() <= 0 ? 4 : it.getMaxScore();
        }
        List<com.sellm.assessment.dto.DomainScoreDto> out = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, double[]> e : agg.entrySet()) {
            double score = e.getValue()[0], max = e.getValue()[1];
            double rate = max > 0 ? score / max : 0;
            out.add(new com.sellm.assessment.dto.DomainScoreDto(e.getKey(), score, max, rate));
        }
        return out;
    }

    /**
     * 据评测答案自动分析各功能域表现,生成可填入"训练表现"的结构化文本。
     * 行级权限校验;分维度聚合(纯 Java)+ 分析文本生成(AiGateway 出网脱敏)。
     */
    public String analyzePerformance(Long childId, String scaleId, List<Answer> answers) {
        Child child = childRepository.findById(childId);
        if (child == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "儿童档案不存在");
        }
        accessGuard.checkChildAccess(currentUser.require(), child);   // 越权→403
        Scale scale = scaleRepository.findById(scaleId);
        if (scale == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "量表不存在");
        }
        List<com.sellm.assessment.dto.DomainScoreDto> domains = computeDomainScores(scaleId, answers);
        return analysisService.analyze(scale.getName(), child.getName(), domains);
    }
}
