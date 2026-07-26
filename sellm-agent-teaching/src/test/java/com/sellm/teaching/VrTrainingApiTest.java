package com.sellm.teaching;

import com.fasterxml.jackson.databind.ObjectMapper;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** VR 交互训练:生成草案不落库 / 定稿+行级 / 回传加密往返 / 软删。SmartLayerClient 用 stub。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VrTrainingApiTest {

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",
            () -> "jdbc:h2:mem:vr_db;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @TestConfiguration
    static class Cfg {
        @Bean @Primary StubClient stubClient() { return new StubClient(); }
    }

    static class StubClient implements SmartLayerClient {
        @Override public String generate(String t, String c, String d, String s, String m) { return "x"; }
        @Override public com.sellm.teaching.dto.TeachingGenerateResponse generateContent(String ct, String req, String opts) {
            var resp = new com.sellm.teaching.dto.TeachingGenerateResponse();
            resp.setContent("[VR处方草案] " + req);
            return resp;
        }
    }

    @Test
    void 生成处方草案不落库() throws Exception {
        mvc.perform(post("/api/teaching/vr/prescriptions/generate")
                .header("X-User-Id", "1").contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "childId", 7, "disorderType", "ASD", "trainGoal", "社交沟通", "sceneId", "greeting"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.id").doesNotExist())
            .andExpect(jsonPath("$.data.aiDraft").isNotEmpty());
    }

    @Test
    void 定稿保存并行级隔离() throws Exception {
        // 用户1 保存
        String body = mvc.perform(post("/api/teaching/vr/prescriptions")
                .header("X-User-Id", "1").contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "childId", 8, "disorderType", "ASD", "trainGoal", "社交沟通", "status", "FINAL"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.id").isNumber())
            .andReturn().getResponse().getContentAsString();
        // 用户1 能列到
        mvc.perform(get("/api/teaching/vr/prescriptions").header("X-User-Id", "1").param("childId", "8"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[0].childId").value(8));
        // 用户999 列不到(行级)
        mvc.perform(get("/api/teaching/vr/prescriptions").header("X-User-Id", "999").param("childId", "8"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void 回传训练数据observation加密往返() throws Exception {
        String saved = mvc.perform(post("/api/teaching/vr/prescriptions")
                .header("X-User-Id", "1").contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "childId", 9, "disorderType", "ASD", "trainGoal", "社交沟通", "status", "FINAL"))))
            .andReturn().getResponse().getContentAsString();
        long pid = json.readTree(saved).path("data").path("id").asLong();

        mvc.perform(post("/api/teaching/vr/sessions")
                .header("X-User-Id", "1").contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "prescriptionId", pid, "durationSec", 600,
                    "completion", "{\"accuracy\":0.82}", "discomfortFlag", false,
                    "observation", "儿童主动打招呼3次", "rawData", "{}"))))
            .andExpect(status().isOk());

        // 看板读回:observation 解密回明文
        mvc.perform(get("/api/teaching/vr/sessions").header("X-User-Id", "1").param("prescriptionId", String.valueOf(pid)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[0].observation").value("儿童主动打招呼3次"));
    }

    @Test
    void 软删后本人列不到() throws Exception {
        String saved = mvc.perform(post("/api/teaching/vr/prescriptions")
                .header("X-User-Id", "2").contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "childId", 10, "disorderType", "INTELLECTUAL", "trainGoal", "生活技能", "status", "FINAL"))))
            .andReturn().getResponse().getContentAsString();
        long id = json.readTree(saved).path("data").path("id").asLong();

        mvc.perform(delete("/api/teaching/vr/prescriptions/" + id).header("X-User-Id", "2"))
            .andExpect(status().isOk());
        mvc.perform(get("/api/teaching/vr/prescriptions").header("X-User-Id", "2").param("childId", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(0));
    }
}
