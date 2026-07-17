# 教案模块两功能:老师软删+超管硬删 / 上传初稿AI优化落库

> teaching agent。两功能点:(1)删除(老师软删,超管硬删全平台);(2)上传教师初稿→大模型优化→落库。

## 现状(已勘察)

- `lesson_plan` 表**已有 `deleted TINYINT DEFAULT 0` 列**,但删除功能从未接通:Controller 无 delete 端点、查询(findById/findByOwnerId)未过滤 deleted、Mapper 无 softDelete/hardDelete。这正是"删了还在"的根因。
- 行级权限模板:`requireOwnedPlan(userId,id)` 校验 ownerId;`TeachingContent` 已有成熟软删模板(`deleted=1` + `WHERE deleted=0` 过滤 + AppService.delete)。
- 生成模板:`generatePlan` = 落DRAFT → 脱敏 → `smartLayer.generate("lesson_plan", iepContent,...)` → 还原 → 回填。Python teaching 老分支据 task 出 prompt。
- Controller 仅读 `X-User-Id`;超管硬删需补读 `X-User-Role`(网关已注入)。

## 功能(1):删除 — 老师软删 + 超管硬删全平台

### 后端 teaching agent
- **LessonPlanMapper / XML**:加 `softDelete(id)`(`UPDATE...SET deleted=1`)、`hardDelete(id)`(`DELETE FROM lesson_plan WHERE id=#{id}`)、`findAll()`(超管查全平台,`WHERE deleted=0`);现有 `findById`/`findByOwnerId` 的 SQL **加 `AND deleted=0`** 过滤(修"删了还在")。
- **LessonPlanRepository**:加 `softDelete/hardDelete/findAll` 透传。
- **TeachingAppService**:
  - `deletePlan(userId, id)`:`requireOwnedPlan` → `planRepo.softDelete(id)`(老师软删自己的)。
  - `hardDeletePlan(id)`:超管专用,`planRepo.hardDelete(id)`(不校验 owner,物理删)。
  - `listAllPlans()`:超管查全平台(`findAll`)。
- **LessonPlanController**:
  - `DELETE /api/teaching/lesson-plans/{id}`:读 `X-User-Id` + `X-User-Role`。role=SUPER_ADMIN 走 `hardDeletePlan`(全平台硬删);否则 `deletePlan`(本人软删)。
  - `GET /api/teaching/lesson-plans/all`:超管看全平台(role 校验,非超管 403)。放在 `/{id}` 之前避免路径冲突(`all` 不被当 id)。

### 网关
- 路由已是 `/api/teaching/**` 通配 → 自动覆盖 DELETE 与 /all,无需改。

### 前端(web TeachingView/LessonPanel + 小程序)
- `api/teaching.js` 加 `deleteLessonPlan(id)` = `http.delete('/teaching/lesson-plans/'+id)`;超管页加 `listAllLessonPlans()`。
- LessonPanel/教案列表:每行加"删除"按钮(确认弹窗),调 delete 后刷新列表。
- (超管)可在内容区或档案页加"全平台教案"视图调 /all + 删除。**最小实现先做老师删除按钮**,超管全平台视图作为该页增强。

## 功能(2):上传教师初稿 → AI优化 → 落库

### Python smart-layer(teaching.py)
- 老分支(task 路由)加 `optimize_lesson` 分支:把 `payload.draft`(教师初稿)作为 source,prompt 为"你是特殊教育备课专家。请在保留教师原意基础上,优化润色以下教案初稿(结构/分层/可操作性/规范表述),输出完整优化稿"。复用 `invoke_and_report` + 路由(task=teaching/TEXT)。

### 后端 teaching agent
- **SmartLayerClient**:加方法 `optimizeLesson(draft, disorderType, scene, mode)` 或复用 `generate`——简洁起见复用 `generate("optimize_lesson", draftContent, disorderType, scene, mode)`,HttpSmartLayerClient 对 `optimize_lesson` task 把内容放进新字段 `draft`(或复用 iepContent 字段语义)。**采用**:HttpSmartLayerClient 对 `optimize_lesson` 也走 iepContent 承载(Python 端读 iepContent 作初稿),零新增字段。
- **GeneratePlanRequest**:加可选 `draftContent`(教师初稿正文)。
- **TeachingAppService.optimizePlan(userId, req)**:落 DRAFT → 脱敏 `req.draftContent` → `smartLayer.generate("optimize_lesson", draft,...)` → 还原 → aiDraft+content 回填 → 返回 PlanResponse。与 generatePlan 同构(脱敏硬阻断、SmartLayer 失败兜底文案)。
- **LessonPlanController**:`POST /api/teaching/lesson-plans/optimize`:读 X-User-Id,调 optimizePlan。放在 `POST /`(generate)之外的子路径,不冲突。

### 前端
- LessonPanel 加"上传初稿优化"入口:文本域(粘贴初稿)+ 障碍/场景/模式选项 → 调 `optimizeLessonPlan(payload)` → 展示优化稿(同生成结果区,可继续编辑/定稿)。
- `api/teaching.js` 加 `optimizeLessonPlan(payload)` = `http.post('/teaching/lesson-plans/optimize', payload)`。

## 测试
- teaching agent:
  - `LessonPlanDeleteTest`:老师软删自己→list 不见、库 deleted=1;删他人→403;超管 DELETE→硬删(库无记录);超管 /all 看全平台;非超管 /all→403;findById 过滤 deleted(软删后 get→404)。
  - `LessonPlanOptimizeTest`:传初稿→optimize 返回优化稿(stub LLM 回显含初稿/占位)→落库 DRAFT;脱敏失败硬阻断;空初稿→400。
- Python:`test_teaching` 加 optimize_lesson task 用例。
- 前端 `npm run build` 绿。

## 全局约束
- 五条红线不破(脱敏硬阻断/AI只产DRAFT人工定稿/PII/适配器默认mock/Python不直连业务库)。
- 超管硬删是**破坏性操作**:Controller 严格校验 role=SUPER_ADMIN,前端二次确认弹窗。
- 行级权限:老师只能删/改自己的(requireOwnedPlan);超管全平台。
- 每改完:teaching agent `mvn -pl sellm-agent-teaching test` 绿 + 全 reactor 编译;Python pytest;前端 build;追加 `.claude/CLAUDE_CHANGES.md`。

## 验证(运行时)
重启 teaching agent + smart-layer(需本地新代码或重建镜像)后,经网关 curl:老师建教案→删→list 不见;超管 /all 见→硬删→库无;上传初稿→optimize→落库 DRAFT。归档 INTEGRATION.md。

## 风险
- **超管识别依赖网关注入 X-User-Role**:teaching agent 信任 header(同接缝A)。直连 agent 端口可伪造 role——依赖"agent 端口只对网关开放"红线(A3,文档已固化)。
- `/all` 与 `/{id}` 路径顺序:Spring 默认 `/all` 会被 `/{id}` 的 PathVariable 捕获,需确保映射不冲突(用不同 HTTP 动词或显式 `/all` 在前;GET /{id} 与 GET /all 同动词,Spring 按精确优先,但稳妥起见 /all 用独立子路径已天然区分)。
