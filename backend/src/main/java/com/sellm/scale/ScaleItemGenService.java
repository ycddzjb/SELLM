package com.sellm.scale;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellm.aigateway.AiGateway;
import com.sellm.aigateway.PromptRequest;
import com.sellm.common.AssessmentPurpose;
import com.sellm.common.BusinessException;
import com.sellm.common.DisorderType;
import com.sellm.common.ErrorCode;
import com.sellm.scale.dto.GeneratedItemsResult;
import com.sellm.scale.dto.ScaleItemDto;
import com.sellm.scale.dto.ScoreBandDto;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 量表题目 AI 生成:据量表元数据(名称/障碍类型/评估目的/维度/适用月龄)生成测试题目草案。
 * AI 只产草案,不落库;超管前端确认后走 PUT /api/scales/{id} 保存。
 * 量表元数据不含儿童 PII,出网仍走 AiGateway(强制脱敏,传空屏蔽名单)。
 */
@Service
public class ScaleItemGenService {

    private final AiGateway aiGateway;
    private final ObjectMapper json = new ObjectMapper();

    public ScaleItemGenService(AiGateway aiGateway) {
        this.aiGateway = aiGateway;
    }

    /**
     * @param scale      目标量表(取名称/障碍/目的/维度作 prompt)
     * @param count      题目数量(1..50)
     * @param dimensions 可选:覆盖维度清单;为空则用量表现有题目的维度
     * @return 题目草案(itemId/sortOrder 后端生成,stem/dimension/maxScore 来自 AI)
     */
    public List<ScaleItemDto> generateItems(Scale scale, int count, List<String> dimensions) {
        if (count < 1 || count > 50) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "题目数量须在 1..50 之间");
        }
        List<String> dims = (dimensions != null && !dimensions.isEmpty())
            ? dimensions : existingDimensions(scale);

        String prompt = buildPrompt(scale, count, dims);
        String result = aiGateway.generate(new PromptRequest(prompt, List.of(), List.of()));
        List<ScaleItemDto> parsed = parseItems(result);
        // AI 未返回合法 JSON(如 mock 模型或格式不符):兜底按维度生成占位题目骨架,供老师编辑,不阻断流程
        return parsed.isEmpty() ? placeholderItems(scale, count, dims) : parsed;
    }

    /** 兜底占位题目:按维度轮流铺满 count 道,题干为可编辑占位,供老师改写。 */
    private List<ScaleItemDto> placeholderItems(Scale scale, int count, List<String> dims) {
        List<String> ds = (dims != null && !dims.isEmpty()) ? dims : List.of("综合");
        List<ScaleItemDto> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String dim = ds.get(i % ds.size());
            out.add(new ScaleItemDto("q" + (i + 1),
                "【待编辑】" + dim + "维度评估题 " + (i + 1), dim, i + 1, 4));
        }
        return out;
    }

    /**
     * 生成题目草案 + 默认分段(供计分)。题目落库后需 score_band 才能计分,
     * 故按 满分(各题 maxScore 之和)自动切 3 档默认分段,超管可编辑。
     */
    public GeneratedItemsResult generateItemsWithBands(Scale scale, int count, List<String> dimensions) {
        List<ScaleItemDto> items = generateItems(scale, count, dimensions);
        // 量表已有分段则沿用(不覆盖专业配置);否则按满分自动切默认档
        List<ScoreBandDto> bands = (scale.getScoringRule() != null && !scale.getScoringRule().getBands().isEmpty())
            ? existingBands(scale) : defaultBands(items);
        return new GeneratedItemsResult(items, bands);
    }

    /** 按满分自动切 3 档(含边界,区间连续无缝):0~40% 正常 / 41%~70% 临界 / 71%~100% 需关注。 */
    private List<ScoreBandDto> defaultBands(List<ScaleItemDto> items) {
        double max = 0;
        for (ScaleItemDto it : items) max += it.getMaxScore() <= 0 ? 4 : it.getMaxScore();
        long full = Math.round(max);
        long b1 = Math.round(full * 0.4);       // 正常上界
        long b2 = Math.round(full * 0.7);        // 临界上界
        if (b2 <= b1) b2 = b1 + 1;
        if (b2 > full) b2 = full;
        List<ScoreBandDto> bands = new ArrayList<>();
        bands.add(new ScoreBandDto(0, b1, "正常", "各维度表现基本正常,建议常规追踪。"));
        bands.add(new ScoreBandDto(b1 + 1, b2, "临界", "部分维度需关注,建议进一步观察评估。"));
        bands.add(new ScoreBandDto(b2 + 1, full, "需关注", "多维度存在明显困难,建议制定针对性干预。"));
        return bands;
    }

    private List<ScoreBandDto> existingBands(Scale scale) {
        List<ScoreBandDto> out = new ArrayList<>();
        for (ScoreBand b : scale.getScoringRule().getBands()) {
            out.add(new ScoreBandDto(b.getLower(), b.getUpper(), b.getLabel(), b.getInterpretation()));
        }
        return out;
    }

    private String buildPrompt(Scale scale, int count, List<String> dims) {
        StringBuilder p = new StringBuilder();
        p.append("你是特殊教育评估量表编制专家。请为以下量表编写 ").append(count).append(" 道评估题目。\n");
        p.append("量表名称: ").append(scale.getName()).append("\n");
        if (scale.getDisorderType() != null && !scale.getDisorderType().isBlank()) {
            p.append("适用障碍类型: ").append(disorderLabels(scale.getDisorderType())).append("\n");
        }
        if (scale.getPurpose() != null && !scale.getPurpose().isBlank()) {
            p.append("评估目的: ").append(purposeLabels(scale.getPurpose())).append("\n");
        }
        if (scale.getAgeMinMonths() != null || scale.getAgeMaxMonths() != null) {
            p.append("适用月龄: ").append(scale.getAgeMinMonths() == null ? "不限" : scale.getAgeMinMonths())
                .append(" ~ ").append(scale.getAgeMaxMonths() == null ? "不限" : scale.getAgeMaxMonths()).append(" 月\n");
        }
        if (scale.getDescription() != null && !scale.getDescription().isBlank()) {
            p.append("量表简介: ").append(scale.getDescription()).append("\n");
        }
        if (scale.getPsychometricNotes() != null && !scale.getPsychometricNotes().isBlank()) {
            p.append("评估领域内涵参考(据此理解各领域评估什么): ").append(scale.getPsychometricNotes()).append("\n");
        }
        if (!dims.isEmpty()) {
            p.append("需覆盖的评估维度: ").append(String.join("、", dims)).append(",题目应尽量均衡分布到各维度。\n");
        }
        p.append("要求:每题给出题干(stem)、所属维度(dimension)、该题最高分(maxScore,整数,通常 4)。\n");
        p.append("题目须为你原创编写、贴合上述各领域内涵与目标人群,专业、具体、可施测;");
        p.append("不得复制任何已出版量表的原题,只借鉴其公开的领域框架。\n");
        p.append("严格只输出 JSON 数组,不要额外文字,格式:");
        p.append("[{\"stem\":\"题干\",\"dimension\":\"维度\",\"maxScore\":4}]\n");
        p.append("共 ").append(count).append(" 个元素。");
        return p.toString();
    }

    /** 容错解析:抽取首个 [ 到末个 ] 的子串再解析;解析不出题目返回空 list(由调用方兜底,不抛错)。 */
    List<ScaleItemDto> parseItems(String result) {
        List<ScaleItemDto> out = new ArrayList<>();
        if (result != null) {
            int s = result.indexOf('['), e = result.lastIndexOf(']');
            if (s >= 0 && e > s) {
                try {
                    JsonNode arr = json.readTree(result.substring(s, e + 1));
                    if (arr.isArray()) {
                        int order = 1;
                        for (JsonNode n : arr) {
                            String stem = n.path("stem").asText("").trim();
                            if (stem.isEmpty()) continue;
                            String dimension = n.path("dimension").asText("").trim();
                            double maxScore = n.path("maxScore").asDouble(4);
                            if (maxScore <= 0) maxScore = 4;
                            out.add(new ScaleItemDto("q" + order, stem, dimension, order, maxScore));
                            order++;
                        }
                    }
                } catch (Exception ignore) { /* 返回空 list,调用方兜底 */ }
            }
        }
        return out;
    }

    private List<String> existingDimensions(Scale scale) {
        List<String> dims = new ArrayList<>();
        if (scale.getItems() != null) {
            for (ScaleItem it : scale.getItems()) {
                String d = it.getDimension();
                if (d != null && !d.isBlank() && !dims.contains(d)) dims.add(d);
            }
        }
        return dims;
    }

    private String disorderLabels(String csv) {
        List<String> labels = new ArrayList<>();
        for (DisorderType t : DisorderType.fromCsv(csv)) labels.add(t.getLabel());
        return String.join("、", labels);
    }

    private String purposeLabels(String csv) {
        List<String> labels = new ArrayList<>();
        for (AssessmentPurpose pp : AssessmentPurpose.fromCsv(csv)) labels.add(pp.getLabel());
        return String.join("、", labels);
    }
}
