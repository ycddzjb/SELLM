package com.sellm.assessment;

import com.sellm.aigateway.AiGateway;
import com.sellm.aigateway.PromptRequest;
import com.sellm.assessment.dto.DomainScoreDto;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 评测结果自动分析:据各功能域(维度)得分 + 量表功能域内涵,经 AiGateway 生成结构化评测表现分析文本,
 * 供填入诊断"训练表现"框(可编辑)。AI 只产草案,人工把关。达标阈值沿用训练模块 0.8。
 * 量表元数据/得分不含儿童 PII;儿童姓名入屏蔽名单出网脱敏。
 */
@Service
public class AssessmentAnalysisService {

    private static final double PASS_RATE = 0.8;   // 达标阈值,与 StageEvalService 一致

    private final AiGateway aiGateway;

    public AssessmentAnalysisService(AiGateway aiGateway) {
        this.aiGateway = aiGateway;
    }

    /**
     * @param scaleName  量表名(供上下文)
     * @param childName  儿童姓名(脱敏屏蔽用)
     * @param domains    各功能域得分
     * @return 结构化评测表现分析文本(每功能域:表现水平/优势/不足)
     */
    public String analyze(String scaleName, String childName, List<DomainScoreDto> domains) {
        String name = (childName == null || childName.isBlank()) ? "该儿童" : childName;
        StringBuilder p = new StringBuilder();
        p.append("你是特殊教育评估分析专家。以下是").append(name).append("在量表【")
            .append(scaleName == null ? "" : scaleName).append("】各功能域的评测得分。\n");
        p.append("请逐个功能域分析其表现水平(达标率≥80%为达标)、优势与不足,输出结构化中文分析,供教师作为训练表现记录。\n\n");
        p.append("各功能域得分(得分/满分,达标率):\n");
        for (DomainScoreDto d : domains) {
            p.append("- ").append(d.getDimension()).append(": ")
                .append(fmt(d.getScore())).append("/").append(fmt(d.getMaxScore()))
                .append(" (").append(Math.round(d.getRate() * 100)).append("%")
                .append(d.getRate() >= PASS_RATE ? ",达标" : ",未达标").append(")\n");
        }
        p.append("\n要求:每个功能域一小段(功能域名 + 表现水平 + 优势/不足 + 简要干预提示);语言专业、具体、可作为训练表现记录直接使用。");

        return aiGateway.generate(new PromptRequest(p.toString(), List.of(name), List.of()));
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
