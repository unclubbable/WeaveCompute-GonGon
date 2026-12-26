# admin-web

WeaveCompute 管理端（Vue 3 + Vite + Element Plus）。

## 开发

```bash
npm install
npm run dev
npm run build
```

默认 `http://localhost:5174`，`/api` 代理到网关 `8080`。

## 当前结构

- 浅色工作台外壳：236px 左侧导航（≤1120px 自动收为 76px 图标轨）；父组可折叠
- 菜单来自 `/api/admin/routers`：用户 / 财务 / 模型 / 系统管理
- 登录后默认落到首个有权限业务页；模型模块优先 **模型目录**，无目录权限时按 routers 顺序回落
- 页面：
  - **用户**：用户端用户；用户 Key（zs-…，非上游渠道 Key）
  - **系统管理**：管理端用户；角色列表（管理端菜单/按钮权限）
  - **财务**：账户流水；余额预警
  - **模型**：厂商合同；渠道与 Key；模型目录；调用流水

- `components/LogoUpload.vue`：仅 PNG/JPEG/WebP；256×256 方图；输出 data URL ≤ 200 KB；支持预览、替换、清除
- 视觉 Token 见 `src/styles/admin.css`：浅工作台 `#F2F6FC`、白面板、`#1C3C63` 墨、`#1D63FF` 中蓝、细线 `#DCE7F4`、Bahnschrift 数字

## 权限与数据

- 读取：页面挂载时实时请求 `listCatalog/listProviders/listChannels/listContracts/listAdminUsage` 等接口
- 写入：模型/渠道/合同/厂商/Key 的保存、上下架、启停均调用真实接口，并在成功后重新拉取当前页面数据
- 模型编辑表单会提交 `category/series/inputModalities/outputModalities/scenes/supportParams/routeBlurb` 等目录字段
- 附件预览/下载使用 `downloadAdminFile` 返回的 Blob URL，并在关闭或卸载时回收
