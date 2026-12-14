# RDR → Medical Search 单点登录

## 配置

RDR 服务端与 Medical Search 服务端必须配置同一个共享密钥：

```bash
openssl rand -hex 32
```

将生成值分别配置到两个服务的环境变量 `CLINICAL_SEARCH_SSO_SHARED_SECRET`。不要将密钥写入仓库、前端配置或 URL。

- RDR：`rdr.disease.clinical-search.sso.secret`
- Medical Search：`medical-search.sso.integration.secret`
- Medical Search 默认签名有效窗口为 60 秒，可通过 `CLINICAL_SEARCH_SSO_VALIDITY_SECONDS` 调整（1–300 秒）。

RDR 的临床检索页面地址应配置为搜索引擎前端入口，例如 `https://search.example.com/index.html`。跳转路由由系统自动设置为 `#/user/login`。

## 登录协议

1. RDR 从当前已认证会话中获取用户账号 `username`，不接受浏览器自行指定的账号。
2. RDR 使用 HMAC-SHA256 签名以下 UTF-8 原文：

   `targetSystem + "\n" + loginId + "\n" + timestamp + "\n" + nonce`

3. 浏览器跳转至搜索引擎的 `#/user/login`，携带 `loginId`、`timestamp`、`nonce`、`targetSystem` 和 `signature`。参数放在 hash 路由中，不会随页面请求发送给 Web 服务器。
4. 搜索引擎前端立即清除地址栏中的签名参数，并将参数通过 POST JSON 发送至 `/medical-search-admin/sso/login`。
5. 搜索引擎后端验证目标系统、时间窗口、HMAC 签名，并使用 Redis 原子占用 nonce 防止重放。
6. 搜索引擎按 `sys_user.login_id = loginId`、`sys_id = CBDSES`、`user_status = 1` 查询本地用户，使用本系统的 `user_id` 创建原有登录 Token。

RDR 的账号必须与 Medical Search 的 `login_id` 一致。原有统一门户 `/sso` 和账号密码登录保持不变。
