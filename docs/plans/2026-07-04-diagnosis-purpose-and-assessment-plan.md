# 诊断评估页改造:评估目的联动 + 生成施测方案 + 回填上次

## 需求对照现状(先厘清,避免重复劳动)

**需求(1)** 儿童ID下加"评估目的"字段;结合残障类型+目的从量表库筛选"关联量表"下拉(可选可输);输入儿童ID时若上一轮做过评估,自动回填上次的目的+量表。
- 现状:推荐端点 `GET /children/{id}/recommended-scales?purpose=` **已支持障碍+目的筛选**(前几批做的);前端 `recommendedScales(childId,purpose)` 已支持;诊断/评估都能按 childId 查历史(listByChild)。
- **缺口**:诊断页现在"关联量表"是拉全部量表(listScales),没有评估目的字段、没按 childId+purpose 联动筛选、没回填上次。→ 纯前端改造 + 复用已有端点。

**需求(2)** "关联量表"下加"生成指标"按钮:选量表后,大模型结合该儿童档案(障碍特征/基本状态)生成结构化施测方案文档(涵盖量表各维度),供老师线下逐项评估。
- 现状:有 `ScaleItemGenService`(生成量表题目进库),但**语义不同**——那是给量表库补题,这是给具体儿童出一份施测方案。
- **缺口**:新增"生成施测方案"能力(新端点 + service),产出方案文档(不落量表库,供参考/下载)。→ 后端新增 + 前端按钮。

**需求(3)** 多模态生成报告 + 作下轮IEP基线 + 两次评估对比 + 全入库。
- 现状:**基本已实现**——诊断挂多模态素材→生成报告(已有);诊断消费最近评估、Diagnosis.assessmentId 落库(阶段二);IepRecord.baselineAssessmentId(阶段二);StageEval.assessmentId + 两次评估对比 generateNextIep(已有+阶段二);报告/IEP/诊断独立表落档(已有)。
- **缺口**:基本无。仅需确认前端流程顺畅。→ 本次不重复做。

## 结论
本次主要做 **需求(1)前端联动** + **需求(2)新增生成施测方案**。需求(3)已具备,不重复。

## 变更清单

### 后端(需求2:生成施测方案)
1. 新建 `diagnosis/AssessmentPlanService.java`(仿 ScaleItemGenService + DiagnosisService):
   - 入参:Scale(含维度/障碍/目的) + Child 档案摘要(disorderType/disorderLevel/baselineSummary/lastAssessmentBaseline 等非PII概要)。
   - 拼 prompt:要求大模型据量表各评估维度 + 该儿童障碍特征/基本状态,生成一份结构化施测方案(每个维度:评估要点/操作方法/观察指标/评分提示),供老师线下逐项施测。
   - 经 AiGateway(脱敏,child.name 入屏蔽名单)生成叙述文本(方案是叙述文档,非JSON;直接返回文本)。
2. 端点 `POST /api/diagnoses/assessment-plan`(或挂 scale 下),入参 {childId, scaleId},返回方案文本。行级权限 checkChildAccess(childId)。**不落库**(供参考;老师可复制/下载)。或可选落到 diagnosis.inputSummary 供后续生成引用——先不落,保持轻量。
3. 权限:诊断相关端点走 `/api/diagnoses/**`(SUPER_ADMIN/TEACHER/MANAGER,阶段二已放开)。

### 前端(需求1+2)
4. `views/DiagnosisView.vue` 建诊断卡片:
   - 儿童ID 下**加"评估目的"下拉**(ASSESSMENT_PURPOSES:筛查/诊断/功能评估/疗效,可空)。
   - "关联量表"改为**联动筛选**:childId + purpose 变化时,调 `recommendedScales(childId, purpose)` 填充下拉(可选可输——el-select filterable allow-create);childId 为空或无推荐时回退 listScales(全部)。
   - **回填上次**:输入 childId 后,调新接口/复用 listDiagnosesByChild 取该儿童最近一次诊断,自动带出其 scaleId(+ 若能反查目的);给提示"已带出上次评估:量表X"。
   - "关联量表"下**加"生成指标"按钮**:选量表后点击→调生成施测方案端点→弹窗/文本区展示方案文档(可复制/下载),供老师线下施测参考。
5. `api/diagnosis.js`:加 `generateAssessmentPlan({childId, scaleId})`。
6. `api/children.js`:已有 recommendedScales(childId,purpose),复用。回填上次可能需要一个"取上次诊断"的便捷调用(listDiagnosesByChild 已有)。

### 测试
7. 后端:AssessmentPlanService 端点测试(stub AiGateway 返回固定方案文本,断言返回非空、权限 403/行级)。
8. 前端:build 绿。

### 收尾
9. reactor 测试绿;重打包 agent-assessment;重启验证;记 CLAUDE_CHANGES。

## 待确认(执行时)
- 回填上次的"评估目的":Assessment/Diagnosis 表**没存 purpose 字段**(purpose 是量表属性,不是评估记录属性)。所以"回填上次目的"只能取上次量表的 purpose(量表自带),或不回填目的只回填量表。执行时按"回填上次量表 + 该量表的 purpose 作为目的默认值"实现。
- 施测方案是否要落库/可下载 PDF:先做"生成+页面展示+可复制",PDF 下载暂不做(可后续加,复用 PdfExporter)。

## 风险
- 中。后端新增一个纯生成端点(不改数据模型),风险低。前端 DiagnosisView 建诊断区交互增较多(目的字段+联动+回填+方案弹窗)。
- 需求(3)已具备,不动,避免回归。
- 仅 agent-assessment 重打包重启。
