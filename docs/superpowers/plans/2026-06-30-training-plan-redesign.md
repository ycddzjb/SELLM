# 训练方案独立改造:微技能密集干预新表单 + 生成理念

> 训练方案(PLAN)从共用 LessonPanel 独立为专属组件 TrainingPlanPanel,表单与生成理念全面重构,聚焦"针对单个学生的微技能密集干预/高频回合试次/逐试次数据记录/行为塑造"。教学方案(LESSON)不受影响。

## 现状(已勘察)
- 训练方案(PLAN)/教学方案(LESSON)共用 `LessonPanel.vue`(type prop 区分),字段完全相同(特教类型/学段/学科/场景/领域/班级构成)。
- Python `_teaching_prompt` task=plan 现输出【学情分析】【训练目标】...,理念仍是"分层教学",非"微技能密集干预"。
- 后端 `GenerateContentRequest.options` 是自由 Map,新字段直接塞进 options 即可,无需改 DTO 结构。
- DISORDER_TYPES 8 类(ASD/发育迟缓/智力/语言/感统/脑瘫/ADHD/听视障);teachingMeta 有 TEACHING_STAGES(学段)。

## 核心设计决策
1. **训练方案独立成新组件 `TrainingPlanPanel.vue`**(不再共用 LessonPanel),挂到 TeachingView 的"训练方案"tab(type=PLAN)。教学方案继续用 LessonPanel。避免共用组件被 v-if 污染。
2. **训练方案新增选项常量**放 `teachingMeta.js`(TRAINING_* 前缀),与教学选项隔离。
3. **残障等级按类型专业分级**(经确认):建 `DISORDER_LEVELS` 映射,选残障类型后合并去重出候选等级,多选类型时并集;允许手写(el-select allow-create)。
4. **落库/优化/删除复用现有 teaching-content 流程**(contentType=PLAN,options 承载新字段)。生成端点仍 `draftContentGen`/`optimizeAndSave`。
5. **Python task=plan 理念重写**:微技能密集干预 + 高频回合试次 + 逐试次数据记录 + 行为塑造,剔除情感/拓展目标。

## 9 条需求映射(表单字段,全部进 options)

| # | 需求 | 实现 |
|---|---|---|
| 1 | 干预理念 | Python task=plan prompt 重写(见下) |
| 2 | 教学场景→**训练场景**,列表=资源教室/个训室(一对一) | 新常量 `TRAINING_SCENES=[资源教室, 个训室(一对一)]`;label"训练场景" |
| 3 | 特教类型→**残障类型**,显示全部残障类型,**多选** | 用 DISORDER_TYPES,el-select multiple;label"残障类型";options.disorderTypes=[label...] |
| 4 | +**残障等级**,自动适配所选类型常见等级,支持手写 | DISORDER_LEVELS 映射;按已选 disorderTypes 合并候选;multiple+allow-create;options.disorderLevels |
| 5 | 教学主题→**训练主题** | form.title,label"训练主题" |
| 6 | +**训练周期**,下拉=季度/月份/半月 | `TRAINING_CYCLES=[季度,月份,半月]`;options.trainingCycle |
| 7 | +**训练次数**,整数输入 | el-input-number(min1,整数);options.trainingCount |
| 8 | 教学学段→**学生学段** | 复用 TEACHING_STAGES;label"学生学段";options.stage |
| 8'| 去掉**教学学科** | 训练方案表单不含 subject |
| 9 | 教学领域→**训练维度**,11项固定列表,**多选** | `TRAINING_DIMENSIONS=[认知,语言与沟通,社会交往,社会适应,情绪与行为,生活自理,粗大动作,精细动作,感官知觉,学业与职业,休闲娱乐]`;multiple;options.dimensions |

> 训练方案表单**去掉**:教学学科、教学领域(旧6项)、班级人数/构成(微技能干预是"单个学生",非班级)。**保留/改造**:训练主题、残障类型(多选)、残障等级(多选适配)、学生学段、训练场景、训练周期、训练次数、训练维度(多选)。

## 残障等级映射(DISORDER_LEVELS,需求4)
```
ASD(孤独症): 需支持(一级) / 需大量支持(二级) / 需非常大量支持(三级)
INTELLECTUAL(智力障碍): 轻度 / 中度 / 重度 / 极重度
DEVELOPMENTAL_DELAY(发育迟缓): 轻度 / 中度 / 重度
LANGUAGE(语言障碍): 轻度 / 中度 / 重度
SENSORY_INTEGRATION(感统失调): 轻度失调 / 中度失调 / 重度失调
CEREBRAL_PALSY(脑瘫): GMFCS Ⅰ级 / Ⅱ级 / Ⅲ级 / Ⅳ级 / Ⅴ级
ADHD: 轻度 / 中度 / 重度
HEARING_VISION(听视障): 一级 / 二级 / 三级 / 四级
```
选多类型时候选等级取并集去重;手写补充(allow-create)。

## 实施步骤

### 前端
1. `teachingMeta.js`:加 TRAINING_SCENES / TRAINING_CYCLES / TRAINING_DIMENSIONS / DISORDER_LEVELS(引用 meta.js DISORDER_TYPES)。
2. 新建 `components/TrainingPlanPanel.vue`:专属表单(训练主题/残障类型多选/残障等级多选适配/学生学段/训练场景/训练周期/训练次数/训练维度多选)+ 生成(draftContentGen,contentType=PLAN)+ 上传初稿优化(optimizeAndSave)+ 列表/删除(复用 listContents('PLAN')/deleteContent)。镜像 LessonPanel 的生成/优化/删除逻辑,但表单与 buildOptions/backgroundText 换成训练字段。残障等级候选:computed 依据已选 disorderTypes 从 DISORDER_LEVELS 合并。
3. `TeachingView.vue`:训练方案 tab 换成 `<TrainingPlanPanel />`(替 `<LessonPanel type="PLAN"/>`)。
4. `npm run build` 绿。

### Python(ai-smart-layer/app/agents/teaching.py)
5. `_teaching_prompt` task=plan 理念重写:
   - 定位:面向单个学生的**微技能密集干预训练方案**,非集体授课。
   - 强调:高频回合试次(discrete trials)、逐试次数据记录、行为塑造(塑造/链锁/提示与渐褪/强化),剔除情感/拓展目标。
   - 读新 options:disorderTypes(多)、disorderLevels(多)、stage、trainingScene、trainingCycle、trainingCount、dimensions(多)。
   - 输出结构:【学生与目标行为分析】【微技能分解(可操作、可计数)】【训练目标(行为可量化)】【回合试次设计(SD-反应-后果, 每次训练回合数/试次数)】【提示与强化策略】【逐试次数据记录表设计】【周期与频次安排(结合训练周期/次数)】。
   - _prompt_designer 的 plan 分支同步理念(供"提示词"模式)。
6. `_LAYERED_SKELETON` 是教学分层骨架,训练方案 prompt **不引用**它(避免带回"分层教学"理念)。

### 后端
7. 无需改动:options 是自由 Map,新字段(disorderTypes/disorderLevels/trainingScene/trainingCycle/trainingCount/dimensions)直接透传到 Python;HttpSmartLayerClient.generateContent 已把 options 整体塞 body。确认 contentType=PLAN 走 teaching-content 落库正常。

## 测试
- Python:test_teaching 加/改 plan 用例(传新 options,断言 content 非空 + 走 optimize/plan 分支)。
- 前端:npm run build 绿;手工核对表单字段(残障多选、等级适配、维度多选、去掉学科)。
- 后端:teaching agent 现有测试保持绿(PLAN 落库路径未变)。

## 全局约束
- 教学方案(LESSON)零影响:不动 LessonPanel 的 LESSON 行为。
- 五红线:脱敏出网(残障类型/等级/主题经 requirement/options 出网,subjectNames 屏蔽姓名)、AI 产草案(生成进草稿,优化即落库沿用上轮)、Python 只见脱敏文本。
- 数据隔离:PLAN 与 LESSON 靠 content_type 分,已验证;新字段只在 PLAN options。
- 改完追加 CLAUDE_CHANGES.md。

## 风险
- 训练方案落库仍走 teaching-content(content_type=PLAN),与教学方案同表不同 type,列表/档案已按 type 隔离,无串。
- 残障等级"专业分级"是常见约定,非强制标准;允许手写兜底非常规情况。
- Python plan 理念大改,若真实模型输出需调优,可迭代 prompt(不阻断,mock 仍产占位)。
- 训练维度/残障类型多选传数组,options Map 已支持(qtype 类似先例)。
