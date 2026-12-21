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
