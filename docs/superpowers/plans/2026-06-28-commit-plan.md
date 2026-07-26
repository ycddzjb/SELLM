# 提交计划:平台衔接三接缝 + LLM 网关全套

> 分支 `feature/special-edu-llm`(dev_workspace worktree)。当前 49 项未提交改动,横跨两大主题、需按子主题分批 commit。本文档是**提交编排**,非实现计划。

## 改动总览(两大主题)

1. **评估单体并入平台的三条接缝**(A 鉴权 / B AI 收口 / C PII 跨服务)+ A3 端口隔离 + 运行时联调。
2. **LLM 网关**:模型注册表 + ModelRouter 自动路由 + 热更 + 后台页 + MCP + 调用统计 + aids 媒体路由。

## 关键约束:交织文件 + 无交互式 add

部分文件被两主题共同修改,**纯文件粒度无法干净切分**:
- `backend/src/main/resources/application.yml`:同时含 接缝(auth-source / gateway-mode / smart-layer-base-url)与 网关(spring.rabbitmq)。
- `.env.example`:同时含 `SELLM_AUTH_SOURCE`(接缝A)、`SELLM_AI_GATEWAY_MODE`(接缝B)与 `SELLM_RABBITMQ_*`(网关阶段三,实际此前已存在,见下)。
- `SecurityConfig.java`:接缝A(GatewayHeaderAuthFilter 切换)+ 网关(`/api/admin/models`、`/internal/**` RBAC)。

> **环境限制**:本环境不支持 `git add -p / -i`(交互式)。因此**不对单个文件做部分暂存**。对策:把交织文件整体归入它"主要所属"的那个 commit,并在 commit message 注明它附带了另一主题的少量配置行。下方每个交织文件已标注归属。
>
> `gatewayMode/smartLayerBaseUrl` 归 **接缝B**(AI 收口),非网关——它是评估服务 AI 出网路径开关。

## 归属裁定(交织文件)

| 文件 | 归入 | 附带说明 |
|---|---|---|
| `application.yml` | 网关 commit(C4) | 同时含接缝 auth-source/gateway-mode 行;在 C4 message 注明 |
| `.env.example` | 网关 commit(C4) | 同时含 AUTH_SOURCE/GATEWAY_MODE;在 C4 注明 |
| `SecurityConfig.java` | 接缝A commit(C1) | admin/internal RBAC 两行属网关,随 C1 走并注明 |
| `application-dev.yml`/`application-test.yml` | 接缝A commit(C1) | auth-source profile 设置 |
| `AiProperties.java`/`DefaultAiGateway.java`/`AiGatewayConfig.java`/`AiGatewayException.java` | 接缝B commit(C2) | gateway-mode 装配 |

| `application.yml` | 网关 commit(C4) | 同时含接缝 auth-source/gateway-mode 行;在 C4 message 注明 |
| `.env.example` | 接缝 commit(C2) | 本次新增仅 AUTH_SOURCE/GATEWAY_MODE(RABBITMQ_* 早已存在,非本次) |
| `SecurityConfig.java` | 接缝A commit(C1) | admin/internal RBAC 两行属网关,随 C1 走并注明 |
| `application-dev.yml`/`application-test.yml` | 接缝A commit(C1) | auth-source profile 设置 + test RabbitAutoConfig exclude |
| `AiProperties.java`/`DefaultAiGateway.java`/`AiGatewayConfig.java`/`AiGatewayException.java` | 接缝B commit(C2) | gateway-mode 装配 |

> `application.yml` 是唯一真正"跨主题且本次都改"的文件(接缝 auth-source/gateway-mode + 网关 rabbitmq)。无法部分暂存,整体归 C4(最后的网关 commit),并在 C1/C2 message 注明"相关配置随 C4 提交"。

<!-- COMMITS_PLACEHOLDER -->

## 提交序列(7 个 commit,按依赖顺序)

前置:`git checkout -b feat/llm-gateway-and-platform-glue`(不直接提交到 feature/special-edu-llm,遵循分支安全)。

### C1 — feat(security): 评估服务鉴权改信任网关 header(接缝A)
```
git add sellm-common-backend/src/main/java/com/sellm/security/GatewayHeaderAuthFilter.java \
        sellm-common-backend/src/main/java/com/sellm/security/SecurityConfig.java \
        backend/src/test/java/com/sellm/security/GatewayHeaderAuthFilterTest.java \
        backend/src/main/resources/application-dev.yml \
        backend/src/test/resources/application-test.yml
```
- message:`feat(security): 评估服务鉴权改信任网关header(GatewayHeaderAuthFilter,可切换,默认gateway)`
- body 注明:SecurityConfig 含 /api/admin/models、/internal/** 的 RBAC(随网关主题但与本 filter 同文件,一并提交);test profile 加 RabbitAutoConfig exclude。

### C2 — feat(aigateway): AI 调用收口到 Python smart-layer(接缝B)
```
git add sellm-common-core/src/main/java/com/sellm/aigateway/AiGatewayException.java \
        sellm-common-backend/src/main/java/com/sellm/aigateway/SmartLayerAiGateway.java \
        sellm-common-backend/src/main/java/com/sellm/aigateway/AiGatewayConfig.java \
        sellm-common-backend/src/main/java/com/sellm/aigateway/AiProperties.java \
        sellm-common-backend/src/main/java/com/sellm/aigateway/DefaultAiGateway.java \
        backend/src/test/java/com/sellm/aigateway/SmartLayerAiGatewayTest.java \
        ai-smart-layer/app/agents/assessment.py \
        ai-smart-layer/tests/test_assessment.py \
        .env.example
```
- message:`feat(aigateway): 评估AI收口到Python smart-layer(SmartLayerAiGateway,gateway-mode可切换默认inproc)`
- 注:assessment.py 此 commit 为"接缝B初版";后续 C6 会再改它(路由)。本批先提稳定版,C6 增量。
- ⚠️ 顺序问题见下方"取舍"。

### C3 — feat(child): PII 跨服务脱敏画像端点(接缝C)
```
git add backend/src/main/java/com/sellm/child/ChildController.java \
        backend/src/main/java/com/sellm/child/dto/ChildAnonProfileResponse.java \
        backend/src/test/java/com/sellm/child/ChildAnonProfileApiTest.java
```
- message:`feat(child): 跨服务脱敏儿童画像端点 profile-anon(行级权限+Anonymizer擦洗,明文不出assessment)`

### C4 — chore(deploy): A3 端口隔离 + 平台联调归档 + 网关运行配置
```
git add docker/docker-compose.yml \
        backend/pom.xml \
        backend/src/main/resources/application.yml \
        frontend/INTEGRATION.md \
        docs/superpowers/plans/2026-06-28-assessment-agent-platform-integration.md
```
- message:`chore(deploy): A3端口隔离红线(compose说明+模板)+amqp依赖+网关运行配置+联调归档`
- 注:application.yml 含接缝(auth-source/gateway-mode)+网关(rabbitmq)两主题配置,集中此 commit。

### C5 — feat(modelregistry): 模型注册表 + 后台 CRUD + 密钥解析(网关阶段一)
```
git add sellm-common-backend/src/main/java/com/sellm/modelregistry/ModelRegistryEntry.java \
        sellm-common-backend/src/main/java/com/sellm/modelregistry/ModelRegistryMapper.java \
        sellm-common-backend/src/main/java/com/sellm/modelregistry/ModelRegistryRepository.java \
        sellm-common-backend/src/main/java/com/sellm/modelregistry/ModelKeyResolver.java \
        sellm-common-backend/src/main/resources/mybatis/ModelRegistryMapper.xml \
        backend/src/main/java/com/sellm/modelregistry/ModelRegistryController.java \
        backend/src/main/java/com/sellm/modelregistry/ModelRegistryChangePublisher.java \
        backend/src/main/java/com/sellm/modelregistry/ModelRegistryAmqpConfig.java \
        backend/src/main/resources/schema.sql backend/src/main/resources/seed-dev.sql \
        backend/src/test/java/com/sellm/modelregistry/ModelRegistryApiTest.java \
        backend/src/test/java/com/sellm/modelregistry/ModelKeyResolverTest.java \
        frontend/src/api/models.js frontend/src/views/ModelRegistryView.vue \
        frontend/src/router/index.js frontend/src/layouts/MainLayout.vue \
        docs/superpowers/plans/2026-06-28-llm-gateway-model-registry-routing.md
```
- message:`feat(modelregistry): 模型注册表+后台「内置模型」页+密钥别名解析+RabbitMQ热更(模型不写死可运维)`
- 注:含阶段一(表/CRUD/密钥)+阶段三的 Java 发布端(ChangePublisher/AmqpConfig)+前端页;schema 同时含 model_registry 与 model_usage(C7),整体随此 commit(schema 不宜拆)。

### C6 — feat(routing): Python ModelRouter 自动路由 + 5 Agent 接入(网关阶段二)
```
git add ai-smart-layer/app/routing/ ai-smart-layer/app/adapters/llm.py \
        ai-smart-layer/app/adapters/media.py ai-smart-layer/app/config.py \
        ai-smart-layer/app/main.py ai-smart-layer/requirements.txt \
        ai-smart-layer/app/agents/research.py ai-smart-layer/app/agents/teaching.py \
        ai-smart-layer/app/agents/aids.py ai-smart-layer/app/rag/pipeline.py \
        ai-smart-layer/app/agents/assessment.py \
        ai-smart-layer/tests/test_model_router.py ai-smart-layer/tests/test_llm_registry_factory.py \
        ai-smart-layer/tests/test_media_routing.py \
        ai-smart-layer/tests/test_research.py ai-smart-layer/tests/test_teaching.py \
        ai-smart-layer/tests/test_aids.py
```
- message:`feat(routing): smart-layer ModelRouter按模态+档位+成本自动路由,5 Agent接入(含aids图/音/视频模态路由),RabbitMQ订阅热更`
- 注:assessment.py 在 C2 已提初版,此处为路由增量(同文件二次提交,正常)。

### C7 — feat(modelregistry): 模型调用统计(T3.3)
```
git add sellm-common-backend/src/main/java/com/sellm/modelregistry/ModelUsageMapper.java \
        sellm-common-backend/src/main/java/com/sellm/modelregistry/ModelUsageRepository.java \
        sellm-common-backend/src/main/resources/mybatis/ModelUsageMapper.xml \
        backend/src/test/java/com/sellm/modelregistry/ModelUsageApiTest.java \
        docs/superpowers/plans/2026-06-28-llm-gateway-model-registry-routing.md \
        docs/superpowers/plans/2026-06-28-commit-plan.md
```
- message:`feat(modelregistry): 模型调用统计(calls/成功率/平均延迟,smart-layer上报→后台展示)`
- 注:ModelRegistryController.java 含 usage 端点但已在 C5 提交(同文件);usage 的 controller 改动若想独立,需 C5 前不写 usage——见取舍。MCP(app/mcp/)归此或单列 C8。

### C8 — feat(mcp): MCP Server 对外能力暴露
```
git add ai-smart-layer/app/mcp/ ai-smart-layer/tests/test_mcp_server.py
```
- message:`feat(mcp): MCP Server暴露评估画像/量表只读tool(JWT透传经行级权限,不绕鉴权)`

## 关键取舍与风险

1. **同文件二次提交**:`assessment.py`(C2→C6)、`ModelRegistryController.java`/`schema.sql`(C5 含 usage 端点与 model_usage 表,但 C7 才提 usage 的 mapper/repo)。**问题**:C5 提交时 controller 引用了 `ModelUsageRepository`(C7 才提),会编译失败。
   - **对策(推荐)**:**合并 C5+C7**——模型注册表与调用统计同属 modelregistry 模块、互相引用,强行拆分会留下"编译不过"的中间 commit,违背"每个 commit 可构建"。合并为一个 `feat(modelregistry): 注册表+后台页+热更+调用统计`。
2. **每个 commit 可编译**:Java 的 C1/C2/C5 有跨文件引用(SecurityConfig→GatewayHeaderAuthFilter、Controller→Repository),拆得太细会出现中间 commit 编译失败。**原则:宁可主题粗一档,也要保证每个 commit 单独 checkout 能 build**。
3. **无 `git add -p`**:`application.yml` 双主题行无法分拆,整体归 C4。

## 建议的最终精简方案(5 commit,保证每个可构建)

| # | message | 范围 |
|---|---|---|
| 1 | `feat(security): 评估鉴权改信任网关header(接缝A)` | GatewayHeaderAuthFilter+SecurityConfig+test+dev/test profile |
| 2 | `feat(aigateway): AI收口Python smart-layer(接缝B)` | SmartLayer*+AiGatewayConfig+AiProperties+AiGatewayException+assessment.py初版+.env.example |
| 3 | `feat(child): 跨服务脱敏画像profile-anon(接缝C)` | ChildController+DTO+test |
| 4 | `feat(modelregistry): 模型注册表+路由+热更+后台页+统计+MCP(LLM网关)` | modelregistry 全套 + routing/ + mcp/ + 前端页 + media路由 + agents路由 + application.yml + schema/seed + docker + pom + INTEGRATION + docs |
| 5 | (并入 4 或单列)`docs: 提交计划+设计文档` | 两份 plan 文档 |

> 精简方案把 LLM 网关四阶段合为 1 个大 commit(主题内聚、避免中间不可构建),接缝 A/B/C 各 1 个。**每个 commit 单独可 `mvn clean test` 通过**。代价:commit 4 较大,但主题单一。

## 提交前检查清单
- [ ] 新建分支(勿直提 feature/special-edu-llm)
- [ ] 每个 commit 后 `mvn -q -pl <涉及模块> -am test` 绿(至少编译)
- [ ] `git status` 无遗漏文件
- [ ] 不含密钥明文(已确认:key 仅 env,注册表存别名)
- [ ] `.claude/CLAUDE_CHANGES.md` 不入库(gitignore 已挡)— 确认它未被 add
