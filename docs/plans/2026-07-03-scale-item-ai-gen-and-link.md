# 环节3(量表题目AI生成)+ 打通评估-诊断-训练-追踪

分两阶段。阶段一(环节3)独立可交付;阶段二(打通)涉及数据模型加外键,较大。

---

## 阶段一:大模型根据量表生成测试题目(环节3)

### 需求
超管选一个量表 → 大模型据量表名称/障碍类型/评估目的/维度,生成一批题目草案(超管指定题数)→ 超管前端预览/编辑 → 走现有"编辑量表"保存落库。AI 只产草案,人工定稿。

### 现状(已探明)
- 量表全在单体 backend(com.sellm.scale),无 AppService 层,Controller 直依赖 ScaleRepository。
- ScaleController 无任何 AI 端点;题目走 ScaleRequest.items 整体提交,update 是全删全插。
- 本服务已有 AiGateway 用法范例:StageEvalService(注入 AiGateway+ObjectMapper,readTree 解析 JSON)、DiagnosisService(拼 prompt)。
- POST /api/scales/** 已限 SUPER_ADMIN,新端点天然受限,无需改 SecurityConfig。
- AiGateway.generate(PromptRequest) 强制脱敏;题目场景传空屏蔽名单安全;不配 key 默认 MockAiModel 不外联。

### 设计
新增 `POST /api/scales/{scaleId}/generate-items`,入参 `{count, dimensions?}`(count=题数;dimensions 可选覆盖,默认用量表现有维度),返回 `List<ScaleItemDto>` 草案**不落库**。超管在前端量表编辑弹窗预览/编辑后,走现有 `PUT /api/scales/{scaleId}` 保存。

### 变更清单

**后端 backend**
1. 新建 `scale/ScaleItemGenService.java`:仿 StageEvalService,构造注入 `AiGateway`;持有 `ObjectMapper`。方法 `generateItems(Scale scale, int count, List<String> dimensions)`:
   - 拼 prompt:量表名/障碍类型(disorderType→中文可选)/评估目的(purpose)/维度清单/适用月龄,要求模型输出**严格 JSON 数组** `[{"stem":"题干","dimension":"维度","maxScore":4}]`,共 count 题,覆盖各维度。
   - `aiGateway.generate(new PromptRequest(prompt, List.of(), List.of()))`(空名单)。
   - 解析:参考 OpenAiVisionModel 的容错——截取首个 `[` 到末个 `]` 子串再 `json.readTree`,遍历数组,`path("stem").asText()` / `path("dimension").asText()` / `path("maxScore").asDouble(4)`;itemId 后端自动生成(如 `q1..qN` 或 `gN`),sortOrder 按序号。解析失败抛 BusinessException(友好提示"AI 未按格式返回,请重试")。
2. 新建 `scale/dto/GenerateItemsRequest.java`:`int count`(校验 1..50)、`List<String> dimensions`(可空)。
3. `ScaleController.java` 加端点 `POST /{scaleId}/generate-items`:findById 取量表(不存在 400),调 ScaleItemGenService,返回 `Result.ok(List<ScaleItemDto>)`。
4. (可选)`ScaleItemGenService` 注入 RagRetriever,检索 SCALE_SYSTEM 知识库增强 prompt(仿 DiagnosisService);非必需,先不加,保持简单。

**前端 frontend**
5. `api/scales.js`:加 `generateScaleItems(scaleId, payload)` → POST `/scales/{id}/generate-items`。
6. `views/ScaleLibraryView.vue`:量表编辑弹窗的"题目"分区加一个「AI 生成题目」按钮 + 题数输入(el-input-number)→ 调 generateScaleItems → 把返回草案填入 form.items(追加或替换,给个选择/提示)→ 超管可编辑后点保存(走现有 onSave→updateScale)。生成中 loading + 二次确认(替换现有题目时)。

**测试 backend**
7. `ScaleApiTest` 或新增 `ScaleItemGenApiTest`:stub AiGateway(仿 DiagnosisApiTest 的 @TestConfiguration StubAi)返回固定 JSON 题目数组;断言 `POST /{id}/generate-items` 返回 items 数组、条数=count、字段齐全;非超管 403;count 越界 400;AI 返回非法 JSON → 400 友好错误。

**收尾**:reactor 测试绿;前端 build;重打包重启 agent-assessment;经网关验证生成端点;记 CLAUDE_CHANGES。

### 阶段一风险
- 低-中。纯新增端点+service,不改现有量表 CRUD/计分。AI 解析做容错。默认 mock 模型下返回 mock 文本→解析可能失败,测试用 stub 保证;真实生成需模型 key。

---

## 阶段二:打通评估-诊断-训练-追踪(数据模型关联)

### 目标(对照你的蓝图缺口)
1. 诊断落 assessmentId 外键(现在只运行时读、不落库,事后无法反查用了哪条评估)。
2. IEP 落 baseline 结构化关联(现在基线只是 Child 文本快照)。
3. 训练追踪"两次评估对比"落到 Assessment(现在用 StageEval 的 BASELINE/OUTCOME 两行,与 assessment 表并行未打通)。

### 变更方向(待阶段一完成后细化)
- `Diagnosis` 加 `assessmentId` 列(schema ALTER + 实体 + Mapper + Repository + 生成时记录所用评估)。
- `IepRecord` 加 `baselineAssessmentId` / `baselineDiagnosisId`(明确基线来源)。
- `TrainingCycle` 加 `startAssessmentId`/`endAssessmentId`,或让 StageEval 关联 assessmentId,使"周期起止两次评估"真正复用 assessment 表。
- generateNextIep 的达成度对比可选择性纳入两次 Assessment 分差。

### 阶段二风险
- 中-高。多张表加外键 + schema 迁移(dev H2 用 ADD COLUMN IF NOT EXISTS)+ 多服务(assessment/training 都在 backend,同一服务好些)。需回归 diagnosis/iep/training 全测试。**建议阶段一交付验证后单独规划细化,不与阶段一同批改。**

---

## 执行顺序
先做**阶段一**(环节3),交付验证。阶段二在阶段一稳定后另开计划(涉及数据模型,风险独立)。本次先落阶段一。
