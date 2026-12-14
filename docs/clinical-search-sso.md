# 临床大数据检索引擎单点登录

RDR 与 Medical Search 使用同一共享密钥，密钥只配置在两个后端，不进入前端。

生成密钥：

```bash
openssl rand -hex 32
```

两个服务均配置环境变量：

```bash
CLINICAL_SEARCH_SSO_SHARED_SECRET=<同一随机密钥>
```

## 登录流程

1. RDR 从当前登录会话获取账号 `username`，该值必须与 Medical Search 的 `sys_user.login_id` 一致。
2. RDR 生成毫秒时间戳，并使用 HMAC-SHA256 签名原文 `loginId + "\n" + timestamp`。
3. 浏览器跳转到搜索引擎登录页，携带 `loginId`、`timestamp`、`signature`。
4. 搜索引擎前端清除地址栏参数，并 POST 到 `/medical-search-admin/sso/login`。
5. 搜索引擎后端校验签名和 60 秒有效期，再按 `login_id` 查询启用用户，使用本系统 `user_id` 创建 Token。

接口请求体：

```json
{
  "loginId": "admin",
  "timestamp": 1797264000000,
  "signature": "<HMAC-SHA256>"
}
```

原有统一门户 `/sso` 和账号密码登录保持不变。短时签名在有效期内可重复使用；本方案不引入 Redis 一次性票据。
