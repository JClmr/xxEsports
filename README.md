# XX电竞 · 陪玩护航点单系统

一句话：客户在 Android 上下单，公司在另一个 Android 上接单派单，中间是一个 Spring Boot 兜底。
没有多商家、没有平台抽成、没有“生态闭环”，就是一家店自己用的东西。

做这个小东西的初衷很朴素：**自己的店，自己的单，数据在自己手里**。顺带开源出来，你想拿去开店、拿去改、拿去当 Compose 练习册，都行。

---

## 现在是什么状态

| 部分 | 状态 |
| --- | --- |
| Android 客户端（`app-client`） | 能跑。默认 **演示模式**：不连服务器，所有功能走内置演示后端，装完就能点 |
| Android 工作台（`app-merchant`） | 能跑。同一个演示模式；老板 / 店长 / 客服 / 财务 / 陪玩师五种身份都有 |
| 服务端（`server`） | **是真的**，不是 mock：Kotlin + Spring Boot 3.5 + PostgreSQL + Redis + Flyway |
| 真机验证 | Android 16（PLF110）上把下单 → 派单 → 接单 → 服务 → 提交 → 验收 → 评价整条链路跑过 |

> 一句话解释“演示模式”和“真后端”的关系：
> APK 里的演示后端（`core/.../data/DemoBackend.kt`）是照着 `server/` 的接口合同写的一份本地实现，返回字段一模一样。
> 上层那一百多个 `api.get/post` 调用一行没改，改的只是 `gradle.properties` 里的开关。

---

## 三步跑起来

**1. 装 App**

`dist/` 下有两个现成的 debug APK，装上就是演示模式：

- `XX电竞-客户端-debug.apk`
- `XX电竞工作台-debug.apk`

**2. 登录（演示模式）**

- 验证码固定 `123456`，点“获取验证码”会自动填进去。
- 客户端：默认就是 `demo@qq.com`，勾协议 → 登录 / 注册。
- 工作台：用 `owner@qq.com`（老板）或 `player1@qq.com`（陪玩师）等几条快捷账号；**随便填一个 QQ 邮箱第一次进工作台，也会直接给你“体验老板”身份**，方便把全功能都摸一遍。

| 邮箱 | 身份 | 能干嘛 |
| --- | --- | --- |
| `demo@qq.com` | 客户 | 逛、下单、支付、验收、评价、售后、钱包、聊天 |
| `owner@qq.com` | 老板 | 全部权限：派单、商品、财务、成员邀请、公告 |
| `manager@qq.com` | 店长 | 派单 + 商品 + 公告 |
| `service@qq.com` | 客服 | 派单、广播、处理售后 |
| `finance@qq.com` | 财务 | 财务总览、提现审核 |
| `player1@qq.com` / `player2@qq.com` | 陪玩师 | 接单大厅、我的订单、收益、提现 |

演示数据存在各自 App 的 SharedPreferences 里，杀进程还在。想重开一局：系统设置里清一下该 App 的存储，或者 `adb shell pm clear jclm.sjz.xx.client`。

**3. 想接真后端**

改 `gradle.properties` 三行，再按 [`server/README.md`](server/README.md) 把服务端跑起来：

```properties
xx.demoMode=false
xx.apiBaseUrl=http://YOUR_SERVER_IP:8080
xx.wsBaseUrl=ws://YOUR_SERVER_IP:8080/ws
```

然后重新 `assembleDebug`。手机真机记得用电脑的局域网 IP（`10.0.2.2` 只对模拟器有意义）。用 HTTPS 就往反代后面放，地址换成 `https://` 就行。

---

## 登录页为什么长这样

之前是“上面一块深色渐变色块 + 下面一张卡片”，中间一道齐刷刷的切线，像两张图硬拼的。现在改成：

- **一张渐变铺满整屏**：顶端深色 → 暖橙 / 墨绿 → 收到页面底色；品牌文字直接坐在渐变上，不再自带底板。
- 登录卡片是 Miuix 的玻璃面板（`glassPanel` + `layerBackdrop`），底下透出来的还是同一张渐变，所以不是“贴上去的一块”。
- 输入框统一用 Miuix `TextField`，浅色卡片上给了 `surfaceAlt` 底色，看得见边界；按钮、开关、卡片、顶栏也都走 Miuix。
- 底栏是 `GlassNavigationBar` 悬浮胶囊。**真模糊要 Android 13+**；低版本 `backdrop` 传 `null`，由库自己回退，不保证有一样的通透感。

布局上尽量照 [Miuix](https://github.com/compose-miuix-ui/miuix) 的路子来：能复用库组件就别自己造轮子，留白和圆角统一，别一个页面一个样。

---

## 能点出来的功能

**客户端**

- 首页：主推、公告、数据卡、游戏分段、分类、搜索、收藏
- 商品详情：规格、保底规则 / 补偿规则、评价
- 下单：确认页 → 模拟支付 / 钱包支付 → 订单时间线（每一步都有记录）
- 验收 / 驳回完成 / 评价 / 售后；与客服、陪玩师聊天（含图片）
- 钱包、模拟充值、账本；消息中心；隐私开关；注销账号
- 登录：QQ / Foxmail 邮箱 + 验证码，未注册自动建号，协议与 18 岁确认

**工作台**

- 仪表盘：今日成交额、待派单 / 待验收 / 服务中、近 7 天柱状图
- 订单：搜索筛选、广播抢单、指派陪玩师、客服处理售后、提交完成凭证
- 陪玩师视角：接单大厅、我的订单（开始服务、提交完成）、收益与提现
- 商品管理：上架、编辑、下架；保底类必填完成标准与补偿规则
- 财务：收入总览、订单分成流水、提现审核（通过 / 驳回自动退回）
- 成员邀请码（老板）、成员列表、公告管理、消息中心

**服务端**

- QQ 邮箱验证码（Redis TTL / 冷却 / 错误上限）、JWT 访问令牌 + Refresh Token 轮换（只存哈希）
- 订单状态机、整数分账本、陪玩师分成 60%（可配）、提现冻结与审核
- 图片上传（magic bytes 校验 + 签名 URL）、文件鉴权代理
- 原生 WebSocket 推送，REST 才是最终事实
- Flyway 自动建表 + 种子数据

---

## 目录结构

```text
.
├─ app-client/          # 客户端壳工程：Activity + BuildConfig + 图标
├─ app-merchant/        # 工作台壳工程
├─ core/                # 双端共用：主题、Miuix 组件封装、全部页面、API 客户端、模型
│  └─ .../core/data/
│     ├─ ApiClient.kt   # 对外唯一的数据入口，演示 / 真后端在这里分流
│     └─ DemoBackend.kt # 口袋服务器：认证、订单、派单、聊天、钱包……都在这
├─ server/              # 真服务端（独立 Gradle 工程）
├─ deploy/              # systemd 单元、docker-compose 参考
├─ scripts/             # 备份、API 冒烟/功能测试、SSH 小工具、图标生成
├─ docs/                # 验收记录、安全说明、服务器预检、截图
├─ dist/                # 预编译的演示版 APK
└─ gradle.properties    # ★ 演示开关和服务器地址，改这三行就够了
```

`gradle/libs.versions.toml` 里是统一版本目录；`server/` 是独立构建，所以有它自己的 `build.gradle.kts` 和 `settings.gradle.kts`，别找错。

---

## 演示后端是怎么“演”的

文件就一个：`core/src/main/java/jclm/sjz/xx/core/data/DemoBackend.kt`。它干的事很像把一台服务器塞进 App 的口袋：

- `ApiClient` 构造时若 `demoMode=true`，所有 `get/post/put/patch/delete` 直接进 `DemoBackend.handle()`，不发网络请求；
- 数据一整个 JSON，保存在 `SharedPreferences("xx_demo_<appKey>")`，重启还在；
- 登录、商品、订单状态机、派单、聊天、通知、钱包、账本、提现、公告、邀请码都有实现，字段和 `server/` 对齐；
- 每个路由组上面都标了对应的真实 Controller / Service，想对照着看真实现，翻注释就行；
- 演示环境没有 WebSocket（页面切回来自己刷新），支付 / 充值是模拟的，图片上传只认接口不存文件。

工作台和客户端各有一份独立的演示状态（两个 App 各玩各的），所以你在工作台里派的单不会跑到客户端里——这是故意的，省得你两边互相“串戏”。想看跨端联动，就接真后端。

**演示环境也有规矩**：库存、状态流转、权限、金额都用同一套校验，不是返回一堆万能成功的假 JSON。比如完成说明不填也不传图会被拦，客服账号看不了财务，这些在演示里同样成立。

---

## 自己构建

环境：Windows / macOS / Linux，JDK 21（Android 构建用 Android Studio 的 JBR 也行），Android SDK Platform 37.2，Gradle Wrapper 自带（9.6.0）。

```bash
# Android 双端（在项目根目录）
./gradlew :app-client:assembleDebug :app-merchant:assembleDebug

# 服务端（server 是独立工程）
./gradlew -p server bootJar
```

版本要点：

- AGP `9.5.3`、Kotlin `2.5.0`、Compose UI `1.13.0`、Material3 `1.5.0`、Activity Compose `1.13.1`、Coil `3.7.0`
- `compileSdk 37.2`（`minorApiLevel = 2`）/ `targetSdk 37` / `minSdk 24`
- Miuix `top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc06` + `miuix-glass-android:0.9.5-rc06`
- 服务端：Kotlin `2.4.20`、Spring Boot `3.5.16`、JDK 21

只换 SDK 位置的话，改 `local.properties`（不进仓库）。`gradle.properties` 里的三项：

```properties
xx.demoMode=true                          # true=演示，false=连真后端
xx.apiBaseUrl=http://10.0.2.2:8080        # 真机填电脑局域网 IP
xx.wsBaseUrl=ws://10.0.2.2:8080/ws
```

---

## 测试脚本

服务端起来之后，在项目根目录：

```bash
API_BASE=http://127.0.0.1:8080 python scripts/api_smoke_test.py
API_BASE=http://127.0.0.1:8080 python scripts/api_feature_test.py
```

冒烟脚本走完整条主链路；功能脚本盯角色越权、邀请码、商品 CRUD、上传、退款、隐私、提现这些边角。脚本会真的在库里写数据，**别对着生产库跑**。

SSH 小工具（`ssh_exec.py` / `ssh_put.py`）需要的 `SSH_HOST`、`SSH_USER`、`SSH_PASSWORD` 全走环境变量，仓库里一个真地址都没有。

---

## 已知没做 / 没验证

- 真实支付、真实打款、真实退款：没有。目前是模拟支付 + 钱包账本。
- T+7 定时结算、24 小时自动验收：配置项在，定时任务没写；当前“验收即结算”。
- 推送（FCM / 厂商 / APNs）：没接；有 WebSocket 在前台够用，后台靠切回来刷新。
- 真实 QQ 邮箱发信：本地验证用的是固定验证码；SMTP 配置位和发信代码在，没拿真授权码压过。
- 实名认证 / 人脸核验 / 内容审核：都是“上线后你自己安排的运营流程”，代码里只有 18 岁确认和协议勾选。
- 平板 / 折叠屏 / TalkBack / 动态深浅色：只验证了手机竖屏；客户端固定暖浅色、工作台固定深色。
- 演示模式里的“图片上传”不存图，所以订单凭证、头像这类图在演示里是空 URL（页面有占位）；接真后端就有。

---

## 常见问题

**连不上服务器？**
先确认手机和电脑在一个网段，`curl http://电脑IP:8080/actuator/health` 通不通；再确认 `xx.demoMode=false` 且重新构建了。别改完 properties 不重装就在那儿纳闷。

**验证码收不到？**
`APP_DEV_OTP_ENABLED=true` 时验证码固定 `123456`；改成 `false` 才走 SMTP，这时候要看授权码和 465 端口。

**演示数据怎么清？**
清 App 数据即可，或者命令行：`adb shell pm clear jclm.sjz.xx.client`、`adb shell pm clear jclm.sjz.xx.merchant`。

**为什么我改完账户密码不生效？**
`.env` 改完要重启 `xxesports`；APK 改完要重新 `assembleDebug`。老话说得好：重启解决一半问题。

**为什么玻璃底栏在旧手机上不够通透？**
底层模糊要 Android 13+，低版本是回退样式。这个问题归 Miuix 管，不赖本项目。

---

## 许可

MIT，见 [LICENSE](LICENSE)。“XX电竞”只是示例品牌，部署前不改名直接上线，也行，就是有点社死。

## 致谢

- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix)：本项目所有好看的地方基本都靠它（主题、组件、玻璃材质），其余是作者不断试出来的。
- Jetpack Compose、Spring Boot、PostgreSQL、Redis 以及所有被 `build.gradle.kts` 点名到的开源项目。
