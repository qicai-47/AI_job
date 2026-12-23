# 智能售后工单与知识库问答系统

一个面向售后场景的工单管理与 AI 助手系统，采用 **Spring Boot 业务后端 + Flask/LangChain AI 服务** 的双服务结构，覆盖工单提交、AI 自动分类、派单、处理、质检和知识库问答等流程。

> 本项目为软件工程基础训练课程项目（4 人小组）。代码中不包含任何真实密钥，敏感配置通过 `.env` 注入。

## 功能

- **工单全流程**：创建、附件上传、AI 自动分类、自动派单、处理、质检通过/退回。
- **AI 自动分类**：根据工单描述和附件文本，从 10 个售后分类中给出标签；分类失败时工单保留“待分类”状态，不阻塞主流程。
- **RAG 知识问答**：PDF/TXT 文档解析（PDF 文本层，不含扫描件 OCR）、递归字符分割（200 字符 / 20 重叠）、`text-embedding-v4` 向量化、ChromaDB 检索、相似度阈值过滤、来源标注。
- **ReAct Agent**：11 个工单业务工具，包括工单查询、分类、处理员列表、待处理分析、超时预警、分类统计、派单建议、周报等。
- **角色区分**：管理员/处理员使用完整 Agent，普通用户只能使用知识库检索 Agent；由 Java 端根据 JWT 角色决定，而不是信任客户端传入的 `ai_id`。其他业务接口也由 Java 按角色与资源归属校验。
- **会话历史**：MySQL 持久化，支持多轮对话和会话重命名/删除。

## 架构

```mermaid
flowchart LR
    B[浏览器 HTML/JS] --> J[Spring Boot<br/>REST API + JWT]
    J --> M[(MySQL)]
    J --> R[(Redis)]
    J -->|HTTP / RestTemplate<br/>3s 连接 / 60s 读取超时| P[Flask AI 服务]
    P --> Q[通义千问<br/>qwen4-max]
    P --> E[text-embedding-v4]
    P --> C[(ChromaDB)]
    P --> M
```

## 技术栈

| 层 | 技术 |
| --- | --- |
| 业务后端 | Java 17、Spring Boot、MyBatis、MySQL、Redis、JWT、Spring Security（仅用于密码编码） |
| AI 服务 | Python、Flask、LangChain、ChromaDB、DashScope（通义千问 qwen4-max + text-embedding-v4） |
| 文档处理 | PyMuPDF、递归字符分割、文件 MD5 去重 |
| 前端 | 原生 HTML/CSS/JS |

## 目录结构

```text
AI_job/
├── Chatbot/
│   ├── ai/
│   │   ├── api/service.py              # Flask HTTP API
│   │   ├── rag/                        # 向量库、RAG 链路
│   │   ├── agent/                      # ReAct Agent、工具
│   │   ├── handler/                    # 配置、日志、历史、工单服务
│   │   ├── prompt/                     # 提示词模板
│   │   ├── eval/                       # 检索评测脚本与问题集
│   │   └── data/                       # 示例知识文档（向量库不入库）
│   ├── requirements.txt
│   ├── tests/                          # pytest 自动化回归
│   └── .env.example                    # 环境变量示例（真实 .env 不提交）
├── web-ai/                             # Spring Boot 后端
├── web_ai.sql                          # MySQL 结构与初始数据
├── .gitignore
└── README.md
```

## 快速开始

环境要求：JDK 17、Maven 3.9+、Python 3.9+、MySQL 8.x、Redis。

### 1. 准备中间件

- MySQL 8.x：创建 `web_ai` 数据库并导入 `web_ai.sql`（公开版本仅包含 8 张表的纯结构 DDL，不包含任何用户、联系人、聊天记录或密码哈希；请自行注册账号并在本地准备演示数据）
- Redis：默认 `localhost:6379`

```sql
CREATE DATABASE IF NOT EXISTS web_ai DEFAULT CHARACTER SET utf8mb4;
```

```bash
mysql -u root -p web_ai < web_ai.sql
```

### 2. 配置环境变量

```powershell
cd Chatbot
Copy-Item .env.example .env
```

编辑 `Chatbot/.env`，至少填写：

| 变量 | 说明 |
| --- | --- |
| `DASHSCOPE_API_KEY` | 阿里云百炼/通义千问 API Key |
| `AI_SERVICE_TOKEN` | Java→Flask 共享随机令牌（请求头 `X-AI-Service-Token`），未配置时受保护接口失败关闭 |
| `DB_HOST` / `DB_USERNAME` / `DB_PASSWORD` / `DB_NAME` | MySQL 连接信息 |
| `JWT_SECRET` | 至少 32 个字符的随机字符串 |
| `MAIL_FROM` / `MAIL_USERNAME` / `MAIL_PASSWORD` | 163 邮箱发件配置（仅验证码登录需要） |

Python 端通过 `python-dotenv` 读取 `Chatbot/.env`；Spring Boot 通过 `spring.config.import` 读取同一份文件。请不要把真实 `.env` 提交到 Git。

### 3. 启动 AI 服务

```powershell
cd Chatbot
python -m pip install -r requirements.txt

# 首次运行（或替换知识文档后）导入知识库
python ai/rag/vector_store.py

# 启动 Flask，默认只监听 127.0.0.1:5000
python ai/api/service.py
```

如需远程访问 AI 服务，可在 `.env` 中设置 `AI_SERVICE_HOST=0.0.0.0`，但生产环境应通过网关鉴权，不要直接暴露 Flask 端口。

除 `/health` 外的所有 Flask 接口都要求 `X-AI-Service-Token`。Java 的 `RestTemplate` 已配置拦截器自动添加该请求头，令牌与 Java 从同一份 `Chatbot/.env` 读取，前端无需感知。

### 4. 启动 Java 后端

在 `web-ai` 目录下（或项目根目录）启动，确保 Spring Boot 能找到 `Chatbot/.env`：

```powershell
cd web-ai
mvn spring-boot:run
```

如果使用 IDEA，请把 Run Configuration 的 Working directory 设置为 `AI_job` 或 `web-ai`；否则请手动在运行环境中配置上述变量。

浏览器访问：<http://localhost:8080>

## 主要接口

| 服务 | 方法与路径 | 说明 |
| --- | --- | --- |
| Java | `POST /ai/chat` | 聊天（Java 根据 JWT 角色选择 Agent） |
| Java | `GET /ai/history` | 会话列表/消息 |
| Java | `POST /ticket/create` | 创建工单，事务提交后异步触发 AI 分类 |
| Java | `POST /ticket/auto-classify` | 手动触发工单分类 |
| Java | `POST /ticket/auto-assign` | 自动派单 |
| Flask | `POST /api/classify-ticket` | 工单分类 |
| Flask | `POST /ai/chat` | AI 对话 |
| Flask | `GET /health` | 健康检查 |

## 设计要点

- **双服务解耦**：业务数据与工单流转留在 Java 后端，AI 能力由 Flask 服务提供；Java 通过带超时的 `RestTemplate` 调用，AI 服务异常不会阻塞工单创建。所有 Java→Flask 业务请求自动携带共享令牌，Flask 未配置令牌时返回 503，令牌错误返回 401。
- **异步分类**：工单创建在事务提交后，通过 `ticketTaskExecutor` 有界线程池异步分类，避免同步等待大模型响应；分类失败时工单保持在“待分类”状态，等待人工处理。
- **RAG 可解释性**：检索结果附带 `source` 元数据，Prompt 要求模型仅基于资料回答，并在资料不足时明确说“无法回答”；检索器支持相似度阈值过滤。
- **工具级权限隔离**：`ChatController` 从 JWT 解析角色，`ADMIN`/`HANDLER` 使用完整 Agent，普通用户只拿到知识库检索 Agent，防止通过修改 `ai_id` 越权；会话历史只允许访问已关联到当前 JWT 用户的会话。
- **分类输出约束**：分类任务使用独立的 `temperature=0.0` 模型实例；Python 与 Java 两侧都按 10 类白名单校验，非法输出不会落库，工单保留“待分类”等待人工处理。
- **角色与资源归属校验**：用户管理、处理员档案、自动派单、质检、自动分类等接口由 `TokenFilter` 强制角色；工单、工单记录和附件由控制器按 JWT 用户与资源归属校验（普通用户的“全部工单”请求自动降级为仅本人数据）。上传/下载/删除路径统一限制在 `<工作目录>/data/uploads` 之内。
- **历史记录**：Python 侧用 MySQL 保存对话消息；查询时取最近 N 条后按时间正序返回，保证多轮上下文正确。

## 评测

```powershell
cd Chatbot
# 只测检索证据是否召回，不调用聊天模型
python ai/eval/rag_eval.py --output ai/eval/results/rag_eval_baseline.json
# 真实调用分类模型，在自建 10 类平衡场景集上评估
python ai/eval/classification_eval.py --output ai/eval/results/classification_eval_baseline.json
```

**2026-12-21 实跑基线（仅代表下列自建数据集，不是生产指标）：**

- **RAG 检索**：`questions.json` 扩展为 39 条（34 条有依据、5 条资料库未覆盖）。有依据问题 Top-K 文本包含期望关键证据的比例为 **34/34（100%）**；但资料库未覆盖的 5 条里只有 **1/5** 在阈值 0.3 下返回空结果，其余 4 条仍返回了某种上下文。这说明“召回命中”与“正确拒答”是不同问题：当前阈值/无证据门槛仍需通过 rerank 或单独校准改进，不能据此宣称生成答案 100% 正确。
- **工单分类**：`classification_cases.json` 为每类 3 条的自建合成场景（共 30 条）。低温独立分类模型 + 白名单校验后的结果为 **30/30（100%）**、10 类 Macro-F1 **1.0000**、非法/异常输出 **0/30**，平均调用延迟约 **1374.7 ms**、P95 约 **2474.5 ms**（本地一次观测）。场景较模板化、样本量小且由开发者自建，只能作为功能回归基线，不代表真实工单准确率；下一步应收集人工标注的真实/脱敏工单。
- JSON 报告保存在 `Chatbot/ai/eval/results/`。复跑需要有效的 `DASHSCOPE_API_KEY`，会产生少量真实嵌入/对话 API 调用费用。

### 自动化测试

```powershell
cd Chatbot
python -m pytest -q          # Python：PDF 加载回归、分类白名单、服务间鉴权、Agent 上限等
cd ..\web-ai
mvn test                      # Java：TokenFilter 角色策略、资源归属、下载路径、密码脱敏等
```

当前本地结果：**Python pytest 12 passed；Java JUnit 23 tests，0 failures / 0 errors / 0 skipped**。Java 测试使用 Mockito/MockRestServiceServer，不依赖运行中的 MySQL、Redis 或真实大模型。

## 已知限制与后续计划

- Agent 目前基于 LangChain 的 ReAct 文本解析，尚未迁移到 function calling / LangGraph，也不支持流式输出；`agent.yaml` 中的 `max_iterations`、`timeout` 已实际传入 `AgentExecutor`，工具调用可观测性与更细粒度审计仍在演进。
- 附件目前只解析文本类文件，图片/扫描件尚未支持 OCR。
- 已对用户角色管理、处理员档案、自动派单、质检、自动分类/记录写入等接口增加服务端角色校验，并对工单、历史会话、附件访问增加资源归属校验；但仍需继续补「处理员只能操作分配给自己工单」等细粒度规则，不能把当前实现当作完整的企业级 RBAC。
- Python 现有 `ai/test/` 下保留的是手动演示脚本；正式自动化回归放在 `Chatbot/tests/`（pytest），Java 回归在 `web-ai/src/test/`（JUnit/Mockito）。
- 后续可做：混合检索 + rerank、对话评测集、Docker Compose、GitHub Actions、流式响应和更完整的权限模型。
