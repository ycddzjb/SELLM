# 儿童档案季度目标 + 训练周期粒度分流(IEP教育计划/训练计划)

> 三块:(A)儿童档案"年度IEP方案"改名"年度IEP目标"+新增"季度干预目标"字段;(B)训练周期选项改为 学年/学期/季度/月份;(C)按周期粒度分流生成——学年/学期→IEP教育计划(宏观蓝图),季度/月份→IEP训练计划(专项密集干预)。

## 现状(已勘察)
- child 有 annualIepSummary(年度IEP方案概要)、monthlyGoal(月度干预目标),无季度。四件套用 Map+putExtended/toChild 模式(disorderLevel 刚加过,照抄)。
- ChildDetailView 展示区(descriptions)+编辑区(dialog form)+ editForm/openEdit/onSaveFields 三处引用这些字段。
- TRAINING_CYCLES = [季度/月份/半月]。
- Python teaching.py task=plan 已读 opts.trainingCycle;当前统一走"微技能密集干预"理念(训练计划)。
- 前端训练方案 buildOptions 已传 trainingCycle(label)。

## A. 儿童档案季度干预目标(新增字段)

### 后端 child 加 quarterlyGoal
- schema:`ALTER TABLE child ADD COLUMN IF NOT EXISTS quarterly_goal VARCHAR(1024);`
- Child 实体 + getter/setter;ChildMapper.xml(resultMap/allColumns/insert/update);ChildRepository(toChild set + putExtended put);ChildRequest + ChildResponse(字段+构造+of+getter)。照 disorderLevel/monthlyGoal 模式镜像。
- ChildController.applyExtended 加 child.setQuarterlyGoal(req.getQuarterlyGoal())。

### 前端 ChildDetailView
- 展示区:"年度IEP方案"label 改为"年度IEP目标";其下加"季度干预目标"(child.quarterlyGoal),再是"月度干预目标"(现有)。顺序:年度IEP目标 → 季度干预目标 → 月度干预目标。
- 编辑区 dialog:同样改名 + 加季度干预目标输入;editForm 加 quarterlyGoal;openEditFields 回填;onSaveFields payload 带 quarterlyGoal。

## B. 训练周期选项
- teachingMeta TRAINING_CYCLES 改为:[学年, 学期, 季度, 月份](去掉半月;新增学年/学期)。

## C. 按周期粒度分流:IEP教育计划 vs IEP训练计划

### 分流规则
- 学年/学期 → **IEP教育计划**:"教什么、学什么"整体宏观蓝图,特教教师主导,面向学业/生活/社交综合领域,周期学期/学年。
- 季度/月份 → **IEP训练计划**:"补哪项、练哪项"专项康复脚本,康复师/治疗师主导,针对具体技能缺陷(构音/运动/感统/行为)高频数据驱动密集干预,周期周/月(现有微技能密集干预理念)。

### Python teaching.py task=plan 分流
- 读 opts.trainingCycle,判断粒度:cycle in {学年,学期} → 教育计划分支;{季度,月份} → 训练计划分支(现有理念)。
- **教育计划分支**(新):prompt 定位"IEP个别化教育计划(宏观教育蓝图)",特教教师视角,综合领域(学业/生活/社交/沟通/运动等),结构:【学生整体发展现状】【年度/学期教育总目标(分领域)】【各领域学期目标与教学重点】【教育安排与资源支持】【评估与调整机制】。不用微技能/回合试次(那是训练计划的)。
- **训练计划分支**(现有):保留当前五大板块微技能密集干预 prompt(季度/月份)。
- _prompt_designer 的 plan 分支同理按 cycle 分流(可选,先做正文生成)。

### 前端提示(可选增强)
- 训练方案页:选学年/学期时提示"将生成 IEP 教育计划(宏观)";选季度/月份提示"将生成 IEP 训练计划(专项)"。轻量,help 文案即可。

## 测试
- 后端:child 加 quarterlyGoal 后 CRUD 存取(建/查/改);全 reactor 编译;325 测试不回归(删 dev 库重建若脏)。
- Python:test_teaching 加 plan 教育计划(cycle=学期)与训练计划(cycle=月份)两用例,断言 content 非空 + 走对应分支。
- 前端 build 绿。

## 全局约束
- 五红线:脱敏出网、AI 只产 DRAFT、Python 不直连业务库。
- child.quarterlyGoal 明文(同 monthlyGoal 级)。
- 训练方案落库仍 content_type=PLAN(教育/训练计划都是 PLAN,靠 trainingCycle 区分理念);不新增 type。
- 教学方案/课后练习零影响。
- 改完 CLAUDE_CHANGES.md。

## 里程碑
1. 后端 child 加 quarterlyGoal(四件套+DTO+Controller),编译+测试绿。
2. 前端 ChildDetailView 改名+季度目标(展示+编辑)。
3. teachingMeta TRAINING_CYCLES 改学年/学期/季度/月份。
4. Python teaching.py task=plan 按 cycle 粒度分流(教育计划新分支 + 训练计划保留)。
5. 前端训练方案提示(可选)+ build;联调重建镜像验证两类计划生成。

## 风险
- **分流判断在 Python 靠 trainingCycle 中文 label 匹配**(学年/学期/季度/月份);label 改动需与前端 TRAINING_CYCLES 一致(硬编码中文,已在 teachingMeta 固定)。
- IEP教育计划与现有 iep 模块的"IEP"概念可能语义重叠——此处是训练方案模块内按周期产出的"教育计划"文本(content_type=PLAN),与独立 iep 模块(诊断后 IEP)不同源,不冲突,但需在文案/文档说明避免混淆。
- 存量训练方案 trainingCycle 可能是旧值(季度/月份/半月);半月归入训练计划(默认训练计划分支兜底)。
