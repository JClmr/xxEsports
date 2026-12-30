# xx-esports

陪玩 / 护航点单系统。客户端在 Android 上下单，公司用工作台派单、安排陪玩师，后端是一个 Spring Boot 服务。只给一家店用，没做多商家。

## 仓库结构

```
app-client      客户端壳（Activity + 图标）
app-merchant    工作台壳
core            两边共用的页面、主题、组件、API 客户端和演示后端
server          Spring Boot 后端，独立 Gradle 工程
deploy          systemd 单元、docker-compose 参考
scripts         备份、接口测试、SSH 小工具、图标生成
docs            验收记录、安全说明、截图
dist            编好的 debug APK
```

## 装 APK 试一下

`dist/` 里有两个包：`XX电竞-客户端-debug.apk` 和 `XX电竞工作台-debug.apk`。

默认是演示模式。不连服务器也能点，数据存在手机本地，杀进程不丢。两个 App 各存各的。

验证码固定 `123456`，点“获取验证码”会自己填进去。勾上协议就能登录。

| 邮箱 | 身份 |
| --- | --- |
| demo@qq.com | 客户，余额 5000 元 |
| owner@qq.com | 老板 |
| manager@qq.com | 店长 |
| service@qq.com | 客服 |
| finance@qq.com | 财务 |
| player1@qq.com / player2@qq.com | 陪玩师 |

工作台第一次用任意 QQ 邮箱登录，会被当成老板。这是演示模式的逻辑，方便把界面看全。客户端用任意邮箱登录则是普通客户。

演示数据想重置，清应用数据就行：

```
adb shell pm clear jclm.sjz.xx.client
adb shell pm clear jclm.sjz.xx.merchant
```

## 接真服务端

改 `gradle.properties` 里的三项：

```properties
xx.demoMode=false
xx.apiBaseUrl=http://YOUR_SERVER_IP:8080
xx.wsBaseUrl=ws://YOUR_SERVER_IP:8080/ws
```

重新 `assembleDebug`。真机调试别用 `10.0.2.2`，那是模拟器的地址，填电脑的局域网 IP。

服务端怎么跑、怎么部署，看 [server/README.md](server/README.md)。

## 演示模式

代码在 `core/src/main/java/jclm/sjz/xx/core/data/DemoBackend.kt`。

`ApiClient` 构造时如果 `demoMode = true`，`requestRaw` 会直接把请求交给 `DemoBackend.handle()`，不发网络请求。上层页面用的还是同一套 `api.get/post`。

说明几点：

- `DemoBackend` 里的路由照 `server/` 的接口写，返回字段一致。路由旁边注释了对应的 Controller 或 Service。
- 数据是整个 JSON 存在 SharedPreferences 里（`xx_demo_<appKey>`）。
- 演示模式没有 WebSocket，页面切回来会重新拉数据。
- 支付、充值是模拟的，图片上传只返回一个文件 id，不落盘。
- 客户端和工作台的数据是分开的，不会互通。

真实接口都在 `server/`，没有省略。

## 界面

用了 [Miuix](https://github.com/compose-miuix-ui/miuix) 0.9.5-rc06。

- 登录页是一张从状态栏铺到底的渐变，客户端从深棕到橙再到米色，工作台从墨蓝到墨绿。玻璃卡片浮在上面，没有单独的头部色块。
- 底部导航是 `GlassNavigationBar`。系统低于 Android 13 时没有 backdrop 模糊，显示的是库的回退样式。
- 输入框、按钮、开关、卡片、顶栏在 `core/ui/Components.kt` 里统一封了一层，页面里直接调。

## 功能

客户端

- 首页：主推、公告、数据卡、游戏分类、搜索、收藏
- 商品详情、规格选择
- 下单、模拟支付、钱包支付
- 订单时间线、验收、驳回完成、评价、售后
- 聊天、消息中心、通知
- 钱包、模拟充值、账本
- 隐私开关、注销账号

工作台

- 仪表盘、近 7 天成交
- 订单：广播、指派、开始服务、提交完成、处理售后
- 陪玩师：接单大厅、我的订单、收益、提现
- 商品管理：上架、编辑、下架
- 财务总览、提现审核
- 邀请码、成员列表、公告

服务端

- QQ 邮箱验证码：Redis，10 分钟有效，60 秒冷却，5 次错误上限
- JWT，refresh token 轮换，刷新令牌只存哈希
- 订单状态机，整数分账本，分成比例可配
- 提现先冻结，审核通过后才改状态，驳回自动退回
- 图片上传：magic bytes 校验，HMAC 签名 URL
- 原生 WebSocket

## 构建

JDK 21，Android SDK Platform 37.2。compileSdk 37.2，targetSdk 37，minSdk 24。

```
./gradlew :app-client:assembleDebug :app-merchant:assembleDebug
./gradlew -p server bootJar
```

版本在 `gradle/libs.versions.toml` 里：AGP 9.5.3、Kotlin 2.5.0、Compose UI 1.13.0、Material3 1.5.0、Activity Compose 1.13.1、Coil 3.7.0、Miuix 0.9.5-rc06。服务端是 Kotlin 2.4.20 + Spring Boot 3.5.16。

## 测试脚本

```
API_BASE=http://127.0.0.1:8080 python scripts/api_smoke_test.py
API_BASE=http://127.0.0.1:8080 python scripts/api_feature_test.py
```

脚本会往库里写数据，别对着线上环境跑。

`ssh_exec.py` 和 `ssh_put.py` 的 host、user、password 从环境变量取，仓库里没有真实地址。

## 已知没做

- 真实支付、打款、退款。目前只有模拟支付和钱包账本。
- 24 小时自动验收、T+7 定时结算。现在验收即结算。
- 推送。只有 WebSocket，App 在后台就得等切回来刷新。
- 真实 QQ 邮箱发信。只测过固定验证码，SMTP 代码在，没拿真实授权码跑过。
- 实名认证、内容审核。
- 平板、折叠屏、TalkBack、动态深浅色。只验证了手机竖屏，客户端固定浅色，工作台固定深色。
- 图片上传的 UI 没逐张点过。

## 常见问题

验证码收不到：`APP_DEV_OTP_ENABLED=true` 时验证码固定 `123456`；改成 `false` 才走邮件，这时候检查 SMTP 授权码和 465 端口。

连不上服务端：先 `curl http://电脑IP:8080/actuator/health`，再确认 `gradle.properties` 里 `xx.demoMode=false`、地址对、手机和电脑在同一网络，改完重新构建。

底栏模糊不明显：Android 13 以下没有 backdrop。

## License

MIT，见 [LICENSE](LICENSE)。

## 致谢

- [miuix](https://github.com/compose-miuix-ui/miuix)
- Jetpack Compose、Spring Boot、PostgreSQL、Redis
