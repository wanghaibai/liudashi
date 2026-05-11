# 向量数据库（RAG）与天气能力设计说明

本文说明：**如何用向量数据库约束 / 增强大模型**（检索增强生成，RAG），以及当前项目中 **天气查询能力** 的实现方式与扩展点。与根目录 `ARCHITECTURE.md` 互补。

---

## 〇、当前仓库实现（本机 Windows 联调）

为免单独部署 Milvus/Qdrant 等进程，当前默认采用 **进程内内存向量库**（LangChain4j `InMemoryEmbeddingStore`）+ **共用假语料**（`FakeRagCorpus`，启动时嵌入并写入同一张「表」；**不按用户隔离**，所有会话共用检索空间，适合本地演示）。

- **开关**：`liudashi.rag.enabled`（`application.yaml` 默认可按需打开；`application-test.yaml` 中为 `false`，避免 CI 下载 ONNX）。  
- **检索参数**：`liudashi.rag.max-results`、`liudashi.rag.min-score`。  
- **对话注入**：`FortuneChatService` 在固定 System 人设之后注入「知识库摘录」`SystemMessage`（见 `LocalRagRetriever`）。  
- **健康检查**：`GET /api/health` 返回 `rag`：`local-memory`（开启且 Bean 就绪）或 `off`。  
- **首次联网**：启用 RAG 时需下载 **AllMiniLm** ONNX 权重；失败时看启动日志，可暂时 `liudashi.rag.enabled=false`。

生产环境可替换为 **PGVector / Qdrant** 等持久化向量库，并加上 **租户 metadata 过滤**；下文「设计」与「选型」仍适用。

---

## 一、为什么需要向量数据库

| 目标 | 说明 |
|------|------|
| **规范回答** | 将「允许引用的知识」放在向量库中，回答前检索相关片段注入上下文，减少胡编（仍不能完全杜绝，需结合审核与拒答策略）。 |
| **领域知识** | 命理话术、产品手册、合规条款等结构化/非结构化文档，切块后入库。 |
| **与关键词检索的区别** | 向量检索按语义相似度排序，适合同义表述、口语化提问。 |

---

## 二、RAG 整体数据流（ASCII）

```
  +-------------+     离线/定时任务      +------------------+
  | 原始文档     | -------------------> | 分块 Chunk        |
  | PDF/Markdown|                       | (固定大小/语义切) |
  +-------------+                       +---------+--------+
                                                  |
                                                  v
                                        +------------------+
                                        | Embedding 模型   |
                                        | (向量维度 d)      |
                                        +---------+--------+
                                                  |
                                                  v
                                        +------------------+
                                        | 向量数据库        |
                                        | + metadata      |
                                        |   (source,页码)  |
                                        +------------------+


  +-------------+     在线一次对话       +------------------+
  | 用户问题     | -------------------> | Query Embedding   |
  +-------------+                       +---------+--------+
                                                  |
                                                  v
                                        +------------------+
                                        | Top-K 相似检索    |
                                        | (阈值/过滤条件)   |
                                        +---------+--------+
                                                  |
                                                  v
                                        +------------------+
                                        | 拼进 Prompt      |
                                        | 「仅依据以下摘录」|
                                        +---------+--------+
                                                  |
                                                  v
                                        +------------------+
                                        | 大模型生成回复    |
                                        +------------------+
```

---

## 三、导入向量数据库（入库管线）

建议拆成独立流水线，与在线对话解耦（可异步队列）：

1. **采集**：文档版本、来源 URL、权限标签。  
2. **清洗**：去噪、去重、敏感信息脱敏（向量库不宜存未脱敏 PII）。  
3. **分块（Chunk）**：例如 300～800 字重叠 50～100 字；或按 Markdown 标题分段。  
4. **向量化**：调用与在线检索 **同一套** Embedding 模型（维度一致）。  
5. **写入**：每条记录包含：`id`、`vector`、`text`、`metadata`（`doc_id`、`chunk_index`、`tenant_id` 等）。  
6. **索引与副本**：按 QPS 规划分片；生产环境做备份与 TTL 策略（若适用）。

**质量检查**：抽样人工看 Top-K 是否与 query 相关；监控「检索为空」比例。

---

## 四、大模型使用向量数据库（在线检索）

在 **每一轮用户消息** 进入主模型前（或与 Tool 并行）：

1. 用用户当前句（或经改写后的查询）做 **Embedding**。  
2. 在向量库 **相似度搜索**（余弦 / 内积，视库而定），取 **Top-K**（如 K=5），可加 **分数阈值** 丢弃弱相关结果。  
3. 将检索到的文本块拼接为 **「知识摘录」** `SystemMessage` 或独立 `UserMessage`，并在系统提示中写明：  
   - 仅允许基于摘录作答；摘录不足时请说明「资料中未提及」并禁止臆造。  
4. 再拼接会话历史（你们已有的短期 / 中期 / 长期记忆）与本轮用户输入，调用主 `ChatModel`。

**与现有工程对齐**：`FortuneChatService` 在 **固定人设 System 之后** 注入 RAG 摘录，再拼接「中期摘要」「长期事实」「短期原文」与本轮用户句（与上文「〇」一致）。

---

## 五、技术选型（Java / LangChain4j 生态）

| 组件 | 常见选项 | 备注 |
|------|----------|------|
| 向量库 | Milvus、Qdrant、Weaviate、**PGVector**、Redis Stack、Elasticsearch 向量 | 运维成本：PGVector 与已有 PostgreSQL 同栈较省 |
| Embedding | 与 DashScope / OpenAI 兼容的接口，或自建 ONNX | 须与入库模型一致 |
| 编排 | **LangChain4j** `EmbeddingStore`、`EmbeddingModel`、`ContentRetriever` | 与现有 `ChatModel` 同 BOM 管理版本 |

**LangChain4j 概念映射（实现时查阅官方文档对应模块名）**：

- `EmbeddingModel.embed(TextSegment)` → 向量  
- `EmbeddingStore.add(Embedding)` / 批量导入  
- `EmbeddingStore.findRelevant(Embedding, maxResults, minScore)` → Top-K  

可将 `ContentRetriever` 封装为独立 Bean，在 `FortuneChatService` 中注入并返回「摘录字符串」。

---

## 六、安全与合规

- **租户隔离**：`metadata` 中带 `userId` / `orgId`，检索时必须带相同过滤条件。  
- **权限**：仅索引用户有权阅读的文档。  
- **可解释性**：回复中可附「引用 chunk id」供审计（产品可选）。  
- **更新与删除**：文档改版后需 **重新嵌入** 或 **删除旧向量**，避免陈旧知识。

---

## 七、天气能力（已实现概要）

### 7.1 需求

- 用户说「**今天天气怎么样**」：依赖 **浏览器定位**（经纬度）由前端传给后端，或引导用户说城市名。  
- 用户说「**今天北京天气怎么样**」：从文案中解析城市名，或由前端传 `weatherCity` 明确指定。

### 7.2 实现策略

- 使用 **Open-Meteo** 免费 HTTP API（无需 API Key，适合联调；生产请阅读其使用条款与限流）。  
- 后端在检测到用户句含 **「天气」** 时，按优先级解析位置：  
  1. 请求体 `weatherCity`（显式城市）  
  2. 请求体 `latitude` + `longitude`（定位）  
  3. 正则从中文句中提取「某某 + 天气」类城市片段  
- 将 **天气摘录** 以独立 `SystemMessage` 注入，再调用大模型润色回答。

### 7.3 隐私说明

- **精确定位**涉及隐私：仅在前端 **用户授权** `navigator.geolocation` 后传经纬度；后端不落库坐标（除非产品明确要求并合规）。  
- 建议在隐私政策中说明用途与保留时长。

### 7.4 请求字段（与前端联调）

在 `POST /api/chat` 的 JSON 中可增加（均为可选）：

| 字段 | 类型 | 说明 |
|------|------|------|
| `latitude` | number | WGS-84 纬度，约 -90～90 |
| `longitude` | number | 经度，约 -180～180 |
| `weatherCity` | string | 显式城市，如「北京」「上海市」 |

配置开关：`liudashi.weather.enabled`（`application.yaml` 默认 `true`；测试 profile 中为 `false` 避免外呼）。

实现类：`com.liudashi.liudashi_agent.weather.OpenMeteoWeatherService`，由 `FortuneChatService` 在用户句含「天气」时调用，将摘录作为 `SystemMessage` 注入（与 RAG 摘录同为 System 层注入，顺序以 `FortuneChatService` 为准）。

---

## 八、后续扩展（Tool Calling）

更复杂场景（多步：查天气 → 再查日历）可改为 **模型函数调用 / Tool**，由 LangChain4j `AiServices` 或厂商原生 tool 协议统一调度；本文档中的天气实现为 **服务端规则触发 + HTTP**，便于先跑通联调，再演进为 Tool。

---

## 九、文档索引

| 文件 | 内容 |
|------|------|
| `ARCHITECTURE.md` | 仓库总体架构、记忆分层、Redis 可选 |
| `docs/VECTOR_RAG_AND_WEATHER_TOOLS.md`（本文件） | 向量库 RAG 管线 + 天气与隐私 |
