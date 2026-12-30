# 想改点啥？先看两眼

欢迎提 issue、提 PR，也欢迎直接 fork 改成自己的店。

## 先把项目跑起来

- 只看看界面：装 `dist/` 的演示包，或者 `./gradlew :app-client:assembleDebug` 自己编一个。
- 想接真后端：读 [`server/README.md`](server/README.md)，改 `gradle.properties` 的 `xx.demoMode` / `xx.apiBaseUrl` / `xx.wsBaseUrl`。
- 服务端构建：`./gradlew -p server bootJar`（`server/` 是独立 Gradle 工程）。

## 提交前的清单

1. 能编过：`:app-client:assembleDebug`、`:app-merchant:assembleDebug`（动了 server 就再加 `-p server bootJar`）。
2. 如果动了接口：`core/.../data/DemoBackend.kt` 和 `server/` 两边一起改，字段对齐，不然演示模式和真后端会各说各话。
3. 别把 `.env`、真实 IP、账号密码、Token 带进仓库。
4. 真机点一遍自己改的页面，别只看编译通过。

## 代码口味

- 界面能用 Miuix 的就别自己重造（`Card`、`TextField`、`Switch`、`Button`、`GlassNavigationBar`…），布局先参考 [Miuix 的组件和示例](https://github.com/compose-miuix-ui/miuix)。
- 颜色、圆角、间距统一走 `core/ui/Theme.kt` 和 `Components.kt`，别每个页面一套手写数值。
- 注释说人话：写“为什么这么干”，别写“初始化变量”。中文英文都行，别端着。
- 新增接口/换页面，顺手把 `docs/acceptance.md` 里能验证的那一行补上。
- 金额一律整数分，状态流转先在服务端校验；前端隐藏按钮不算权限控制。

## 提 issue 的时候带上

- 哪个端（客户端 / 工作台 / 服务端）、什么机型或系统版本；
- 演示模式还是真后端（`xx.demoMode` 是 true 还是 false）；
- 复现步骤 + 日志 / 截图，越具体越好；
- 如果只是“我觉得这个按钮丑”，也欢迎，直接说想改成啥样。

## 许可证

提交的代码默认按本仓库的 MIT 协议走。不改协议、不搞 CLA 那套，省事。
