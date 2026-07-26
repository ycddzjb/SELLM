# 教案自动关联班级学情 — 实施计划

> 目标:特教班级任课教师在整个学期稳定。教师生成教案时,不再手工填班级构成,
> 系统据「当前教师 + 学科 + 当前学期」自动解析所教班级,聚合该班学生的脱敏学情快照,
> 自动带入教案设计(班级构成 + 学情分析输入)。

## 决策(已确认)
- 花名册模型:**新增 `class_student` 表**(支持跨学期换班历史)
- 编排位置:**前端编排 + 后端出聚合端点**(teaching 服务保持对 backend 零调用)
- 隐私:跨服务只走**脱敏聚合**,复用现有 `profile-anon` 脱敏出口,明文姓名绝不出 backend

## 现状关键事实(调研结论)
- 班级 `class_room`、任课 `teacher_class(teacher_id,class_id)`、学生 `child`、诊断 `diagnosis`
  全在 **backend 单体**(库 `asd_assistant`);teaching 是独立服务/库,对 backend 零调用。
- `teacher_class` 无学科/学期;`child` 无 class_id;`class_room` 无人数构成字段。
- `child` 结构化学情主要在 `diagnosis.dimensions`(动作/语言沟通/社会交往/认知理解/生活自理,
  各含 能力等级|现存障碍|能力缺陷)+ `baseline_summary` / `last_assessment_baseline`。
- 已有脱敏出口:`GET /api/children/{id}/profile-anon` → `ChildAnonProfileResponse`
  (subjectRef 占位 + disorderType + 4 个脱敏概要),已包成 MCP tool。
- 网关:`/api/classes/**`、`/api/children/**` 均路由 backend(8080);`/api/teaching/**` → teaching(8081)。
- 教案链路:LessonPanel → draftContentGen → teaching → Python `_peizhi_shyw_lesson_prompt`;
  classComposition 是老师手填 5 个数字拼成的一行文本,LLM 凭空编 A/B/C 分层。

---

## P1 — 后端地基(backend 单体,可独立交付验证)

### P1.1 任课安排表 teaching_assignment
`schema.sql` 新增:
```sql
CREATE TABLE IF NOT EXISTS teaching_assignment (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    teacher_user_id BIGINT NOT NULL,
    class_id        BIGINT NOT NULL,
    subject         VARCHAR(64) NOT NULL,   -- 学科(生活语文等)
    school_year     VARCHAR(16),            -- 学年,如 2026
    semester        VARCHAR(8),             -- 上/下
    org_id          BIGINT NOT NULL,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```
- 保留 `teacher_class`(通用归属)不动;新表加学科+学期粒度。
- 新增:实体 `TeachingAssignment`、`TeachingAssignmentMapper`(+XML)、`TeachingAssignmentRepository`。

### P1.2 班级花名册 class_student
```sql
CREATE TABLE IF NOT EXISTS class_student (
    id           BIGINT PRIMARY KEY AUTO_INCREMENT,
    class_id     BIGINT NOT NULL,
    child_id     BIGINT NOT NULL,
    school_year  VARCHAR(16),
    semester     VARCHAR(8),
    created_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```
- 新增 `ClassStudentMapper`(+XML):`listChildIdsByClass(classId, year, semester)`、
  `insert`、`deleteByClass`。
- 回填:提供从 `parent_profile.class_id` 一次性迁移/回填的可选脚本(存量数据)。

### P1.3 profile-anon 扩维(结构化学情)
`ChildAnonProfileResponse` 增字段:`disorderLevel`、`dimensions`(取最新 diagnosis.dimensions,
脱敏后透传)。装配处(ChildController profile-anon)补齐;仍走 Anonymizer 硬阻断。

### P1.4 两个聚合端点(backend,复用 CurrentUser/AuthPrincipal + 行级权限)
- `GET /api/teaching-assignments/mine?subject=&year=&semester=`
  → 当前教师(X-User-Id)本学期教该学科的班级列表(0/1/多)。
- `GET /api/classes/{id}/class-profile?year=&semester=`
  → 班级学情快照 DTO `ClassProfileResponse`,**整体脱敏**:
  - `composition`: 总/重/中/轻/正常 人数(由各生 disorder_level 聚合归类)
  - `dimensionSummary`: 各能力维度普遍水平(由各生 dimensions 聚合)
  - `students`: 仅 subjectRef 占位 + disorderType/level(无明文姓名)
  - 权限:仅该班任课教师 / 本机构管理员 / 超管;非任课教师 403。

### P1.5 学期快照缓存(可选,性能)
按 `(class_id, year, semester)` 缓存快照;花名册或评估变更时失效。MVP 可先不做,端点直算。

---

## P2 — 前端编排(自动回填)

`LessonPanel.vue`:
- 选定 `subject` 后(且特教类型已选),调 `/teaching-assignments/mine` 解析班级:
  - 1 个班 → 自动选中;多个 → 下拉让教师选;0 个 → 保持手填(回退)。
- 解析到班级后调 `/classes/{id}/class-profile` 拉快照:
  - **自动回填**5 个人数框(total/severe/moderate/mild/normal),教师仍可覆盖。
  - 快照(脱敏)存入 `buildOptions()` 的新字段 `classProfile`(结构化 JSON)。
- 新增前端 api:`frontend/src/api/teaching.js` 或新建模块加
  `myAssignments(params)`、`classProfile(classId, params)`。
- 当前学期:前端从机构配置/日期推断默认值,允许教师改(与学期下拉联动)。

## P3 — Python 学情增强

`ai-smart-layer/app/agents/teaching.py` `_peizhi_shyw_lesson_prompt`:
- opts 有 `classProfile` 时,学情分析板块用**真实聚合学情**(composition + dimensionSummary)
  作为输入,替代"凭 5 个数字虚构";无则回退现有逻辑。
- Java 侧 `GenerateContentRequest.options` 已是 Map 透传,`classProfile` 自动流转,**Java 不改**。

---

## 隐私红线校验
- 班级学情跨服务只走脱敏聚合:backend 出参前 Anonymizer 擦洗 + 硬阻断,明文姓名不出 backend。
- 教案只用**班级级聚合画像**(维度普遍水平 + 人数分布),不带个体明文。
- teaching/Python 全程只见占位符与聚合文本。

## 改动文件清单
后端(backend):schema.sql;新增 clazz/ 或 assignment/ 包下 TeachingAssignment*、ClassStudent* 若干类 +
2 个 Controller 端点(或并入 ClazzController + 新 TeachingAssignmentController);
ChildAnonProfileResponse + 其装配处;ClassProfileResponse 新 DTO。
前端:LessonPanel.vue、api 模块。
Python:teaching.py(_peizhi_shyw_lesson_prompt)。
网关:无需改(/api/classes、/api/teaching-assignments 命中 backend 路由;新前缀 teaching-assignments
需确认加入 backend Path 断言)。

## 验证
- P1:backend `mvn test`;curl 造 teacher+assignment+roster 数据验证两个端点出参与权限(403)。
- P2:前端 build;手工走查自动回填与多班选择、0 班回退。
- P3:Python 构造带 classProfile 的 payload 验证学情板块用真实数据;无 classProfile 回退。

## 待确认(实施前)
- 网关 backend Path 断言需加 `/api/teaching-assignments/**`(P1.4 新前缀)。
- "当前学期/学年"来源:机构级配置 vs 前端按日期推断(P2 默认按日期,可后续加配置)。
- 任课安排的录入入口(UsersView 建老师时?或新管理页?)—— P1 先建表+查询,录入 UI 可 P2 附带。
