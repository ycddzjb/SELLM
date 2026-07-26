package com.sellm.teaching;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellm.agentcommon.SmartLayerException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LessonPlanDeleteOptimizeTest {

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",
            () -> "jdbc:h2:mem:lp_del_opt_db;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StubSmartLayerClient stub;

    @TestConfiguration
    static class Stubs {
        @Bean @Primary StubSmartLayerClient stubSmartLayerClient() { return new StubSmartLayerClient(); }
    }

    static class StubSmartLayerClient implements SmartLayerClient {
        volatile boolean throwError = false;
        volatile String lastTask;
        volatile String lastContent;
        @Override public String generate(String task, String iepContentOrPlan, String disorderType,
                                         String scene, String mode) {
            if (throwError) throw new SmartLayerException("down");
            lastTask = task; lastContent = iepContentOrPlan;
            return "[AI 优化] " + task + " 文本";
        }
        @Override public com.sellm.teaching.dto.TeachingGenerateResponse generateContent(String contentType, String requirement, String optionsJson) {
            var resp = new com.sellm.teaching.dto.TeachingGenerateResponse();
            resp.setContent("[AI] " + contentType);
            return resp;
        }
    }

    private Long createPlan(long userId) throws Exception {
        var res = mvc.perform(post("/api/teaching/lesson-plans")
                .header("X-User-Id", String.valueOf(userId)).contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "scene", "SCHOOL", "mode", "ONE_ON_ONE", "disorderType", "ASD",
                    "iepContent", "长期目标:共同注意"))))
            .andExpect(status().isOk()).andReturn();
        return json.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    // <!-- CASES -->

    @Test
    void 老师软删自己教案后列表不见且get404() throws Exception {
        Long id = createPlan(5L);
        // 删除(非超管→软删)
        mvc.perform(delete("/api/teaching/lesson-plans/" + id).header("X-User-Id", "5"))
            .andExpect(status().isOk());
        // 自己列表不再含
        mvc.perform(get("/api/teaching/lesson-plans").header("X-User-Id", "5"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[?(@.id == " + id + ")]").isEmpty());
        // get 软删后 404(NOT_FOUND)
        mvc.perform(get("/api/teaching/lesson-plans/" + id).header("X-User-Id", "5"))
            .andExpect(status().isNotFound());
    }

    @Test
    void 删他人教案403() throws Exception {
        Long id = createPlan(5L);
        mvc.perform(delete("/api/teaching/lesson-plans/" + id).header("X-User-Id", "9"))
            .andExpect(status().isForbidden());
    }

    @Test
    void 超管硬删全平台任一教案() throws Exception {
        Long id = createPlan(5L);  // 老师5的教案
        // 超管(X-User-Role=SUPER_ADMIN)删别人的 → 硬删,放行
        mvc.perform(delete("/api/teaching/lesson-plans/" + id)
                .header("X-User-Id", "1").header("X-User-Role", "SUPER_ADMIN"))
            .andExpect(status().isOk());
        // 原主人也查不到(NOT_FOUND)
        mvc.perform(get("/api/teaching/lesson-plans/" + id).header("X-User-Id", "5"))
            .andExpect(status().isNotFound());
    }

    @Test
    void 超管查全平台教案_非超管403() throws Exception {
        createPlan(5L);
        createPlan(7L);
        // 超管 /all 看到全部
        mvc.perform(get("/api/teaching/lesson-plans/all")
                .header("X-User-Id", "1").header("X-User-Role", "SUPER_ADMIN"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));
        // 非超管 /all → 403
        mvc.perform(get("/api/teaching/lesson-plans/all").header("X-User-Id", "5").header("X-User-Role", "TEACHER"))
            .andExpect(status().isForbidden());
    }

    @Test
    void 上传初稿优化落库DRAFT并调optimize_lesson() throws Exception {
        stub.throwError = false;
        mvc.perform(post("/api/teaching/lesson-plans/optimize")
                .header("X-User-Id", "5").contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "scene", "SCHOOL", "mode", "ONE_ON_ONE", "disorderType", "ASD",
                    "draftContent", "我的教案初稿:先点名再做手指操"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.content").value("[AI 优化] optimize_lesson 文本"));
        org.assertj.core.api.Assertions.assertThat(stub.lastTask).isEqualTo("optimize_lesson");
        org.assertj.core.api.Assertions.assertThat(stub.lastContent).contains("手指操");
    }

    @Test
    void 优化空初稿400() throws Exception {
        mvc.perform(post("/api/teaching/lesson-plans/optimize")
                .header("X-User-Id", "5").contentType("application/json")
                .content(json.writeValueAsString(Map.of("scene", "HOME", "mode", "GROUP", "disorderType", "ASD"))))
            .andExpect(status().isBadRequest());
    }
}
