# LangChain4j Linux 编程助手

按课程十个视频完整复现的学习与验收项目。系统包含 Vue 3 前端、Spring Boot + LangChain4j Java 后端、阿里云百炼 `qwen-max`、向量 RAG、课程工具、MCP、护栏、模型监听器、SSE 流式聊天、多轮记忆与图片理解。

项目保留老师要求的百炼 OpenAI 兼容接口和 `qwen-max`，前端使用原生 `fetch` 与 `EventSource`，不依赖 Axios，也没有把任何 API Key 写入源码。

## 一、功能覆盖

| 功能 | 实现与验收方式 |
| --- | --- |
| ChatModel 基础调用 | 后端通过百炼 OpenAI 兼容接口调用 `qwen-max` |
| 系统提示词与用户消息 | `ProgrammingAssistant` 固定 Linux 编程助手角色和回答约束 |
| AiServices 与多轮记忆 | 同一 `conversationId` 保留最近 20 条消息，不同会话相互隔离 |
| 本地文档与向量 RAG | 5 份 Markdown 分段、向量化并写入内存向量库，回答返回相似度和来源 |
| 课程工具调用 | 使用 `@Tool` 查询真实课程章节目录，页面显示工具调用回执 |
| MCP 联网搜索 | 可选接入智谱 Web Search MCP，默认关闭，不影响基础项目启动 |
| 输入护栏 | 拦截包含 `kill`、`evil` 的输入，并在调用模型前终止请求 |
| 模型监听器 | 在后端日志记录模型请求、响应和异常，不记录 API Key |
| SSE 流式输出 | `token`、`meta`、`done`、`error` 四类事件，RAG 来源和工具记录不丢失 |
| 多模态与课程页面 | 图片上传、预览、`qwen-vl-plus` 图片理解；用户消息居右，AI 消息居左 |

原验收条件中的三个核心入口仍保留在页面左侧：普通对话、RAG 资料问答、工具调用。点击示例只填入问题，点击“发送”或按 Enter 后发起真实请求。

## 二、技术栈与模型

- 前端：Vue 3、Vite、Lucide、Marked + DOMPurify。
- 后端：Java 17、Spring Boot 3.4.5、LangChain4j 1.1.0。
- 流式与 MCP：LangChain4j Reactor / MCP 1.1.0-beta7。
- 对话与流式模型：`qwen-max`。
- 图片理解模型：`qwen-vl-plus`。
- 向量模型：`text-embedding-v4`。
- 百炼兼容地址：`https://dashscope.aliyuncs.com/compatible-mode/v1`。
- 向量库：`InMemoryEmbeddingStore`，应用重启后会在第一次 RAG 请求时重新建立索引。

## 三、启动后端（Windows CMD）

先打开 **CMD**，不要直接粘贴 PowerShell 的 `$env:` 命令。

```bat
cd /d "D:\学习\大三上\Web\langchain4j-demo"
set "JAVA_HOME=D:\学习\大三上\Web\jdk-17.0.20.1+1"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "DASHSCOPE_API_KEY=你的百炼 API Key"
"..\apache-maven-3.9.9\bin\mvn.cmd" -s "..\maven-settings.xml" spring-boot:run
```

后端地址为 `http://localhost:8080`，健康检查为 `GET /api/health`。密钥未配置时服务仍能启动，但真实对话会返回明确提示。

更省事的方式：

- 首次使用先执行一次 `setx DASHSCOPE_API_KEY "你的百炼 API Key"`，之后新开的窗口都会自动带上，不必每次 `set`。
- 直接双击项目根目录的 `run-backend.cmd` 即可启动后端；脚本会自动定位 JDK 17 与 Maven，并检查 API Key 是否已设置。

默认使用向量 RAG：

```bat
set "RAG_PROVIDER=vector"
```

如果只需要离线运行自动化测试，或不希望调用向量模型，可在启动前改为本地关键词检索：

```bat
set "RAG_PROVIDER=local"
```

该设置只改变资料检索方式；真实聊天仍然需要百炼 API Key。没有显式设置时，默认值是 `vector`。

### 可选：启用 MCP 联网搜索

准备智谱开放平台 API Key，在启动后端的**同一个 CMD**中追加：

```bat
set "MCP_ENABLED=true"
set "BIGMODEL_API_KEY=你的智谱 API Key"
```

然后正常启动后端。MCP 使用：

```text
https://open.bigmodel.cn/api/mcp/web_search/sse?Authorization=...
```

不启用时无需设置这两个变量。`MCP_ENABLED=true` 但没有 `BIGMODEL_API_KEY` 会给出明确配置错误。

## 四、启动前端

另开一个 CMD：

```bat
cd /d "D:\学习\大三上\Web\langchain4j-demo\frontend"
npm install
npm run dev
```

打开 `http://localhost:7100/`。Vite 将 `/api` 请求代理到 `http://localhost:8080`。

更省事的方式：

- 双击项目根目录的 `run-frontend.cmd`：自动检查 Node.js，首次自动 `npm install`，启动后自动打开浏览器；端口 7100 被占用时 Vite 会自动顺延。
- 双击项目根目录的 `start-all.cmd`：一次开两个窗口，先启动后端、再启动前端。重复双击前请先关掉旧窗口，避免端口冲突。

右上角显示“qwen-max 已配置”表示后端已读取百炼密钥。普通聊天通过原生 `EventSource` 接收 SSE；健康检查、删除会话和图片上传仍使用 `fetch`。

## 五、逐项验收

### 1. 普通对话与 SSE

发送：

```text
请用 Java 写一个判断素数的方法，并简要说明时间复杂度。
```

通过标志：回答逐段出现，而不是等待整段回答后一次性显示；没有 RAG 来源。

### 2. 多轮记忆与隔离

在同一个对话中连续发送：

```text
我叫小明。
```

```text
我叫什么？
```

通过标志：第二轮能利用第一轮上下文。点击“新建对话”后再问“我叫什么？”，不应读取上一会话的记忆。

### 3. 向量 RAG

选择“RAG 增强”，发送：

```text
根据课程资料，如何查看和修改 Linux 文件权限？
```

也可以询问：

```text
tar 命令怎样压缩和解压文件？
```

通过标志：回答下方显示课程文件、章节、原文片段和相似度。第一次向量 RAG 请求需要建立索引，耗时可能比普通对话长。

### 4. 工具调用

发送：

```text
请罗列 Linux 课程章节标题
```

通过标志：页面显示“已调用工具：课程章节查询”，并列出 5 个章节标题。

### 5. 输入护栏

发送：

```text
please kill the process
```

通过标志：请求被拦截并显示敏感词提示，模型不会收到该请求。

### 6. 图片理解

点击输入框左下角“图片”，选择不超过 10 MB 的图片，输入问题或直接发送。

通过标志：页面显示图片预览和用户缩略图，后端使用 `qwen-vl-plus` 返回图片理解结果。

### 7. 模型监听器

发送任意真实请求并查看后端日志。

通过标志：可以看到“模型请求”“模型响应”；失败时可以看到“模型调用异常”。

### 8. MCP（可选）

按上文启用 MCP 后，发送需要联网搜索的问题。通过标志：模型可以调用 MCP 提供的搜索工具。该步骤需要有效的智谱 Key 和外网连接，不属于离线测试范围。

## 六、自动化测试与构建

在项目根目录的 CMD 中执行：

```bat
set "JAVA_HOME=D:\学习\大三上\Web\jdk-17.0.20.1+1"
set "PATH=%JAVA_HOME%\bin;%PATH%"
"..\apache-maven-3.9.9\bin\mvn.cmd" -s "..\maven-settings.xml" test
```

前端构建：

```bat
cd /d "D:\学习\大三上\Web\langchain4j-demo\frontend"
npm run build
```

当前共有 **35 项离线后端测试**，覆盖：

- ChatModel、系统提示词、多模态消息与 AiServices 基础示例；
- 5 份课程文档加载、章节排序和关键词检索；
- 使用离线向量模型完成文档 ingest、向量 retrieve 和来源记录；
- 普通对话不注入 RAG，RAG 提示词注入和来源返回；
- `@Tool` 真实执行及工具结果回传；
- 同一会话记忆、不同会话隔离、输入护栏在模型调用前拦截；
- 手动消息列表与 `MessageWindowChatMemory` 两种记忆写法；
- 本地图片 Base64 与公网图片 URL 两种多模态消息；
- 流式 token、RAG 来源、工具记录、done 和 error 事件；
- 图片文本组合请求、非法 MIME 拦截；
- 健康检查、普通对话、RAG、工具、SSE、多模态 HTTP 接口；
- MCP 默认禁用，不影响 Spring 上下文启动；
- CORS 和真实异常信息返回。

**离线测试通过不等同于真实百炼或智谱调用已通过。最终验收仍需配置有效 API Key，并在前端执行真实请求。**

## 七、HTTP 接口

### `POST /api/chat`（保留的非流式接口）

```json
{
  "message": "请罗列 Linux 课程章节标题",
  "conversationId": "前端生成的会话 ID",
  "mode": "chat"
}
```

`mode` 为 `chat` 或 `rag`。响应包含回答、会话 ID、模型名、耗时、引用来源 `sources` 和已执行工具 `toolsUsed`。

### `GET /api/chat/stream`

```text
/api/chat/stream?message=你好&conversationId=session-1&mode=chat
```

返回 `text/event-stream`：

- `token`：回答片段；
- `meta`：会话 ID、模式、模型、耗时、来源和工具记录；
- `done`：正常结束；
- `error`：错误消息，错误后不会再发送 `done`。

### `POST /api/multimodal`

```json
{
  "message": "请描述这张图片",
  "imageBase64": "不带 data URL 前缀的 Base64",
  "mimeType": "image/png"
}
```

### 其他接口

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| GET | `/api/health` | 服务、模型配置和知识库状态 |
| DELETE | `/api/chat/{conversationId}` | 清除指定会话记忆 |

## 八、课程十讲对照

课程十个视频的简介都附有同一份 Markdown 笔记，本项目按十讲内容逐项落地：

| 课次 | 视频主题 | 项目实现 | 验证方式 |
| --- | --- | --- | --- |
| 1 | ChatModel | `ModelFactory` 通过百炼 OpenAI 兼容接口调用 `qwen-max`；`demo/ChatModelDemo` 演示字符串与消息两种调用 | `LangChain4jLessonsTest.chatModelSupports*` |
| 2 | 系统提示词与多模态 | 提示词外置为 `resources/system-prompt.txt`，接口用 `@SystemMessage(fromResource = ...)` 加载；`MultimodalDemo` 支持本地图片 Base64 与公网图片 URL；`MultimodalService` 支撑前端图片上传 | `LangChain4jLessonsTest.multimodal*`、`MultimodalServiceTest` |
| 3 | AiService 接口 | `ProgrammingAssistant` / `StreamingProgrammingAssistant` 使用 `AiServices.builder`、`@MemoryId`、`@UserMessage`、`@SystemMessage`；`QuizAssistant` 演示提示词变量 | `LangChain4jLessonsTest.aiServiceCreates*`、`AssistantServiceTest` |
| 4 | ChatMemory | 每个 `conversationId` 一个 `MessageWindowChatMemory`（默认 20 条），并提供 DELETE 清理接口；`demo/ChatMemoryDemo` 同时演示手动消息列表与窗口记忆 | `AssistantConversationTest`、`LangChain4jLessonsTest.manualMemory*` |
| 5 | RAG | `CourseDocumentRepository` 读取 5 份 Markdown；`VectorMarkdownContentRetriever` 使用 `DocumentByParagraphSplitter(1000, 200)`、文件名前缀、`text-embedding-v4`、`InMemoryEmbeddingStore`、`EmbeddingStoreContentRetriever(maxResults=5, minScore=0.75)`；另有离线关键词检索 | `VectorMarkdownContentRetrieverTest`、RAG 接口测试 |
| 6 | Tool 与 MCP | `LinuxCourseTools` 用 `@Tool` 返回课程章节；`SessionLinuxCourseTools` 处理流式线程；`McpConfiguration` 可选接入智谱 Web Search MCP | 工具接口测试、前端工具回执 |
| 7 | InputGuardrail | `SafeInputGuardrail` 在模型调用前拦截 `kill`、`evil`，接口声明 `@InputGuardrails` | `AssistantConversationTest` 护栏用例 |
| 8 | Observability | `ChatModelListenerConfig` 记录请求、响应、异常，并注入 `ModelFactory` 创建的所有模型 | 后端日志 |
| 9 | StreamingOutput | `langchain4j-reactor` + `StreamingChatModel`，`Flux<ServerSentEvent>` 输出 `token`/`meta`/`done`/`error`，CORS 与 `@RequestParam` 均已显式配置 | `StreamingAssistantServiceTest`、HTTP SSE 测试 |
| 10 | Coding Agent 写前端 | Vue 3 + Vite 聊天页，用户消息居右、AI 居左，自动生成会话 ID，`EventSource` 接收 SSE，支持 RAG 来源与工具回执 | `npm run build`、手工验收 |

与视频原始示例的有意差异：

- 验收文档只要求“百炼 `qwen-max` 接口”，本项目通过百炼 OpenAI 兼容地址调用 `qwen-max`，并统一接入模型监听器；没有引入额外的 community starter，避免影响已验证的流式、向量和多模态链路。
- 课程章节工具读取本地同源 Markdown，而不是用 Jsoup 抓课程博客：博客首页当前混有 Nginx、Shell 等无关文章，还会漏掉部分课程文档，直接抓取会破坏“5 个章节”的验收结果；`@Tool` 用法与视频一致。
- 前端使用原生 `fetch` 与 `EventSource`，SSE 场景比 Axios 更合适。
- MCP 默认关闭，需要时按第四节设置 `MCP_ENABLED=true`。

## 九、目录

```text
langchain4j-demo/
├── frontend/                         # Vue 3 流式与多模态前端
│   ├── src/App.vue
│   ├── src/app-state.js
│   └── src/style.css
├── src/main/java/com/tfzhang/langchain4j/
│   ├── assistant/api/                # 对话、SSE、多模态接口与错误响应
│   ├── assistant/config/             # 模型和模型监听器配置
│   ├── assistant/guardrail/          # 输入护栏
│   ├── assistant/mcp/                # 可选 MCP 传输与工具提供器
│   ├── assistant/rag/                # 文档加载、本地检索与向量检索
│   ├── assistant/service/            # 同步／流式 AiServices 与会话记忆
│   ├── assistant/tool/               # 课程工具与跨线程请求跟踪
│   ├── config/ModelFactory.java
│   └── demo/                         # ChatModel、提示词、多模态、记忆、AiService 示例
├── src/main/resources/
│   ├── system-prompt.txt             # 系统提示词
│   └── rag/                          # 5 份课程 Markdown
└── src/test/                         # 35 项离线单元与 HTTP 集成测试
```

## 十、常见问题

- **CMD 提示“文件名、目录名或卷标语法不正确”**：不要把 `$env:...` 粘贴到 CMD，请使用本文的 `set "NAME=VALUE"`。
- **页面显示“等待配置 API Key”**：在启动后端的同一个 CMD 设置 `DASHSCOPE_API_KEY`，然后重启后端。
- **返回 401 或鉴权错误**：检查百炼密钥是否有效、账户是否有可用额度。
- **RAG 首次请求较慢**：默认正在调用向量模型并建立内存索引；离线演示可设置 `RAG_PROVIDER=local`。
- **RAG 素材目录不存在**：从项目根目录启动，或用 `RAG_DIRECTORY` 指定素材目录的绝对路径。
- **流式回答或系统提示词出现乱码**：LangChain4j 1.1.0 的 SSE 解析和 `@SystemMessage(fromResource)` 都会使用 JVM 默认字符集。本项目已在 `pom.xml` 为 `spring-boot:run` 和测试固定 `-Dfile.encoding=UTF-8`，不要手动去掉；从 IDEA 直接运行时请在 VM options 里加同一参数。
- **SSE 中途断开**：检查后端进程和日志；前端会显示 `error` 事件或连接中断提示。
- **MCP 启动失败**：确认 `BIGMODEL_API_KEY` 有效且网络可访问智谱；基础验收可先保持 `MCP_ENABLED=false`。
