# service-model

厂商 / 合同 / 渠道 / 模型目录 / **用户统一 Key** 管理。  
管理端与用户端 JWT 与 `service-user` 共用 secret；B 端调用用 `Authorization: Bearer zs-...`。

## 启动前

1. 库表：`sql/01_schema_v1.sql` 中 `zhishuan_model`（及鉴权用的 `zhishuan_user`）。
2. 复制 `application-local.yml.example` → `application-local.yml`，填库密码与 **和 user 相同的** `zhishuan.jwt.secret`。
3. 管理账号：先在 user 服务注册并绑 SUPER。

## 接口（均需 `Authorization: Bearer <管理端 token>`）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET/POST | `/api/model/admin/providers` | 厂商列表 / 新建 |
| GET/PUT | `/api/model/admin/providers/{id}` | 详情 / 更新 |
| PUT | `/api/model/admin/providers/{id}/status` | 启停 `{"status":0\|1}` |
| GET/POST | `/api/model/admin/contracts` | 合同列表（`?providerId=`）/ 新建 |
| GET/PUT | `/api/model/admin/contracts/{id}` | 详情 / 更新 |
| PUT | `/api/model/admin/contracts/{id}/status` | 生效/失效 |
| POST | `/api/model/admin/files/contract` | multipart 上传合同文件（OSS） |
| GET | `/api/model/admin/files/{id}` | 文件元数据 |
| GET/POST | `/api/model/admin/channels` | 渠道列表 / 新建 |
| GET/PUT | `/api/model/admin/channels/{id}` | 详情 / 更新 |
| PUT | `/api/model/admin/channels/{id}/status` | 启停 |
| GET | `/api/model/admin/channel-keys?channelId=` | Key 列表（仅脱敏） |
| POST | `/api/model/admin/channel-keys` | 新建；响应含一次明文 `apiKey` |
| PUT | `/api/model/admin/channel-keys/{id}/status` | 启停 |
| GET/POST | `/api/model/admin/catalog` | 目录列表（可筛 `providerId/status/visibleC/visibleB/hotPick`）/ 新建 |
| GET/PUT | `/api/model/admin/catalog/{id}` | 详情 / 更新 |
| PUT | `/api/model/admin/catalog/{id}/status` | 上架/下架 `{"status":0\|1}` |

价格单位：**分 / 百万 token**（售价 `priceIn/Out`；官方参考价 `officialPriceIn/Out`；合同采购价 `costIn/Out`）。  
上架（`status=1`）必须绑启用中的渠道与生效合同，且厂商一致；售价不得低于合同采购价。草稿可先不下架价、不绑渠道。

## 用户统一 Key（JWT）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/model/key/mine` | 我的 Key 列表（无明文） |
| POST | `/api/model/key` | 新建；响应含一次明文 `apiKey`；body: `title`/`remark` |
| PUT | `/api/model/key/{id}` | 改标题/说明 |
| POST | `/api/model/key/{id}/reset` | 重置；响应含一次明文 |
| PUT | `/api/model/key/{id}/status` | 启停 |

## 统一 Key 鉴权探测

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/model/v1/key/whoami` | `Authorization: Bearer zs-...`，返回 userId/keyId |

## 模型转发（OpenAI 兼容）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/model/v1/chat/completions` | Bearer zs-；`stream=false` 返回上游 JSON；`stream=true` 返回 OpenAI SSE；扣费走 bill |

联调：渠道 `protocol=mock`（或 `baseUrl=mock://local`）可假桩；`application-local.yml` 配 `zhishuan.bill.*` 与 bill 内部口令一致。开放 API 支持 `stream=true`（SSE）。

## C 端问答（用户 JWT + WebSocket）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET/POST | `/api/model/chat/sessions` | 会话列表 / 新建（模型须 `chat_enabled`） |
| GET | `/api/model/chat/sessions/{id}/messages` | 消息历史 |
| WS | `/api/model/chat/ws?token=` | 流式问答（JSON：`chat` → `delta*` → `done`） |

网关：`/api/model/chat/**` → `8082`。细则见 `doc/user/后端/service-model-接口.md`。

## 管理端 Key 监管

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/model/admin/keys` | 列表（`userId`/`status`/`limit`） |
| PUT | `/api/model/admin/keys/{id}/status` | 启停 |

一人多把；每用户最多 20 把。明文仅创建/重置返回一次。

## 启动

```bash
cd backend/ZhiSuan
mvn clean install -DskipTests
mvn -pl service-model spring-boot:run
```

网关：`/api/model/admin/**` → `8082`。
