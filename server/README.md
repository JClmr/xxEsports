# 服务端

Kotlin + Spring Boot 3.5 + PostgreSQL + Redis + Flyway。一个 jar，一家公司。

APK 里的演示后端只是把接口在本地重放了一遍。真数据、真登录、真订单都在这里。

## 依赖

- JDK 21
- PostgreSQL 16
- Redis 7（可选，连不上会退回内存模式）
- 一个能发信的 QQ 邮箱（要真实验证码时才需要）

## 本机运行

```bash
sudo -u postgres psql -c "create user xxesports password 'CHANGE_ME';"
sudo -u postgres psql -c "create database xxesports owner xxesports;"

cp .env.example .env          # 改掉 DB_PASSWORD、JWT_SECRET、MEDIA_SECRET

./gradlew -p server bootJar

set -a; . ./.env; set +a
java -jar server/build/libs/xx-esports-server.jar

curl http://127.0.0.1:8080/actuator/health
```

表结构由 Flyway 在启动时创建。`APP_SEED_DEMO=true` 会写入 6 个商品和一批试用账号。

试用阶段验证码固定 `123456`（`APP_DEV_OTP_ENABLED=true`），支付是模拟的（`APP_ALLOW_MOCK_PAY=true`）。正式上线前记得关掉。

## 部署

建议的目录：

```
/opt/xx-esports/
├─ server.jar
├─ .env                 # chmod 600
├─ backup.sh
├─ logs/server.log
├─ data/uploads/
└─ backups/
```

systemd 单元在 `deploy/xxesports.service`，用户名和路径按自己的机器改：

```bash
sudo cp deploy/xxesports.service /etc/systemd/system/xxesports.service
sudo systemctl daemon-reload
sudo systemctl enable --now xxesports
sudo systemctl status xxesports
```

8080 用 Nginx 或 Caddy 反代并加 HTTPS。5432、6379 只监听 127.0.0.1。

备份：

```bash
XX_HOME=/opt/xx-esports ./backup.sh
```

## 账号

`APP_SEED_DEMO=true` 时会有这些试用账号：

| 邮箱 | 角色 |
| --- | --- |
| owner@qq.com | 老板 |
| manager@qq.com | 店长 |
| service@qq.com | 客服 |
| finance@qq.com | 财务 |
| player1@qq.com、player2@qq.com | 陪玩师 |
| demo@qq.com | 客户 |

默认验证码 `123456`。

自己认领老板：

```dotenv
BOOTSTRAP_OWNER_EMAIL=你的邮箱
BOOTSTRAP_OWNER_CODE=一次性口令
```

重启服务，工作台用这个邮箱登录，展开“首次部署 / 老板认领？”填口令。成功之后把这两行删掉再重启。

添加员工走邀请码：老板在成员页生成 24 小时有效的邀请码。

## 真实邮件

```dotenv
APP_DEV_OTP_ENABLED=false
MAIL_HOST=smtp.qq.com
MAIL_PORT=465
MAIL_USERNAME=你的QQ邮箱
MAIL_AUTH_CODE=QQ邮箱的SMTP授权码
```

`MAIL_AUTH_CODE` 不是 QQ 密码。

## 配置

| 变量 | 说明 | 默认 |
| --- | --- | --- |
| `SERVER_PORT` | 监听端口 | 8080 |
| `APP_PUBLIC_BASE_URL` | 拼图片地址用的公网地址 | `http://127.0.0.1:8080` |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | PostgreSQL | 见 application.yml |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Redis | 127.0.0.1:6379 |
| `JWT_SECRET` / `MEDIA_SECRET` | 签名密钥 | 开发占位，上线要换 |
| `ACCESS_TOKEN_MINUTES` / `REFRESH_TOKEN_DAYS` | 令牌有效期 | 720 / 30 |
| `APP_DEV_OTP_ENABLED` / `APP_DEV_OTP_CODE` | 固定验证码开关和值 | true / 123456 |
| `APP_ALLOW_MOCK_PAY` | 模拟支付、模拟充值 | true |
| `APP_SEED_DEMO` | 写入试用账号和商品 | true |
| `BOOTSTRAP_OWNER_EMAIL` / `BOOTSTRAP_OWNER_CODE` | 老板认领 | 空 |
| `STORAGE_DIR` | 上传文件目录 | ./data/uploads |
| `PLAYER_SHARE_BPS` | 陪玩师分成，基点 | 6000（60%） |
| `SETTLEMENT_DELAY_DAYS` | T+N 结算天数，目前只存配置 | 7 |

## 接口

接口都在 `/api/v1` 下，认证用 `Authorization: Bearer <accessToken>`。

| 路径 | 用在哪 | 控制器 |
| --- | --- | --- |
| `/auth/config`、`/auth/send-code`、`/auth/verify`、`/auth/refresh`、`/auth/logout` | 双端登录 | `AuthController`、`AuthService` |
| `/home`、`/games`、`/products`、`/products/{id}`、`/announcements`、`/coupons` | 客户端 | `CatalogController`、`ViewService` |
| `/orders`、`/orders/{id}`、`/orders/{id}/pay|cancel|accept|reject-completion|reviews|dispute` | 客户端 | `OrderController`、`OrderService` |
| `/me`、`/me/privacy`、`/me/age-confirm`、`/favorites`、`/wallet`、`/wallet/ledger`、`/wallet/recharge`、`/notifications` | 客户端 | `MeController` |
| `/conversations`、`/conversations/{orderId}/messages`、`/conversations/{orderId}/read` | 双端 | `ConversationController` |
| `/staff/dashboard`、`/staff/orders`、`/staff/orders/{id}/assign|broadcast|start|complete|resolve-dispute` | 工作台 | `StaffController`、`OrderService` |
| `/staff/products`、`/staff/players`、`/staff/invites`、`/staff/accept-invite`、`/staff/announcements`、`/staff/finance/overview`、`/staff/earnings`、`/staff/withdrawals` | 工作台 | `StaffController` |
| `/player/offers`、`/player/offers/{orderId}/accept|decline`、`/player/orders` | 陪玩师 | `PlayerController`、`OrderService` |
| `/files`、`/files/{id}/content` | 上传和读取图片 | `FileController` |
| `ws://host/ws?token=<accessToken>` | 实时刷新 | `WebSocketConfig`、`RealtimeService` |

`core/.../data/DemoBackend.kt` 里的路由是照这张表写的，参数和返回字段一致。加接口的时候两边都要改。

## 订单状态

```
PENDING_PAYMENT ──pay──▶ PAID_WAITING_DISPATCH ──broadcast/assign──▶ WAITING_PLAYER_ACCEPT
        │                        │                                         │ accept
        │ cancel                 │ cancel                                  ▼
        ▼                        ▼                                  WAITING_SERVICE
    CANCELLED                REFUNDED                                    │ start
                                                                         ▼
       DISPUTED ◀──dispute── PENDING_ACCEPTANCE ◀──complete──           IN_SERVICE
          │                        │ accept
          │ resolve                ▼
          ├─ refund ─▶ REFUNDED  COMPLETED
          └─ reject ─▶ COMPLETED
```

金额用整数分。每笔余额变化都写 `ledger_entries`。陪玩师分成默认 60%（`PLAYER_SHARE_BPS`）。提现先把余额扣下来，审核通过改状态，驳回原路退回。

## 还没做的

- T+N 结算、24 小时自动验收：配置在，定时任务没写。现在验收即结算。
- 真实支付、打款、推送。
- Docker Compose 配置放在 `deploy/`，没在 CI 里跑过。用宿主机安装更稳。
- 只支持 QQ / Foxmail 邮箱。换域名要改 `AuthService` 和客户端的邮箱正则。

## 排查

| 现象 | 先查 |
| --- | --- |
| 服务起不来 | `.env` 的数据库密码和库名；`journalctl -u xxesports -n 100` |
| 收不到验证码 | `APP_DEV_OTP_ENABLED` 是不是 true；false 的话查 SMTP 授权码和 465 端口 |
| APK 连不上 | `gradle.properties` 里 `xx.demoMode=false` 了吗，IP 对不对，手机和服务器同一网段吗 |
| 图片打不开 | `APP_PUBLIC_BASE_URL` 还是不是 127.0.0.1；`STORAGE_DIR` 权限 |
| 登录后马上掉线 | `JWT_SECRET` 是不是换过；服务器时间对不对 |
