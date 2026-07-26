package com.sellm.common;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class AssessmentPurposeTest {

    @Test
    void 四个目的齐全且有中文标签() {
        assertThat(AssessmentPurpose.values()).hasSize(4);
        assertThat(AssessmentPurpose.SCREENING.getLabel()).isEqualTo("筛查");
        assertThat(AssessmentPurpose.DIAGNOSIS.getLabel()).isEqualTo("诊断");
        assertThat(AssessmentPurpose.FUNCTIONAL.getLabel()).isEqualTo("功能评估");
        assertThat(AssessmentPurpose.EFFICACY.getLabel()).isEqualTo("疗效");
    }

    @Test
    void 合法逗号串校验通过() {
        AssessmentPurpose.validateCsv("SCREENING,EFFICACY");
        AssessmentPurpose.validateCsv("");
        AssessmentPurpose.validateCsv(null);
    }

    @Test
    void 非法码校验抛异常() {
        assertThatThrownBy(() -> AssessmentPurpose.validateCsv("SCREENING,NOPE"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 逗号串转列表() {
        assertThat(AssessmentPurpose.fromCsv("SCREENING,EFFICACY"))
            .containsExactly(AssessmentPurpose.SCREENING, AssessmentPurpose.EFFICACY);
        assertThat(AssessmentPurpose.fromCsv(" DIAGNOSIS , FUNCTIONAL "))
            .containsExactly(AssessmentPurpose.DIAGNOSIS, AssessmentPurpose.FUNCTIONAL);
        assertThat(AssessmentPurpose.fromCsv("")).isEmpty();
    }
}
