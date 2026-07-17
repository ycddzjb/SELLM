package com.sellm.modelregistry;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellm.support.AuthTestSupport;
import com.sellm.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ModelUsageApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository userRepo;

    private long createModel(String admin) throws Exception {
        String body = "{\"name\":\"用量测试\",\"modality\":\"TEXT\",\"tier\":\"FAST\"," +
            "\"provider\":\"openai-compatible\",\"enabled\":true,\"priority\":10}";
        MvcResult r = mvc.perform(post("/api/admin/models").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsString()).get("data").asLong();
    }

    @Test
    void 上报累加并算成功率与平均延迟() throws Exception {
        String admin = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "mu_admin", "secret123", "SUPER_ADMIN", null);
        long id = createModel(admin);

        // 内网上报:2 成功(100/300ms)+ 1 失败(200ms) → calls=3 successes=2 avg=200
        for (String b : new String[]{
                "{\"success\":true,\"latencyMs\":100}",
                "{\"success\":true,\"latencyMs\":300}",
                "{\"success\":false,\"latencyMs\":200}"}) {
            mvc.perform(post("/internal/models/" + id + "/usage")
                    .contentType(MediaType.APPLICATION_JSON).content(b))
                .andExpect(status().isOk());
        }

        mvc.perform(get("/api/admin/models/" + id + "/usage").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.calls").value(3))
            .andExpect(jsonPath("$.data.successes").value(2))
            .andExpect(jsonPath("$.data.avgLatencyMs").value(200));
    }

    @Test
    void 非超管查统计403() throws Exception {
        String teacher = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "mu_teacher", "secret123", "TEACHER", 700L);
        mvc.perform(get("/api/admin/models/1/usage").header("Authorization", "Bearer " + teacher))
            .andExpect(status().isForbidden());
    }
}
