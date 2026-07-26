package com.sellm.common;

import java.util.ArrayList;
import java.util.List;

/**
 * 评估目的(选表方法学维度B):量表按临床用途分四类,对应「筛查→诊断→制定IEP/康复计划→疗效追踪」流程。
 * 一张量表可跨多个目的(如 CARS 既可筛查又可疗效追踪),故以逗号分隔 CSV 存储,镜像 {@link DisorderType}。
 */
public enum AssessmentPurpose {
    SCREENING("筛查"),      // 高敏感度,少漏诊
    DIAGNOSIS("诊断"),      // 高特异性,少误诊
    FUNCTIONAL("功能评估"), // 为制定干预方案服务
    EFFICACY("疗效");       // 对变化敏感,可重复施测

    private final String label;

    AssessmentPurpose(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 校验逗号分隔串里每个码都是合法枚举名;非法抛 IllegalArgumentException。空串/ null 视为合法(无目的)。 */
    public static void validateCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return;
        }
        for (String code : csv.split(",")) {
            String c = code.trim();
            if (c.isEmpty()) continue;
            AssessmentPurpose.valueOf(c); // 非法码抛 IllegalArgumentException
        }
    }

    /** 逗号串转枚举列表(忽略空白项);非法码抛异常。 */
    public static List<AssessmentPurpose> fromCsv(String csv) {
        List<AssessmentPurpose> list = new ArrayList<>();
        if (csv == null || csv.isBlank()) {
            return list;
        }
        for (String code : csv.split(",")) {
            String c = code.trim();
            if (!c.isEmpty()) {
                list.add(AssessmentPurpose.valueOf(c));
            }
        }
        return list;
    }
}
