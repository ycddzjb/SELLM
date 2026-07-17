package com.sellm.diagnosis;

import com.sellm.aigateway.AiGateway;
import com.sellm.aigateway.PromptRequest;
import com.sellm.child.Child;
import com.sellm.common.DisorderType;
import com.sellm.scale.Scale;
import com.sellm.scale.ScaleItem;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 施测方案生成:据量表各评估维度 + 该儿童档案(障碍特征/基本状态),生成一份结构化施测方案,
 * 供老师/康复师线下按方案对儿童逐项评估/诊断。AI 只产参考方案,不落库。
 * 出网走 AiGateway 强制脱敏(儿童姓名/机构入屏蔽名单)。
 */
@Service
public class AssessmentPlanService {

    private final AiGateway aiGateway;

    public AssessmentPlanService(AiGateway aiGateway) {
        this.aiGateway = aiGateway;
    }

    /**
     * @param scale      关联量表(取名称/障碍/目的/各维度)
     * @param child      儿童档案(取障碍类型/等级/基线概要等非 PII 摘要)
     * @param schoolName 机构名(脱敏屏蔽用)
     * @return 结构化施测方案文本(叙述,供线下逐项施测)
     */
    public String generatePlan(Scale scale, Child child, String schoolName) {
        String childName = (child.getName() == null || child.getName().isBlank()) ? "该儿童" : child.getName();
        StringBuilder p = new StringBuilder();
        p.append("你是特殊教育评估施测专家。请据以下量表的评估维度,结合该儿童的障碍特征与基本状态,");
        p.append("生成一份结构化、可操作的施测方案,供老师/康复师线下按方案对该儿童逐项评估/诊断。\n");
        p.append("量表: ").append(scale.getName());
        if (scale.getDisorderType() != null && !scale.getDisorderType().isBlank()) {
            p.append(" · 适用: ").append(disorderLabels(scale.getDisorderType()));
        }
        p.append("\n");
        Set<String> dims = new LinkedHashSet<>();
        if (scale.getItems() != null) {
            for (ScaleItem it : scale.getItems()) {
                if (it.getDimension() != null && !it.getDimension().isBlank()) dims.add(it.getDimension());
            }
        }
        if (!dims.isEmpty()) {
            p.append("需涵盖的评估维度: ").append(String.join("、", dims)).append("\n");
        }
        p.append("儿童: ").append(childName).append("(").append(schoolName == null ? "" : schoolName).append(")");
        if (child.getDisorderType() != null) p.append(" · 障碍类型: ").append(child.getDisorderType());
        if (child.getDisorderLevel() != null && !child.getDisorderLevel().isBlank())
            p.append(" · 等级: ").append(child.getDisorderLevel());
        p.append("\n");
        if (child.getBaselineSummary() != null && !child.getBaselineSummary().isBlank())
            p.append("基线概要: ").append(child.getBaselineSummary()).append("\n");
        if (child.getLastAssessmentBaseline() != null && !child.getLastAssessmentBaseline().isBlank())
            p.append("上次评估基线: ").append(child.getLastAssessmentBaseline()).append("\n");
        if (child.getInterventionProgress() != null && !child.getInterventionProgress().isBlank())
            p.append("干预进度: ").append(child.getInterventionProgress()).append("\n");
        p.append("\n要求:逐个评估维度输出——评估要点、操作方法(如何引导/呈现任务)、观察指标、评分提示(达标/未达标判断);");
        p.append("方案须贴合该儿童的障碍特征与当前水平,语言清晰可执行,供线下逐项施测。");

        return aiGateway.generate(new PromptRequest(
            p.toString(), List.of(childName), schoolName == null ? List.of() : List.of(schoolName)));
    }

    private String disorderLabels(String csv) {
        StringBuilder sb = new StringBuilder();
        for (DisorderType t : DisorderType.fromCsv(csv)) {
            if (sb.length() > 0) sb.append("、");
            sb.append(t.getLabel());
        }
        return sb.toString();
    }
}
