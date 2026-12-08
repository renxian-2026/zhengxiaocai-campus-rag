# 郑财数字人 — 云服务器部署手册（Docker）

把整套系统（MySQL + Redis Stack + 后端 + 前端）用 Docker 部署到一台云服务器，
对外提供公网访问入口，供校内师生线上自助试用。

> 本手册对应 `deploy/` 目录。项目根目录下的《部署运行说明.md》讲的是**本机开发环境**，
> 两者是不同场景，不要混用。

---

## 一、架构

```
                    师生浏览器
                        │
                        │  http://<服务器公网IP>[:端口]
                        ▼
              ┌───────────────────┐
              │   web (Nginx)     │  ← 唯一对外暴露的容器
              │   容器 zcdh-web    │
              └─────────┬─────────┘
                        │  Docker 内网
        ┌───────────────┼────────────────┐
        │ /            │ /api、/uploads  │
        ▼              ▼                │
   前端静态文件     ┌──────────┐         │
  （构建产物）      │  server  │         │
                  │  zcdh-server        │
                  └────┬─────┘         │
                       │                │
          ┌────────────┴────────────┐   │
          ▼                         ▼   │
   ┌────────────┐          ┌────────────┐
   │   mysql    │          │   redis    │
   │  zcdh-mysql│          │  zcdh-redis│
   │  数据/用户  │          │ 知识库向量  │
   └────────────┘          └────────────┘
     （仅内网，不暴露到公网）
```

**四个容器，分工明确：**

| 容器 | 镜像 | 作用 | 是否对外 |
|---|---|---|---|
| `zcdh-web` | 自建（Nginx） | 前端页面 + 反向代理 | ✅ **唯一入口** |
| `zcdh-server` | 自建（Spring Boot） | 后端接口 / RAG 问答 | ❌ 仅内网 |
| `zcdh-mysql` | `mysql:8.0` | 用户、知识库、会话数据 | ❌ 仅内网 |
| `zcdh-redis` | `redis/redis-stack-server` | 知识库向量库（RediSearch） | ❌ 仅内网 |

---

## 二、前置条件

**服务器**：2 核 4G 起步（推荐 2 核 8G），系统 Ubuntu 22.04 / 24.04。
磁盘 40G 以上（镜像 + 依赖 + 数据大约占 8~10G）。

**已备好**：阿里云百炼 API Key（对话和向量化都依赖它）。

**重要前提**：本项目的数据落点是 **MySQL 8 + Redis Stack**。
- 数据库脚本由 MySQL 8.1 导出，使用了 `utf8mb4_0900_ai_ci` 排序规则，
  **必须用 MySQL 8.x，不能用 5.7**（5.7 会报 `Unknown collation` 导入失败）。
- Redis 必须是 **Redis Stack**（带 RediSearch 模块）。普通 Redis 会让后端直接启动失败。

---

## 三、部署步骤

### 第 1 步：服务器安装 Docker

```bash
# 官方脚本安装
curl -fsSL https://get.docker.com | sh

# 配置国内镜像加速（国内服务器不配这一步，拉镜像会超时）
sudo mkdir -p /etc/docker
sudo tee /etc/docker/daemon.json >/dev/null <<'EOF'
{
  "registry-mirrors": [
    "https://mirror.ccs.tencentyun.com",
    "https://docker.mirrors.ustc.edu.cn",
    "https://hub-mirror.c.163.com"
  ],
  "log-driver": "json-file",
  "log-opts": { "max-size": "20m", "max-file": "3" }
}
EOF

sudo systemctl daemon-reload
sudo systemctl restart docker

# 验证
docker version
docker compose version
```

> `log-opts` 那两行是限制容器日志体积的。不加的话，跑上几周日志能把磁盘吃满——
> 这是云服务器上最常见的"莫名宕机"原因之一。

### 第 2 步：上传项目

在你 **Windows 本机**执行（把整个项目传上去，`node_modules` 和 `target` 不必传）：

```powershell
# 假设服务器公网 IP 是 1.2.3.4，登录用户是 ubuntu
scp -r ./zhengxiaocai-campus-rag ubuntu@1.2.3.4:/opt/
```

上传后在服务器上确认目录结构：

```bash
cd /opt/zhengxiaocai-campus-rag
ls          # 应能看到 client/  server/  deploy/  数据库脚本/  .dockerignore
ls deploy   # 应能看到 Dockerfile.server  Dockerfile.client  docker-compose.yml  nginx/
```

### 第 3 步：配置环境变量

```bash
cd /opt/zhengxiaocai-campus-rag/deploy
cp .env.example .env
vim .env       # 或用 nano
```

**必须改的三项：**

| 变量 | 说明 |
|---|---|
| `MYSQL_ROOT_PASSWORD` | 数据库密码，改成强密码 |
| `APP_JWT_SECRET` | 登录令牌签名密钥，泄露 = 别人能伪造管理员。用 `openssl rand -base64 32` 生成 |
| `DASHSCOPE_API_KEY` | 百炼 API Key，**填错会导致能启动但一提问就 401** |

### 第 4 步：迁移存量上传文件 ⚠️ **不要跳过**

数据库里已有的记录（尤其是知识库文档）指向 `uploads` 目录下的实际文件。
**只导数据库不导文件，会导致知识库文档"看得见但打不开、无法向量化"。**

从本机把 `./uploads` 的内容传上去（约 6MB）：

```powershell
# Windows 本机执行
mkdir -p <项目本地路径>\deploy\data\uploads
# 先把 ./uploads 的内容复制进去，再整体上传
```

或者直接在服务器上接收：

```bash
# 服务器上先建目录
mkdir -p /opt/郑财数字人/deploy/data/uploads

# Windows 本机执行（注意结尾的 /. 表示复制目录内容而非目录本身）
scp -r "./uploads\." ubuntu@1.2.3.4:/opt/郑财数字人/deploy/data/uploads/
```

传完后服务器上检查：

```bash
ls /opt/郑财数字人/deploy/data/uploads
# 应看到 avatar/  kb/  notice/  vector/ 四个目录
```

### 第 5 步：构建并启动

```bash
cd /opt/zhengxiaocai-campus-rag/deploy
docker compose up -d --build
```

首次构建需要 **5~15 分钟**（要下载 Maven 依赖和 npm 依赖），耐心等。
以后只改代码不改依赖的话，重建只要一两分钟。

查看进度与结果：

```bash
docker compose ps          # 四个服务都应为 running / healthy
docker compose logs -f server    # 看后端启动日志，出现 Started ServerApplication 即成功
```

### 第 6 步：验证

```bash
# 1) 容器状态
docker compose ps

# 2) 后端健康
curl -I http://127.0.0.1/

# 3) 关键：索引是否建出来了（这步过了，知识库才算真的可用）
docker compose exec redis redis-cli FT._LIST
# 期望输出：1) "campus-knowledge-index"

# 4) 模块是否齐全
docker compose exec redis redis-cli MODULE LIST | grep -i search
# 期望能看到 search 模块
```

浏览器访问 `http://<服务器公网IP>`，应能看到登录页。

**别忘了在云控制台的安全组里放行端口**（默认 80；若改了 `HTTP_PORT` 就放行对应端口）。

### 第 7 步：初始化知识库

Redis 是全新的空库，知识库文档需要重新向量化一次：

1. 访问 `http://<公网IP>/admin/login`，用管理员账号 `admin` 登录
2. 左侧菜单进 **知识库**
3. 对列表中的每份文档点击 **「向量化」**
4. 回到首页用学生账号提问校园相关问题，验证回答中引用了知识库内容

验证向量是否写入：

```bash
docker compose exec redis redis-cli FT.INFO campus-knowledge-index | grep -A2 num_docs
# num_docs 应大于 0
```

---

## 四、日常运维

```bash
cd /opt/zhengxiaocai-campus-rag/deploy

# 查看状态 / 日志
docker compose ps
docker compose logs -f --tail=100 server

# 重启单个服务
docker compose restart server

# 停止全部（数据保留在卷里）
docker compose down

# 更新代码后重新部署（不会丢数据）
docker compose up -d --build

# 备份数据库
docker compose exec mysql mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" db_campus_rag_qa > backup_$(date +%F).sql

# 备份上传文件
tar czf uploads_$(date +%F).tar.gz data/uploads
```

**数据存放位置：**

| 数据 | 位置 | 说明 |
|---|---|---|
| 数据库 | Docker 卷 `zhengcai-digital-human_mysql-data` | 删卷即全部丢失 |
| 向量库 | Docker 卷 `zhengcai-digital-human_redis-data` | 删卷后需重新向量化 |
| 上传文件 | 宿主机 `deploy/data/uploads/` | 直接可见，便于备份 |

---

## 五、把镜像迁移到另一台服务器（可选）

如果目标服务器网络受限、不便现场构建，可以在有网的机器上构建好再整体搬过去：

```bash
# ① 在能构建的机器上构建并导出镜像
cd deploy
docker compose build
docker save zhengcai-digital-human-server:1.0 zhengcai-digital-human-web:1.0 -o zcdh-images.tar
gzip zcdh-images.tar

# ② 传到目标服务器
scp zcdh-images.tar.gz ubuntu@1.2.3.4:/opt/

# ③ 目标服务器上导入
gunzip zcdh-images.tar.gz
docker load -i zcdh-images.tar

# ④ 启动（此时 compose 用的是已有镜像，不会重新构建）
cd /opt/zhengxiaocai-campus-rag/deploy
docker compose up -d --no-build
```

> 注意：MySQL 和 Redis 用的是官方镜像，仍需要目标服务器能拉到，
> 或一并 `docker save` / `docker load` 带过去。

---

## 六、常见问题

| 现象 | 原因与处理 |
|---|---|
| 后端容器反复重启，日志报 `Failed to connect to 127.0.0.1:6379` | Redis 没连上。检查 `redis` 容器是否 healthy；确认 compose 里 `SPRING_DATA_REDIS_HOST=redis` 没被改坏 |
| 后端报 `Unknown collation: 'utf8mb4_0900_ai_ci'` | MySQL 版本低于 8。本项目**必须用 MySQL 8.x** |
| 启动能成功，但一提问就报 401 | `DASHSCOPE_API_KEY` 填错或过期。改 `.env` 后 `docker compose up -d server` |
| 前端能打开，但接口全部 404 | 检查 `web` 容器是否正常，`/api` 反代指向 `http://server:8000`。看 `docker compose logs web` |
| 提问答时前端转圈很久、然后一次性弹出全部内容 | Nginx 的 `proxy_buffering off` 没生效，检查 `deploy/nginx/default.conf` |
| 刷新 `/admin/knowledge` 这类地址出现 404 | Nginx 的 `try_files ... /index.html` 缺失，检查站点配置 |
| 知识库文档点向量化提示文件不存在 | 第 4 步存量上传文件没迁。检查 `deploy/data/uploads/kb/` 下有没有文件 |
| 检索总是不命中知识库、总是走联网兜底 | Redis 里没有向量。执行第 7 步向量化，并用 `FT.INFO` 确认 `num_docs > 0` |
| 服务器内存吃紧被 OOM Kill | 把 compose 里 `server` 的 `-Xmx1280m` 调小，或升级到 8G 规格 |
| `docker compose up` 卡在 `Pulling` 很久 | 镜像加速没配好，回到第 1 步检查 `/etc/docker/daemon.json` 并重启 docker |

**排查顺序建议**：先 `docker compose ps` 看谁不健康 → 再 `docker compose logs <服务名>` 看具体报错。
绝大多数问题都能从这两个命令里直接读出来。

---

## 七、关于备案

- 直接用 **`http://IP:端口`** 访问：**不需要备案**，适合内测和比赛演示。
- 要挂 **域名 + 80/443** 端口：服务器在大陆节点需要 **ICP 备案**，通常需 1~2 周。

给校内师生试用的前期，建议先用 IP 直连，把功能跑顺了再考虑域名。

---

## 八、与 WorkBuddy 自带云端部署的关系

需要说明一点：**WorkBuddy 自带的云端部署无法承载本项目**，原因有两条，都不可绕过：

1. 它的发布沙箱只支持 Node.js / Python / Go / 静态站点，**不支持 Java / Maven / Gradle**（沙箱内没有 JVM）。
2. 沙箱只暴露**一个 HTTP 端口**，不提供数据库与缓存服务；本项目依赖 MySQL 与 Redis Stack，会在发布前预检阶段被拒绝。

因此本手册走的是**自有云服务器 + Docker** 路线。这也是唯一能承载
「Java 后端 + MySQL + Redis 向量库」这套组合的方式。
