package com.sellm.scale;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellm.aigateway.AiGateway;
import com.sellm.aigateway.PromptRequest;
import com.sellm.support.AuthTestSupport;
import com.sellm.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 量表题目 AI 生成端点测试:stub AiGateway 返回固定 JSON 题目数组,验证生成草案(不落库)。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ScaleItemGenApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository userRepo;

    /** 记录 AI 是否被调用(验证走了脱敏网关)。 */
    static volatile boolean aiCalled = false;

    @TestConfiguration
    static class StubAi {
        @Bean @Primary
        AiGateway stubGateway() {
            return (PromptRequest req) -> {
                aiCalled = true;
                // 模型可能在 JSON 外多输出文字,故前后加噪声,验证容错解析
                return "好的,以下是题目:\n[" +
                    "{\"stem\":\"能否与人对视\",\"dimension\":\"社交\",\"maxScore\":4}," +
                    "{\"stem\":\"能否用语言表达需求\",\"dimension\":\"沟通\",\"maxScore\":4}," +
                    "{\"stem\":\"能否独立进食\",\"dimension\":\"生活自理\",\"maxScore\":4}" +
                    "]\n以上共 3 题。";
            };
        }
    }

    private String superAdmin(String username) throws Exception {
        return AuthTestSupport.registerAndLogin(mvc, json, userRepo, username, "secret123", "SUPER_ADMIN", null);
    }

    private void createScale(String token, String scaleId) throws Exception {
        Map<String, Object> body = Map.of(
            "scaleId", scaleId, "name", "生成测试量表", "version", "v1",
            "disorderType", "ASD", "purpose", "SCREENING", "description", "测试",
            "items", List.of(Map.of("itemId", "i1", "stem", "原有题", "dimension", "社交", "sortOrder", 1, "maxScore", 4)),
            "bands", List.of());
        mvc.perform(post("/api/scales").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
            .andExpect(status().isOk());
    }

    @Test
    void 超管生成题目草案返回列表且不落库() throws Exception {
        String token = superAdmin("gen_sa1");
        createScale(token, "gen_s1");
        aiCalled = false;

        mvc.perform(post("/api/scales/gen_s1/generate-items")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("count", 3))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.items.length()").value(3))
            .andExpect(jsonPath("$.data.items[0].stem").value("能否与人对视"))
            .andExpect(jsonPath("$.data.items[0].dimension").value("社交"))
            .andExpect(jsonPath("$.data.items[0].itemId").value("q1"))
            .andExpect(jsonPath("$.data.items[2].itemId").value("q3"))
            // 默认分段:题目落库计分需 score_band,自动切 3 档
            .andExpect(jsonPath("$.data.bands.length()").value(3))
            .andExpect(jsonPath("$.data.bands[0].label").value("正常"));
        org.assertj.core.api.Assertions.assertThat(aiCalled).isTrue();

        // 不落库:量表详情题目仍是原有的 1 道
        mvc.perform(get("/api/scales/gen_s1").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.items.length()").value(1));
    }

    @Test
    void 量表不存在返回400() throws Exception {
        String token = superAdmin("gen_sa2");
        mvc.perform(post("/api/scales/nope/generate-items")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("count", 3))))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 题数越界返回400() throws Exception {
        String token = superAdmin("gen_sa3");
        createScale(token, "gen_s3");
        mvc.perform(post("/api/scales/gen_s3/generate-items")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("count", 999))))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 老师无权生成题目返回403() throws Exception {
        String sa = superAdmin("gen_sa4");
        createScale(sa, "gen_s4");
        String teacher = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "gen_tch", "secret123", "TEACHER", 1L);
        mvc.perform(post("/api/scales/gen_s4/generate-items")
                .header("Authorization", "Bearer " + teacher)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("count", 3))))
            .andExpect(status().isForbidden());
    }
}
