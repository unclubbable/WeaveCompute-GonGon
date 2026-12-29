# WeaveCompute（织算）

算力环境                      未完成

桌面级Agent应用         未完成

在线大模型问答            已完成

第三方 API 中转服务    已完成

## 端口

| 路径 | 端口 |
|------|------|
| `backend/ZhiSuan/gateweb` | 8080 |
| `backend/ZhiSuan/service-user` | 8081 |
| `backend/ZhiSuan/service-model` | 8082 |
| `backend/ZhiSuan/service-bill` | 8083 |
| `frontend/user-web` | 5173 |
| `frontend/admin-web` | 5174 |

---

## 用户站

首页、模型广场、网页问答、控制台（余额 / 用量 / 充值）、用量流水、我的 Key 。

| 页面 | 截图 |
|------|------|
| 首页 | ![首页](assets/user/user-home.png) |
| 模型广场 | ![广场](assets/user/user-plaza.png) |
| 网页问答 | ![问答](assets/user/user-chat.png) |
| 控制台总览 | ![控制台](assets/user/user-console.png) |
| 用量与流水 | ![用量](assets/user/user-usage.png) |
| 我的 Key | ![Key](assets/user/user-key.png) |

### 问答页面

| DeepSeek | Mock Forward |
|----------|--------------|
| ![deepseek](assets/user/user-chat-deepseek.png) | ![mock](assets/user/user-chat-other-model.png) |

### 多模态（图片 / 文件）

网页问答支持上传图片与 PDF 等文档：图片走 `image_url`，文件先落库再双推送到上游 `file_id`（模型须含 `IMAGE` / `FILE`）。

| 识图 | 读 PDF |
|------|--------|
| ![识图](assets/user/user-chat-image.png) | ![PDF](assets/user/user-chat-pdf.png) |

### 支付宝扫码

控制台点「充值」→ 选支付宝 → 填金额 → 出收款码

| 选支付方式 | 填金额 | 收款码 |
|------------|--------|--------|
| ![方式](assets/user/user-pay-method.png) | ![金额](assets/user/user-alipay-amount.png) | ![收款码](assets/user/user-alipay-qr.png) |

---

## 管理端

模型目录 / 渠道 / 合同、调用流水、用户与 Key、角色、财务分析、账本、预警

| 页面 | 截图 |
|------|------|
| 模型目录 | ![目录](assets/admin/admin-catalog.png) |
| 渠道与 Key | ![渠道](assets/admin/admin-channels.png) |
| 厂商合同 | ![合同](assets/admin/admin-contracts.png) |
| 调用流水 | ![流水](assets/admin/admin-usage.png) |
| 用户端用户 | ![用户](assets/admin/admin-clients.png) |
| 用户 Key | ![用户Key](assets/admin/admin-keys.png) |
| 管理端用户 | ![管理员](assets/admin/admin-admins.png) |
| 角色列表 | ![角色](assets/admin/admin-roles.png) |
| 财务分析 | ![财务](assets/admin/admin-finance.png) |
| 账户流水 | ![账本](assets/admin/admin-ledger.png) |
| 余额预警 | ![预警](assets/admin/admin-alerts.png) |

---

## 算力市场

## 文档中心

## Agent客户端

## 客服工单

## Python 调用开放 API

走网关，把官方 OpenAI SDK 的 `base_url` 指到 `http://localhost:8080/api/model/v1`，`api_key` 填 `zs-...`（明文只在「我的 Key」创建/重置时出现一次）。  
`stream=False` 一次拿完整回复；`stream=True` 走 OpenAI 兼容 SSE（边生成边吐）。带图/文件时在 `messages` 里塞多模态 parts；模型 `inputModalities` 要含 `IMAGE` / `FILE`。

先装依赖：`pip install openai requests`

### 验 Key

`GET /api/model/v1/key/whoami`：确认这把 `zs-` Key

```python
import requests

API_KEY = "zs-你的密钥"
r = requests.get(
    "http://localhost:8080/api/model/v1/key/whoami",
    headers={"Authorization": f"Bearer {API_KEY}"},
    timeout=30,
)
print(r.status_code, r.json())
```

### 纯文本对话

```python
from openai import OpenAI

client = OpenAI(
    api_key="zs-你的密钥",
    base_url="http://localhost:8080/api/model/v1",
)

resp = client.chat.completions.create(
    model="deepseek-v4-flash",
    messages=[{"role": "user", "content": "你好，用一句话介绍你自己"}],
    stream=False,
)
print(resp.choices[0].message.content)
```

流式（打字机）：

```python
stream = client.chat.completions.create(
    model="deepseek-v4-flash",
    messages=[{"role": "user", "content": "用三句话介绍织算"}],
    stream=True,
)
for chunk in stream:
    delta = chunk.choices[0].delta.content if chunk.choices else None
    if delta:
        print(delta, end="", flush=True)
print()
```

多轮就把历史自己拼进 `messages`（user / assistant 交替），服务端不记开放 API 的会话。

### 带图片

`content` 用 parts：文字 + `image_url`（本地图转 data URL）。`model` 换成支持 `IMAGE` 的上架模型。

```python
import base64
import mimetypes
from pathlib import Path

from openai import OpenAI

client = OpenAI(
    api_key="zs-你的密钥",
    base_url="http://localhost:8080/api/model/v1",
)

def to_data_url(path: str) -> str:
    p = Path(path)
    mime = mimetypes.guess_type(p.name)[0] or "application/octet-stream"
    b64 = base64.b64encode(p.read_bytes()).decode("ascii")
    return f"data:{mime};base64,{b64}"

image_path = "demo.png"  # 改成你的图片路径
resp = client.chat.completions.create(
    model="plaza-glm-demo",  # 目录里 inputModalities 含 IMAGE 的 modelCode
    messages=[
        {
            "role": "user",
            "content": [
                {"type": "text", "text": "描述这张图片里有什么"},
                {
                    "type": "image_url",
                    "image_url": {"url": to_data_url(image_path)},
                },
            ],
        }
    ],
    stream=False,
)
print(resp.choices[0].message.content)
```

### 带文件（PDF / 文档等）— 直推上游

模型 `inputModalities` 须含 `FILE`。开放 API **不落平台附件表**：先按 `model` 直推上游 `/files`，再 chat 引用返回的上游 `file_id`（网页问答仍会把附件存库以便回看）。

```python
from pathlib import Path

import requests
from openai import OpenAI

API_KEY = "zs-你的密钥"
BASE = "http://localhost:8080/api/model/v1"
MODEL = "deepseek-v4-flash"  
file_path = "demo.pdf"  # 改成你的文件路径

# 1) 直推上游（multipart：model + file）
with open(file_path, "rb") as f:
    up = requests.post(
        f"{BASE}/files",
        headers={"Authorization": f"Bearer {API_KEY}"},
        data={"model": MODEL},
        files={"file": (Path(file_path).name, f)},
        timeout=120,
    )
up.raise_for_status()
body = up.json()
if body.get("code") != 0:
    raise RuntimeError(body)
file_id = body["data"]["id"]  # 上游 file-api-...，不是平台数字 id

# 2) 再聊天（引用上游 file_id）
client = OpenAI(api_key=API_KEY, base_url=BASE)
resp = client.chat.completions.create(
    model=MODEL,
    messages=[
        {
            "role": "user",
            "content": [
                {"type": "text", "text": "总结这份文件的要点"},
                {"type": "file", "file_id": file_id},
            ],
        }
    ],
    stream=False,
)
if not resp.choices:
    raise RuntimeError(resp.model_dump())
print(resp.choices[0].message.content)
```

也可以在 chat 里直接塞 `file.file_data`（data URL），网关会代传到上游 `/files` 再引用，同样不写平台附件表；大文件更建议上面的两步。  
网页问答：先 `POST /api/model/chat/files`（用户 JWT，落库），发送时带 `attachmentIds`，后端再双推送到上游。
