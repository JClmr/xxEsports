# 上线前要看的安全事项

## 已经有

- JWT 用 HMAC-SHA256。access token 有有效期；refresh token 轮换，数据库里只存 SHA-256 哈希；退出登录会撤销。
- 验证码存 Redis：10 分钟有效，60 秒冷却，5 次错误上限。Redis 连不上会退回内存。
- `/api/v1/me/**`、`/orders/**`、`/staff/**`、`/player/**`、`/conversations/**` 都要 Bearer token。角色按 `staff_members` 表查，前端隐藏按钮不算权限控制。
- 金额全部用整数分。订单、支付、退款、收益、提现都有状态校验和 `ledger_entries` 流水。SQL 是参数化的。
- 上传文件最大 10MB，按 magic bytes 判断 JPG/PNG/WebP。私密文件只给 HMAC 签名的 URL，由后端代理读取，不暴露存储路径。
- 工作台看到的是打码后的客户邮箱。
- 日志里不打印密码、验证码、授权码、完整 token。

## 上线前要处理

1. 把 `APP_DEV_OTP_ENABLED` 改成 `false` 并配好 SMTP；同时把 `APP_SEED_DEMO` 改成 `false`，否则试用账号可以直接登进老板端。
2. 接真实支付之前，`APP_ALLOW_MOCK_PAY` 不要开。
3. 上 HTTPS。debug 包允许明文，release 不允许。
4. 5432 和 6379 只监听 127.0.0.1；8080 不要直接暴露到公网。
5. 配好备份的 cron，最好留一份异机备份。
6. 提现审核通过只是改状态、记流水，不会真的打款。
7. 24 小时自动验收和 T+7 结算没写，现在是验收即结算。
8. 实名认证、短信、推送、内容审核都没接。18 岁确认和协议只是登录、下单时的勾选记录。

## 以后可以做的

- 域名、HTTPS、内网穿透（Tailscale 或 ZeroTier）
- 接支付商户号、退款、代付，账本加待结算和争议冻结
- 每日自动备份数据库和上传目录
- 接入推送、崩溃收集、接口限流
