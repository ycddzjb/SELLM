package com.sellm.teaching;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellm.agentcommon.SmartLayerException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 功能2:上传初稿+修改意见→AI优化→落库 FINALIZED 归档。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ContentOptimizeApiTest {

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",
            () -> "jdbc:h2:mem:content_optimize_db;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StubClient stub;

    @TestConfiguration
    static class Cfg {
        @Bean @Primary StubClient stubClient() { return new StubClient(); }
    }

    static class StubClient implements SmartLayerClient {
        final AtomicReference<String> lastDraft = new AtomicReference<>();
        final AtomicReference<String> lastAdvice = new AtomicReference<>();
        volatile boolean throwError = false;
        @Override public String generate(String t, String c, String d, String s, String m) { return "x"; }
        @Override public com.sellm.teaching.dto.TeachingGenerateResponse generateContent(String ct, String req, String opts) {
            var resp = new com.sellm.teaching.dto.TeachingGenerateResponse();
            resp.setContent("[AI] " + ct);
            return resp;
        }
        @Override public String optimizeContent(String ct, String draft, String advice, String opts) {
            if (throwError) throw new SmartLayerException("down");
            lastDraft.set(draft); lastAdvice.set(advice);
            return "[AI优化] " + ct + " 成稿";
        }
    }

    @Test
    void 优化初稿即落库FINALIZED并传修改意见() throws Exception {
        stub.throwError = false;
        var res = mvc.perform(post("/api/teaching/contents/optimize")
                .header("X-User-Id", "5").contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "contentType", "LESSON", "title", "我的教案",
                    "requirement", "初稿:先点名再做手指操",
                    "advice", "增加感统训练目标", "options", Map.of()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("FINALIZED"))
            .andExpect(jsonPath("$.data.content").value("[AI优化] LESSON 成稿"))
            .andReturn();
        long id = json.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();
        // 修改意见已传给智能层
        org.assertj.core.api.Assertions.assertThat(stub.lastAdvice.get()).contains("感统");
        org.assertj.core.api.Assertions.assertThat(stub.lastDraft.get()).contains("手指操");
        // 已落库:出现在本人列表(FINALIZED)
        mvc.perform(get("/api/teaching/contents?type=LESSON").header("X-User-Id", "5"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[?(@.id == " + id + ")]").isNotEmpty());
    }

    @Test
    void 空初稿400() throws Exception {
        mvc.perform(post("/api/teaching/contents/optimize")
                .header("X-User-Id", "5").contentType("application/json")
                .content(json.writeValueAsString(Map.of("contentType", "LESSON", "title", "t", "options", Map.of()))))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 无修改意见也可优化() throws Exception {
        stub.throwError = false;
        mvc.perform(post("/api/teaching/contents/optimize")
                .header("X-User-Id", "6").contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "contentType", "LESSON", "title", "无意见教案",
                    "requirement", "初稿内容", "options", Map.of()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("FINALIZED"));
    }
}
