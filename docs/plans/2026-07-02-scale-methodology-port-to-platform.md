# 量表方法学移植到 dev_workspace 平台 — 完整计划

## 背景与澄清
之前误把"量表选表方法学"改动做到了**工作目录单体**(D:\works\test\SELLM\{backend,frontend})。用户真正要改的是 **dev_workspace 多Agent平台的 agent-assessment 管理端**。本计划把单体那套改动**完整移植**到平台;单体已有改动**保留不动**(作参考)。

## 平台现状(已探明)
- 平台 scale 模块 = "单体改动前"状态,新字段/枚举**一个都没有**,全部"从头加"。
- **关键结构差异**:`DisorderType` 在共享模块 `sellm-common-core`(不在 backend),被 6 个模块依赖。`AssessmentPurpose` 也应放 common-core。
- **ChildController 差异**:平台 recommendedScales 用 `[,，、]` 拆分 child.disorderType 取并集(单体是单值);移植 purpose 过滤要适配这套循环。
- 平台前端(meta.js/ScaleLibraryView/AssessmentView/children.js)也是基础版,全部从头加。
- 平台有独立 `dev_workspace/.claude/CLAUDE_CHANGES.md`,变更记这里。
- 构建:Maven reactor,根 pom 在 dev_workspace/,wrapper 只有 backend/mvnw。common-core 已 install 本地仓。

## 移植设计(与单体一致的决策)
- 障碍类型:common-core DisorderType 加 `ADAPTIVE_BEHAVIOR("适应行为")` 第9类。
- 评估目的:common-core 新建 `AssessmentPurpose` 枚举(SCREENING/DIAGNOSIS/FUNCTIONAL/EFFICACY,CSV多值,validateCsv/fromCsv,镜像 DisorderType)。
- scale 表加6列:purpose VARCHAR(64)、age_min_months INT、age_max_months INT、admin_cost VARCHAR(8)、has_local_norm BOOLEAN、psychometric_notes VARCHAR(1024)。年龄单位月。
- 推荐端点加 `?purpose=` 按目的CSV交集过滤(年龄维留TODO,Child无月龄字段)。
- 默认量表库:seed 27 个常用量表(9类障碍×4目的),CARS 保留演示题目,其余目录头信息。

## 变更清单

### A. 共享模块 sellm-common-core
1. `common/DisorderType.java`:加 `ADAPTIVE_BEHAVIOR("适应行为")`。
2. `common/AssessmentPurpose.java`(新建):4值枚举+label+validateCsv+fromCsv。
3. test `common/DisorderTypeTest.java`:`hasSize(8)`→9,加 ADAPTIVE_BEHAVIOR 断言。
4. test `common/AssessmentPurposeTest.java`(新建):镜像单体。

### B. backend(agent-assessment)
5. `scale/Scale.java`:加6字段+getter+全参构造器(保留旧构造器委托)。
6. `resources/schema.sql`:加6条 `ALTER TABLE scale ADD COLUMN IF NOT EXISTS`。
7. `resources/mybatis/ScaleMapper.xml`:scaleHeadMap 加映射;SELECT用 <sql> 片段统一列清单;insertScale/updateScale 加列。
8. `scale/ScaleRepository.java`:抽 buildScale 统一读列(INT null兜底/Boolean直取);toHeadMap 统一写列+AssessmentPurpose.validateCsv。
9. `scale/dto/ScaleRequest.java`+`ScaleResponse.java`:加字段+of()赋值。
10. `scale/ScaleController.java`:toScale() 传新字段。
11. `child/ChildController.java`:recommendedScales 加 `@RequestParam(required=false) String purpose`;在平台既有的"多类型拆分取并集"循环里加 purpose CSV 交集过滤;非法目的码400。
12. `resources/seed-dev.sql`:补 CARS 新字段值+新增26个常用量表(9类障碍×4目的,与单体同一份清单)。

### C. 平台前端 dev_workspace/frontend
13. `api/meta.js`:DISORDER_TYPES 加 ADAPTIVE_BEHAVIOR;加 ASSESSMENT_PURPOSES+purposeLabel+purposeCsvToLabels+ADMIN_COSTS+adminCostLabel。
14. `api/children.js`:recommendedScales(childId, purpose) 加参数。
15. `views/ScaleLibraryView.vue`:表格加 评估目的/适用月龄/成本/本土常模 列;表单加 purpose多选/月龄区间/成本/常模/信效度控件;form/resetForm/openEdit回填/onSave payload 五处加字段;ageRangeLabel 辅助。
16. `views/AssessmentView.vue`:加"评估目的"筛选下拉;reloadScales 传 purpose;量表选项 label 补目的标签。

### D. 测试(backend)
17. `scale/ScaleApiTest.java`:加带新字段创建读回+非法目的400用例(HashMap body)。
18. `scale/ScaleRepositoryTest.java`+test `resources/scale-seed.sql`:补新列,加读回/往返/非法目的/空值用例。
19. `child/RecommendedScalesApiTest.java`:seed 加 purpose,加 DIAGNOSIS/EFFICACY 维度匹配+非法400用例。

### E. 构建验证与收尾
20. reactor 构建:`cd dev_workspace && backend/mvnw -f pom.xml -pl backend -am test`(common-core 改动被一并编译)。common-core 测试也要跑到。若 wrapper 路径问题,退化为 `backend/mvnw -f ../sellm-common-core/pom.xml install` 先装 common-core 再测 backend。
21. 全绿后重启 agent-assessment(带 `SELLM_NACOS_ENABLED=true`,dev profile),等 Nacos 重注册。
22. 平台前端已在跑(5173),Vite 热更;必要时 `npm run build` 验证可编译。
23. 端到端验证:经网关8888 登录→GET /api/scales 看新字段→recommended-scales?purpose= 三档验证(DIAGNOSIS/EFFICACY/非法400)。
24. 追加 `dev_workspace/.claude/CLAUDE_CHANGES.md` 记录(非单体那份)。

## 待执行时确认
- Child 无月龄/出生日期字段(平台同单体),年龄维推荐过滤留 TODO,不阻塞。
- dev H2 库 `dev_workspace/backend/data/asd_dev`:schema.sql 用 ADD COLUMN IF NOT EXISTS 幂等加列;seed MERGE 幂等。若报列缺失删 data/ 重建。

## 风险
- **中**。改共享模块 common-core 波及整个 reactor,但只做向后兼容追加(枚举末尾加值+新增类),不改现有签名。构建时 -am 确保依赖模块同步编译。
- 其它 agent(teaching/research/aids/qa)当前进程仍用旧 common-core jar 运行——它们不感知新枚举,无影响;除非重启它们,否则不用重新 build。只有 agent-assessment 需要重 build+重启。
- 重启 agent-assessment 期间平台登录会短暂 503(该服务下线到 Nacos 注册完成),约十几秒。
