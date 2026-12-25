/**
 * 浏览器端 HMAC-SHA256 请求签名（Web Crypto API，零依赖）
 * 与服务端 UnifiedAuthFilter 完全一致：
 *   signText = timestamp + "\n" + nonce + "\n" + rawBody
 *   X-Signature = Base64(HMAC-SHA256(secret, signText))
 *
 * 注意：crypto.subtle 仅在 HTTPS（安全上下文）可用，本项目是 HTTPS，OK。
 */

const encoder = new TextEncoder();

function toBase64(buffer) {
  const bytes = new Uint8Array(buffer);
  let binary = '';
  for (const b of bytes) binary += String.fromCharCode(b);
  return btoa(binary);
}

/** 生成随机 nonce（每个请求唯一，5 分钟内不可重复） */
export function randomNonce() {
  if (crypto.randomUUID) return crypto.randomUUID().replace(/-/g, '');
  const arr = new Uint8Array(16);
  crypto.getRandomValues(arr);
  return Array.from(arr, (b) => b.toString(16).padStart(2, '0')).join('');
}

/** 计算 HMAC-SHA256 并返回 Base64 */
export async function hmacBase64(secret, data) {
  const key = await crypto.subtle.importKey(
    'raw',
    encoder.encode(secret),
    { name: 'HMAC', hash: 'SHA-256' },
    false,
    ['sign']
  );
  const signature = await crypto.subtle.sign('HMAC', key, encoder.encode(data));
  return toBase64(signature);
}

/**
 * 为一个请求生成签名头。
 * @param secret  前端专用密钥（联系管理员获取）
 * @param method  HTTP 方法
 * @param body    请求体字符串；GET/HEAD 传空串即可
 * @returns { rawBody, headers }
 */
export async function signRequest(secret, method, body = '') {
  const timestamp = String(Math.floor(Date.now() / 1000));
  const nonce = randomNonce();
  const upper = (method || 'GET').toUpperCase();
  const rawBody = upper === 'GET' || upper === 'HEAD' ? '' : body;
  const signText = `${timestamp}\n${nonce}\n${rawBody}`;
  const signature = await hmacBase64(secret, signText);
  return {
    rawBody,
    headers: {
      'X-Timestamp': timestamp,
      'X-Nonce': nonce,
      'X-Signature': signature,
      'X-Client-Id': 'vue'
    }
  };
}

/* ===================== axios 用法 =====================
import axios from 'axios';
import { signRequest } from './sign';

const SECRET = '你的前端专用密钥';
const api = axios.create({ baseURL: 'https://47.92.80.247' });

api.interceptors.request.use(async (config) => {
  const method = (config.method || 'get').toUpperCase();
  // 关键点：自己把 data 序列化成字符串，签名体和实际发送体必须字节一致
  let rawBody = '';
  if (config.data != null && method !== 'GET' && method !== 'HEAD') {
    rawBody = typeof config.data === 'string'
      ? config.data
      : JSON.stringify(config.data);
    config.data = rawBody;
    config.headers['Content-Type'] = 'application/json';
  }
  const { headers } = await signRequest(SECRET, method, rawBody);
  Object.assign(config.headers, headers);
  return config;
});

// 之后正常调用即可
api.get('/api/messages/received?limit=20');
api.post('/api/evo/token/xxx', { key: 'value' });
======================================================== */

/* ===================== fetch 用法 =====================
import { signRequest } from './sign';

const SECRET = '你的前端专用密钥';

async function request(path, method = 'GET', data = null) {
  const rawBody = data == null ? '' : JSON.stringify(data);
  const { headers } = await signRequest(SECRET, method, rawBody);
  return fetch('https://47.92.80.247' + path, {
    method,
    headers: {
      ...headers,
      ...(rawBody ? { 'Content-Type': 'application/json' } : {})
    },
    body: method === 'GET' || method === 'HEAD' ? undefined : rawBody
  });
}

await request('/api/messages/received?limit=20');
======================================================== */

/* ===================== 浏览器自检（对拍）=====================
// 在浏览器控制台执行，应输出 G5K+ru2kSLTWPqqqX674hdf6T1XNY/PRFS7gd/pg86Y=
import { hmacBase64 } from './sign';
await hmacBase64('test-secret-1234567890', '1700000000\nnonce-123456\n');
============================================================ */
