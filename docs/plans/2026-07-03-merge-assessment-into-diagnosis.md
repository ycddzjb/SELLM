# 量表评估整合进多模态诊断

## 需求
"智能评估"下的"量表评估"功能孤立(出分后只能跳报告,与诊断零关联)。要把量表评估整合进多模态诊断;移除"量表评估"二级菜单。方案 C:前端诊断页内嵌量表答题 + 后端诊断生成时消费量表结果。

## 现状(已探明)
- 量表评估:AssessmentView 选儿童+目的+量表→el-rate 答题→`POST /assessments`(submit)→计分存 Assessment(totalScore/bandLabel/interpretation)+写 child.lastAssessmentBaseline→唯一出口跳 /report。**与诊断零关联**。
- 多模态诊断:DiagnosisView 建诊断(childId+scaleId+structuredInput)→挂素材→generate→编辑→定稿。`generate` 聚合[素材识别文本 + inputSummary + 量表维度名 + RAG],**从不读 Assessment 分数**。scaleId 只贡献维度名。
- Assessment `listByChild` 按 id DESC(最近在前);`AssessmentAppService.submit` 已可复用。

## 设计
两条腿一起:
1. **后端(数据整合)**:`DiagnosisAppService.generate` 注入 `AssessmentRepository`,按 childId 取最近一条 Assessment(优先匹配诊断的 scaleId,无则取最近任意),把"量表评估结果(总分/分段/解读)"作为独立输入拼进 prompt。`DiagnosisService.generate` 增一个 `assessmentSummary` 参数,在 prompt 里作为"量表评估结果"段。诊断从此真正消费评估分数——即使评估是在别处做的。
2. **前端(交互整合)**:DiagnosisView 的"建诊断"卡片内嵌量表答题:选量表(默认拉推荐,可切全部)→ el-rate 逐题打分(复用 AssessmentView 那套)→ 建诊断时先 `submitAssessment({childId,scaleId,answers})` 计分,再 `createDiagnosis`。答题可选(不填也能建诊断,退化为原纯多模态流程)。展示刚出的量表分数供参考。
3. **移除菜单**:MainLayout 智能评估二级菜单去掉"量表评估"项;删/停用 AssessmentView 路由(保留组件文件不删,仅移除菜单+路由入口,避免牵连 report 链路)。/report 仍可用(报告基于 assessmentId,不受影响)。

## 变更清单

### 后端 backend(agent-assessment)
1. `DiagnosisAppService.java`:构造器注入 `AssessmentRepository`;`generate` 里查 `assessmentRepository.listByChild(childId)` 取最近一条(优先 scaleId 匹配),格式化成 summary 文本(如"量表评估:总分X·分段Y;解读Z"),传给 diagnosisService.generate。无评估则传 null。
2. `DiagnosisService.java`:`generate` 方法签名加 `String assessmentSummary` 参数;prompt 里若非空,加"量表评估结果: ..."段(在结构化训练表现之后、素材之前)。
3. 若有 DiagnosisService 单测(签名变),同步改调用。

### 前端 frontend
4. `views/DiagnosisView.vue`:
   - "关联量表"下拉保留;新增"量表评估(可选)"区:选量表后拉题目(getScale)→el-rate 答题;有答题则 onCreate 时先 submitAssessment 再 createDiagnosis,展示得分。
   - 引入 assessments.js 的 submitAssessment、scales.js 的 getScale、meta 的 ASSESSMENT_PURPOSES(目的可选)。
   - childId 变化时可拉推荐量表(recommendedScales)——沿用 AssessmentView 逻辑,可选。
5. `layouts/MainLayout.vue`:智能评估 el-sub-menu 去掉 `<el-menu-item index="/assessment">量表评估</el-menu-item>`。
6. `router/index.js`:移除 `assessment` 路由(或保留组件、仅去菜单——二选一;倾向移除路由入口,组件文件留存不删)。
7. `views/DashboardView.vue` / LandingView:若有指向 /assessment 的卡片/链接,一并清理(探查时确认)。

### 测试 backend
8. 诊断消费评估的测试:建 child→submit 一次 assessment→建诊断→generate,断言生成走通(mock AiGateway 的现有诊断测试若在,扩一条含 assessment 的);或至少保证 DiagnosisService 新参数不破坏现有诊断测试。
9. 现有 AssessmentApiTest 保持不变(submit 端点仍在,内嵌答题复用它)。

### 收尾
10. reactor 构建 `backend/mvnw -f pom.xml -pl backend -am test` 全绿。
11. 前端 build 绿。
12. 重打包 assessment jar + 重启 agent-assessment(Nacos)。
13. 经网关端到端:建 child→诊断页内嵌答题建诊断→generate 走通,诊断 prompt 含量表分数(mock 模型下看链路通)。
14. 追加 dev_workspace/.claude/CLAUDE_CHANGES.md。

## 待确认(执行时)
- 探查 DashboardView/LandingView/其它组件是否有 /assessment 跳转,一并清理避免死链。
- 是否有针对 DiagnosisService.generate 旧签名的单测,改签名后同步。
- report 链路(/report 基于 assessmentId)保留不动;移除的只是"量表评估"独立菜单入口,不删除评估/报告后端能力。

## 风险
- 中。改 DiagnosisService.generate 签名(内部方法,影响面可控);前端 DiagnosisView 增答题交互(较多 UI)。
- 内嵌答题设为可选,不填则诊断退化为原多模态流程,不破坏现有诊断。
- 仅 agent-assessment 重打包重启。report 链路与 AssessmentView 组件保留,可回退。
