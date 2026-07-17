package com.sellm.assessment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellm.aigateway.AiGateway;
import com.sellm.aigateway.PromptRequest;
import com.sellm.support.AuthTestSupport;
import com.sellm.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AssessmentApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private UserRepository userRepository;

    @TestConfiguration
    static class StubAi {
        @Bean @Primary
        AiGateway stubGateway() {
            return (PromptRequest req) -> "功能域分析:社交-达标;沟通-未达标,建议加强。";
        }
    }

    @BeforeEach
    void seedScale() {
        jdbc.update("DELETE FROM score_band");
        jdbc.update("DELETE FROM scale_item");
        jdbc.update("DELETE FROM scale");
        jdbc.update("INSERT INTO scale(scale_id,name,version) VALUES ('cars','CARS','v1')");
        jdbc.update("INSERT INTO scale_item(scale_id,item_id,stem,dimension) VALUES ('cars','q1','社交','社交')");
        jdbc.update("INSERT INTO scale_item(scale_id,item_id,stem,dimension) VALUES ('cars','q2','沟通','沟通')");
        jdbc.update("INSERT INTO score_band(scale_id,lower_bound,upper_bound,label,interpretation) VALUES ('cars',0,3,'正常','未见明显异常')");
        jdbc.update("INSERT INTO score_band(scale_id,lower_bound,upper_bound,label,interpretation) VALUES ('cars',4,7,'轻-中度','建议进一步评估')");
    }

    @Test
    void 老师提交评估得到计分结果且落库() throws Exception {
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepository, "asm_teacher", "pw123456", "TEACHER");
        // 建档
        String cb = mvc.perform(post("/api/children").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("name","小明","disorderType","ASD","orgId",1))))
            .andReturn().getResponse().getContentAsString();
        long childId = json.readTree(cb).path("data").asLong();

        mvc.perform(post("/api/assessments").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "childId", childId, "scaleId", "cars",
                    "answers", List.of(Map.of("itemId","q1","score",2),
                                       Map.of("itemId","q2","score",3))))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.bandLabel").value("轻-中度"))
            .andExpect(jsonPath("$.data.id").isNumber())
            // 按功能域聚合得分:社交/沟通两域
            .andExpect(jsonPath("$.data.domainScores.length()").value(2))
            .andExpect(jsonPath("$.data.domainScores[?(@.dimension=='社交')]").isNotEmpty())
            .andExpect(jsonPath("$.data.domainScores[?(@.dimension=='沟通')]").isNotEmpty());
    }

    @Test
    void 据答题AI分析各功能域填训练表现() throws Exception {
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepository, "asm_ana", "pw123456", "TEACHER");
        String cb = mvc.perform(post("/api/children").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("name","小红","disorderType","ASD","orgId",1))))
            .andReturn().getResponse().getContentAsString();
        long childId = json.readTree(cb).path("data").asLong();

        mvc.perform(post("/api/assessments/analyze").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "childId", childId, "scaleId", "cars",
                    "answers", List.of(Map.of("itemId","q1","score",4),
                                       Map.of("itemId","q2","score",1))))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.content").value(org.hamcrest.Matchers.containsString("功能域")));
    }

    @Test
    void 家长提交评估被拒403() throws Exception {
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepository, "asm_parent", "pw123456", "PARENT");
        mvc.perform(post("/api/assessments").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "childId", 1, "scaleId", "cars",
                    "answers", List.of(Map.of("itemId","q1","score",2))))))
            .andExpect(status().isForbidden());
    }
}
