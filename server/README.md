# 服务端 · 真的，不是演的

Kotlin + Spring Boot 3.5 + PostgreSQL + Redis + Flyway。一个 jar，一个公司，不搞多租户那套。

APK 里的“演示后端”只是把这套接口在本地重演了一遍；真数据、真登录、真订单，都在这里。

## 需要什么

- JDK 21（构建和运行都是）
- PostgreSQL 16
- Redis 7（可选，连不上会退回内存模式，小规模玩玩可以）
- 一个能发信的 QQ 邮箱（正式登录用；试用阶段可以不配）

## 本机先跑起来

```bash
# 1. 建库建用户（照 .env.example 改密码）
sudo -u postgres psql -c "create user xxesports password 'CHANGE_ME';"
sudo -u postgres psql -c "create database xxesports owner xxesports;"

# 2. 构建（项目根目录执行，server 是独立 Gradle 工程）
./gradlew -p server bootJar

# 3. 配环境
cp .env.example .env      # 把 DB_PASSWORD / JWT_SECRET / MEDIA_SECRET 改掉

# 4. 启动。Flyway 会自动建表，APP_SEED_DEMO=true 时会塞 6 个商品和一堆试用账号
set -a; . ./.env; set +a
java -jar server/build/libs/xx-esports-server.jar

# 5. 验一下
curl http://127.0.0.1:8080/actuator/health
# {"status":"UP"}
```

试用阶段 `APP_DEV_OTP_ENABLED=true`，验证码固定 `123456`，`APP_ALLOW_MOCK_PAY=true` 允许模拟支付。**上线前至少关掉前一个。**

## 服务器上怎么放

推荐目录 `/opt/xx-esports`：

```text
/opt/xx-esports/
├─ server.jar          # server/build/libs/xx-esports-server.jar 传上来
├─ .env                # 权限 600，别提交
├─ backup.sh           # scripts/backup.sh
├─ logs/server.log
├─ data/uploads/       # 图片存储（STORAGE_DIR）
└─ backups/
```

systemd 单元见 `deploy/xxesports.service`（里面用户名/路径按你的机器改）：

```bash
sudo cp deploy/xxesports.service /etc/systemd/system/xxesports.service
sudo systemctl daemon-reload
sudo systemctl enable --now xxesports
sudo systemctl status xxesports
```

防火墙只放 8080（或让 Nginx/Caddy 反代到 8080，前面加 HTTPS）。**5432 / 6379 只监听 127.0.0.1，别开到公网**，这是底线。

备份：`XX_HOME=/opt/xx-esports ./backup.sh`，挂 crontab 定时跑。

## 第一次进工作台

两种路子，挑一个：

**A. 试用账号直接进**（`APP_SEED_DEMO=true`）

`owner@qq.com`、`manager@qq.com`、`service@qq.com`、`finance@qq.com`、`player1@qq.com`、`player2@qq.com`，验证码 123456。

**B. 认领老板**

在 `.env` 里填：

```dotenv
BOOTSTRAP_OWNER_EMAIL=你的@qq.com
BOOTSTRAP_OWNER_CODE=随便一串你记得住的一次性口令
```

重启服务 → 工作台用这个邮箱登录 → 展开“首次部署 / 老板认领？” → 填口令 → 进去就是 OWNER。认领完把这两行删掉再重启。

之后加员工走“成员邀请”：老板在“成员”页生成 24 小时一次性邀请码，新成员在登录页填邀请码 + 验证码即可。

## 正式发信

```dotenv
APP_DEV_OTP_ENABLED=false
MAIL_HOST=smtp.qq.com
MAIL_PORT=465
MAIL_USERNAME=你的QQ邮箱
MAIL_AUTH_CODE=QQ邮箱设置里开的SMTP授权码
```

授权码不是 QQ 密码，也不是验证码。没配授权码就老老实实 `APP_DEV_OTP_ENABLED=true` 先用着，别把登录炸了。

## 配置速查

| 变量 | 作用 | 默认 |
| --- | --- | --- |
| `SERVER_PORT` | 监听端口 | 8080 |
| `APP_PUBLIC_BASE_URL` | 拼图片/回调地址用的公网地址 | `http://127.0.0.1:8080`（请改） |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | PostgreSQL | 见 application.yml |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Redis | 127.0.0.1:6379 |
| `JWT_SECRET` / `MEDIA_SECRET` | 签名密钥，各来一串随机值 | 开发占位，上线必换 |
| `ACCESS_TOKEN_MINUTES` / `REFRESH_TOKEN_DAYS` | 令牌寿命 | 720 / 30 |
| `APP_DEV_OTP_ENABLED` / `APP_DEV_OTP_CODE` | 固定验证码开关 | true / 123456 |
| `APP_ALLOW_MOCK_PAY` | 模拟支付、模拟充值 | true |
| `APP_SEED_DEMO` | 塞试用账号和 6 个商品 | true |
| `BOOTSTRAP_OWNER_EMAIL` / `BOOTSTRAP_OWNER_CODE` | 一次性老板认领 | 空 |
| `STORAGE_DIR` | 上传图片落盘目录 | ./data/uploads |
| `PLAYER_SHARE_BPS` | 陪玩师分成（基点） | 6000 = 60% |
| `SETTLEMENT_DELAY_DAYS` | T+N 结算天数（目前只存配置，没跑定时结算） | 7 |

## 接口怎么对应

所有接口都在 `/api/v1` 下，认证用 `Authorization: Bearer <accessToken>`。

| 路径 | 谁在用 | 控制器 |
| --- | --- | --- |
| `/auth/config`、`/auth/send-code`、`/auth/verify`、`/auth/refresh`、`/auth/logout` | 双端登录 | `AuthController` + `AuthService` |
| `/home`、`/games`、`/products`、`/products/{id}`、`/announcements`、`/coupons` | 客户端 | `CatalogController` + `ViewService` |
| `/orders`、`/orders/{id}`、`/orders/{id}/pay|cancel|accept|reject-completion|reviews|dispute` | 客户端 | `OrderController` + `OrderService` |
| `/me`、`/me/privacy`、`/me/age-confirm`、`/favorites`、`/wallet`、`/wallet/ledger`、`/wallet/recharge`、`/notifications` | 客户端 | `MeController` |
| `/conversations`、`/conversations/{orderId}/messages`、`/conversations/{orderId}/read` | 双端 | `ConversationController` |
| `/staff/dashboard`、`/staff/orders`、`/staff/orders/{id}/assign|broadcast|start|complete|resolve-dispute` | 工作台 | `StaffController` + `OrderService` |
| `/staff/products`、`/staff/players`、`/staff/invites`、`/staff/accept-invite`、`/staff/announcements`、`/staff/finance/overview`、`/staff/earnings`、`/staff/withdrawals` | 工作台 | `StaffController` |
| `/player/offers`、`/player/offers/{orderId}/accept|decline`、`/player/orders` | 陪玩师 | `PlayerController` + `OrderService` |
| `/files`、`/files/{id}/content` | 双端上传/看图 | `FileController` |
| `ws://host/ws?token=<accessToken>` | 双端实时刷新 | `WebSocketConfig` + `RealtimeService` |

APK 演示模式（`core/.../data/DemoBackend.kt`）里的路由表就是按上面这张表写的。对照着看，两边字段一致；哪天接口加字段，记得两边一起加。

## 订单状态机

```text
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

钱都按整数分记账：`ledger_entries` 每笔余额变化都有记录；陪玩师分成默认 60%；提现先冻结、审核通过才打款、驳回自动退回。模拟打款、模拟充值只用于试用，别当真实支付用。

## 还有哪些没做

- T+7 定时结算、24 小时自动验收：字段子和配置，没写定时任务，目前“验收即结算”。
- 真实支付网关、真实打款、FCM/厂商推送、APNs：没接。
- Docker Compose 版能写进 `deploy/docker-compose.yml`，但没在 CI 里验证过，原生安装更稳。
- 只支持 QQ / Foxmail 邮箱登录（产品要求），换别的域名要改 `AuthService` 里的校验和客户端正则。

## 排查点

| 现象 | 先看什么 |
| --- | --- |
| 服务起不来 | `.env` 里 DB 密码/库名；`journalctl -u xxesports -n 100` |
| 验证码收不到 | `APP_DEV_OTP_ENABLED` 是不是 true；false 就查 SMTP 授权码和 465 端口 |
| APK 连不上 | `gradle.properties` 里 `xx.demoMode=false` 了吗、IP 对不对、手机和服务器在不在一个网段 |
| 图片打不开 | `APP_PUBLIC_BASE_URL` 是不是还写着 192.168.1.104；`STORAGE_DIR` 目录权限 |
| 手机登录后立刻掉 | JWT_SECRET 被换过（旧 token 全失效）或数据库时间不对 |

就这么多。代码不复杂，都是照着一条真实点单链路写的；有问题先翻 `docs/acceptance.md` 里“已知没做”那一节，十有八九已经招了。
