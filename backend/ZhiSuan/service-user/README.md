# service-user

注册 / 密码登录 / 短信验证码登录；JWT；注册送 6 元（600 分批次）。  
管理端同体系登录、RBAC（菜单/按钮权限）、用户与角色、调余额。

## 启动前

1. 执行本地 `sql/01_schema_v1.sql`（至少 `zhishuan_user`、`zhishuan_bill`）。
2. 复制 `src/main/resources/application-local.yml.example` 为 `application-local.yml`，填库密码与 JWT。
3. 管理端账号：先注册一个手机号，再任选其一：
   - `application-local.yml` 配 `zhishuan.admin.bootstrap-phone: "手机号"`（启动自动绑 SUPER）
   - 或执行 `sql/02_bind_admin_role.sql`（先 `SET @phone=...`）

## 接口

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/register` | 注册 |
| POST | `/api/auth/login` | 用户端密码登录 |
| POST | `/api/auth/sms/send` | 发验证码 |
| POST | `/api/auth/sms/login` | 验证码登录 |
| POST | `/api/auth/admin/login` | **管理端登录**（无角色 → 4030） |
| GET | `/api/admin/me` | 当前管理员 + 角色/权限（需 Bearer） |
| GET | `/api/admin/users?limit=50` | 用户列表（含可用余额分） |
| POST | `/api/admin/users/{userId}/balance` | 调余额：`amountCents` 正发负扣；发放需 `permanent`/`expireAt`；`remark` 必填 |

调余额请求示例：

```json
{
  "amountCents": 1000,
  "permanent": true,
  "expireAt": null,
  "remark": "活动补偿"
}
```

```bash
cd backend/ZhiSuan
mvn clean install -DskipTests
mvn -pl service-user spring-boot:run
```
