# 教案档案显示作者名/机构名 + 修复优化未真生效

> 两问题:(1)教学档案列表显示教案创作者用户名+所在机构名;(2)「优化初稿并归档」未按修改意见真优化(根因:docker smart-layer 旧镜像无 optimize 代码 + 注册表脏模型)。

## 问题(2):优化未真生效 — 根因与修复(部署+数据,非代码bug)

### 根因(已查实)
- docker `sellm-smartlayer` 是 **2026-06-27 旧镜像**,内含的 teaching.py **无 mode=optimize 分支**(grep 查不到)。优化请求打到旧镜像→不认 optimize→走默认/通配→未按修改意见优化。
- 模型注册表当前唯一 enabled 是**脏数据** `诊断测试模型`(id=8,baseUrl=`https://x` 假地址,modality=MULTIMODAL)。即便代码对,teaching 路由 TEXT 也不命中它,回退 mock LLM(只回显字符数)。

### 修复
1. **重建 docker smart-layer 镜像**(含最新 app/,有 optimize+advice 分支):`docker build -t sellm-smartlayer:dev ./ai-smart-layer` → 重启容器。验证容器内 teaching.py 含 optimize。
2. **清理脏模型**:删/禁用注册表 id=8(假地址);如需真优化,注册一个 TEXT 档真实模型(provider=openai-compatible + 有效 base_url + apiKeyRef + env 注入 key)并 enabled;否则保持 mock(优化逻辑生效但 mock LLM 回显,真优化需配真模型)。
3. 验证:经网关 optimize,smart-layer 日志确认走 optimize 分支;配真模型时返回真实优化稿(非字符回显)。

> 注:代码本身(Java optimizeAndSave + Python optimize 分支 + advice)已就绪并测试通过(上一轮)。本问题纯部署/数据。**镜像不重建则永远跑旧代码**。

## 问题(1):档案显示作者用户名+机构名(前端映射,不增后端耦合)

### 现状
- ContentResponse 已含 ownerId(数字)。teaching agent 无 user/org 表。
- 评估服务已有 `GET /api/users`(超管/管理者,返回 username+orgId)、`GET /api/orgs`(超管,返回 id+name)。前端已有 `listUsers`/`listOrgs`。
- 档案页超管视角已显示 ownerId 列;普通教师只看自己。

### 方案(前端映射,经确认)
- **TeachingArchiveView**(仅超管视角需要,普通教师作者即自己):
  - load 时并行拉 `listUsers()` + `listOrgs()`,建 `userId→{username, orgId}` 与 `orgId→orgName` 两个 Map。
  - 「作者」列改为显示 `username`(回退 ownerId);新增「机构」列显示 `orgName`(经 user.orgId → org.name)。
  - 非超管:不显示作者/机构列(本人教案,无需)。
  - 容错:user/org 拉取失败或 id 缺失 → 显示 ownerId / "—",不报错。
- 无需改后端(listUsers/listOrgs 已就绪,超管有权限)。
- (可选)普通教师视角也可显示自己用户名+机构(从 auth store 取),但价值低,本次仅超管档案做。

## 测试与验证
- 前端 `npm run build` 绿。
- 运行时:重建镜像后,超管登录→教学档案→作者列显示用户名、机构列显示机构名;优化初稿→smart-layer 走 optimize 分支(日志确认)。归档 INTEGRATION.md。

## 全局约束
- 不改后端契约(问题1纯前端);五红线不破。
- 镜像重建:`ai-smart-layer/Dockerfile` 已存在,docker build 不外联(pip 已配清华源,见历史)。
- 脏模型清理是数据操作,经超管端点删除,非代码。
- 改完追加 CLAUDE_CHANGES.md。

## 风险
- 重建镜像耗时(pip 装 fastapi/pymilvus 等);若失败回退旧镜像不影响业务(优化走 mock)。
- /api/users 对超管返回全部用户,量大时档案页拉全量做映射有开销;当前规模可接受,海量需后端按 ownerId 批量取(技术债,标注)。
- 真优化需配真实 TEXT 模型 + key;不配则优化逻辑生效但输出为 mock 占位(功能链路对,内容非真优化)。
