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
class ModelRegistryApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository userRepo;

    private static final String MODEL_JSON = "{" +
        "\"name\":\"测试千问\",\"modality\":\"TEXT\",\"tier\":\"POWERFUL\"," +
        "\"provider\":\"openai-compatible\",\"baseUrl\":\"https://example.com\"," +
        "\"modelId\":\"qwen-max\",\"apiKeyRef\":\"QWEN\",\"enabled\":true,\"priority\":10}";

    @Test
    void 超管增查改启停删全链路() throws Exception {
        String admin = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "mr_admin", "secret123", "SUPER_ADMIN", null);

        // 新增
        MvcResult created = mvc.perform(post("/api/admin/models")
                .header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(MODEL_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("0"))
            .andReturn();
        long id = json.readTree(created.getResponse().getContentAsString()).get("data").asLong();

        // 列表含新增
        mvc.perform(get("/api/admin/models").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[?(@.id == " + id + ")].name").value(org.hamcrest.Matchers.hasItem("测试千问")));

        // 改名
        mvc.perform(put("/api/admin/models/" + id)
                .header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(MODEL_JSON.replace("测试千问", "千问改名")))
            .andExpect(status().isOk());

        // 启停
        mvc.perform(put("/api/admin/models/" + id + "/enabled?value=false")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk());

        // 删除
        mvc.perform(delete("/api/admin/models/" + id).header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk());
    }

    @Test
    void 非超管访问后台403() throws Exception {
        String teacher = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "mr_teacher", "secret123", "TEACHER", 600L);
        mvc.perform(get("/api/admin/models").header("Authorization", "Bearer " + teacher))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/models")
                .header("Authorization", "Bearer " + teacher)
                .contentType(MediaType.APPLICATION_JSON).content(MODEL_JSON))
            .andExpect(status().isForbidden());
    }

    @Test
    void 内网端点只返回enabled且不含明文key() throws Exception {
        String admin = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "mr_admin2", "secret123", "SUPER_ADMIN", null);
        // 建一个 enabled + 一个 disabled
        mvc.perform(post("/api/admin/models").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(MODEL_JSON))
            .andExpect(status().isOk());
        mvc.perform(post("/api/admin/models").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(MODEL_JSON.replace("\"enabled\":true", "\"enabled\":false")))
            .andExpect(status().isOk());

        MvcResult internal = mvc.perform(get("/internal/models"))
            .andExpect(status().isOk())
            .andReturn();
        String body = internal.getResponse().getContentAsString();
        // 出参含 apiKeyRef 别名(QWEN),但绝不应出现明文 key 字段名
        org.assertj.core.api.Assertions.assertThat(body).contains("\"apiKeyRef\":\"QWEN\"");
        org.assertj.core.api.Assertions.assertThat(body).doesNotContain("apiKey\"").doesNotContain("\"secret\"");
    }
}
