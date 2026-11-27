# ShaNiuchat

基于 DeepSeek API 的原生 Android 聊天客户端。Kotlin + Jetpack Compose 自绘 UI，不使用 Material3 组件库。

本项目是 [chat-demo](https://github.com/)（React 18 Web 客户端，MIT）的 Android 原生重写实现，业务语义与其保持一致：流式对话、深度思考、联网搜索与引用、消息分支、附件上传、语音输入与朗读、会话归档导入导出。

## 技术栈

| 组件 | 版本 |
| --- | --- |
| Kotlin / Compose 编译器 | 2.0.21 |
| AGP | 8.7.3 |
| Gradle | 8.9 |
| Compose BOM | 2024.12.01 |
| compileSdk / targetSdk / minSdk | 36 / 36 / 24 |
| 网络 | OkHttp 4.12.0 + 自实现字节级 SSE 解析 |
| 存储 | Room 2.6.1 |
| DI | Hilt 2.52 (KSP) |

## 构建

```bash
./gradlew :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

CI（GitHub Actions）在每次 push 到 `main` 时执行 `assembleDebug` 与单元测试，并上传 APK 为构建产物。

## API Key

应用不内置任何密钥。首次启动后在设置页填入自己的 DeepSeek API Key，密钥经 Android Keystore（AES/GCM）加密后存于本地。

**切勿将含密钥的文件提交到本仓库。** 仓库的 `.gitignore` 已排除 `testAPI.txt`、`.env*`、`local.properties` 与所有 keystore 文件。

## 设计来源与合规声明

界面的颜色、字号、间距、圆角等设计变量译自 chat-demo 的 `theme.css`（`--dsw-*` 变量族），属功能性与事实性信息。

本项目**不包含**任何 DeepSeek 官方资源：不使用其名称与 Logo、不打包其应用图标、启动页品牌元素、Lottie 动画文件、字体或 native 二进制（`libWCDB.so`、`libliteavsdk.so` 等）。应用图标为自有素材。

`applicationId` 为 `com.shaniuchat.android`，与官方应用包名无关联。若需对外分发，请自行替换为自有品牌标识。

## 许可

MIT。见 [LICENSE](LICENSE)。原始 Web 实现版权归 DeepSeek 所有，其许可声明一并保留。
