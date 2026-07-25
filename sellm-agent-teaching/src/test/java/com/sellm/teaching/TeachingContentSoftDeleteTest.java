package com.sellm.teaching;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellm.anonymizer.Anonymizer;
import com.sellm.anonymizer.AnonymizationResult;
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

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 教学档案软删除 + 角色化删除权限:教师软删、超管可见软删档案并硬删。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TeachingContentSoftDeleteTest {

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",
            () -> "jdbc:h2:mem:tc_softdel_db;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @TestConfiguration
    static class Cfg {
        @Bean @Primary Anonymizer noopAnonymizer() {
            return new Anonymizer() {
                @Override public AnonymizationResult anonymize(String text, List<String> names, List<String> schools) {
                    return new AnonymizationResult(text, Map.of());
                }
                @Override public String restore(String text, Map<String, String> map) { return text; }
            };
        }
        @Bean @Primary SmartLayerClient stubClient() {
            return new SmartLayerClient() {
                @Override public String generate(String t, String c, String d, String s, String m) { return "x"; }
                @Override public com.sellm.teaching.dto.TeachingGenerateResponse generateContent(String ct, String req, String opts) {
                    com.sellm.teaching.dto.TeachingGenerateResponse resp = new com.sellm.teaching.dto.TeachingGenerateResponse();
                    resp.setContent("[AI] " + ct);
                    return resp;
                }
            };
        }
    }

    /** 建 LESSON 内容并定稿,返回 id。 */
    private Long createFinalized(long userId, String title) throws Exception {
        var res = mvc.perform(post("/api/teaching/contents")
                .header("X-User-Id", String.valueOf(userId))
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "contentType", "LESSON", "title", title, "requirement", "需求", "options", Map.of()))))
            .andExpect(status().isOk()).andReturn();
        Long id = json.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();
        mvc.perform(post("/api/teaching/contents/" + id + "/finalize").header("X-User-Id", String.valueOf(userId)))
            .andExpect(status().isOk());
        return id;
    }

    @Test
    void 教师软删后本人不可见但超管可见带软删标记() throws Exception {
        Long id = createFinalized(5L, "教师的教案");
        // 教师(非超管)删 → 软删
        mvc.perform(delete("/api/teaching/contents/" + id).header("X-User-Id", "5"))
            .andExpect(status().isOk());
        // 本人列表不再含
        mvc.perform(get("/api/teaching/contents").param("type", "LESSON").header("X-User-Id", "5"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[?(@.id == " + id + ")]").isEmpty());
        // 本人 get 404
        mvc.perform(get("/api/teaching/contents/" + id).header("X-User-Id", "5"))
            .andExpect(status().isNotFound());
        // 超管 /all 仍能看到,且 deleted=1
        mvc.perform(get("/api/teaching/contents/all").param("type", "LESSON")
                .header("X-User-Id", "1").header("X-User-Role", "SUPER_ADMIN"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[?(@.id == " + id + ")].deleted").value(org.hamcrest.Matchers.hasItem(1)));
    }

    @Test
    void 超管可硬删已软删的档案() throws Exception {
        Long id = createFinalized(5L, "待永久删除");
        // 教师软删
        mvc.perform(delete("/api/teaching/contents/" + id).header("X-User-Id", "5"))
            .andExpect(status().isOk());
        // 超管硬删(此前 bug:findById 过滤 deleted=0 会 404)
        mvc.perform(delete("/api/teaching/contents/" + id)
                .header("X-User-Id", "1").header("X-User-Role", "SUPER_ADMIN"))
            .andExpect(status().isOk());
        // 硬删后超管 /all 也不含
        mvc.perform(get("/api/teaching/contents/all").param("type", "LESSON")
                .header("X-User-Id", "1").header("X-User-Role", "SUPER_ADMIN"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[?(@.id == " + id + ")]").isEmpty());
    }

    @Test
    void 教师删他人档案403() throws Exception {
        Long id = createFinalized(5L, "别人的教案");
        mvc.perform(delete("/api/teaching/contents/" + id).header("X-User-Id", "9"))
            .andExpect(status().isForbidden());
    }
}
