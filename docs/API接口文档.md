# 校园智能问答助手 — 后端 API 接口文档

> 依据后端源码逐行核对生成，口径以 `com.zhengxiaocai.controller` 下的 11 个 Controller 为准。
> 生成日期：2026-10-11

- 服务地址：`http://127.0.0.1:8000`
- 统一前缀：`/api/v1`（前端 `client/src/utils/request.js` 中 `baseURL: '/api/v1'`）
- 接口总数：**53 个**

---

## 一、通用约定

### 1.1 鉴权

所有需要登录的接口通过请求头携带 JWT：

```
Authorization: Bearer <token>
```

- 算法 `HS256`，有效期 **24 小时**，载荷 `{id, username, role}`（`role` 为 `admin` / `user`）
- 后端从 `Authorization` 头中解析 Bearer Token（`AuthHelper.extractToken`）
- 三级校验力度：
  - `requireAdmin` → 必须是管理员
  - `requireUser` → 必须是学生，且每次重新查库校验 `status=1`（**账号被禁用立即失效**）
  - `requirePayload` → 只校验 Token 有效，不限定角色（用于 `/chat/ask`、`/chat/admin/*`、FAQ 列表、公告列表）

### 1.2 统一响应体

```json
{ "code": 200, "msg": "操作成功", "data": {} }
```

| 字段 | 类型 | 说明 |
|---|---|---|
| `code` | int | 200 成功；401 未登录/Token 失效；403 无权限；500 服务异常 |
| `msg` | string | 提示信息 |
| `data` | object | 业务数据，失败时为 `null` |

分页接口的 `data` 固定为：

```json
{ "records": [], "total": 120, "page": 1, "size": 10 }
```

> ⚠️ **重要**：项目所有异常（含 401/403/500）均返回 **HTTP 200**，业务错误只能靠 body 里的 `code` 字段区分。前端 `request.js` 响应拦截器正是据此判断并跳转登录页。

### 1.3 通用分页/查询参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `page` | int | 1 | 页码 |
| `size` | int | 10 | 每页条数 |
| `keyword` | string | `""` | 模糊搜索关键字 |
| `category_id` | int | 0 | 分类筛选，0 表示全部 |
| `session_id` | int | 0 | 会话筛选，0 表示全部 |
| `status` | int | -1 | 状态筛选，-1 表示全部 |
| `vector_status` | string | `""` | 向量化状态筛选 |
| `role_type` | string | `""` | 角色类型筛选 |

---

## 二、认证模块 `/api/v1/auth`

| # | 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|---|
| 1 | POST | `/auth/admin/login` | 匿名 | 管理员登录 |
| 2 | POST | `/auth/user/login` | 匿名 | 学生登录 |
| 3 | POST | `/auth/user/register` | 匿名 | 学生注册 |
| 4 | GET | `/auth/admin/info` | admin | 获取当前管理员信息 |
| 5 | GET | `/auth/user/info` | user | 获取当前学生信息 |

**请求体 — Login 通用**

```json
{ "username": "admin", "password": "123456" }
```

**请求体 — 注册**（`RegisterDto`，`confirm_password` / `real_name` / `class_name` 为 snake_case）

```json
{
  "username": "2024001",
  "password": "123456",
  "confirm_password": "123456",
  "real_name": "张三",
  "gender": "男",
  "college": "信息工程学院",
  "major": "计算机科学与技术",
  "class_name": "计科2401",
  "phone": "13800000000"
}
```

**返回**：登录返回 `{ token, ...用户信息 }`，前端将 token 存入 `localStorage`（管理员 `adminToken` / 学生 `userToken`）。

---

## 三、问答模块 `/api/v1/chat`（8 个）

| # | 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|---|
| 6 | GET | `/chat/sessions` | user | 我的会话列表 |
| 7 | POST | `/chat/sessions` | user | 新建会话 |
| 8 | PUT | `/chat/sessions/{sid}` | user | 重命名会话 |
| 9 | DELETE | `/chat/sessions/{sid}` | user | 删除会话 |
| 10 | GET | `/chat/sessions/{sid}/messages` | user | 会话内消息列表 |
| 11 | POST | `/chat/ask` | 登录 | **SSE 流式问答** |
| 12 | GET | `/chat/admin/sessions` | 登录 | 全校会话（分页 + keyword） |
| 13 | GET | `/chat/admin/messages` | 登录 | 全校问答记录（分页 + `session_id` + keyword） |

**8. 重命名会话** 请求体 `{ "title": "新标题" }`

**11. 流式问答 `POST /chat/ask`**

- `Content-Type: application/json`，`produces: text/event-stream`
- 请求体（`ChatAskDto`）：

```json
{ "question": "学校图书馆开放时间？", "session_id": 12 }
```

> `session_id` 为 0 或空时后端自动新建会话。

- **SSE 事件协议**：

| type | 时机 | 载荷 |
|---|---|---|
| `session` | 检索完成、生成开始前 | `{ sessionId, sources: [{ fileName, chunkIndex, score, content(截断180字) }] }` |
| `notice` | 触发联网搜索时 | 联网提示（前端显示"联网"标签） |
| `delta` | 每个增量 token | `{ content }` |
| `done` | 回答落库后 | `{ messageId, content }` 完整回答 |
| `error` | 异常 | `{ content: 错误信息 }` |

> `sources` 中的联网结果额外带 `fromWeb: true` 与 `url` 字段。
> ⚠️ 该接口**未封装进 `client/src/api/index.js`**，由 `Chat.vue` 内用原生 `fetch` 实现。

---

## 四、知识库模块 `/api/v1/kb`（10 个）

| # | 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|---|
| 14 | GET | `/kb/categories` | admin | 分类列表 |
| 15 | GET | `/kb/categories/options` | **匿名** | 分类下拉选项 |
| 16 | POST | `/kb/categories` | admin | 新增分类 |
| 17 | PUT | `/kb/categories/{cid}` | admin | 修改分类 |
| 18 | DELETE | `/kb/categories/{cid}` | admin | 删除分类 |
| 19 | GET | `/kb/documents` | admin | 文档列表（+ `category_id` / `vector_status`） |
| 20 | POST | `/kb/documents` | admin | **上传文档**（multipart） |
| 21 | POST | `/kb/documents/{docId}/vectorize` | admin | 触发向量化 |
| 22 | GET | `/kb/documents/{docId}/chunks` | admin | 查看分片（分页） |
| 23 | DELETE | `/kb/documents/{docId}` | admin | 删除文档 |

**分类请求体 `CategoryDto`**（`sort_num` 为 snake_case）

```json
{ "name": "学籍管理", "remark": "备注", "sort_num": 0 }
```

**20. 上传文档** — `multipart/form-data`

| 字段 | 类型 | 说明 |
|---|---|---|
| `category_id` | Integer | 所属分类，必填 |
| `file` | File | 白名单：`txt / doc / docx / pdf / md` |

落地路径：`./uploads/kb/{yyyyMMddHHmmss}_{hash8}.{ext}`，入库 `vector_status='pending'`，需再调 21 号接口向量化。

**21. 向量化**：解析文档 → 按 `chunk_size=500 / overlap=80` 切分 → 逐片写 `t_doc_chunk` → 生成 2048 维向量 → 持久化到 `./uploads/vector/campus_kb.json`。

---

## 五、学生管理 `/api/v1/users`（4 个）

| # | 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|---|
| 24 | GET | `/users` | admin | 学生列表（分页 + keyword + `status`） |
| 25 | POST | `/users` | admin | 新增学生 |
| 26 | PUT | `/users/{userId}` | admin | 修改学生 |
| 27 | DELETE | `/users/{userId}` | admin | 删除学生 |

**请求体 `UserSaveDto`**（新增时 `password` 默认 `123456`，`status` 默认 1）

```json
{
  "username": "2024002",
  "password": "123456",
  "real_name": "李四",
  "gender": "男",
  "college": "信息工程学院",
  "major": "软件工程",
  "class_name": "软工2401",
  "phone": "13900000000",
  "status": 1
}
```

---

## 六、FAQ 常见问题 `/api/v1/faq`（6 个）

| # | 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|---|
| 28 | GET | `/faq` | 登录 | 列表（分页 + keyword + `category_id`） |
| 29 | GET | `/faq/hot` | **匿名** | 热门问题 |
| 30 | GET | `/faq/{fid}` | **匿名** | 详情（会累加 viewCount） |
| 31 | POST | `/faq` | admin | 新增 |
| 32 | PUT | `/faq/{fid}` | admin | 修改 |
| 33 | DELETE | `/faq/{fid}` | admin | 删除 |

**请求体 `FaqDto`**

```json
{ "question": "如何申请助学贷款？", "answer": "……", "category_id": 0, "sort_num": 0, "status": 1 }
```

---

## 七、校园公告 `/api/v1/notices`（5 个）

| # | 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|---|
| 34 | GET | `/notices` | 登录 | 列表（分页 + keyword） |
| 35 | GET | `/notices/{nid}` | **匿名** | 详情（会累加 viewCount） |
| 36 | POST | `/notices` | admin | 新增 |
| 37 | PUT | `/notices/{nid}` | admin | 修改 |
| 38 | DELETE | `/notices/{nid}` | admin | 删除 |

**请求体 `NoticeDto`**（`is_top` 为 snake_case）

```json
{ "title": "关于期末考试安排的通知", "content": "……", "is_top": 0, "status": 1 }
```

---

## 八、问答反馈 `/api/v1/feedback`（3 个）

| # | 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|---|
| 39 | POST | `/feedback` | user | 学生提交反馈 |
| 40 | GET | `/feedback` | admin | 反馈列表（分页 + `feedback_type`） |
| 41 | GET | `/feedback/latest` | admin | 最新反馈 |

**请求体 `FeedbackDto`**

```json
{ "message_id": 1024, "feedback_type": "like", "content": "回答很准确" }
```

---

## 九、数据统计 `/api/v1/stats`（2 个）

| # | 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|---|
| 42 | GET | `/stats/overview` | admin | 概览 8 张统计卡片 |
| 43 | GET | `/stats/charts` | admin | 图表数据（4 组） |

---

## 十、系统管理（3 个）

| # | 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|---|
| 44 | GET | `/api/v1/logs` | admin | 操作日志（分页 + keyword + `role_type`） |
| 45 | GET | `/api/v1/config` | admin | 读取系统参数 |
| 46 | PUT | `/api/v1/config` | admin | 批量保存系统参数 |

> 注意：这两个路径**不在 `/api/v1/chat` 之类的子前缀下**，`SystemController` 未使用类级 `@RequestMapping`，直接写在方法上。

**46. 保存配置 `ConfigBatchDto`**

```json
{
  "items": [
    { "config_key": "rag_top_k", "config_value": "4" },
    { "config_key": "rag_score_threshold", "config_value": "0.25" }
  ]
}
```

**可运行时修改的 RAG 参数**（改完立即生效）：

| config_key | 默认值 | 含义 |
|---|---|---|
| `rag_top_k` | 4 | 检索返回分片数 |
| `rag_score_threshold` | 0.25 | 相似度阈值 |
| `chunk_size` | 500 | 文档切分块大小 |
| `chunk_overlap` | 80 | 切分重叠长度 |
| `temperature` | 0.3 | 大模型采样温度 |
| `system_prompt` | 校园助手提示词 | 系统提示词 |
| `rag_web_search_enabled` | 1 | 联网搜索开关 |
| `rag_web_search_count` | 5 | 联网搜索条数 |
| `rag_web_trigger_score` | 0.45 | 联网触发阈值 |

---

## 十一、个人中心 `/api/v1/profile`（6 个）

| # | 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|---|
| 47 | PUT | `/profile/admin` | admin | 修改管理员资料 |
| 48 | PUT | `/profile/admin/password` | admin | 修改管理员密码 |
| 49 | POST | `/profile/admin/avatar` | admin | 上传管理员头像（multipart，字段 `file`） |
| 50 | PUT | `/profile/user` | user | 修改学生资料 |
| 51 | PUT | `/profile/user/password` | user | 修改学生密码 |
| 52 | POST | `/profile/user/avatar` | user | 上传学生头像（multipart，字段 `file`） |

**管理员资料 `AdminProfileDto`**

```json
{ "nickname": "管理员", "phone": "13800000000", "email": "a@b.com", "gender": "男" }
```

**学生资料 `UserProfileDto`**

```json
{ "real_name": "张三", "gender": "男", "college": "信息工程学院", "major": "计科", "class_name": "计科2401", "phone": "13800000000" }
```

**改密码 `PasswordDto`**

```json
{ "old_password": "123456", "new_password": "654321", "confirm_password": "654321" }
```

---

## 十二、首页 `/`（1 个）

| # | 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|---|
| 53 | GET | `/` | 匿名 | 服务健康检查/根响应 |

---

## 附：安全说明（务必知悉）

1. **Spring Security 过滤器链不参与鉴权** —— `SecurityConfig` 为 `anyRequest().permitAll()`，鉴权 100% 依赖每个 Controller 手写 `authHelper.requireXxx`。**新增接口必须手写校验，否则默认裸奔。**
2. **匿名接口共 4 个**：`/kb/categories/options`、`/faq/hot`、`/faq/{fid}`、`/notices/{nid}`（后两者无频控，可被刷 `viewCount`）。
3. `/chat/ask` 与 `/chat/admin/*` 仅用 `requirePayload`，未限定角色 —— 学生 Token 理论上可访问管理员会话列表，属**越权风险点**。
4. 密码明文存储、JWT 密钥硬编码在 `application.properties`，上线前需整改。
5. CORS 为 `allowedOriginPatterns("*") + allowCredentials(true)`。


---

> 本文档由后端源码逐行核对生成，覆盖全部 53 个 `/api/v1` 接口的路径、方法、权限、请求体与响应结构。

