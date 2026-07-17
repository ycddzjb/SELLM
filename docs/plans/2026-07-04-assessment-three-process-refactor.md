# 智能评估重构:三过程(诊断评估/IEP/训练追踪)+ 生成可打分题目

## 用户反馈(要解决的)
1. "生成指标"产的是叙述方案文档,不能打分、只弹窗、不落库、不可编辑。→ 改为**生成可打分题目,写回量表+自动配分段,落库可编辑**,老师据此逐项打分计分。
2. 需求3在前端没体现;智能评估应是**三个过程:诊断评估→IEP→训练追踪**,导航收敛、三过程首尾串接成闭环。

## 已定决策
- 生成可打分题目:**写回 scale_item + 自动配 score_band**,复用现有计分引擎(submitAssessment 绑 scaleId+score_band)。
- 导航收成三过程;report 并入诊断评估(不再单列);一次做完整重构。

## 探查关键结论
- 训练追踪:后端14端点前端**全接了**,需求3的"两次评估对比→下轮IEP"功能已在 TrainingView,只是藏在平铺菜单里。
- IEP:断点——定稿后无"进入训练周期"入口;历史IEP列表(listIepsByChild)未展示。
- report:与诊断链路平行重复,量表评估已并入诊断,report 应并入。
- 计分强约束:scoring 要求 scale 有 score_band、每题必答、总分命中分段。所以生成题目落库必须**同时补 score_band**。

## 变更清单

### 一、生成可打分题目(改造需求1)
后端:
1. 复用/改造 `ScaleItemGenService`(已产 List<ScaleItemDto>):已能生成 stem/dimension/maxScore 题目。新增能力:**同时生成 score_band 分段建议**(总分区间→标签→解读),使生成结果可直接计分。或:题目落库后按 maxScore 总和自动生成 2-3 档默认分段(正常/临界/异常),超管可改。
2. 端点:诊断页的"生成指标"改调**新的"生成可打分题目"端点**——`POST /api/scales/{scaleId}/generate-items` 已存在(返回题目草案)。改造:前端拿到草案后,允许老师编辑,再走 `PUT /api/scales/{scaleId}` 落库(题目+分段一起存)。若量表无分段则自动补默认分段。
3. 关键:落库后该量表即可在诊断页"现场答题"计分(submitAssessment 链路已通)。

前端 DiagnosisView:
4. "生成指标"按钮改为:调 generate-items → 得到可打分题目草案 → **可编辑的题目列表**(stem/dimension/maxScore,复用量表编辑的题目控件)→ 确认后 updateScale 落库到当前量表 → 提示"题目已存入量表,可现场答题" → 现场答题区自动刷新用新题目。
5. 去掉旧的"施测方案文本弹窗"(generateAssessmentPlan);AssessmentPlanService 端点保留或删除(倾向保留后端,前端不再入口)。

### 二、导航收成三过程
6. `MainLayout.vue` 智能评估 el-sub-menu 改 3 子项:
   - 诊断评估 `/diagnosis`(含量表评估+报告)
   - IEP `/iep`
   - 训练追踪 `/training`
   - 移除 `/report` 菜单项(功能并入诊断;路由保留兼容 ChildDetailView 跳转,或改跳诊断)。
7. 三过程首尾串接(补跨过程入口):
   - 诊断评估定稿 → 已有"据此生成 IEP →"(goIep diagnosisId)✅ 保留。
   - **IEP 定稿 → 新增"建立训练周期 →"** 按钮:router.push /training?childId=&iepId=&diagnosisId=,TrainingView 自动带入建周期。
   - 训练追踪 生成下轮IEP → 已有 goIep(iepId)✅。
   - 训练追踪 → 新一轮:下轮IEP定稿后可再建周期(闭环)。

### 三、IEP 过程补全
8. `IepView.vue`:
   - 加"该儿童历史 IEP 列表"(listIepsByChild):可回看/切换。
   - 定稿后加"建立训练周期"入口(见上)。
   - 展示 IEP 关联(来源 diagnosisId/reportId、cycleId、baselineAssessmentId 若有)。

### 四、训练追踪 UX(功能已全,补体验)
9. `TrainingView.vue`:childId 支持从 query 带入(IEP 跳转过来自动填);历史阶段评估可回看(getStageEval 已定义未用)。趋势图暂不做(表格够用)。

### 五、report 并入
10. ReportView 保留(旧 assessmentId 链路兼容),但从主菜单移除;ChildDetailView 里指向 /report 的跳转评估是否保留待定(倾向保留,不破坏旧数据)。

### 测试 + 收尾
11. 后端:生成题目+自动分段的测试(stub AiGateway);计分链路回归。
12. 前端 build 绿。
13. reactor 测试绿;重打包 agent-assessment;重启验证;记 CLAUDE_CHANGES。

## 执行顺序(一次做完,但按此序降风险)
先做"一、生成可打分题目"(最具体、可独立验证),再做"二/三/四 导航与串接"(纯前端为主),最后"五 report 并入"。

## 待确认(执行时)
- 自动分段规则:题目 maxScore 总和为满分,默认切 3 档(如 0~40%正常 / 40~70%临界 / 70~100%异常)?还是让 AI 连分段一起生成?倾向"AI 生成题目 + 后端按满分自动切默认档,超管可改"。
- generateAssessmentPlan(施测方案文本)端点:后端保留(未来可能有用),前端移除入口。

## 风险
- 中-高。涉及前端三个 View 大改 + 导航 + 生成题目落库+分段。数据模型基本不动(复用 scale_item/score_band)。
- 训练追踪功能已全,主要是导航暴露+串接,风险低。
- 仅 agent-assessment 重打包重启。
