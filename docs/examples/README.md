# HMAC-SHA256 签名对拍样例

服务端与客户端签名算法一致性的对拍工具。样例是纯 JDK 实现，与服务端 `UnifiedAuthFilter` 的 `hmac(...)` 完全相同。

## 算法

```
signText = timestamp + "\n" + nonce + "\n" + rawBody
signature = Base64( HMAC-SHA256(secret, signText) )      // Hex 也可
```

- `timestamp`：秒级时间戳（毫秒会自动按秒处理），签名前先 `trim`
- `nonce`：随机串，原样参与签名，5 分钟内不可重复
- `rawBody`：
  - GET / DELETE 等无 body 请求 → 空字符串 `""`（query 参数不参与签名）
  - POST / PUT / PATCH → 原始请求体（UTF-8，**不是** JSON 重新格式化后的字符串）
  - multipart 图片上传 → 空字符串 `""`（文件内容不参与签名）
- 密钥 `secret`：按 `X-Client-Id` 选择（见主文档），第三方推送用各自平台密钥

## 已知答案向量（对拍基准）

用下面的固定输入，`HmacSignatureExample.java` 必须产出完全相同的签名。任何一处不一致都说明算法/编码有差异。已用 Java、.NET、服务端三方交叉验证一致。

### Vector 1 — GET，空 body

| 项 | 值 |
|---|---|
| secret | `test-secret-1234567890` |
| timestamp | `1700000000` |
| nonce | `nonce-123456` |
| rawBody | `""` |
| signText | `1700000000\nnonce-123456\n` |
| **Base64** | `G5K+ru2kSLTWPqqqX674hdf6T1XNY/PRFS7gd/pg86Y=` |
| **Hex** | `1b92beaeeda448b4d63eaaaa5faef885d7fa4f55cd63f3d1152ee077fa60f3a6` |

### Vector 2 — POST，JSON body

| 项 | 值 |
|---|---|
| secret | `test-secret-1234567890` |
| timestamp | `1700000000` |
| nonce | `nonce-abcdef` |
| rawBody | `{"deviceId":"BOX001","reportType":"alarm"}` |
| signText | `1700000000\nnonce-abcdef\n{"deviceId":"BOX001","reportType":"alarm"}` |
| **Base64** | `qvO/b8TM/79t6jwo2PmEUcoBYfW81/j0YVKUhTUK7T4=` |
| **Hex** | `aaf3bf6fc4ccffbf6dea3c28d8f98451ca0161f5bcd7f8f461529485350aed3e` |

### Vector 3 — POST，UTF-8 中文 body

| 项 | 值 |
|---|---|
| secret | `vue-test-secret-0987654321` |
| timestamp | `1700000001` |
| nonce | `vue-nonce-001` |
| rawBody | `{"name":"测试","v":1}` |
| signText | `1700000001\nvue-nonce-001\n{"name":"测试","v":1}` |
| **Base64** | `uW6not6rUJmYrTW1Qu43qetJZKJWeZvAkEyvqgMvSxU=` |
| **Hex** | `b96ea7a2deab509998ad35b542ee37a9eb4964a256799bc0904cafaa032f4b15` |

> Vector 3 用于验证 UTF-8 编码一致性；若你的实现得到不同结果，通常是按平台默认编码（如 GBK）而非 UTF-8 计算了 HMAC。

## 运行样例

```bash
# 1) 打印已知答案向量，核对是否与上表一致
javac -encoding UTF-8 HmacSignatureExample.java
java HmacSignatureExample

# 2) 用你自己的密钥和参数签名（body 含空格时作为多个参数会自动用空格拼接）
java HmacSignatureExample <secret> <timestamp> <nonce> <body>
```

注意：Windows 中文环境编译时需加 `-encoding UTF-8`，否则源码里的中文注释会按 GBK 解析报错。

## 客户端自检清单

签名总是 401 时，按顺序排查：

1. 用 Vector 1 对拍：本地产物与上表 Base64 完全一致 → 算法正确
2. 确认 `secret` 选对：Vue 前端 `X-Client-Id: vue` + 前端专用密钥；第三方用平台密钥；其余用全局密钥
3. 确认请求体的字节与签名时用的字节**完全一致**（JSON 字段顺序、空格、Unicode 转义都要一致）
4. 确认 `X-Timestamp` 是秒级且与服务器时间偏差 ≤ 300 秒
5. 确认每次请求 `X-Nonce` 不重复（5 分钟窗口内）
6. 确认 `X-Signature` 用的是 Base64（样例输出第一行），不是误用了 Hex（虽然服务端兼容，但别把 Base64 当 Hex 传）

## Vue / 浏览器前端签名（Web Crypto API）

浏览器原生 `crypto.subtle` 支持 HMAC-SHA256，无需任何第三方库，样例见同目录 `sign.js`。

要点：
- 密钥用**前端专用密钥**，请求头带 `X-Client-Id: vue`（服务端据此选 `web-secret`）
- `X-Timestamp` 秒级，`X-Nonce` 每次随机且不重复
- GET/HEAD 的 body 按空串签名；query 参数不参与签名
- POST 的签名体必须与 HTTP 实际发送的 body **字节完全一致**：先 `JSON.stringify` 成字符串再签名并发送，不要让 axios 二次序列化
- `crypto.subtle` 只在 HTTPS 下可用，本项目是 HTTPS

最小可用代码（axios 拦截器，直接复制）：

```js
import axios from 'axios';

const encoder = new TextEncoder();
const SECRET = '你的前端专用密钥';
const b64 = (buf) => {
  let s = '';
  for (const b of new Uint8Array(buf)) s += String.fromCharCode(b);
  return btoa(s);
};
const nonce = () => crypto.randomUUID().replace(/-/g, '') ||
  Array.from(crypto.getRandomValues(new Uint8Array(16)), b => b.toString(16).padStart(2, '0')).join('');

async function signHeaders(method, rawBody) {
  const ts = String(Math.floor(Date.now() / 1000));
  const nc = nonce();
  const key = await crypto.subtle.importKey('raw', encoder.encode(SECRET),
    { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
  const sig = await crypto.subtle.sign('HMAC', key,
    encoder.encode(`${ts}\n${nc}\n${rawBody}`));
  return { 'X-Timestamp': ts, 'X-Nonce': nc, 'X-Signature': b64(sig), 'X-Client-Id': 'vue' };
}

const api = axios.create({ baseURL: 'https://47.92.80.247' });
api.interceptors.request.use(async (cfg) => {
  const m = (cfg.method || 'get').toUpperCase();
  let raw = '';
  if (cfg.data != null && m !== 'GET' && m !== 'HEAD') {
    raw = typeof cfg.data === 'string' ? cfg.data : JSON.stringify(cfg.data);
    cfg.data = raw;
    cfg.headers['Content-Type'] = 'application/json';
  }
  Object.assign(cfg.headers, await signHeaders(m, raw));
  return cfg;
});

// 调用示例（无需自己算签名）
api.get('/api/messages/received?limit=20');
```

自检：浏览器控制台执行 `await hmacBase64('test-secret-1234567890', '1700000000\nnonce-123456\n')`（见 `sign.js`），应得到 `G5K+ru2kSLTWPqqqX674hdf6T1XNY/PRFS7gd/pg86Y=`。

> 安全提醒：前端密钥会随 JS 下发到浏览器，任何访问者都能拿到。请仅授予查询类接口权限、独立密钥、可随时轮换；涉及写入/删除的操作应走后端签名代理，不要把长期高权限密钥放前端。
