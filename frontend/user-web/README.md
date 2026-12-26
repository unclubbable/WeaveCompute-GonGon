# user-web

织算用户站（Vue 3 + Vite）。气质：浅底亮蓝 Brand Blue。

## 启动

```bash
cd frontend/user-web
npm install
npm run dev
```

默认本地：`http://127.0.0.1:5173/`（API 经 Vite 代理到网关 `8080`）

## 说明

- 全局 Token：`src/styles/tokens.css`
- 首页：`src/views/home/`
- 模型广场 / 详情：`src/views/plaza/`（已联调目录接口）
- 网页问答：`src/views/chat/`（需登录；WebSocket 流式）
- 控制台：`src/layouts/ConsoleLayout.vue` + `src/views/console/`、`src/views/account/`（用量/流水/Key）
- 登录：`src/views/auth/LoginView.vue`
- 算力市场 / 注册 / 文档：路由仍为占位页
