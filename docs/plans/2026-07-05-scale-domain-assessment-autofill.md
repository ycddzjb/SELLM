# 诊断评估:量表按功能域显示+逐项录入+结果自动分析回填训练表现

## 需求
选定 VB-MAPP/PEP-3(或任何量表)后:①显示量表要评测的功能域+具体题目;②老师逐项录入评测结果;③据各功能域内涵+评测结果自动分析,填入"训练表现"框(可编辑);④修订后形成结构化个性化评测报告。

## 已定决策
- 题目来源:**AI 生成代替题**(ScaleItemGenService,不复现 VB-MAPP/PEP-3 官方版权题库)。
- 分析粒度:**按功能域(dimension)分组显示 + 分维度聚合计分 + 自动分析回填训练表现**。

## 现状与差距(已探明)
- VB-MAPP/PEP-3 仅量表头,无 scale_item/score_band → 需先用"生成指标"补题(已具备该能力)。
- 计分引擎只出总分,AssessmentResult 无维度字段;前端答题平铺不分组 → 需加分维度。
- 训练表现纯手填,量表分只以总分文本进诊断 prompt,维度分未进 → 需加自动分析回填。
- 可复用范式:StageEvalService.summarizeScores/computeDelta(按项聚合+达标判定)、DiagnosisService(分段叙述生成)。

## 变更清单

### 一、按功能域分组答题(前端)
1. DiagnosisView.vue 现场答题区:把 scaleItems 按 dimension 分组渲染(每个功能域一个小标题 + 该域题目 el-rate)。无 dimension 的归"综合"。
2. 生成指标(已有)已能按维度产题;VB-MAPP/PEP-3 选中后老师先点"生成指标"补题(或超管预先补好),再按域答题。

### 二、计分引擎加分维度聚合(后端)
3. 新增"按维度得分"能力。方案:不改动现有 DefaultScoringEngine 计分主链(总分/分段不变,避免回归),**新增一个分维度聚合方法**(仿 StageEvalService.summarizeScores):据 scale.items 的 dimension + answers,算每个功能域的 [得分和/满分和/达标率]。
4. 放在哪:新增 `assessment/DomainScoreService`(或在 AssessmentAppService 内),submit 时一并算出分维度结果。AssessmentResult 或 AssessmentResponse 加 `domainScores`(List<{dimension,score,maxScore,rate}>)。

### 三、结果自动分析→回填训练表现(核心)
5. 新增端点 `POST /api/assessments/{id}/analyze`(或诊断侧 `POST /api/diagnoses/analyze-assessment`):据该次评估的分维度得分 + 量表各功能域内涵,经 AiGateway 生成一段**结构化评测表现分析文本**(每功能域:表现水平/优势/不足),返回文本。仿 StageEvalService.generateNarrative。
6. 前端:量表答题提交计分后,自动(或点"AI分析")调该端点→把返回的分析文本**填入 structuredInput(训练表现)框**,老师可编辑。
7. 之后走现有:训练表现进 createDiagnosis→诊断 generate→结构化诊断报告(已具备)。

### 四、诊断 prompt 带维度分(增强,可选)
8. DiagnosisAppService 的 assessmentSummary 现只传总分;可扩展带分维度得分,让诊断报告也基于功能域。低优先,先做 1-3。

## 分阶段(降风险)
- 阶段A(核心):按功能域分组答题(前端) + 分维度聚合计分(后端) + 自动分析回填训练表现(端点+前端)。
- 阶段B(增强):诊断 prompt 带维度分。

本次做阶段A。

## 关键约束
- **不预置/不复现 VB-MAPP/PEP-3 官方题目**;题目一律 AI 生成的代替题,页面明示"AI 生成参考题,非官方题库"。
- 分维度聚合纯 Java 算(不出网);只有"分析文本生成"出网,走 AiGateway 脱敏。
- 计分主链(总分/score_band)不动,分维度是附加信息,避免破坏现有 submitAssessment/计分测试。

## 待确认(执行时)
- 分维度"达标"阈值:沿用 StageEvalService 的 maxScore×0.8?还是量表分段?先用 0.8 与训练模块一致。
- 自动回填是"提交即自动填"还是"点AI分析按钮再填":倾向后者(可控,避免误填),给个按钮。

## 风险
- 中。后端加分维度聚合(新增不改旧)+ 新分析端点;前端答题区分组重构 + 回填。计分主链不动,回归面可控。
- 仅 agent-assessment 重打包重启。真分析文本依赖真实模型(smartlayer),mock 下出占位。
