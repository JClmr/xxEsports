# 参与开发

## 环境

- Android：Android Studio + JDK 21，SDK Platform 37.2
- 服务端：JDK 21
- 构建命令见根目录 README

## 提交前

- `./gradlew :app-client:assembleDebug :app-merchant:assembleDebug` 能过
- 改了 server 就跑 `./gradlew -p server bootJar`
- 改了接口，`core/.../data/DemoBackend.kt` 和 `server/` 要一起改，字段得对齐，不然演示和真后端对不上
- 不要提交 `.env`、真实 IP、token、账号密码
- 改动在真机上点一遍

## 代码习惯

- UI 能用 Miuix 就用 Miuix，颜色和尺寸放在 `core/ui/Theme.kt`、`Components.kt`
- 金额用整数分
- 权限判断放服务端
- 注释写清楚为什么这么写
- 改动大就更新 `docs/acceptance.md`

## Issue

说清楚：哪个端（客户端 / 工作台 / 服务端）、机型或系统版本、开没开演示模式、复现步骤、日志或截图。

## 许可证

提交的代码按 MIT 协议发布。
