package com.sellm.child;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellm.support.AuthTestSupport;
import com.sellm.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ChildAnonProfileApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository userRepo;
    @Autowired private ChildRepository childRepo;

    private Child seedChildWithName(String name, String disorderType, Long orgId, String baseline) {
        Child c = new Child(null, name, disorderType, orgId);
        c.setBaselineSummary(baseline);
        return childRepo.save(c);
    }

    @Test
    void 脱敏画像含障碍类型与占位标识不含明文姓名() throws Exception {
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "anon_t1", "secret123", "TEACHER", 500L);
        // 概要里故意写入孩子姓名,验证被擦洗
        Child child = seedChildWithName("小明", "ASD", 500L, "小明在社交方面有进步");

        mvc.perform(get("/api/children/" + child.getId() + "/profile-anon")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("0"))
            .andExpect(jsonPath("$.data.disorderType").value("ASD"))
            .andExpect(jsonPath("$.data.subjectRef").value("[儿童" + child.getId() + "]"))
            // 红线:出参任何字段都不得含明文姓名;概要里的"小明"被擦成占位符
            .andExpect(jsonPath("$.data.baselineSummary").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("小明"))))
            .andExpect(jsonPath("$.data.baselineSummary").value(org.hamcrest.Matchers.containsString("[儿童1]")));
    }

    @Test
    void 出参不暴露姓名监护人机构字段() throws Exception {
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "anon_t2", "secret123", "TEACHER", 501L);
        Child child = seedChildWithName("小红", "LANGUAGE", 501L, "语言理解提升");

        mvc.perform(get("/api/children/" + child.getId() + "/profile-anon")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            // DTO 白名单:没有 name / guardianUserId / orgId 这些字段
            .andExpect(jsonPath("$.data.name").doesNotExist())
            .andExpect(jsonPath("$.data.guardianUserId").doesNotExist())
            .andExpect(jsonPath("$.data.orgId").doesNotExist());
    }

    @Test
    void 他机构老师访问脱敏画像403() throws Exception {
        Child other = seedChildWithName("他机构娃", "ASD", 502L, "概要");
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "anon_t3", "secret123", "TEACHER", 503L);

        mvc.perform(get("/api/children/" + other.getId() + "/profile-anon")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());
    }

    @Test
    void 不存在的儿童返回业务错误() throws Exception {
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "anon_t4", "secret123", "TEACHER", 504L);

        mvc.perform(get("/api/children/99999999/profile-anon")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isBadRequest());
    }
}
