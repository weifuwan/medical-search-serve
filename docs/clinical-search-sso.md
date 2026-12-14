# 临床大数据检索引擎单点登录

RDR 和 Medical Search 后端使用同一个共享密钥。密钥只保存在服务端环境变量中，不写入前端或代码仓库。

生成密钥：

```bash
openssl rand -hex 32
```

两个后端均配置：

```bash
CLINICAL_SEARCH_SSO_SHARED_SECRET=<同一随机密钥>
```

RDR 从当前登录会话获取 `username`，它必须与 Medical Search 的 `sys_user.login_id` 一致。RDR 生成毫秒时间戳，并使用 HMAC-SHA256 对 `loginId + "\n" + timestamp` 签名。

跳转地址使用 Medical Search 现有的普通路由，不使用 Hash 路由：

```text
https://search.example.com/user/login?loginId=admin&timestamp=...&signature=...
```

Medical Search 的 Nginx 将未知前端路径回退到 `index.html`。应用进入 `/user/login` 时跳过当前用户初始化请求，避免未登录重定向清除 SSO 参数。登录页立即清除地址栏中的签名参数，并将三个参数 POST 到 `/medical-search-admin/sso/login`。

后端校验签名及 60 秒有效期，再按 `login_id` 查询启用用户，使用本系统 `user_id` 创建 Token。原有统一门户 SSO 和账号密码登录保持不变。签名在有效期内可重复使用，因此无需 Redis 一次性票据。
