# service-bill

钱包批次、账本流水、模型三栏用量与扣费；支付宝本页扫码充值。端口 `8083`。

其它服务调用内部接口须带请求头：`X-Zhishuan-Internal-Token`（与 `zhishuan.internal.token` 一致）。

## 支付宝充值（precreate）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/bill/pay/alipay/precreate` | 用户 JWT；返回 `qrCode` |
| GET | `/api/bill/pay/orders/{outTradeNo}` | 轮询状态；可查单补入账 |
| POST | `/api/bill/pay/alipay/notify` | 支付宝回调（无 JWT） |
| POST | `/api/bill/pay/alipay/local-simulate` | 仅 `allow-local-simulate=true` |

配置写在 `application-local.yml` 的 `zhishuan.alipay.*`（讯家沙箱同款字段）。假充值 `recharge-mock` 仍保留。

## 余额预警

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/bill/admin/alerts` | 管理端列表 |
| PUT | `/api/bill/admin/alerts/{id}/ack` | 确认 |
| GET | `/api/bill/alerts/mine` | 用户站内 |
| GET | `/api/bill/alerts/threshold` | 查本人阈值 |
| PUT | `/api/bill/alerts/threshold` | 设本人阈值（分） |
| DELETE | `/api/bill/alerts/threshold` | 恢复平台默认 |

生效阈值：用户 `zs_alert_pref` 自设优先，否则 `zhishuan.alert.threshold-cents`（默认 100 分=1 元）。  
MQ：仅库外可选广播，与站内 HTTP 无关；默认关。易忘说明：`doc/user/后端/余额预警-易忘口径.md`。表：`zs_alert_pref`、`zs_balance_alert`。
