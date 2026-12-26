# WeaveCompute（织算）

统一 AI 模型网关 + 用户站 / 管理端。本仓库是可联调的工程代码；本地台账在 `doc/`（已 ignore）。

## 结构

| 路径 | 说明 | 本地端口 |
|------|------|----------|
| `backend/ZhiSuan/gateweb` | 网关 | 8080 |
| `backend/ZhiSuan/service-user` | 注册登录、管理端 RBAC | 8081 |
| `backend/ZhiSuan/service-model` | 目录 / Key / 问答 | 8082 |
| `backend/ZhiSuan/service-bill` | 钱包 / 流水 / 预警 | 8083 |
| `frontend/user-web` | 用户站（广场、问答、控制台） | 5173 |
| `frontend/admin-web` | 管理端 | 5174 |

## 本机联调（最短）

1. 中间件与库按各服务 `application-local.yml.example` 配好（`application-local.yml` 不入库）。
2. 后端（在 `backend/ZhiSuan`）：

```bash
mvn -q -pl gateweb,service-user,service-model,service-bill -am package -DskipTests
# 四个终端分别：
mvn -pl gateweb spring-boot:run
mvn -pl service-user spring-boot:run
mvn -pl service-model spring-boot:run
mvn -pl service-bill spring-boot:run
```

3. 前端：

```bash
cd frontend/user-web && npm install && npm run dev
cd frontend/admin-web && npm install && npm run dev
```

用户站 / 管理端的 `/api` 已代理到网关 `8080`。

## 联调账号口径

- 用户端示例：`15069840419` / `Test1234`（以你库内实际账号为准）
- 管理端：同体系登录；需已绑管理角色（见 `service-user` README）

## 说明

- 算力市场、Agent 下载、文档中心等仍有占位页，未全量落地。
- 更细的模块说明见各子目录 README。
