package com.sellm.child;

import com.sellm.anonymizer.Anonymizer;
import com.sellm.child.dto.ChildAnonProfileResponse;
import com.sellm.diagnosis.Diagnosis;
import com.sellm.diagnosis.DiagnosisRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 儿童脱敏画像装配 —— 跨服务出参的唯一装配点,集中承载脱敏红线,禁止在别处复制。
 *
 * <p>用本档案姓名擦洗各自由文本(同时擦电话/证件/邮箱正则),任一字段残留 PII 则
 * Anonymizer 抛 AnonymizationException 硬阻断,不出网。障碍类型/等级为非 PII 直出。
 */
@Service
public class ChildAnonProfileService {

    private final Anonymizer anonymizer;
    private final DiagnosisRepository diagnosisRepository;

    public ChildAnonProfileService(Anonymizer anonymizer, DiagnosisRepository diagnosisRepository) {
        this.anonymizer = anonymizer;
        this.diagnosisRepository = diagnosisRepository;
    }

    public ChildAnonProfileResponse build(Child c) {
        String name = c.getName();
        List<String> names = (name == null || name.isBlank()) ? List.of() : List.of(name);
        // 最新诊断的结构化维度(listByChild 按 id DESC);无则空
        String dims = null;
        List<Diagnosis> ds = diagnosisRepository.listByChild(c.getId());
        if (ds != null && !ds.isEmpty()) {
            dims = ds.get(0).getDimensions();
        }
        return new ChildAnonProfileResponse(
            "[儿童" + c.getId() + "]",
            c.getDisorderType(),
            c.getDisorderLevel(),
            scrub(c.getBaselineSummary(), names),
            scrub(c.getAnnualIepSummary(), names),
            scrub(c.getMonthlyGoal(), names),
            scrub(c.getInterventionProgress(), names),
            scrub(dims, names));
    }

    /** 对单个自由文本字段脱敏(空值直接返回);残留 PII 抛 AnonymizationException 硬阻断。 */
    private String scrub(String text, List<String> names) {
        if (text == null || text.isBlank()) {
            return text;
        }
        return anonymizer.anonymize(text, names, List.of()).getAnonymizedText();
    }
}
