# 智能教具模块改造 — 文案改名 + 教具推荐字段扩展 + 默认教具库

## 需求
(1) 前端所有"文生素材"文案改为"教具生成"。
(2) 教具推荐:按残障类型查看,每个教具展示 5 项——教具名称、适合的残障类型、适用场景、使用方法与建议、成本情况。默认库铺一批经典特教教具/辅具。

## 现状(已探明)
- 只改平台 dev_workspace。辅具 = `sellm-agent-aids` 后端(端口 8083,已注册 Nacos) + 前端 AidsView.vue(路由 /aids)。
- 后端 teaching_aid 纯读链路(RecommendController→AppService→Repository→Mapper→XML),字段 id/name/disorder_types/category/usage_guide;按 disorderType 用 SQL `LIKE '%"CODE"%'` 过滤;直接返回 TeachingAid 实体(无 DTO)。默认库 6 个。
- 5 目标字段映射:名称=name✅、残障类型=disorderTypes✅(前端未展示列)、使用方法与建议=usage_guide✅(语义覆盖)、**适用场景=缺**、**成本情况=缺**。
- 已决策:成本 `cost_level` 枚举 LOW/MEDIUM/HIGH;适用场景 `scenario` 自由文本;默认库精选 20-30 个。

## 变更清单

### A. 后端 sellm-agent-aids(加 scenario + cost_level 两列)
1. `resources/schema.sql`:
   - teaching_aid 表 DDL 在 usage_guide 后加 `scenario TEXT,` `cost_level VARCHAR(16),`。
   - MERGE 种子:列清单加 scenario/cost_level;**默认库从 6 个扩到 ~24 个经典教具**(按 9 类障碍×典型场景),每行补齐 disorder_types/category/usage_guide/scenario/cost_level。
2. `TeachingAid.java`:加 `scenario`/`costLevel` 字段 + getter/setter。
3. `mybatis/TeachingAidMapper.xml`:resultMap 加 `scenario`、`cost_level→costLevel`;SELECT 列清单加这两列。
4. `TeachingAidRepository.java`:fromRow 加 setScenario/setCostLevel(String 直取)。
5. Controller/AppService/Mapper 接口:无需改(纯读透传,新字段随实体序列化)。
6. `RecommendApiTest.java`:加断言覆盖 scenario/costLevel;"返回全部==6"改为新种子条数(或改为 >=6 更稳)。

### B. 前端(文案 + 教具推荐表格列)
7. `views/AidsView.vue`:
   - 文案:标题 L3「智能教具 · 推荐与文生素材」→「智能教具 · 推荐与教具生成」;注释 L21「文生素材」→「教具生成」;tab label L22「文生素材」→「教具生成」。(name="asset" 等英文标识符不动,避免牵连 api)
   - 教具推荐表格:改为 5 列——教具名(name)、适合残障类型(disorderTypes 转中文标签,用 disorderLabel)、适用场景(scenario)、使用方法与建议(usageGuide)、成本(costLevel 转 低/中/高,用 adminCostLabel)。
   - 引入 meta.js 的 disorderLabel + adminCostLabel。
8. `api/aidsAgent.js`:注释 L7「文生素材」→「教具生成」(纯注释)。
9. `views/DashboardView.vue` L34:desc「文生教学素材」→「教具生成」相关表述。
10. `views/LandingView.vue` L35:desc「障碍类型教具推荐与文生素材」→「…与教具生成」。

### C. 构建验证与重启
11. reactor 构建:`backend/mvnw -f pom.xml -pl sellm-agent-aids -am test`(aids 也依赖 common-core)。
12. dev H2 文件库:aids 用 dev H2 文件库,**加列后旧库不会自动 ALTER**——需删 aids 的 data/ 目录重建(或确认其 schema 初始化策略)。执行时先查 aids 的 dev 库位置和 sql init 配置。
13. 重打包 aids jar + 重启 agent-aids(带 Nacos + dev profile),等重注册。
14. 前端已在跑(5173,Vite 热更),必要时 npm run build 验证。
15. 端到端:经网关 8888 GET /api/aids/recommendations?disorderType=ASD 看 5 字段;不传看全部(~24)。
16. 追加 dev_workspace/.claude/CLAUDE_CHANGES.md。

## 关键确认点(执行时)
- **aids 的 dev H2 库怎么加列**:先查 agent-aids 的 application-dev.yml sql init 配置和 data/ 位置。若是 always+continue-on-error,加的 ALTER 语句要写进 schema.sql;若纯靠 CREATE IF NOT EXISTS 不会加列到旧库,则需删库重建。这一步决定新列能否落到运行库。

## 风险
- 低-中。teaching_aid 是独立表,加列不影响别的模块。aids 后端纯读,改动集中。
- agent-aids 需重打包+重启(和 assessment 同款流程,期间该 agent 短暂下线,教具推荐/生成不可用十几秒)。其它 agent 不受影响。
- 默认教具库元数据由我按专业常识填(名称/场景/成本),正式用前需专业校订——同量表库口径。
