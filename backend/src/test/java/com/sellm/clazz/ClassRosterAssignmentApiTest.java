package com.sellm.clazz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellm.child.Child;
import com.sellm.child.ChildRepository;
import com.sellm.parent.ParentProfileMapper;
import com.sellm.support.AuthTestSupport;
import com.sellm.user.AppUser;
import com.sellm.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 端到端联调:教案自动关联班级学情全链路。
 * 建班级 + 名册(不同障碍等级学生)→ class-profile 验人数构成+脱敏;
 * 建任课 → teaching-assignments/mine 验教师据学科解析所教班级;权限 403。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClassRosterAssignmentApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository userRepo;
    @Autowired private ClazzRepository clazzRepo;
    @Autowired private ChildRepository childRepo;
    @Autowired private ParentProfileMapper parentProfileMapper;

    private Child seedChild(String name, String disorderType, String level, Long orgId, String baseline) {
        Child c = new Child(null, name, disorderType, orgId);
        c.setDisorderLevel(level);
        c.setBaselineSummary(baseline);
        return childRepo.save(c);
    }

    private long createClass(String token, String name, String disorderTypes) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("disorderTypes", disorderTypes);
        String resp = mvc.perform(post("/api/classes")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return json.readTree(resp).path("data").asLong();
    }

    @Test
    void 名册加学生后class_profile出人数构成且脱敏() throws Exception {
        String mgr = AuthTestSupport.registerAndLogin(mvc, json, userRepo,
            "roster_mgr1", "secret123", "MANAGER", 20L);
        long classId = createClass(mgr, "培智三年级", "INTELLECTUAL");

        // 造本机构(org=20)三名不同等级学生
        Child c1 = seedChild("张三", "INTELLECTUAL", "重度", 20L, "能认读5字");
        Child c2 = seedChild("李四", "INTELLECTUAL", "中度", 20L, "能认读15字");
        Child c3 = seedChild("王五", "ASD", "需支持一级", 20L, "能仿说");

        // 加入名册
        for (Child c : new Child[]{c1, c2, c3}) {
            mvc.perform(post("/api/classes/" + classId + "/roster/" + c.getId())
                    .header("Authorization", "Bearer " + mgr))
                .andExpect(status().isOk());
        }

        // class-profile:人数构成聚合(重1/中1/轻1),且各生脱敏(subjectRef 占位、无明文姓名)
        String resp = mvc.perform(get("/api/classes/" + classId + "/class-profile")
                .header("Authorization", "Bearer " + mgr))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.composition.total").value(3))
            .andExpect(jsonPath("$.data.composition.severe").value(1))
            .andExpect(jsonPath("$.data.composition.moderate").value(1))
            .andExpect(jsonPath("$.data.composition.mild").value(1))
            .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        // 脱敏红线:整个响应不含明文姓名(UTF-8 解码后中文断言才有效)
        assertThat(resp).doesNotContain("张三").doesNotContain("李四").doesNotContain("王五");
        assertThat(resp).contains("[儿童" + c1.getId() + "]");
    }

    @Test
    void 名册移除学生后人数减少() throws Exception {
        String mgr = AuthTestSupport.registerAndLogin(mvc, json, userRepo,
            "roster_mgr2", "secret123", "MANAGER", 21L);
        long classId = createClass(mgr, "培智四年级", "INTELLECTUAL");
        Child c1 = seedChild("赵六", "INTELLECTUAL", "轻度", 21L, null);
        mvc.perform(post("/api/classes/" + classId + "/roster/" + c1.getId())
                .header("Authorization", "Bearer " + mgr)).andExpect(status().isOk());
        mvc.perform(delete("/api/classes/" + classId + "/roster/" + c1.getId())
                .header("Authorization", "Bearer " + mgr)).andExpect(status().isOk());
        mvc.perform(get("/api/classes/" + classId + "/class-profile")
                .header("Authorization", "Bearer " + mgr))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.composition.total").value(0));
    }

    @Test
    void 建任课后教师据学科解析所教班级() throws Exception {
        String mgr = AuthTestSupport.registerAndLogin(mvc, json, userRepo,
            "assign_mgr1", "secret123", "MANAGER", 22L);
        // 教师账号(同机构)
        String teacherToken = AuthTestSupport.registerAndLogin(mvc, json, userRepo,
            "assign_teacher1", "secret123", "TEACHER", 22L);
        AppUser teacher = userRepo.findByUsername("assign_teacher1");
        long classId = createClass(mgr, "培智五年级", "INTELLECTUAL");

        // 管理员建任课安排:该教师教该班「生活语文」2026 上
        Map<String, Object> a = new HashMap<>();
        a.put("teacherUserId", teacher.getId());
        a.put("classId", classId);
        a.put("subject", "生活语文");
        a.put("schoolYear", "2026");
        a.put("semester", "上");
        mvc.perform(post("/api/teaching-assignments")
                .header("Authorization", "Bearer " + mgr)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(a)))
            .andExpect(status().isOk());

        // 管理员按班查:含该教师名
        mvc.perform(get("/api/teaching-assignments/by-class/" + classId)
                .header("Authorization", "Bearer " + mgr))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[0].subject").value("生活语文"))
            .andExpect(jsonPath("$.data[0].teacherName").value("assign_teacher1"));

        // 教师本人按学科+学期查 mine:解析到该班
        mvc.perform(get("/api/teaching-assignments/mine")
                .header("Authorization", "Bearer " + teacherToken)
                .param("subject", "生活语文")
                .param("schoolYear", "2026")
                .param("semester", "上"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[?(@.classId == " + classId + ")]").isNotEmpty())
            .andExpect(jsonPath("$.data[?(@.classId == " + classId + ")].className")
                .value(org.hamcrest.Matchers.hasItem("培智五年级")));
    }

    @Test
    void 一键回填从家长档案班级导入名册() throws Exception {
        String mgr = AuthTestSupport.registerAndLogin(mvc, json, userRepo,
            "backfill_mgr1", "secret123", "MANAGER", 23L);
        long classId = createClass(mgr, "培智六年级", "INTELLECTUAL");
        // 造两名学生并经 repository 直接建家长档案关联到该班
        Child c1 = seedChild("小明", "INTELLECTUAL", "中度", 23L, null);
        Child c2 = seedChild("小红", "INTELLECTUAL", "轻度", 23L, null);
        // 直接落 parent_profile.class_id → child_id(模拟家长注册绑班)
        for (Child c : new Child[]{c1, c2}) {
            Map<String, Object> pp = new HashMap<>();
            pp.put("userId", 900000L + c.getId());   // 造一个不冲突的家长 user_id
            pp.put("classId", classId);
            pp.put("childId", c.getId());
            parentProfileMapper.insert(pp);
        }
        // 一键回填:应新增 2 人
        mvc.perform(post("/api/classes/" + classId + "/roster/backfill")
                .header("Authorization", "Bearer " + mgr))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").value(2));
        // 再次回填幂等:新增 0
        mvc.perform(post("/api/classes/" + classId + "/roster/backfill")
                .header("Authorization", "Bearer " + mgr))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").value(0));
    }

    @Test
    void 教师维护名册返回403() throws Exception {
        String mgr = AuthTestSupport.registerAndLogin(mvc, json, userRepo,
            "perm_mgr1", "secret123", "MANAGER", 24L);
        long classId = createClass(mgr, "培智七年级", "INTELLECTUAL");
        Child c1 = seedChild("学生X", "INTELLECTUAL", "中度", 24L, null);
        String teacherToken = AuthTestSupport.registerAndLogin(mvc, json, userRepo,
            "perm_teacher1", "secret123", "TEACHER", 24L);
        // 教师无权加名册
        mvc.perform(post("/api/classes/" + classId + "/roster/" + c1.getId())
                .header("Authorization", "Bearer " + teacherToken))
            .andExpect(status().isForbidden());
    }
}
