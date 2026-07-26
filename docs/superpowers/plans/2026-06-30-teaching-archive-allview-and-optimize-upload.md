# 教案增强:超管档案看全平台 + 初稿文件上传/修改意见/优化即落库

> teaching agent + teaching-content 模块。两需求:(1)超管教学档案看到全平台教师教案;(2)「上传初稿,AI优化」升级:支持上传本地文件(txt/docx)+ 修改意见输入 + 优化后直接落库定稿。

## 现状(已勘察)

- **档案页 TeachingArchiveView**:`listContents('LESSON'/'COURSEWARE')` 按 owner 取数 → 超管也只看自己。后端已有 `GET /api/teaching/contents/all?type=`(超管全平台,非超管 403),前端未用。
- **优化(功能2现状)**:`optimizeDraft(req)` 经 outbound 脱敏→AI→还原,**不落库**返草稿;前端 LessonPanel 粘贴文本→优化→进草稿区→需手动"定稿保存"。
- 前端有 `docx`(写)无 `mammoth`(读);`finalizeNew` 落库 FINALIZED;`GenerateContentRequest` 有 requirement 无"修改意见"字段。
- 超管识别:经网关注入 `X-User-Role`(teaching agent 信任 header,同既有删除)。

## 需求(1):超管教学档案看全平台

### 前端(TeachingArchiveView + api)
- `api/teaching.js` 加 `listAllContents(type)` = `http.get('/teaching/contents/all', {params:{type}})`。
- TeachingArchiveView:`useAuthStore`,`load()` 中超管用 `listAllContents`,否则 `listContents`。标题/列加"作者"列(超管视角展示 ownerId,便于区分)。删除:超管删任意(后端已硬删),老师删自己。
- (无需改后端:`/all` 端点已就绪。)

### 后端(补 ownerId 暴露)
- `ContentResponse` 若未含 ownerId,加上(超管档案要显示作者)。查 ContentResponse 字段,缺则补。

## 需求(2):初稿文件上传 + 修改意见 + 优化即落库

### 前端依赖
- 新增 `mammoth@^1.10.0`(docx→纯文本,浏览器端 `extractRawText`)。`npm install`。

### 前端(LessonPanel)
- "上传初稿,AI优化"区改造:
  - 加**文件上传**(`<el-upload>` 限 .txt/.docx,`:auto-upload=false`,`on-change` 读取):.txt 用 `FileReader.readAsText`;.docx 用 `mammoth.extractRawText({arrayBuffer})` 提取纯文本 → 填入初稿 textarea(`uploadDraft`)。
  - 加**修改意见** textarea(`advice`):教师填"如何优化"(如"增加感统目标、精简导入环节")。
  - "优化初稿"按钮 → 调 `optimizeAndSave`(落库版):传 contentType/requirement(初稿)/advice(修改意见)/title/options。
  - 优化即落库:成功后提示"已优化并归档",清空上传区,刷新档案列表(若在档案页)。**不再进草稿区手动定稿**(按用户"优化即落库定稿")。
  - 保留标题输入(落库需 title;若空给默认"优化教案-时间戳"或要求填写)。

### 后端(teaching-content)
- `GenerateContentRequest` 加 `advice`(修改意见,可空)。
- `SmartLayerClient.optimizeContent` + HttpSmartLayerClient:加 advice 参数(随 body 传 Python)。
- `TeachingContentAppService`:`optimizeDraft` 改/增 `optimizeAndSave(userId, req)`:
  - outbound 脱敏→`smartLayer.optimizeContent(type, draft, advice, optionsJson)`→还原;
  - 落库 FINALIZED(复用 finalizeNew 逻辑或直接 new + save),title 用 req.title(空则默认);
  - 返回 ContentResponse(含 id/status)。
  - 脱敏失败硬阻断(outbound 已处理)。
- `TeachingContentController`:`POST /contents/optimize`(落库版,区别于原 /draft/optimize)。**保留 /draft/optimize 或直接替换**——按"优化即落库",改为落库端点;前端只调落库版。

### Python(teaching.py)
- optimize 分支 prompt 纳入 advice:有修改意见时附加"教师修改意见:{advice},请按此优化"。优化润色+排版规范(用户要求"优化润色和排版")。

## 测试
- 后端:`optimizeAndSave` 落库 FINALIZED + advice 传递 + 空初稿400 + 脱敏硬阻断;超管 /all 看全平台(已有测试,补 ownerId 断言)。
- Python:optimize 分支带 advice 用例。
- 前端:`npm run build` 绿(mammoth 引入后)。

## 全局约束
- 五条红线:脱敏硬阻断、PII、适配器默认mock、Python不直连业务库;超管硬删/全平台经网关 X-User-Role(端口隔离红线)。
- **优化即落库改变了"AI只产草案人工定稿"红线**:用户明确要求"优化后落库保存"。折中:落库为 FINALIZED 但教师仍可在档案/教案列表编辑(teaching-content 有 edit 端点)→ 即"先落库,可后改",不违背"人工可控"。**在计划标注此红线偏移并已获用户确认。**
- mammoth 锁版本 ^1.10.0;docx 解析纯前端,不外联。
- 改完:teaching agent test + Python pytest + 前端 build;追加 CLAUDE_CHANGES.md。

## 验证(运行时)
经网关:① 超管登录→教学档案→看到多教师教案(/all);② LessonPanel 上传 .txt/.docx→提取文本→填修改意见→优化初稿→落库 FINALIZED→档案可见。本地 smart-layer(含 optimize+advice)联调,归档 INTEGRATION.md。

## 风险
- **docx 解析**:mammoth 提取纯文本会丢格式(表格/图)。教案初稿多为文本,可接受;复杂排版丢失需提示用户"仅提取文字"。
- **优化即落库无人工复核**:若 AI 输出质量差直接进档案。缓解:落库后教师可在档案编辑/删除(已有能力);标题必填避免脏数据。
- **`/all` 性能**:全平台教案量大时无分页。当前规模可接受,海量需后续加分页(标注技术债)。
