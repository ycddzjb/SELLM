# 训练方案:学生ID关联儿童档案自动带出(残障类型/等级/基线)+ 学段字段上移

> 两修订:(1)学生学段上移到残障类型上面(纯前端顺序);(2)训练主题字段改为"学生ID"(可选可输),输入已存在的 childID 时,自动从儿童档案带出残障类型、残障等级、基线数据。需给档案新增残障等级字段 + 评估基线字段。

## 决策(已确认)
- 残障等级:**给儿童档案新增 disorderLevel 字段**(建档可填)。
- 基线:**新增 lastAssessmentBaseline 字段**,评估提交后自动写入(评分结果摘要)。
- 取数:**前端直调评估服务** GET /api/children/{id},自动填充训练方案表单。teaching agent 不参与,无跨服务依赖。

## 现状(已勘察)
- Child 四件套(实体/Mapper/XML/Repository/DTO)用 Map 传参 + putExtended/toChild 转换扩展字段;加字段照 baselineSummary 等 6 个扩展字段的模式镜像。
- AssessmentAppService.submit 现只存 Assessment,不回写 child。result 有 totalScore/bandLabel/interpretation。
- ChildrenView 建档表单有 name/disorderType/guardianUserId,form reactive + openCreate/openEdit 重置。
- 前端已有 getChild(id)、listChildren();GET /api/children/{id} 走 authenticated + AccessGuard 行级。
- TrainingPlanPanel 现有 form.title(训练主题)/baseline/disorderTypes/disorderLevels/stage 等。

## 修订(1):学生学段上移(纯前端)
- TrainingPlanPanel 表单顺序:学生学段 → 残障类型 → 残障等级 → (学生ID) → 基线数据 → ...(学段移到残障类型上面)。

## 修订(2):学生ID关联档案自动带出

### 后端:child 加两字段
1. **schema.sql**:`ALTER TABLE child ADD COLUMN IF NOT EXISTS disorder_level VARCHAR(64);` + `ALTER TABLE child ADD COLUMN IF NOT EXISTS last_assessment_baseline VARCHAR(2048);`
2. **Child.java**:加 disorderLevel / lastAssessmentBaseline 字段 + getter/setter。
3. **ChildMapper.xml**:resultMap 加 2 个 result(disorder_level→disorderLevel, last_assessment_baseline→lastAssessmentBaseline);allColumns 加 2 列;insert VALUES 加 2 参;update SET 加 2 赋值。
4. **ChildRepository**:toChild 加 2 setter;putExtended 加 2 put。
5. **ChildRequest**:加 disorderLevel(建档填);**ChildResponse**:加 disorderLevel + lastAssessmentBaseline(+ of() 工厂 + 构造)。
6. **ChildController**:create/update 的 applyExtended 或等价处把 disorderLevel 从 req 装配到 child(lastAssessmentBaseline 不由建档填,由评估写)。

### 后端:评估提交写回基线
7. **AssessmentAppService.submit**:score 后,把结果摘要写回 child.lastAssessmentBaseline 并 childRepository.update(child)。摘要格式如:`最近评估(量表X):总分{totalScore}·{bandLabel};{interpretation}`。放在 save(Assessment) 前后均可(同事务)。

### 前端:建档表单加残障等级
8. **ChildrenView**:建档 dialog 加"残障等级"el-form-item(el-input,可空);form 加 disorderLevel;openCreate/openEdit 重置/回填。createChild/updateChild payload 带 disorderLevel。

### 前端:训练方案学生ID + 自动填充
9. **TrainingPlanPanel**:
   - 训练主题字段**改为"学生ID"**(el-input 或 el-select 可选可输;label"学生ID")。form.title 语义仍作为落库标题(用学生ID/姓名);另存 form.studentId。
   - 输入/选择 childID 后(blur 或 change),调 `getChild(id)`:成功→自动填充 form.disorderTypes(由 child.disorderType 映射 code)、form.disorderLevels(child.disorderLevel 拆分)、form.baseline(child.lastAssessmentBaseline 或 baselineSummary 兜底);失败/不存在→提示"未找到该学生ID,可手动填写",不阻断(允许纯手输)。
   - 保留手动可改(自动填充后仍可编辑)。
   - childID 传入 options.studentId 供 Python 记入方案基本信息;title 落库用"学生{ID}训练方案-主题"或学生ID。

> **训练主题何去何从**:需求(2)说"训练主题字段调整成学生ID字段"。故训练主题输入框换成学生ID;训练方案的"主题"改由学生ID + 训练维度体现,或 requirement 里仍可含主题描述。**落库 title 用学生ID 相关串**(如 `学生{studentId}·训练方案`)。

## 测试
- 后端:child 加字段后 CRUD 测试绿(残障等级存取);评估 submit 后 child.lastAssessmentBaseline 被写入(新增/改测试);全 reactor 编译。
- 前端:npm run build 绿;手工核对学生ID输入自动填充。
- Python:训练方案 options 多 studentId,plan prompt 基本信息可选纳入(不强制)。

## 全局约束
- 五红线:child 姓名仍 FieldCipher 加密;残障等级/基线非姓名类 PII,VARCHAR 明文可(与 disorderType/baselineSummary 同级)。跨服务前端取档案经 AccessGuard 行级鉴权(老师限本机构/超管跨机构)。
- 评估写回 child 在评估服务内(同库),非跨服务。
- 教学方案/课后练习零影响。
- 改完 CLAUDE_CHANGES.md。

## 风险
- **训练主题改学生ID 的语义**:训练方案原以主题驱动,改学生ID后主题信息弱化。落库 title 需有意义(用学生ID),否则档案列表标题不可读。建议 title=`学生{ID}·{训练维度或日期}`。已在计划标注。
- **残障类型映射**:已确认 child.disorderType 存 **code**(如 ASD,建档占位"如 ASD"、联调返回 "ASD")。故前端自动填充 form.disorderTypes 直接用 child.disorderType 的 code,无需反查(单值→放入数组)。
- **AccessGuard 行级**:前端直调 getChild,老师只能取本机构学生;跨机构学生ID 会 403,提示"无权或不存在"。
- lastAssessmentBaseline 仅在"评估提交后"才有;新建档案未评估时为空,基线自动填充回退 baselineSummary 或提示手填。
