# ZhiSuan

| 模块 | 端口 | 说明 |
|------|------|------|
| gateweb | 8080 | 网关；`/health`；`/api/auth/**` → user |
| service-user | 8081 | 注册登录 |
| zhishuan-common | — | Result / 错误码 |

```bash
cd backend/ZhiSuan
mvn clean install -DskipTests
mvn -pl gateweb spring-boot:run
mvn -pl service-user spring-boot:run
```

用户服务配置见 `service-user/README.md`。
