# 量表题目批次化:追加式生成 + 按测评次数分批施测

## 需求
量表题目支持"批次":每次 AI 生成一批**追加**入库(不替换旧题),每批标批次号;题目为按公开领域框架产的原创题,覆盖对应量表评估维度/内容(不复现官方版权题库)。诊断评估按该儿童该量表**测到第几次**取对应批次题目施测;不同批次不重复,逐批覆盖全部评估内容。

## 已定决策
- **生成时机(红线)**:批次题目由超管在量表库管理**预先生成、审核定稿**;诊断评估**只按次数调用已有批次**,现场不自动生成入库(守住 AI 只产草案人工定稿红线)。评估选量表时若对应批次不存在→提示"请超管先在量表库管理生成第N批题目",不现场生成。
- **范围**:完整做——batch 贯穿 scale_item / score_band / assessment 三表 + 计分引擎按批 + 生成追加 + 前端两页。

## 关键冲突(必须一并处理,否则炸)
1. **itemId 冲突**:现每批恒 q1..qN。多批共存 q1 重复→answers 分不清批次。**itemId 带批次前缀**(如 b2_q1)。
2. **计分引擎全题必答+全集满分命中分段**:多批共存时按全集校验必炸。**计分只对本批 items + 本批 band**。
3. **score_band 按批隔离**:每批分段按该批满分切,混表会串→score_band 加 batch。
4. **assessment 记本次测哪批**。

## 变更清单

### 一、数据模型(三表加 batch)
1. schema.sql:
   - `ALTER TABLE scale_item ADD COLUMN IF NOT EXISTS batch INT DEFAULT 1;`
   - `ALTER TABLE score_band ADD COLUMN IF NOT EXISTS batch INT DEFAULT 1;`
   - `ALTER TABLE assessment ADD COLUMN IF NOT EXISTS batch INT DEFAULT 1;`
2. ScaleItem.java / ScoreBand.java:加 batch 字段+构造/getter(保留旧构造默认 batch=1)。
3. ScaleItemDto/ScoreBandDto:加 batch 透传。

### 二、Mapper/Repository(追加而非替换)
4. ScaleMapper.xml:itemRowMap/bandRowMap + 所有 select/insert 加 batch;
   - 新增 `findItemsByBatch(scaleId,batch)`、`findBandsByBatch`、`deleteItemsByScaleAndBatch`、`deleteBandsByScaleAndBatch`、`findMaxItemBatch(scaleId)`、`findDistinctBatches(scaleId)`。
5. ScaleRepository:findById 读 batch;
   - 新增 `appendBatch(scaleId, items, bands)`:算 nextBatch=max+1,itemId 前缀 b{batch}_,只 insert 不 delete;
   - 新增 `findByBatch(scaleId, batch)`(取单批 Scale 子集,含该批 band);`listBatches(scaleId)`;
   - 保留旧 `update` 全替换给"整表编辑"场景(单批编辑用 replaceBatch)。
6. ScaleItemGenService:itemId 生成带批次前缀;generateItemsWithBands 结果标 batch。

### 三、计分按批(核心防炸)
7. AssessmentAppService.submit:入参加 batch;计分用 `repository.findByBatch(scaleId,batch)`(只本批 items+band)而非全量 findById;computeDomainScores 同样按本批。
8. DefaultScoringEngine 不改(它对传入的 Scale 全量校验——只要传的是"本批子集 Scale"就正确)。
9. Assessment 存 batch;AssessmentMapper 加 `countByChildAndScale(childId,scaleId)`(算测到第几次)。

### 四、生成/管理端(库管理:追加批次)
10. ScaleController:generate-items 保持"只产草案不落库";新增 `POST /api/scales/{id}/batches`(超管定稿:把编辑好的题目+分段作为**新批次追加**落库,调 appendBatch);`GET /api/scales/{id}?batch=N` 按批取;`GET /api/scales/{id}/batches` 列批次。
11. ScaleLibraryView:生成题目→编辑→**"追加为新批次"**(不再整表替换);展示已有批次列表(第几批/题数)。

### 五、诊断评估(按次数取批,不现场生成)
12. AssessmentMapper.countByChildAndScale → 前端/后端算"下次是第 K 次"。
13. DiagnosisView onScaleChange:选量表后按"第 K 次"取 batch=K 题目(getScale?batch=K);该批不存在→提示"该量表暂无第K批题目,请超管先在量表库管理生成";存在→渲染本批答题。
14. submitAssessment 提交带 batch;计分按本批。

### 六、测试+收尾
15. 后端:批次追加不覆盖旧批、按批取题、按批计分(部分题作答不再炸)、countByChildAndScale;calc 主链回归。
16. 前端 build;重打包 agent-assessment 重启;记 CLAUDE_CHANGES。

## 分模块实施顺序(降风险,单批次仍在一个PR内完整)
A. 三表加 batch + 实体/DTO/Mapper/Repository 读写(不改行为,batch 默认1,现有全绿)
B. appendBatch + generate 带前缀 + 库管理"追加批次"UI
C. findByBatch + 计分按批(submit 带 batch)+ DefaultScoringEngine 传子集
D. 诊断评估按次数取批 + countByChildAndScale + 前端按批答题/提示
E. 测试+重启+验证

## 版权边界(不变)
- 题目一律 AI 按**公开领域框架**产原创题,覆盖对应评估维度/内容;数量、批次数、维度覆盖可对齐官方规模,但**不复现任何官方题目原文**。页面明示"AI 原创参考题,非官方题库"。

## 风险
- 高(本项目最大改动):贯穿三表+计分+两页。分模块 A→E 每步可编译可测,batch 默认1保证现有数据/测试不破。
- score_band 按批隔离是易漏点,计分传子集是防炸关键。
- 仅 agent-assessment 重打包重启。真题目依赖真实模型。
