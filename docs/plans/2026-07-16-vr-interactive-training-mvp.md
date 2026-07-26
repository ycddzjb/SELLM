# VR 交互训练一期 MVP:平台侧处方编排 + 数据闭环

## 需求
「智能教学」新增第四模块 **VR 交互练习**,与教学方案/训练方案/课后练习并列。一期**不碰 VR 渲染端**,只在平台侧跑通闭环:AI 生成 VR 训练处方草案 → 教师定稿 → 记录/回传训练数据 → 汇入阶段评估。VR 内容端走**外采集成或模拟数据**,即便无真头显,平台侧编排与数据链路先立起来、可演示。详见 `docs/spec/vr_interactive_training_spec.md`。

## 已定决策
- **平台角色(红线)**:平台做"处方编排 + 数据中台",**不自研 3D 内容、不运行 VR 运行时**。渲染归 VR 终端。
- **三红线对齐**:① 处方交 AI 生成只传脱敏画像(复用 `profile-anon`,不带姓名/身份);② AI 产物一律标"草案",教师定稿才生效;③ 行为/情绪观测 `observation` 加密落库。
- **归属**:VR 处方与记录属**教学 Agent(sellm-agent-teaching, 8081)**,对齐现有 `LessonPlan`/`TeachingContent` 的 Controller/AppService/Repository/Mapper 分层。
- **范围**:一期做——两张表 + CRUD + AI 处方生成 + 数据回传接口 + 前端第 4 tab(处方表单 + 记录看板)。数据解读 AI(`/analyze`)一期出**桩/简版**,二期增强。

## 关键约束(避免踩现有坑)
1. **软删对齐**:处方删除用软删(参考现有教学档案 `TeachingContentSoftDelete`),行级仅本人。
2. **AI 超时**:VR 处方生成属 AIGC 长文本,复用教学现有超时策略(前端 180s / 下游 360s / 网关 370s),不新造。
3. **脱敏收口**:生成处方**必须**经 Python smart-layer(gateway-mode),Java 侧不直连 LLM;入参走 `profile-anon` 脱敏画像。
4. **ModelRouter 回退**:smart-layer VR 处方生成走 ModelRouter,选不到模型回退 mock,不阻断。
5. **VARCHAR→TEXT**:`observation`/`raw_data` 等长文本用 TEXT,勿用短 VARCHAR(参考 P17 教训)。

## 变更清单

### 一、数据模型(教学 Agent schema)
1. `sellm-agent-teaching/src/main/resources/schema.sql` 新增两表:
   ```sql
   CREATE TABLE IF NOT EXISTS vr_prescription (
     id BIGINT PRIMARY KEY AUTO_INCREMENT,
     child_id BIGINT NOT NULL,
     disorder_type VARCHAR(32) NOT NULL,
     train_goal VARCHAR(64) NOT NULL,
     scene_id VARCHAR(64),
     session_plan TEXT,           -- JSON:次数/单次时长上限
     sensory_params TEXT,         -- JSON:亮度/音量/运动强度
     status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',  -- DRAFT/FINAL/RUNNING/DONE
     created_by BIGINT NOT NULL,
     deleted TINYINT NOT NULL DEFAULT 0,
     created_at DATETIME DEFAULT CURRENT_TIMESTAMP
   );
   CREATE TABLE IF NOT EXISTS vr_session_record (
     id BIGINT PRIMARY KEY AUTO_INCREMENT,
     prescription_id BIGINT NOT NULL,
     duration_sec INT DEFAULT 0,
     completion TEXT,             -- JSON:完成度/正确率
     discomfort_flag TINYINT NOT NULL DEFAULT 0,
     observation TEXT,            -- 加密后密文(PII 敏感)
     raw_data TEXT,               -- JSON 原始回传
     created_at DATETIME DEFAULT CURRENT_TIMESTAMP
   );
   ```

### 二、Java 实体 / DTO(教学 Agent)
2. 新增 `VrPrescription.java` / `VrSessionRecord.java`(实体,字段+构造+getter,对齐 `TeachingContent` 风格)。
3. 新增 DTO:
   - `dto/GenerateVrPrescriptionRequest.java`(childId, disorderType, trainGoal, sceneId 可选)
   - `dto/VrPrescriptionResponse.java`
   - `dto/VrSessionRequest.java`(VR 端回传:prescriptionId, durationSec, completion, discomfortFlag, observation, rawData)
   - `dto/VrSessionResponse.java`

### 三、Mapper / Repository
4. 新增 `VrPrescriptionMapper.java` + `mybatis/VrPrescriptionMapper.xml`:insert/findById/listByChild(过滤 deleted=0 且 created_by=当前)/update/softDelete。
5. 新增 `VrSessionMapper.java` + `mybatis/VrSessionMapper.xml`:insert/listByPrescription。
6. 新增 `VrPrescriptionRepository.java` / `VrSessionRepository.java`:封装 Mapper,行级权限校验,`observation` 存前加密/读后解密(复用平台既有加密工具)。

### 四、AppService + Controller
7. 新增 `VrTrainingAppService.java`:
   - `generatePrescription(req, userId)`:取 `profile-anon` 脱敏画像 → 调 smart-layer 生成处方草案 → 返回(status=DRAFT,不落库或落草案)。
   - `savePrescription` / `list` / `update` / `softDelete`。
   - `recordSession(req)`:接收 VR 回传,加密 observation 落库。
   - `analyzeSession(id)`:一期出简版(直接汇总 completion + 桩建议),标"草案"。
8. 新增 `VrTrainingController.java`:映射第 7 章接口(`/api/teaching/vr/**`),经网关。
9. `SmartLayerClient.java` / `HttpSmartLayerClient.java`:加 `generateVrPrescription(anonProfile, goal)` 调 `POST {smartlayer}/v1/agents/teaching/invoke`(带 task=vr_prescription)。

### 五、Python smart-layer
10. `ai-smart-layer/app/agents/teaching.py`:`invoke_teaching` 增 `task=="vr_prescription"` 分支——按障碍类型/目标/场景组 prompt,走 ModelRouter(task_type=teaching, TEXT/STANDARD),选不到回退 mock;产出结构化处方 JSON(节次计划 + 感觉友好默认值:ASD 低亮度/低音量)。
11. `ai-smart-layer/tests/test_teaching.py`:加 vr_prescription 用例(mock 下断言返回结构含 session_plan/sensory_params)。

### 六、前端(第 4 tab)
12. `frontend/src/views/TeachingView.vue`:`el-tabs` 加第 4 个 `el-tab-pane label="VR交互练习" name="vr"`,挂 `VrPracticePanel`。
13. 新增 `frontend/src/components/VrPracticePanel.vue`:
    - 处方配置表单(障碍类型/训练目标/场景/生成按钮 → AI 草案 → 编辑 → 定稿保存);
    - 训练记录看板(按处方列 session:时长/完成度/不适标记;`analyze` 出建议草案)。
14. 新增 `frontend/src/api/vrTraining.js`:封装第 7 章接口。

### 七、测试
15. 新增 `sellm-agent-teaching/src/test/java/com/sellm/teaching/VrTrainingApiTest.java`:处方 CRUD + 软删行级 + session 回传 + 加密落库回读一致 + 生成走 smart-layer(mock)。

## 落地顺序(每步可编译)
1. schema + 实体 + DTO
2. Mapper/XML + Repository(加密)
3. smart-layer vr_prescription 分支 + py 测试
4. AppService + Controller + SmartLayerClient
5. Java API 测试(VrTrainingApiTest)
6. 前端 tab + 组件 + api
7. `mvn -pl sellm-agent-teaching -am test` 绿 + smart-layer `pytest` 绿

## 验收
- [ ] 教学页出现第 4 tab「VR交互练习」
- [ ] 生成处方走 smart-layer、入参脱敏、产物标草案、教师可编辑定稿
- [ ] VR 回传接口落库,observation 加密存储、读回明文一致
- [ ] 处方软删行级仅本人;记录看板按处方展示
- [ ] `mvn -pl sellm-agent-teaching -am test` 绿;smart-layer `pytest` 绿
- [ ] 无真头显时用模拟数据可跑通全链路(可演示)

## 非目标(一期不做)
- 沉浸式 3D 内容渲染 / 头显固件 / 手柄交互(归 VR 终端)
- WebXR 自研场景(二期)
- 数据解读 AI 增强(一期简版)
- 外采产品正式对接协议(一期用模拟数据或路线 A 预留接口)
