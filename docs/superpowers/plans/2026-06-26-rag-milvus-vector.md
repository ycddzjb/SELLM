# 计划:RAG 升级为 Milvus 向量检索(参考智谱知识库,实际用通义 embedding)

> worktree dev_workspace。Python(embedding+Milvus检索)+ Java(MilvusRagRetriever HTTP调Python,可切换降级)。

## 决策(已确认)
- 向量库:**Milvus**(compose 已有 v2.4.4 / 19530)。
- embedding:**通义 DashScope text-embedding-v3**(1024维),复用现有 SELLM_AI 同 key/网关(项目实际用通义,非智谱)。
- 实现层:**Python smart-layer**(已有 rag 骨架 embedder/retriever/pipeline)。
- 与现有关键词检索:**可切换 + 降级**——配了 embedding key + Milvus 可达走向量;否则降级回 DbRagRetriever 关键词。保证无向量环境也能跑。
- 本期**只升级检索**,不做文档上传管理页;knowledge_doc(MySQL)保留为源数据,Milvus 作索引。

## 现状(调研结论)
- Java RAG:RagRetriever 接口(retrieve/retrieveByCategory)+ DbRagRetriever(关键词,@Primary)+ knowledge_doc 表(doc_id/category/content/source)。6 处调用(report/iep×2/diagnosis/family-iep/stage-eval),只用 doc.content 拼 prompt。seed 9 条(3类各3)。
- Python:app/rag/{embedder,retriever,pipeline}.py 有 Mock 骨架;config 已有 milvus_host/port;LLM 走 httpx HTTP/1.1 调通义兼容接口;main.py 有 /v1/agents/*/invoke。requirements 无 pymilvus/embedding。
- Milvus 在 compose(standalone 嵌入式etcd+local);smart-layer 未入 compose。
- Java→Python 样板:AbstractHttpSmartLayerClient(JDK HttpClient HTTP/1.1)POST baseUrl+/path;SELLM_SMARTLAYER_URL 默认 localhost:8090。

<!-- PLACEHOLDER -->

## Python 层改造(ai-smart-layer)
### A. 依赖与配置
- requirements.txt 加 `pymilvus==2.4.x`(对齐 Milvus 2.4.4)。embedding 用 httpx 调通义,无需额外 SDK。
- config.py 加:`embed_provider`(mock|openai,默认mock)、`embed_base_url`、`embed_api_key`、`embed_model`(text-embedding-v3)、`embed_dim`(1024);milvus 配置已在。

### B. 真实 embedder / retriever(替换 Mock,工厂按 provider 选)
- embedder.py 加 `DashScopeEmbedder`:httpx(http1=True)POST `embed_base_url + /v1/embeddings`,body {model, input:[text]},Bearer embed_api_key,取 data[0].embedding。`get_embedder()`:provider=openai 且 key → 真实;否则 MockEmbedder。
- retriever.py 加 `MilvusRetriever`:pymilvus connect(milvus_host/port);collection `sellm_kb`(字段 id/doc_id/category/content/source/vector);search 按 query_vec + category 标量过滤,返回 [{docId,category,content,source,score}]。`get_retriever()`:milvus 可连 → 真实;否则 MockRetriever。
- pipeline.py 工厂改 get_embedder()/get_retriever()(照 llm.get_llm() 模式)。

### C. 新增 RAG 端点(main.py)
- `POST /v1/rag/index`:body {docs:[{docId,category,content,source}]} → 逐条 embed → upsert Milvus(同 docId 先删后插,幂等)→ 返回 {indexed:N}。供灌库。
- `POST /v1/rag/retrieve`:body {query, category?, topK} → embed query → Milvus search(category 过滤)→ 返回 {docs:[{docId,category,content,source,score}]}。供 Java 调。
- collection 不存在则建(schema:id主键/doc_id/category/content/source/vector(dim=embed_dim));建 IVF_FLAT 或 HNSW 索引 + COSINE。
- embedding/milvus 不可用时端点返回空 docs(Java 侧据空降级,或 Java 先探活)。

## Java 层改造(sellm-common-backend)
### D. MilvusRagRetriever(HTTP 调 Python,可切换降级)
- 新增 `MilvusRagRetriever implements RagRetriever`:retrieve/retrieveByCategory → POST SELLM_SMARTLAYER_URL + /v1/rag/retrieve(JDK HttpClient HTTP/1.1,仿 AbstractHttpSmartLayerClient)→ 解析 docs → List<KnowledgeDoc>。
- **降级**:HTTP 失败/超时/返回空 → fallback 调注入的 DbRagRetriever(关键词)。保证不挂。
- 装配开关:`sellm.rag.provider`(keyword|vector,默认 keyword)。RagConfig:provider=vector → MilvusRagRetriever(@Primary,内含 DbRagRetriever 降级);否则 DbRagRetriever(@Primary)。
- KnowledgeDoc 接口/6 处调用方**不改**(向量同吃 query+category+topK,返回同结构)。
- ApplicationContextTest 断言 @Primary 是 DbRagRetriever → 改为按默认 provider 断言(默认 keyword 仍 DbRagRetriever,不破)。

### E. 灌库
- knowledge_doc(MySQL,SoT)→ Milvus:提供灌库触发。方式:Java 启动后/手动端点 或 Python 启动读 or 一次性脚本。**取最简**:Python 加 `POST /v1/rag/reindex`(从 Java 拉 or 接收 docs);或 Java RagConfig 启动时把 knowledge_doc 全量 POST /v1/rag/index(vector provider 时)。→ 用后者:Java 侧 RagIndexer 启动 ApplicationRunner,vector provider 时读 knowledge_doc 全量灌入 Milvus(幂等 upsert)。

## 编排
- docker/docker-compose.yml 把 ai-smart-layer 纳入(EXPOSE 8090,depends_on milvus);Python milvus_host 用服务名 `milvus`(容器内)或 localhost(本机起)。dev 本机起 Python 时 milvus_host=localhost:19530。

## 实施步骤
1. Python:依赖 pymilvus + config embed_*;DashScopeEmbedder + MilvusRetriever + 工厂;main.py /v1/rag/index + /v1/rag/retrieve;py_compile + 单测(mock 降级路径)。
2. Milvus 起(docker compose up -d milvus);Python 起(embed provider=openai+key,milvus localhost)联调 index+retrieve。
3. Java:MilvusRagRetriever + RagConfig 开关 + 降级 + RagIndexer 启动灌库;改 ApplicationContextTest 断言;编译 + 测试。
4. 端到端:vector provider 下 report/iep/diagnosis 生成时走向量检索(日志/返回含相关片段);关掉 provider 降级关键词仍工作。
5. 文档:CLAUDE_CHANGES + .env.example 加 SELLM_EMBED_* / SELLM_RAG_PROVIDER。

## 验证
- Python:/v1/rag/index 灌 9 条 → /v1/rag/retrieve 查"剥珠 精细动作"返回 IEP_CASE 相关片段(语义,非子串)。
- Java:provider=vector 调通(降级路径:停 Python/Milvus → 自动回关键词,不报错)。
- 全量后端测试不回归(默认 keyword,DbRagRetriever 测试仍绿)。

## 不做(本期外)
- 文档上传/切分管理页(knowledge_doc 仍靠 seed/手维护);Milvus 生产化(拆 etcd/minio);智谱 embedding(用通义);重排序 rerank;多向量混合检索。

## 风险
- embedding/Milvus 任一不可用 → 必须降级关键词(已设计 fallback),否则生成功能挂。
- pymilvus 版本须对齐 Milvus 2.4.4。
- knowledge_doc 改动后需重灌 Milvus(reindex);本期数据少(9条),启动全量灌可接受。
- dev 本机 Python 连 docker Milvus 用 localhost:19530(端口映射已有)。
- 向量维度 1024 固定;换 embedding 模型需重建 collection。

