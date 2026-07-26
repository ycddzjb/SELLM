package com.sellm.child;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellm.support.AuthTestSupport;
import com.sellm.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecommendedScalesApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepo;
    @Autowired private ChildRepository childRepo;

    @BeforeEach
    void seedScales() {
        jdbc.update("DELETE FROM scale WHERE scale_id IN ('rec_asd','rec_asd2','rec_lang')");
        // rec_asd: 筛查+疗效  rec_asd2: 诊断  rec_lang: 语言/筛查
        jdbc.update("INSERT INTO scale(scale_id,name,version,disorder_type,purpose) VALUES ('rec_asd','ASD筛查量表','v1','ASD','SCREENING,EFFICACY')");
        jdbc.update("INSERT INTO scale(scale_id,name,version,disorder_type,purpose) VALUES ('rec_asd2','ASD诊断量表','v1','ASD','DIAGNOSIS')");
        jdbc.update("INSERT INTO scale(scale_id,name,version,disorder_type,purpose) VALUES ('rec_lang','语言量表','v1','LANGUAGE','SCREENING')");
    }

    @Test
    void 老师对ASD儿童得ASD推荐不含他类() throws Exception {
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "rec_t1", "secret123", "TEACHER", 400L);
        Child child = childRepo.save(new Child(null, "推荐娃", "ASD", 400L));

        mvc.perform(get("/api/children/" + child.getId() + "/recommended-scales")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("0"))
            .andExpect(jsonPath("$.data[?(@.scaleId == 'rec_asd')]").isNotEmpty())
            .andExpect(jsonPath("$.data[?(@.scaleId == 'rec_lang')]").isEmpty());
    }

    @Test
    void 障碍类型为空返回空列表() throws Exception {
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "rec_t2", "secret123", "TEACHER", 401L);
        Child child = childRepo.save(new Child(null, "无类型娃", null, 401L));

        mvc.perform(get("/api/children/" + child.getId() + "/recommended-scales")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void 他机构老师访问推荐403() throws Exception {
        Child other = childRepo.save(new Child(null, "他机构娃", "ASD", 402L));
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "rec_t3", "secret123", "TEACHER", 403L);

        mvc.perform(get("/api/children/" + other.getId() + "/recommended-scales")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());
    }

    @Test
    void 按诊断目的筛选只得诊断量表() throws Exception {
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "rec_t4", "secret123", "TEACHER", 404L);
        Child child = childRepo.save(new Child(null, "诊断娃", "ASD", 404L));

        mvc.perform(get("/api/children/" + child.getId() + "/recommended-scales")
                .param("purpose", "DIAGNOSIS")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[?(@.scaleId == 'rec_asd2')]").isNotEmpty())
            .andExpect(jsonPath("$.data[?(@.scaleId == 'rec_asd')]").isEmpty());
    }

    @Test
    void 按疗效目的命中CSV多值量表() throws Exception {
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "rec_t5", "secret123", "TEACHER", 405L);
        Child child = childRepo.save(new Child(null, "疗效娃", "ASD", 405L));

        // rec_asd 的 purpose 是 'SCREENING,EFFICACY',按 EFFICACY 应命中
        mvc.perform(get("/api/children/" + child.getId() + "/recommended-scales")
                .param("purpose", "EFFICACY")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[?(@.scaleId == 'rec_asd')]").isNotEmpty())
            .andExpect(jsonPath("$.data[?(@.scaleId == 'rec_asd2')]").isEmpty());
    }

    @Test
    void 非法目的码返回400() throws Exception {
        String token = AuthTestSupport.registerAndLogin(mvc, json, userRepo, "rec_t6", "secret123", "TEACHER", 406L);
        Child child = childRepo.save(new Child(null, "娃", "ASD", 406L));

        mvc.perform(get("/api/children/" + child.getId() + "/recommended-scales")
                .param("purpose", "NOPE")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isBadRequest());
    }
}
