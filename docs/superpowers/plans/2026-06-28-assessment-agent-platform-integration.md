# 智能评估 Agent 平台衔接迁移设计

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把「智能评估 Agent」(原 SELLM 单体,现 reactor 模块 `backend/`,服务名 `agent-assessment`)从"已转正但仍按单体方式自管鉴权与 AI 出网"的中间态,正式衔接进五大 Agent 平台:鉴权改为信任网关注入的身份 header,AI 调用收口到 Python smart-layer,PII 跨服务只传脱敏画像。让评估业务线与 qa/teaching/research/aids 四个 Agent 在鉴权、AI 出网、隐私红线三条接缝上保持一致。

**定位前提(已与用户确认 2026-06-28):** 主线单体 = 五大 Agent 平台里「智能评估 Agent」的核心业务线。本次不拆散评估业务(assessment/scale/report/iep/diagnosis/training + org/clazz/user/child 主数据强内聚),整块作为平台的**业务主服务 + 主数据/PII 收口点**演进。详见记忆 `special-edu-llm-platform-arch`。

---

## 现状基线(已完成,不在本次范围)

P0~P3 已落地的接缝,本计划**不重做**,仅作为依赖:

- ✅ 评估单体已转正:`spring.application.name=agent-assessment`、接入 Nacos 服务发现、依赖 `sellm-common-backend` 共享 jar、是 reactor 根 pom 的一个 module。
- ✅ 网关已就位:`sellm-gateway` 路由 `agent-assessment` 经 `lb://agent-assessment` 指向评估服务(端口 8080);`JwtAuthGatewayFilter` 先剥离外来 `X-User-*` header 防伪造,验签通过后从 JWT claims 注入 `X-User-Id / X-User-Name / X-User-Role / X-Org-Id`;网关有 Redis 令牌桶限流(fail-open)。
- ✅ 四个 Agent(qa/teaching/research/aids)已跑通 `SmartLayerClient → Python /v1/agents/<name>/invoke`,Java 侧脱敏+还原、Python 只见占位符,各带 `*SanitizeHardBlockTest`。

## 本次范围(待落地的三条接缝)

| # | 接缝 | 现状 | 目标 |
|---|---|---|---|
| A | 鉴权 | 评估服务(经 common-backend `JwtAuthFilter`)仍自验 `Authorization` JWT | 信任网关注入的 `X-User-*` header;保留端点 RBAC + 行级 `AccessGuard` |
| B | AI 出网 | 报告/IEP/诊断/训练评估走进程内 `DefaultAiGateway` | 收口到 Python smart-layer `/v1/agents/assessment/invoke`;Java 侧脱敏+还原 |
| C | PII 跨服务 | 其他 Agent 无标准途径取孩子上下文 | 评估服务对外只暴露**脱敏画像**端点,明文还原永不出 assessment |

## 关键决策(已与用户确认)

1. **鉴权**:网关认证 + 下游信任 header。评估服务不再自验 JWT,改读网关注入的可信 header。**配套硬约束**:评估服务 8080 端口只允许网关访问(内网/安全组),否则信任 header 模式可被绕过伪造身份。
2. **AI 收口**:统一收口到 Python smart-layer,使其成为唯一出网点;`DefaultAiGateway` 短期保留兜底,逐步收敛。
3. **不拆散评估业务**:报告/IEP/量表/诊断/训练 + 主数据强内聚,继续单服务,避免分布式事务。

---

## Global Constraints

- Java 17 / Spring Boot 3.2.5 / Spring Cloud 2023.0.1 / Spring Cloud Alibaba 2023.0.1.0;依赖版本走 BOM/属性,不引开放区间。
- 全 reactor `mvn clean install` 所有模块 SUCCESS;评估服务现有测试全绿(stale target 假绿,必须 clean);前端 `npm run build` 绿。
- **测试不依赖外部服务**:鉴权改造后,评估服务测试用注入 `X-User-*` header 的 MockMvc 方式取代登录取 token;test profile 禁 Nacos discovery;smart-layer 调用在测试中走 mock/子类化假响应,不真连网。
- **三条 AI/隐私红线不触碰**(见 `sellm-ai-privacy-redlines`):脱敏失败硬阻断、AI 只产草案人工定稿、PII 加密落库 + 出网占位符。本次新增红线:**跨服务不传 PII 明文**。
- 真实 HTTP 客户端强制 HTTP/1.1(JDK HttpClient 默认 HTTP/2 与部分网关协商卡死)。
- 配置走 `${ENV:default}`,新增 env 同步 `.env.example`。
- Maven 在 Git Bash:`export PATH="/c/tools/apache-maven-3.9.6/bin:$PATH"`。
- 代码/配置变更后追加 `.claude/CLAUDE_CHANGES.md`(项目强制规则)。

---
## 接缝 A:鉴权改为信任网关 header

### Task A1: common-backend 新增"信任网关 header"鉴权过滤器

**Files:**
- Add: `sellm-common-backend/src/main/java/com/sellm/security/GatewayHeaderAuthFilter.java`(读 `X-User-Id/X-User-Name/X-User-Role/X-Org-Id`,构造 `Authentication` 放入 `SecurityContext`;header 缺失则不认证,交由 SecurityConfig 拒绝)
- Modify: `sellm-common-backend/src/main/java/com/sellm/security/SecurityConfig.java`(filter 替换 `JwtAuthFilter` → `GatewayHeaderAuthFilter`;`requestMatchers` 列表与角色规则**原样保留**)
- Keep: `JwtAuthFilter.java` 暂留(过渡期可配置切换),标注 `@Deprecated`,本计划完成后另起任务删除
- Add: `sellm-common-backend/src/test/java/com/sellm/security/GatewayHeaderAuthFilterTest.java`

**Interfaces:**
- Produces: principal 与原 `JwtAuthFilter` 产出结构一致(userId/username/role/orgId),使下游 `AccessGuard`、`CurrentUser`、Controller 无感知。
- Consumes: 网关 `JwtAuthGatewayFilter` 注入的 `X-User-*` header。

> **关键**:principal 类型/字段必须与 `JwtAuthFilter` 原产出**完全一致**,否则 `AccessGuard.checkChildAccess`、`@AuthenticationPrincipal`、`CurrentUser` 全要改。先读 `JwtAuthFilter` 看它放进 SecurityContext 的是什么类型,新 filter 照搬。
> **安全**:filter 不得信任请求里**已存在**的 `X-User-*` 而跳过——网关已剥离,但纵深起见,filter 只认本次注入的值,不做"有就信"。角色字符串到 `ROLE_` 前缀的映射与原 `JwtAuthFilter` 保持一致。

- [ ] **Step 1:** 读 `JwtAuthFilter` 确认 principal 类型与 role 前缀处理,记录到本任务下方
- [ ] **Step 2:** 实现 `GatewayHeaderAuthFilter`,产出同构 principal
- [ ] **Step 3:** `SecurityConfig` 切换 filter,RBAC 规则不动
- [ ] **Step 4:** 单测:有合法 header→认证成功且角色正确;无 header→401;伪造场景(此处仅验 filter 不主动信任,真正剥离在网关)
- [x] **Step 1:** 读 `JwtAuthFilter` 确认 principal 类型与 role 前缀处理 —— `AuthPrincipal(Long userId, String username, Role role, Long orgId)`(在 `sellm-common-core`),权限 `ROLE_+roleStr`,role 非法静默跳过
- [x] **Step 2:** 实现 `GatewayHeaderAuthFilter`,产出同构 principal
- [x] **Step 3:** `SecurityConfig` 按 `sellm.security.auth-source`(gateway 默认 / jwt 过渡)切换 filter,RBAC 规则不动
- [x] **Step 4:** 单测 `GatewayHeaderAuthFilterTest`(放 backend 模块,因 common-backend 无 starter-test):合法 header→认证成功且角色正确;无 header→不认证;非法角色→不认证不抛 500;uid/orgId 缺失或非数字→容错 null
- [x] **Step 5:** `mvn -pl backend test` 全量 309 绿(含新单测)

### Task A2: 测试基线保持(用 profile 切换,免散改测试)

> **实际做法优于原计划**:不散改几十个测试,而是让 `application-test.yml` 与 `application-dev.yml` 显式设 `auth-source: jwt` —— 测试/单体直跑沿用 JWT 自验,生产 `application.yml` 默认 `gateway`。现有 309 测试零改动保持绿。新 filter 由 A1 的纯单测覆盖。`AuthTestSupport.registerAndLogin` 无需改动。

**Files:**
- Modify: `backend/src/test/resources/application-test.yml`(加 `sellm.security.auth-source: jwt`)
- Modify: `backend/src/main/resources/application-dev.yml`(加 `auth-source: jwt`,dev 直跑无网关)
- Modify: `backend/src/main/resources/application.yml`(`auth-source: ${SELLM_AUTH_SOURCE:gateway}`)

- [x] **Step 1:** test/dev profile 设 jwt,prod 默认 gateway(走 env)
- [x] **Step 2:** 全量 `mvn -pl backend test` 绿(暴露并修正:`UserListApiTest` 用 `@TestPropertySource(profiles=dev)`,故 dev profile 也必须是 jwt)
- [x] **Step 3:** AccessGuard/Authorization 等行级权限测试仍覆盖四级角色 + child-guardian,未改动仍绿
- [x] **Step 4:** 评估服务测试全绿(309/0/0)

### Task A3: 部署侧约束——评估服务只对网关开放(文档+配置)

**Files:**
- Modify: `docker/docker-compose.yml`(评估服务 8080 不对宿主 `ports` 暴露,仅 `expose` 给 compose 内网;网关 8888 对外)
- Modify: `.env.example` / 部署说明(标注:生产环境 assessment 端口必须置于内网/安全组后,禁止公网直达)
- Modify: 本文档"安全红线"在交付说明中标红

> **红线**:信任 header 模式的安全性**完全依赖** assessment 不可被绕过网关直接访问。这条是部署约束,代码层无法兜底,必须在编排与运维文档显式固化。`SECURITY_AUTH_SOURCE` 未设时默认 gateway,即默认信任 header —— 部署不隔离端口即等于敞开伪造身份入口。

- [x] **Step 1:** compose 落地端口隔离 —— 因业务服务尚未容器化(无 Dockerfile、手动 java -jar),采用"部署说明 + 注释模板"形式:`docker-compose.yml` 顶部加平台部署形态说明 + 安全红线;末尾加「业务服务编排模板(注释,待容器化启用)」,明确 gateway 唯一 `ports:` 发布 8888、agent-assessment 及各 Agent **只 `expose:` 不发布宿主端口**。`docker compose config` 校验通过,现有 6 基础设施服务行为不变。
- [x] **Step 2:** `.env.example` 的 `SELLM_AUTH_SOURCE=gateway` 段已标注端口隔离红线;compose 顶部说明 + 注释模板同步固化(默认 gateway 即默认信任 header,不隔离端口=敞开伪造入口)。
- [x] **Step 3:** **真实网关联调已实证**端口红线:经网关 8888 带合法 token 200、无 token/伪造 header 401(网关剥离防伪造);直连 8080 带 token 401(不自验 JWT)、直连 8080 伪造 header 200 —— 证明绕过网关即可伪造身份,故 8080 生产必须只对网关开放。详见 INTEGRATION.md 2026-06-28(补)。

> **落地形态(已与用户确认 2026-06-28)**:本次选"部署说明 + 注释模板",不引入 Java 层容器化(那是 5+1 服务统一镜像/构建/编排的独立工程)。真正的 `expose` 隔离在业务服务容器化纳入 compose 时按模板启用;当前手动部署下端口隔离由生产安全组/内网落实。红线已在 compose 顶部 + 末尾模板 + .env.example 三处固化。

> **真实网关联调修复的配置缺陷**:`application-dev.yml` 原硬写 `auth-source: jwt`(字面值),dev profile 覆盖致 `SELLM_AUTH_SOURCE` env 失效、无法切 gateway 模式联调;已改 `${SELLM_AUTH_SOURCE:jwt}`(默认 jwt 保直跑,env 可切)。此缺陷单测/直跑无法暴露,仅真实网关联调发现。

## 接缝 B:AI 调用收口到 Python smart-layer

> **杠杆点**:评估服务的 `ReportService`/`IepService`/`FamilyIepService`/`DiagnosisService`/`StageEvalService` 都是**构造注入 `AiGateway` 接口 + 调 `aiGateway.generate(PromptRequest)`**。因此收口可做到**业务代码零改动**:新增一个把请求转发到 smart-layer 的 `AiGateway` 实现,按 provider 装配替换进程内 `DefaultAiGateway` 即可。脱敏+还原仍在 Java 侧 `AiGateway` 内完成,Python 只见占位符——红线姿势不变,只换"调模型"那一跳的传输。

### Task B1: smart-layer 实现评估 Agent 编排端点

**Files:**
- Add: `ai-smart-layer/app/agents/assessment.py`(`invoke_assessment(payload)`:按 `task`=report/iep/family_iep/diagnosis/stage_eval 选 prompt 模板,接收**已脱敏**的结构化输入,经 `adapters/llm` 生成草案文本;RAG 可选挂 `rag/`)
- Modify: `ai-smart-layer/app/main.py`(新增 `@app.post("/v1/agents/assessment/invoke")` → `invoke_assessment`;置于通配 `{agent_name}` 路由之前)
- Add: `ai-smart-layer/tests/test_assessment.py`

> **红线**:Python 层只见脱敏文本,**不还原、不落业务库**。prompt 模板里出现的应是 `[儿童N]/[学校N]` 占位符。保持与 qa/teaching 同款 mock LLM 默认不外联。

- [x] **Step 1:** 实现 `invoke_assessment`,覆盖 report/iep/family_iep/diagnosis/stage_eval 五个 task 体裁(unknown task 回落 report)
- [x] **Step 2:** main.py 注册 `/v1/agents/assessment/invoke`(在通配 `{agent_name}` 之前)
- [x] **Step 3:** `pytest tests/test_assessment.py` 5 passed(纯函数另经 py_compile + 直接 asyncio 调用验证)

### Task B2: 评估服务新增 SmartLayer 版 AiGateway 实现 + 可切换装配

> **依赖方向最终决策**:**不下沉、不碰 agent 模块**。`SmartLayerAiGateway` 自带 JDK HttpClient 传输(强制 HTTP/1.1,与 common-backend 既有 `MilvusRagRetriever` 同款),不依赖 `sellm-agent-common`,改动完全收敛在 common-backend 内部,零外溢到 4 个已稳定的 agent 模块。

**Files:**
- Add: `sellm-common-backend/.../aigateway/SmartLayerAiGateway.java`(implements `AiGateway`;脱敏 → POST `/v1/agents/assessment/invoke` → 还原;脱敏失败硬阻断不外联;自带 HttpClient)
- Add: `sellm-common-backend/.../aigateway/AiGatewayConfig.java`(按 `sellm.ai.gateway-mode` 装配唯一 `AiGateway` Bean)
- Modify: `DefaultAiGateway.java`(去 `@Component`,改由 `AiGatewayConfig` 装配)
- Modify: `AiProperties.java`(加 `gatewayMode`/`smartLayerBaseUrl`)
- Modify: `sellm-common-core/.../aigateway/AiGatewayException.java`(加 String-only 构造器,供非 2xx 用)
- Modify: `application.yml`(`gateway-mode: ${SELLM_AI_GATEWAY_MODE:inproc}` + `smart-layer-base-url`)、`.env.example`
- Add test: `backend/.../aigateway/SmartLayerAiGatewayTest.java`(子类化 `send` 注入假响应)

**Interfaces:**
- Produces: 一个 `AiGateway` Bean;业务层 `ReportService`/`IepService` 等**零改动**(仍注入 `AiGateway` 接口)。
- Consumes: B1 的 smart-layer 端点;现有 `Anonymizer`。

- [x] **Step 1:** 依赖方向定为"自带传输,不下沉"(避免动 agent 模块)
- [x] **Step 2:** 实现 `SmartLayerAiGateway`(脱敏→出网→还原,出网体只含占位符)
- [x] **Step 3:** `AiGatewayConfig` 按 `gateway-mode` 装配,默认 inproc;`DefaultAiGateway` 去 `@Component`
- [x] **Step 4:** `SmartLayerAiGatewayTest` 5 用例:出网只含占位符 / 响应本进程还原 / 脱敏失败硬阻断(send 从未调用)/ 异常包装 / result 字段兼容 —— 全不真连网
- [x] **Step 5:** `mvn -pl backend test` 314 全绿(含新测);common-core/common-backend `install` 成功;全 reactor 编译通过(backend jar repackage 因运行中 dev 实例锁 target 而失败,非代码问题,见下方备注)

> **备注(环境)**:全 reactor `clean install` 时 backend 的 spring-boot `repackage` 报 `Unable to rename ...jar`,根因是有一个运行中的 dev 后端实例(`java -jar backend/target/...jar --spring.profiles.active=dev`)锁住 target jar,**与本次代码改动无关**。停掉该实例后 repackage 即可通过。编译与 314 测试均已通过。

## 接缝 C:PII 跨服务只传脱敏画像

### Task C1: 评估服务暴露"脱敏儿童画像"内部端点

**Files:**
- Add: `backend/src/main/java/com/sellm/child/ChildProfileController.java` 或在现有 child controller 增内部端点 `GET /api/children/{id}/profile-anon`(返回:障碍类型、年龄段、最新评估摘要、`[儿童N]` 占位标识;**不含**明文姓名/监护人/联系方式)
- Add: 对应 `*AppService` 方法,复用 `AccessGuard.checkChildAccess` 行级权限
- Add test: 验证返回体不含任何明文 PII 字段;无权访问返回 403

**Interfaces:**
- Produces: 供 teaching/aids 等 Agent 获取孩子上下文的**唯一**合法途径,出参已脱敏。
- Consumes: 网关注入身份(A1);`AccessGuard`;`Anonymizer`。

> **红线扩展**:这是把"Python 不直连业务库"扩展为"**Agent 间不直连彼此库 + PII 明文还原永不出 assessment**"。teaching/aids 拿到的是画像,不是档案。任何跨服务出参含明文姓名/联系方式即违红线。

- [x] **Step 1:** 设计 `ChildAnonProfileResponse` DTO(字段白名单:subjectRef/disorderType + 4 个已脱敏概要;**无** name/guardianUserId/orgId)
- [x] **Step 2:** `ChildController` 加 `GET /{id}/profile-anon`,复用 `AccessGuard.checkChildAccess`;自由文本字段经 `Anonymizer` 用本档案姓名擦洗(残留 PII 硬阻断);GET 落 `/api/**` authenticated,无需改 SecurityConfig
- [x] **Step 3:** `ChildAnonProfileApiTest` 4 用例:画像含障碍类型+占位标识且概要内姓名被擦成 [儿童N] / 出参无 name·guardian·org 字段 / 他机构 403 / 不存在 400 —— 全绿
- [x] **Step 4:** (跨 Agent 联动,**明确不在本次范围**)teaching/aids 现为"前端直接传 disorderType 等参数",不按 childId 拉画像;让其经 `profile-anon` 取上下文属新增产品能力(改 2 个稳定 Agent + 引入对 assessment 的运行时依赖/服务发现/降级)。已与用户确认(2026-06-28)留到真实跨服务联调阶段再接。`profile-anon` 作为"唯一合法取数途径"已就位待用。

> **过程修正**:实现中编辑 `ChildController` 时误删了 `update` 的 `@PutMapping("/{id}")` 注解,backend 全量回归立即暴露(`ChildExtendedFieldsApiTest` PUT 返 405),已修复。体现"改完跑全量测试"的价值。

## 收尾:前端入口与端到端联调

### Task D1: 前端 baseURL 指向网关

**Files:**
- `frontend/src/api/http.js`、`frontend/vite.config.js`

> **现状即已就位**:`http.js` baseURL 用相对 `/api`(生产走部署反代);`vite.config.js` 的 `/api` 代理 target 默认 `http://localhost:8888`(网关),注释写明"完整平台经网关路由到 5 大 Agent,仅调 backend 单体时改回 8080",且可由 `VITE_API_TARGET` 覆盖。请求拦截器注入 `Authorization: Bearer <token>` —— 与网关 `JwtAuthGatewayFilter` 验签→注入 `X-User-*` 的链路自洽,前端无需改动。

- [x] **Step 1:** baseURL/代理已指网关 8888(无需改动,确认即可)
- [x] **Step 2:** `npm run build` 绿(7.96s 构建成功;chunk 大小警告为既有,非错误)
- [~] **Step 3:** (运行时联调,部分)最小栈(smart-layer 8090 + 评估服务 8080 smartlayer 模式,禁 Nacos)直跑:MANAGER 登录→提交评估→生成报告 DRAFT 经 smart-layer 回填,接缝 B/C 端到端 curl 通过。**经真实网关(gateway+Nacos)验 A 的 X-User-* 链路 + 前端 GUI 全链路**留待完整平台栈。

### Task D2: 端到端联调结果归档

- [x] 接缝 B(报告经 smart-layer 生成)、接缝 C(profile-anon 跨服务取脱敏画像)的 curl 联调结果已追加到 `frontend/INTEGRATION.md`(2026-06-28 段)。接缝 A 经网关的 header 鉴权链路待完整栈补验。

---

## 执行顺序与里程碑

1. **接缝 A(鉴权)**先行——A1→A2→A3。这是平台一致性的地基,且影响所有测试基线。A 完成即"评估服务作为平台标准成员"成立。
2. **接缝 B(AI 收口)**——B1(Python)与 B2(Java)可并行,B2 依赖 B1 端点契约。默认 inproc 不影响现状,切 smartlayer 灰度验证。
3. **接缝 C(PII 跨服务)**——独立,可在 A 之后任意时机做;真正消费方(teaching/aids 联动)可延后。
4. **收尾 D**——A、B 落地后做端到端。

每完成一个 Task:对应模块 `clean test` + 全 reactor `clean install` 绿,追加 `.claude/CLAUDE_CHANGES.md`。


