# liudashi 项目架构说明

本文描述当前仓库内 **刘大师（liudashi）** 联调项目的组成、运行时关系与记忆分层设计。仓库根目录下包含两个子项目：

| 目录 | 技术栈 | 职责 |
|------|--------|------|
| `liudashi_agent` | Java 17、Spring Boot 4、LangChain4j | HTTP API、对话编排、会话记忆、可选 Redis 长期记忆、天气摘录（Open-Meteo）、通义 DashScope（或 Mock）大模型调用 |
| `liudashi_pspring` | Java 17、Spring Boot 4、**Spring AI** | **与 agent 功能对齐的并行实现**（默认端口 **8082**，便于与本仓库 LangChain4j 版同时本地运行）；RAG 使用 Spring AI `SimpleVectorStore` + ONNX Transformers |
| `liudashi_vue` | Vue 3、TypeScript、Vite 6 | 浏览器联调界面；开发模式下通过 Vite 代理访问后端 `/api` |

---

## 1. 总体架构（ASCII）

```
+------------------------------------------------------------------+
|                         浏览器 (用户)                              |
+------------------------------------------------------------------+
        |  HTTP (开发: localhost:5173)
        v
+------------------+       开发环境反向代理            +------------------+
|   liudashi_vue   |  /api/*  --> 127.0.0.1:8081/api  |  liudashi_agent |
|   Vite + Vue 3   |--------------------------------->|  Spring Boot    |
|   端口 5173       |                                   |  端口 8081       |
+------------------+                                   +--------+---------+
                                                                |
                        +---------------------------------------+
                        |
          +-------------+-------------+-----------------------------+
          |                           |                             |
          v                           v                             v
+----------------+          +------------------+          +-------------------+
| Layered        |          | LongTermFactStore|          | ChatModel         |
| Conversation   |          | (memory 或 redis)|          | (Mock / OpenAI    |
| Store (JVM)    |          +--------+---------+          |  兼容通义)         |
| 短期 + 中期     |                   |                   +---------+---------+
+----------------+                   |                             |
                                     v                             v
                            +--------+---------+           +------+------+
                            | Redis (可选)      |           | DashScope   |
                            | 仅 long-term=    |           | HTTPS API   |
                            | redis 时使用     |           +-------------+
                            +------------------+
```

---

## 2. 本机联调数据流（ASCII）

```
  [开发者机器 / Windows]

  npm run dev (5173)                    java -jar / IDE 运行 (8081)
        |                                        ^
        |  浏览器 fetch("/api/chat")            |
        |  同源路径 /api/...                     |
        v                                        |
  +-----------+    Vite proxy    +-----------+--+---> 如需长期记忆且 storage=redis
  |  ChatDialog | -------------> | Tomcat    |-----------> Redis :6379
  |  + agent.ts |   /api -> 8081  | ChatCtrl  |
  +-----------+                  +-----------+
                                       |
                                       +---> 外网 LLM (配置 LLM_API_KEY 且非 Mock)
```

说明：

- 生产或直连后端时，可为前端设置 `VITE_API_BASE` 指向网关或 `https://你的域名`，并配置后端 CORS（`liudashi.cors.allowed-patterns`）。
- 开发阶段默认不写 `VITE_API_BASE`，请求走相对路径，由 **Vite `server.proxy`** 转发到 `http://127.0.0.1:8081`。

---

## 3. 后端分层（ASCII）

```
                    HTTP
                      |
                      v
            +-------------------+
            |  ChatController   |  GET /api/health
            |  LongTermRead*    |  POST /api/chat
            +---------+---------+  *expose-read-endpoint=true 时注册
                      |
                      v
            +-------------------+
            | FortuneChatService|  组装 System + 中期摘要 + 长期事实 + 短期原文 + 本轮用户句
            +----+----------+---+
                 |          |
       +---------+--+    +--+----------+
       | Layered      |  | LongTerm     |
       | Conversation |  | FactStore    |
       | Store        |  | (接口实现)   |
       +--------------+  +--------------+
                              |
                    +---------+---------+
                    | memory (默认)     |
                    | InMemory...       |
                    +-------------------+
                    | redis (可配置)    |
                    | RedisLongTerm...  |
                    +-------------------+
```

### 3.1 产品内 Skills 与 Tools（运行时，非 Cursor）

| 概念 | Java 包 | 含义 |
|------|---------|------|
| **Skills** | `com.liudashi.liudashi_agent.skill` | 业务域技能插件（八字流程、塔罗流程等），契约见 `FortuneSkill`，由编排层调用。 |
| **Tools** | `com.liudashi.liudashi_agent.tool` | 原子可调用能力，契约见 `LiudashiTool`。示例：`RedisMemoryUserListTool` 在 `long-term.storage=redis` 且 `liudashi.tool.redis-memory-users.enabled=true` 时注册，SCAN `liudashi:ltm:*` 列出已有 memoryKey。 |
| **编排** | `agent.FortuneChatService` | 拼装 System、RAG、记忆、天气摘录等与 `ChatModel`；后续可在此注册 Skill 路由与 Tool 注册表。 |

**勿混淆**：仓库根目录 **`scripts/dev/`** 下仅为开发者本机调接口的脚本；**`.cursor/skills/`** 仅为 Cursor 编辑器用说明，**都不参与** Spring Boot 运行时，也不是产品意义上的 Agent Tools。

异常与校验：`ChatApiExceptionHandler` 绑定在 `ChatController` 上，校验失败返回 400 JSON；模型/Redis 等异常记日志后返回 502 JSON，便于前端展示。

---

## 4. 记忆模型（概念 + ASCII）

| 层级 | 存储位置 | 主键 / 触发 | 说明 |
|------|----------|-------------|------|
| **短期** | JVM `LayeredConversationStore` | `sessionId` | 最近 `short-term-pairs` 轮用户/助手**原文**进入模型 |
| **中期** | 同上（折叠文本） | `sessionId` | 超出短期窗口的旧轮次压缩为摘要字符串，以独立 `SystemMessage` 注入 |
| **长期** | `InMemoryLongTermFactStore` 或 `RedisLongTermFactStore` | `userId`（有则优先），否则 `sessionId` | 用户句匹配「记住 / 记忆」时写入事实列表；每次请求注入为 `SystemMessage` 列表 |

```
  单次 POST /api/chat 进入 FortuneChatService 后的消息拼装顺序（示意）:

  [1] 固定 System（人设）
  [2] 可选 System（本会话「中期」折叠摘要）
  [3] 可选 System（长期记忆要点列表）
  [4] 历史 User/Ai（短期窗口内的多轮原文）
  [5] 本轮 UserMessage
        |
        v
     ChatModel.chat(...)
        |
        v
  写回 LayeredConversationStore（短期+中期维护）
  「记住…」命中时写 LongTermFactStore
```

配置入口：`application.yaml` → `liudashi.conversation.*`、`liudashi.long-term.*`。

---

## 5. 大模型接入

- **Bean**：`AiModelConfiguration` 根据 `liudashi.mock-llm` 与是否配置 `LLM_API_KEY` 选择 `MockEchoChatModel` 或 LangChain4j `OpenAiChatModel`（兼容 OpenAI 协议，默认指向阿里云 DashScope）。
- **运行时信息**：`LlmRuntimeInfo` + `GET /api/health` 中的 `llmMode`（`mock` / `live`）、`mockReason`（缺密钥等）。

---

## 6. 主要 HTTP 接口

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/health` | 健康检查；返回 `llmMode`、`longTerm`（memory/redis）等 |
| POST | `/api/chat` | JSON：`sessionId`、`message`、可选 `userId`、`latitude`/`longitude`、`weatherCity`；返回 `reply` |
| GET | `/api/long-term/facts?memoryKey=` | 仅当 `liudashi.long-term.expose-read-endpoint=true` 时存在，联调查看长期事实 |

---

## 7. 目录与关键类（后端）

```
liudashi_agent/
  src/main/java/com/liudashi/liudashi_agent/
    LiudashiAgentApplication.java
    api/
      ChatController.java
      ChatApiExceptionHandler.java
      LongTermReadController.java      # 条件注册
      dto/ChatMessageRequest.java, ChatMessageResponse.java
    agent/
      FortuneChatService.java          # 对话编排
      LayeredConversationStore.java    # 短 + 中期
      LongTermFactStore.java           # 接口
      InMemoryLongTermFactStore.java
      RedisLongTermFactStore.java
    skill/
      FortuneSkill.java                # 技能插件契约（产品 Skills）
    tool/
      LiudashiTool.java                # 原子工具契约（产品 Tools）
    rag/                               # 向量检索（RAG）
    weather/                           # 天气摘录（工具型能力，可逐步迁入 tool）
    config/
      WebMvcConfig.java                  # CORS
      AiModelConfiguration.java
      ConversationProperties.java
      LongTermMemoryProperties.java
      LongTermStorageConfiguration.java
      RedisLongTermClientConfiguration.java
```

---

## 8. 前端要点

```
liudashi_vue/
  src/
    main.ts
    App.vue
    api/agent.ts              # fetchHealth / sendChat / fetchLongTermFacts
    components/ChatDialog.vue  # 会话 UI、开发环境联调快捷区
  vite.config.ts               # /api -> 8081
```

---

## 9. 部署与扩展建议

- **长期记忆持久化**：生产建议 `liudashi.long-term.storage=redis` 或后续改为 JDBC；Redis 需与 `spring.data.redis` 网络互通。
- **密钥**：`LLM_API_KEY`、Redis 密码等仅通过环境变量或私密配置注入，勿提交仓库。
- **关闭调试接口**：生产环境务必将 `expose-read-endpoint` 设为 `false` 或删除该配置。
- **向量检索（RAG）**：本机联调为 LangChain4j **内存** `EmbeddingStore` + 共用假语料（`liudashi.rag.enabled`）；设计、扩展与生产选型见 `docs/VECTOR_RAG_AND_WEATHER_TOOLS.md`。`/api/health` 的 `rag` 字段为 `local-memory` 或 `off`。

---

## 10. 相关文档

| 文件 | 内容 |
|------|------|
| `docs/VECTOR_RAG_AND_WEATHER_TOOLS.md` | 向量库导入与 RAG 使用大模型、天气能力与隐私、与 LangChain4j 选型 |

---

*文档与当前代码同步；若接口或包路径变更，请更新本文件。*
