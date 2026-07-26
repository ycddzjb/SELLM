# 训练周期期初/期末双基线 + 两类跟踪评估报告

> 选项二完整路线。扩展 training 模块:每个训练周期记录「期初基线」和「期末基线」两个独立评估点;阶段评估对比改为"同周期期初 vs 期末";新增"建档基线 vs 最后一次训练后基线"的整体纵向对比报告(手动触发)。

## 决策(已确认)
- **期初基线 = 周期开始时重新评估的独立点**(非上周期期末)。每周期两个独立评估:BASELINE(期初)+OUTCOME(期末)。
- **③-B 单周期对比**:期末 OUTCOME vs 本周期 BASELINE(同周期前后),取代现状"本期 vs 上一周期"。
- **③-A 整体纵向对比**:建档基线(child.baselineSummary) vs 最后一次训练后基线(最末 OUTCOME),手动按钮触发生成报告。

## 现状关键(已勘察)
- training 模块完整:cycle(create/close)+record(训练数据)+stage_eval(scoresSummary本期得分+deltaSummary对比上周期+AI叙述draft)+compare(各周期评估罗列)+next-iep。
- stage_eval 现每周期 1 条,delta 基准是 seq-1 上周期。
- Python assessment.py 已支持 task=stage_eval 叙述生成。
- child.baselineSummary=建档基线;lastAssessmentBaseline=上轮加的最新基线(评估写回)。

## 数据模型改动

### stage_eval 加 phase 区分期初/期末
- **schema**:`ALTER TABLE stage_eval ADD COLUMN IF NOT EXISTS phase VARCHAR(16) DEFAULT 'OUTCOME';`(BASELINE 期初 / OUTCOME 期末;默认 OUTCOME 兼容存量)。
- StageEval 实体 + Mapper/XML(resultMap/insert/查询) + Repository + StageEvalResponse 加 phase。
- 每周期最多两条 stage_eval:phase=BASELINE(期初)、phase=OUTCOME(期末)。

### (可选)纵向报告落库
- 新增 `longitudinal_report` 表(child_id, from_baseline, to_baseline, draft, finalized_content, status, created_at),或**先不落库**只即时生成返回(手动按钮→AI对比→前端展示,教师可导出)。**采用:先不落库,即时生成**(减改动;后续需归档再加表)。

## 后端改动(training 模块)

### 期初基线评估
- **端点**:`POST /api/training-cycles/{id}/baseline-eval`(生成期初基线评估,phase=BASELINE)。逻辑同 generateStageEval 但:
  - 汇总"期初"训练数据得分(或期初单独录入的基线得分);
  - **无 delta**(期初是起点)或 delta 对比上周期期末(可选,先不算);
  - AI 叙述用 task=stage_eval,叙述"本周期起点基线状况"。
- generateStageEval 改为生成 phase=OUTCOME(期末),**delta 基准改为本周期 BASELINE**(查同 cycle phase=BASELINE 的 scoresSummary),取代现状 seq-1。
- AppService:`generateBaselineEval(cycleId)` + 改 `generateStageEval` 的 delta 源。
- 若本周期无 BASELINE 评估,期末 delta 回退 seq-1 上周期期末(向后兼容),或提示先做期初评估。

### ③-B 单周期对比
- 已由"期末 delta vs 本周期期初"实现,无需额外端点;StageEvalResponse.deltaSummary 即同周期前后对比。

### ③-A 整体纵向对比报告
- **端点**:`GET /api/training-cycles/longitudinal?childId=`(手动触发)。
- 逻辑:取 child.baselineSummary(建档基线)+ 该 child 最后一个 OUTCOME 评估的 scoresSummary/finalizedContent(最末训练后基线)→ 组 prompt → AiGateway 生成"整体进步纵向分析报告"(task 可复用 stage_eval 或新 longitudinal)→ 返回 DRAFT 文本。
- 行级权限 AccessGuard;脱敏出网(childName 屏蔽)。
- AppService:`longitudinalReport(childId)`。

## Python(ai-smart-layer)
- assessment.py `_TASK_INTRO` 加 `"longitudinal": "你是特殊教育纵向评估专家,对比建档初始基线与最后一次训练后基线,分析整体进步、达标情况与后续建议。"`(或复用 stage_eval)。
- 期初基线评估复用 task=stage_eval(叙述起点),无需新分支。

## 前端(TrainingView)
- 阶段评估区分两步:①「生成期初基线评估」按钮(周期开始,phase=BASELINE)②「生成期末评估」按钮(现有,phase=OUTCOME,delta=同周期前后)。展示期初/期末两条 + delta。
- 新增「生成纵向对比报告」按钮(建档基线 vs 最末训练后基线)→ 调 longitudinal 端点 → 展示报告(可导出 Word)。
- api/training.js 加 generateBaselineEval / longitudinalReport。

## 测试
- 后端:期初评估落 phase=BASELINE;期末评估 delta 基准=本周期期初(非上周期);纵向报告端点返回含建档基线+最末基线的对比文本;phase 默认 OUTCOME 兼容存量;行级权限。
- Python:longitudinal/stage_eval task 用例。
- 前端 build 绿。

## 全局约束
- 五红线:脱敏出网(childName)、AI只产DRAFT人工定稿、Python不直连业务库(经Java取数)。
- 向后兼容:phase 默认 OUTCOME,存量 stage_eval 不受影响;generateStageEval delta 无本周期期初时回退旧逻辑(seq-1)。
- 不破坏 next-iep(据期末评估生成下一版 IEP,逻辑不变)。
- 改完 CLAUDE_CHANGES.md。

## 里程碑(按序,每步可测)
1. stage_eval 加 phase(schema+实体+Mapper+Repo+DTO),默认 OUTCOME,存量绿。
2. 期初基线评估端点 + 期末 delta 基准改本周期期初(回退兼容)。
3. 整体纵向对比报告端点 + Python task。
4. 前端 TrainingView 两步评估 + 纵向报告按钮。
5. 全链路联调(建周期→期初评估→训练→期末评估→同周期delta→纵向报告)。

## 风险
- **期初基线的数据来源**:期初评估的得分从哪来?若周期开始时单独录一次基线训练数据(record)再评,需前端支持"期初录入";若用建档基线/上周期期末作期初,则简化。**需在实施时明确期初得分录入方式**——建议:期初评估也走 record 录入(周期开始先录基线数据),与期末同机制,只是 phase 不同。
- **兼容**:存量周期只有一条 OUTCOME 评估,纵向报告用最末 OUTCOME 正常;单周期对比无期初时回退。
- 改动集中 training 模块 + 前端 TrainingView + Python 一个 task,不涉其他 Agent。
