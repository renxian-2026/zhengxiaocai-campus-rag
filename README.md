# 郑小财 · RAG 校园智能问答与数字人系统

> 把散落在几百份 PDF / Word 里的校园规章制度，变成**带出处、可溯源**的答案，再由一个 3D 数字人开口讲出来。

![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![Spring AI](https://img.shields.io/badge/Spring%20AI-2.0.1-6DB33F)
![Vue](https://img.shields.io/badge/Vue-3.5-42B883?logo=vuedotjs&logoColor=white)
![Redis](https://img.shields.io/badge/Redis%20Stack-Vector%20Store-DC382D?logo=redis&logoColor=white)
![three.js](https://img.shields.io/badge/three.js-three--vrm-000000?logo=threedotjs&logoColor=white)
![Docker](https://img.shields.io/badge/Docker%20Compose-ready-2496ED?logo=docker&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-yellow.svg)

![智能问答主页](docs/screenshots/02-chat-home.png)

## 这个项目要解决什么问题

学校的规章制度散在几百份 PDF、Word、通知里。学生想知道"图书馆几点开""宿舍报修找谁""学分怎么认定"，通常只有两个选择：翻文件，或者问辅导员。

把问题直接扔给大模型也不行——它会一本正经地编。校园场景里，**一个编造出来的报修电话比没有答案更糟糕**。

所以这套系统的核心不是"让 AI 回答"，而是**让 AI 只在校内文档允许的范围内回答，并且每次都告诉你出处在哪一份文件的哪一段**。界面上每一轮回答下面都有「查看来源」，点开就是原始文档片段。

## 核心能力

- **检索增强问答**：Spring AI 的 `QuestionAnswerAdvisor` + Redis 向量库，Top-K = 8，相似度阈值 0.35，低于阈值直接判定"知识库未收录"，不做臆测
- **来源溯源**：回答与命中的文档分片（chunk）一起返回，前端可展开原文比对
- **文档处理流水线**：Tika 解析 txt/doc/docx/pdf/md → 按 500 字 / 80 字重叠切分 → text-embedding-v4 生成 2048 维向量 → 写入 Redis HNSW 索引；PDF 与 DOCX 里的图表另外用 VLM 生成图注，避免"文字抽取成功但图表信息全丢"
- **兜底策略**：知识库未命中时走联网搜索（博查 API，无密钥则降级抓取 Bing），并在回答里标明"来自网络，非校内文件"
- **3D 数字人**：`three-vrm` 加载 VRM 模型，语音合成驱动口型，配合思考 / 说话 / 倾听等状态切换微表情与呼吸动作
- **权限分离**：JWT 鉴权（24h），学生端问答与管理员后台各自独立路由，后台含知识库管理、问答记录、常见问题、公告、操作日志等模块
- **一键部署**：`docker compose` 拉起 MySQL 8 + Redis Stack + 后端 + Nginx 前端四个服务，只有 Web 对外暴露端口

## 界面预览

学生端与运营后台共用同一套设计语言：郑财蓝 `#2B5EA7` + 米白底，支持浅色 / 深色主题一键切换。以下均为前端实际运行截图，点击可看大图。

| 学生登录 | 管理员登录 | 深色主题 |
| :---: | :---: | :---: |
| [![学生登录](docs/screenshots/01-login-student.png)](docs/screenshots/01-login-student.png) | [![管理员登录](docs/screenshots/03-login-admin.png)](docs/screenshots/03-login-admin.png) | [![深色主题](docs/screenshots/04-login-dark.png)](docs/screenshots/04-login-dark.png) |

首页采用三分栏布局：左侧会话列表，中间为对话区与按分类（图书馆 / 生活服务 / 校园卡 / 教务）组织的引导问题，右侧是 3D 数字人面板——未放入 VRM 模型时降级为静态形象，其余功能不受影响。输入框支持 Enter 发送、Shift+Enter 换行，并带语音输入与答案朗读。

## 系统架构

![架构图](docs/fig_architecture.png)

前端 Vue 3 + Vite 负责对话界面与 3D 渲染，Nginx 反向代理并托管静态资源；后端 Spring Boot 4 承载 REST 接口与 SSE 流式输出，通过 Spring AI 对接大模型与向量库；数据层是 MySQL（业务数据）+ Redis Stack（向量索引 + 会话上下文）。

## RAG 链路

![RAG 流程图](docs/fig_rag_flow.png)

一次提问的完整路径：

1. 用户提问 → 前端 `POST /api/v1/chat/ask`，后端以 `SseEmitter` 逐段推送
2. 问题向量化（text-embedding-v4，2048 维）
3. Redis 向量库按 COSINE 距离检索 Top-8 分片，过滤低于 0.35 的结果
4. 命中则把分片拼进 prompt，由 `qwen3.8-flash` 生成回答并附带来源；未命中则走联网搜索兜底
5. 回答与来源一起落库（会话、消息、反馈三张表），前端渲染「查看来源」与点赞/点踩

技术选型图见 `docs/fig_tech.png`，数据库表关系见 `docs/fig_er_relation.png`。

## 技术选型与踩过的坑

这一节记录的是真实调试过程，也是这个项目里最像"工程"的部分。

**1. 向量维度必须硬对齐，不能让框架去探测**

`RedisVectorStore` 初始化索引时会调 `EmbeddingModel.dimensions()`，默认实现会向远端 embedding 接口发一次探测请求。网络抖动或上游限流时，这一步会直接让应用启动失败。解决办法是用 `FixedDimensionEmbeddingModel` 包一层，把配置里的 2048 直接返回给框架——索引维度是确定的，没必要在启动时问一次。

**2. Redis 必须是 Redis Stack，还不能只听 127.0.0.1**

Spring AI 的 Redis 向量库依赖 RediSearch 与 RedisJSON 模块，装普通 Redis 会在建索引时报"未知命令"。另外 `redis/redis-stack-server` 镜像默认只监听 `127.0.0.1`，容器里的后端根本连不上，且报错信息很不直观，必须显式 `--bind 0.0.0.0`。

内存策略上刻意用了 `noeviction`：向量写满时宁可让写入失败、问题立刻暴露，也不要静默淘汰 key——那会让知识库向量被悄悄删掉，检索结果变得不可信却无人察觉。

**3. Jedis 版本卡在 7.2**

Spring AI 2.0.1 的 Redis 自动配置需要 `RedisClient`，Spring Boot 4 默认带的 Jedis 7.0.0 还没有这个类，启动即 `ClassNotFoundException`，显式升到 7.2.0 才通过。

**4. 文档解析只抽文字，图表全丢**

Tika 能把 PDF/DOCX 里的文字抽干净，但里面的流程图、表格截图会变成空洞。补法是把 PDF 页面按 120 DPI 渲染成图片、从 DOCX 里解出内嵌图片，再交给 `qwen-vl-max` 生成图注，作为额外文本并入该文档的分片。代价是入库变慢，所以只对正文文字超过 200 字的文档启用。

**5. 单密钥方案：对话与向量化同源**

最早是"DeepSeek 对话 + 百炼 embedding"的双密钥方案，但 DeepSeek 不提供 embedding，两套密钥、两个 base-url、维度还要对齐，排查成本高。最终统一走百炼的 OpenAI 兼容端点（`compatible-mode/v1`），一个 `DASHSCOPE_API_KEY` 跑通对话、向量化、图注三件事。

**6. 小规格服务器的内存预算**

2 核 4G 的机器上，MySQL 默认 buffer pool 就能吃掉大半内存。compose 里显式限制 `innodb-buffer-pool-size=256M`、关掉 `performance-schema`、给 Redis 512MB、后端 `-Xmx1280m`，并把每个服务都写上 `mem_limit`，避免任何一个服务把整机拖死。

## 快速开始

### 方式一：Docker Compose（推荐）

```bash
git clone https://github.com/renxian-2026/zhengxiaocai-campus-rag.git
cd zhengxiaocai-campus-rag/deploy
cp .env.example .env      # 填写 MYSQL_ROOT_PASSWORD / APP_JWT_SECRET / DASHSCOPE_API_KEY
docker compose up -d --build
```

首次启动会自动执行 `sql/db_campus_rag_qa.sql` 建库建表（数据卷已存在时不会重复执行）。访问 `http://localhost` 即为前端。

### 方式二：本地开发

环境要求：JDK 17+、MySQL 8（脚本用了 `utf8mb4_0900_ai_ci` 排序规则）、Redis Stack、Node.js 18+。

```bash
# 1. 初始化数据库
mysql -uroot -p < sql/db_campus_rag_qa.sql

# 2. 后端（端口 8000）
cd server
export DASHSCOPE_API_KEY=sk-xxxx        # 必填，对话与向量化共用
export DB_PASSWORD=your_mysql_password
export JWT_SECRET=your_random_secret
./mvnw spring-boot:run                  # Windows: mvnw.cmd spring-boot:run

# 3. 前端（端口 5173，已配 /api 代理）
cd ../client
npm install
npm run dev
```

演示账号：学生 `2022010101 / 123456`，管理员 `admin / 123456`。首次登录后请自行修改。

> 3D 数字人需要一个 VRM 模型文件（体积较大，未入库）。把模型放到 `client/public/models/` 下并按前端配置命名即可；没有模型时其余功能不受影响。

## 目录结构

```
.
├── client/                 # Vue 3 + Vite 前端（对话界面、3D 数字人、管理后台）
│   ├── src/components/     # DigitalHuman3D、LoginShell 等
│   ├── src/composables/    # 语音输入、数字人播报、主题
│   └── src/views/          # user/ 学生端，admin/ 管理后台
├── server/                 # Spring Boot 4 后端
│   └── src/main/java/com/zhengxiaocai/
│       ├── ai/             # RAG 内核：Advisor、向量库配置、VLM 图注、联网增强
│       ├── controller/     # 11 个 REST 控制器，共 53 个 /api/v1 接口
│       ├── service/        # 业务逻辑
│       └── util/           # JWT、文件上传等
├── sql/                    # 数据库脚本（12 张表）
├── deploy/                 # Docker Compose、Dockerfile、Nginx 配置
└── docs/                   # 架构图、流程图、接口文档、界面截图
```

## 接口文档

完整的 53 个接口说明见 [`docs/API接口文档.md`](docs/API接口文档.md)，包含请求/响应示例与错误码。

## 已知限制与后续规划

**当前限制**

- 向量检索是单路召回，没有做 rerank，长文档中的细节问题偶有漏召回
- 多轮对话只保留最近若干轮上下文，跨会话不记忆
- 数字人的口型是与语音合成结果近似对齐，不是音素级驱动
- 联网兜底依赖第三方搜索 API，稳定性受外部服务影响

**下一步**

- 引入 rerank 模型做二阶段排序，提升长文档问答的命中率
- 会话摘要 + 长期记忆，支持"我上次问的那个报修电话是多少"这类指代
- 模型层做成可插拔（百炼 / DeepSeek / 本地 Ollama），通过配置切换
- 知识库增量更新时做分片去重与版本对比，避免重复向量化

## License

[MIT](LICENSE)