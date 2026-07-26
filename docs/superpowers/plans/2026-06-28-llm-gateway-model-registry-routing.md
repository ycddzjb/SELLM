# LLM 网关 + 模型注册表 + 三层自动路由 设计

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让 SELLM 五大 Agent 的多模态 AI 能力(文生文/PPT/图/绘本/视频/音频 + 文本/表格/音/图/视频识别)实现 **「意图识别 → 任务分级 → 工具调用」的自动路由**:按场景自动适配模型、兼顾性能与成本;且 **模型 API 不写死在代码/配置里**——新模型上线经后台「内置模型」模块即时启用,无需改代码、无需重启。

**核心问题拆两半:**
1. **动态路由**:同一类任务(如文生图)可能有多个候选模型(成本/质量/延迟不同),需运行时按"模态 + 任务难度 + 成本策略"选最合适的。
2. **模型可热更**:模型清单(endpoint/model_id/能力/成本/启停)从硬编码/yml 搬到**可后台运维的注册表**,运行时读取 + 热刷新。

---

## 现状基线(必须贴合,不推倒)

- **已有三层雏形**:Java Agent 层(qa/teaching/research/aids/assessment)→ `SmartLayerClient`(HTTP/1.1)→ `ai-smart-layer`(Python)→ 适配器(`get_llm`/`get_media_generator`/embedder)。
- **已有适配器可切换**:LLM(mock/openai)、媒体(mock/openai/wanx,`CompositeMediaGenerator` 按类型分发图/视频/兜底)、embedding(mock/openai)、视频(mock/openai)。**默认全 mock 不外联**。
- **选择是静态的**:`get_llm()` 只看 `settings.ai_provider` 一个全局开关;模型清单写在 `app/config.py` 的 `Settings` + `application.yml` 的 `${ENV:default}`。改模型 = 改配置 + 重启。这就是要升级的点。
- **红线(不可破)**:① 出网脱敏硬阻断(Java 脱敏→Python 只见占位符→Java 还原);② AI 只产 DRAFT 人工定稿;③ PII 加密落库 + 跨服务不传明文;④ 适配器默认不外联;⑤ **Python 不直连业务库**(只连 Milvus,业务数据经 Java 取)。
- **基础设施已就位**:Nacos(发现)、Redis(限流/缓存)、RabbitMQ(事件总线)、Milvus(RAG)。compose 已编排。

## 关键架构决策(经现状勘察确定)

1. **模型注册表的"家"在 Java 侧(common-backend),不在 Python**。理由:红线⑤ Python 不直连业务库;注册表是业务/运维数据(MySQL),且后台 CRUD 复用评估服务已有的超管 RBAC。Python 路由层经 **REST 从 Java 拉模型清单并本地缓存**(同 RAG 经 Java 取数的既有模式)。
2. **路由决策层放在 ai-smart-layer**。它是所有 Agent AI 出网的天然汇聚点;在此加 `ModelRouter` 把现在散在 `get_llm`/`get_media_generator` 的静态选择,升级为"按模态+档位查注册表动态选"。
3. **意图识别两级,规则优先**:task_type/媒体 type/输入 MIME 是结构化已知的,90% 路由靠规则零成本;仅 qa 类自由提问才用一次轻量 LLM 分类兜底。**路由本身尽量不花钱**——这是"兼顾成本"的关键。
4. **密钥永不入库**:注册表存 `api_key_ref`(密钥别名),真实 key 仍走 env/密钥管理。后台只管"用哪个模型/参数",不碰密钥明文。守红线④。
5. **MCP 暂作对外能力暴露,不入内部路由关键路径**。内部模型路由用现有 HTTP + ModelRouter;MCP Server 单独规划(把评估画像/量表/报告能力包成 MCP tool 供外部 AI 客户端调),不为"用上 MCP"给内部链路加协议开销。本计划不含 MCP 实现,仅预留。

---

## 三层架构(目标态)

```
① 接入/调度层  前端/小程序 → sellm-gateway(8888 唯一入口,JWT+限流)
                                  ↓
               Java Agent(qa/teaching/research/aids/assessment)
                  · 业务编排 + 脱敏(Java 侧)+ task_type/modality 标注
                                  ↓ SmartLayerClient(HTTP,带 task/modality/tier_hint)
② 路由层       ai-smart-layer · ModelRouter
                  1. 意图/模态识别(规则优先,qa 类 LLM 兜底)
                  2. 任务分级(FAST/STANDARD/POWERFUL + 成本策略)
                  3. 查【模型注册表缓存】→ 选模型 → 调对应适配器
                                  ↓
③ 垂直模型层   按模态分工的适配器(可切换,默认 mock):
                  TEXT-LLM / IMAGE / VIDEO / AUDIO(TTS) / ASR / EMBEDDING / VISION(识别)
                  ↑ 模型清单来自 Java 注册表(REST 拉取+缓存),非硬编码

   模型注册表(MySQL,common-backend)←后台「内置模型」CRUD(超管)
                  ↑ 变更经 RabbitMQ 广播 → 各 smart-layer 实例刷缓存
```

<!-- DETAIL_PLACEHOLDER -->

## 模型注册表设计(model_registry,MySQL,common-backend)

```sql
CREATE TABLE IF NOT EXISTS model_registry (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT,
    name          VARCHAR(128) NOT NULL,          -- 展示名,如 "通义千问-Max"
    modality      VARCHAR(32)  NOT NULL,          -- TEXT|IMAGE|VIDEO|AUDIO|ASR|EMBEDDING|VISION
    tier          VARCHAR(16)  NOT NULL,          -- FAST|STANDARD|POWERFUL(任务分级用)
    provider      VARCHAR(32)  NOT NULL,          -- openai-compatible|wanx|... (决定用哪个适配器)
    base_url      VARCHAR(512),                   -- 出网地址(非密钥)
    model_id      VARCHAR(128),                   -- 厂商模型标识,如 qwen-max / wanx-v1
    api_key_ref   VARCHAR(128),                   -- 密钥别名(指向 env/KMS),⚠️绝不存明文
    enabled       BOOLEAN NOT NULL DEFAULT TRUE,  -- 启停(一键禁用回退)
    priority      INT NOT NULL DEFAULT 100,       -- 同(modality,tier)多候选时排序,小优先
    cost_per_1k   DECIMAL(10,4),                  -- 成本(路由便宜优先策略用)
    avg_latency_ms INT,                           -- 观测延迟(快模型策略用)
    capability_json VARCHAR(2048),                -- max_tokens/支持流式/支持视觉/分辨率等
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

**Mapper 四件套**(镜像 report 模块):`ModelRegistryEntry`(实体) + `ModelRegistryMapper`(收发 Map) + `mybatis/ModelRegistryMapper.xml`(snake→camel resultMap) + `ModelRegistryRepository`。放 `sellm-common-backend/.../modelregistry/`(底座,各服务共享)。

**密钥解析**:`api_key_ref` → 运行时经 `ModelKeyResolver` 从 env(`SELLM_MODELKEY_<REF>`)或密钥管理取真实 key。注册表/后台/日志**永不出现明文 key**。

## 路由决策逻辑(ModelRouter,ai-smart-layer)

输入:`{task_type, modality, tier_hint?, cost_policy?, payload}`(Java Agent 调用时带上)。

```
route(req):
  # 1. 意图/模态识别 —— 规则优先
  modality = req.modality            # 多数已知:report→TEXT, type=IMAGE→IMAGE, 输入音频→ASR
  if modality is None and task ambiguous (主要 qa 自由提问):
      modality, intent = llm_classify(payload)   # 唯一花钱的兜底,且用 FAST 档小模型

  # 2. 任务分级
  tier = req.tier_hint or DEFAULT_TIER[task_type]
      # 经验默认:简单问答/分类→FAST;报告/IEP/课题长文→POWERFUL;
      #          教案/绘本→STANDARD;批量/离线可降一档省钱

  # 3. 查注册表缓存 → 候选集 → 选模型
  candidates = registry_cache.find(modality, tier, enabled=True)
  if empty: candidates = registry_cache.find(modality, ANY_TIER, enabled=True)  # 降级
  if empty: return MOCK_ADAPTER     # 红线④:无可用真实模型→mock 不外联
  picked = sort(candidates, by=cost_policy or (priority, cost, latency))[0]

  # 4. 调对应适配器(provider 决定 openai-compatible / wanx / ...)
  adapter = adapter_for(picked.provider, picked.modality)
  return adapter.invoke(picked, payload)   # 脱敏文本入,Python 不还原
```

**成本/性能兼顾**:`cost_policy=cheap` 时按 cost 升序;`fast` 时按 latency;默认按 priority。贵模型只在 tier=POWERFUL 且任务确需时命中。路由本身规则化、零额外模型调用(qa 兜底除外)。

## 热更新机制

- **缓存**:smart-layer 启动从 Java `GET /internal/models`(评估服务,内网)拉全量,内存缓存 + TTL(如 60s)兜底。
- **主动刷新**:后台改注册表 → 评估服务发 RabbitMQ 事件 `model.registry.changed` → 各 smart-layer 实例订阅后即时刷缓存。RabbitMQ 不可用时退化为 TTL 轮询(fail-safe,不阻断)。
- **新模型上线 = 后台插一行 + 启用**:OpenAI 兼容协议**无需改代码**(填 base_url/model_id 即可);仅协议不同(如 wanx 异步任务)才新增适配器类(已有 `WanxImageGenerator` 先例)。

## 后台「内置模型」模块(超管)

挂评估服务 `/api/admin/models/**`,复用 `hasRole("SUPER_ADMIN")` 端点 RBAC:
- 列表/详情:模型、模态、档位、启停、成本/延迟、调用统计(后续)。
- 新增/编辑:provider/base_url/model_id/tier/capability,选 `api_key_ref`(不填明文)。
- 启停/调 priority:即时生效(发事件刷缓存)。
- 前端:Vue 管理页(超管菜单),沿用 Element Plus + 现有 admin 页风格。

<!-- TASKS_PLACEHOLDER -->

## Global Constraints

- Java 17 / Spring Boot 3.2.5 / MyBatis;Python 3 / FastAPI。版本走 BOM/现有 requirements,不引开放区间。
- **五条红线不可破**(脱敏硬阻断 / AI 只产 DRAFT / PII 加密+跨服务不传明文 / 适配器默认不外联 / Python 不直连业务库)。新增:**密钥永不入注册表/日志**。
- **默认行为不变**:注册表为空 / 无 enabled 模型 / 拉取失败 → 路由回退 MOCK,等价当前 mock 默认态。灰度可控,不一刀切。
- 测试不依赖外部服务:注册表 CRUD 用 H2;ModelRouter 用假注册表数据 + 子类化适配器注入假响应,不真连网、不连真模型。
- 配置走 `${ENV:default}`;新增 env(如 `SELLM_MODELKEY_*`、`SELLM_MODEL_REGISTRY_URL`)同步 `.env.example`。
- 每个 Task:对应模块 `clean test` + 全 reactor `clean install` 绿;改完追加 `.claude/CLAUDE_CHANGES.md`。

## 执行阶段(每阶段独立可用,按序)

### 阶段一:模型注册表 + 后台 CRUD + 密钥解析(地基,解决"不写死/可热更")

> 先把"模型从配置搬到可运维注册表"落地——这是用户最核心的诉求。本阶段**不碰路由智能**,只把静态配置变成动态数据,且默认空表=回退现状。

- [x] **T1.1** schema.sql 加 `model_registry` 表;seed-dev.sql 插 3 条示例(enabled=FALSE 不外联)
- [x] **T1.2** common-backend 新增 `modelregistry` 四件套(实体/Mapper/XML/Repository,镜像 report)
- [x] **T1.3** `ModelKeyResolver`:`api_key_ref` → env `SELLM_MODELKEY_<REF>`(缺失返 null 不泄露)
- [x] **T1.4** 评估服务 `/api/admin/models/**` CRUD(超管)+ 内网 `GET /internal/models`(供 smart-layer)
- [x] **T1.5** 测试:ModelRegistryApiTest 3(CRUD+越权403+内网不含明文key)+ ModelKeyResolverTest 2,全绿;backend 全量 323

### 阶段二:Python 路由层 ModelRouter(解决"自动适配 + 性能成本")

- [x] **T2.1** smart-layer `routing/model_registry_client.py`:ModelRegistryCache 拉 `/internal/models` + 内存缓存 + TTL(settings.model_registry_ttl=60s);拉取失败/空表返空回退
- [x] **T2.2** `routing/model_router.py` ModelRouter.route:TASK_MODALITY/TASK_TIER 规则映射 + 候选按 priority/cost(cheap)/latency(fast) 排序 + 无精确档位降级同模态 + 空表/模态不匹配→None
- [x] **T2.3** assessment/research agent 改经 `get_router().route()` + `get_llm_for()`(adapters/llm.py 加 RegistryLLM + 工厂,缺 key/非兼容协议→回退 mock)。teaching/aids/qa 同模式待接(多调用点/media/RAG pipeline)
- [x] **T2.4** agent 路由时传 task_type/modality(规则映射已覆盖默认,显式可加 tier_hint/cost_policy)
- [x] **T2.5** 测试:test_model_router 7(priority/cheap/fast/降级/不匹配/tier_hint)+ test_llm_registry_factory 4(回退场景),全绿

### 阶段三:热更新 + 后台前端 + 调用统计(运维闭环)

- [x] **T3.1** ModelRegistryChangePublisher 经 ObjectProvider<RabbitTemplate> 发 fanout 事件 `sellm.model.registry`(fail-safe);smart-layer `routing/registry_subscriber.py`(aio-pika 监听→cache.invalidate);MQ/aio-pika 不可用→静默退化 TTL。test profile exclude RabbitAutoConfiguration
- [x] **T3.2** 前端超管「内置模型管理」页(api/models.js + ModelRegistryView.vue + 路由 + 菜单,密钥只填别名);npm run build 绿
- [ ] **T3.3**(可选,未做)调用统计:各模型调用量/成功率/延迟落库,反哺路由排序与后台展示 —— 留作后续增强

### 阶段四(可选):MCP 对外能力暴露

- [x] MCP Server(`app/mcp/server.py` + `run.py`,mcp SDK):3 个只读 tool(get_child_anon_profile/get_recommended_scales/list_scales)。**要求 JWT 透传给 Java,经其行级权限把关,不绕过鉴权**;只暴露脱敏/只读能力;独立 stdio 入口 `python -m app.mcp.run`,不入内部路由关键路径、不绑 smart-layer 主服务。测试 test_mcp_server 4(token 透传/401/403 映射/SDK 缺失优雅降级)

## 验证路径(运行时联调)

沿用本仓库联调惯例:最小栈(smart-layer + 评估服务 + 注册表数据)curl 验证——① 后台建模型→`/internal/models` 可见;② 改 enabled/priority→smart-layer 缓存刷新→路由命中变化;③ 空表/拉取失败→回退 mock。结果归档 `frontend/INTEGRATION.md`。

## 风险与权衡

- **路由 LLM 兜底的成本**:仅 qa 自由提问触发,且用 FAST 档;务必规则优先,避免每请求都 LLM 分类。
- **缓存一致性**:TTL + 事件双保险;事件丢失最坏 TTL(60s)内收敛,可接受(模型清单非高频变更)。
- **注册表 ≠ 万能**:协议不同的新模型(异步任务/特殊鉴权)仍需新增适配器类;注册表免代码的前提是"OpenAI 兼容协议"。文档需对运维说明这条边界。
- **Java↔Python 模型清单耦合**:Python 依赖 Java `/internal/models` 契约;契约变更需双侧同步,建议版本化该接口。
