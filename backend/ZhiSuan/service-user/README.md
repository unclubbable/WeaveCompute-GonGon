# service-user

注册 / 密码登录 / 短信验证码登录；JWT；注册送 6 元（600 分批次）。

## 启动前

1. 执行本地 `sql/01_schema_v1.sql`（至少 `zhishuan_user`、`zhishuan_bill`）。
2. 复制 `src/main/resources/application-local.yml.example` 为 `application-local.yml`，填库密码与 JWT（讯家同款：公开 yml 用 `CHANGE_ME`，真值只放 local）。
3. 无需再加 `--spring.profiles.active=local`（已 `optional import`）。

验证码本机打在日志里（未接真短信）。Redis 地址已配置，验证码暂仍用内存。

## 接口

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/register` | 注册 |
| POST | `/api/auth/login` | 密码登录 |
| POST | `/api/auth/sms/send` | 发验证码 |
| POST | `/api/auth/sms/login` | 验证码登录 |

```bash
cd backend/ZhiSuan
mvn clean install -DskipTests
mvn -pl service-user spring-boot:run
```
