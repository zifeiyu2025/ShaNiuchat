# 复刻官方 App 界面的方法

目标：让界面的结构、尺寸、配色、交互形态都与官方一致，而不是"看着差不多"。

官方 APK：`apk/DeepSeek_2.10.0_com.deepseek.chat.apk`（v2.10.0）
参考机：Redmi 2510DRK44C，1156×2510 @480dpi（1dp = 3px）

---

## 一、三层取数，缺一层就会失真

| 层 | 手段 | 能拿到什么 | 拿不到什么 |
|---|---|---|---|
| 设计常量 | craft-anything `android_resources_read` | `color/primary` = #426EFE、字符串全文、dimen | Compose 里内联的 dp/sp（编译成 float 常量，无符号） |
| 结构与尺寸 | `uiautomator dump` | 每个节点的 text、bounds、层级、可点击性 | 颜色、圆角、图标形状 |
| 渲染结果 | `screencap` + 逐点取色 | 真实渲染色、圆角视觉、阴影 | 精确 dp、层级关系 |

**必须三层互校**。只用截图会踩两个坑：

1. 截图的预览尺寸不是真实分辨率，按比例估算坐标会差几百像素。
2. 品牌色若在 Logo 渐变里，取色会被抗锯齿带偏——官方 `color/primary` 是 `#426EFE`，从鲸鱼 Logo 上取到的是 `#5A7AEA`。

---

## 二、每种交互形态都要单独实测

同一个 App 里，不同场景的菜单形态可能完全不同，**不能类推**。

已实测的两例：

| 场景 | 形态 |
|---|---|
| 设置页「语言 / 外观」 | 底部单选面板 + 确认按钮 |
| 侧边栏长按会话 | **锚定在项下方的浮动菜单**，右边缘与项右边缘对齐，带图标，背景比面板亮一层（#3C3C3D） |

如果只测了其中一个就套用到另一个，就会做错。这次就犯了这个错——先做了底部动作面板，实际官方是浮动菜单。

---

## 三、adb / uiautomator 操作清单

```bash
# 多设备时必须指定序列号
R="adb-6ed9856c-obBf4K._adb-tls-connect._tcp"      # 真机
E="emulator-5554"                                   # 模拟器

# UI 树（必须关掉 Git Bash 的路径转换，否则 /sdcard 被改写成 Windows 路径）
export MSYS_NO_PATHCONV=1
adb -s "$E" shell uiautomator dump /sdcard/ui.xml
adb -s "$E" pull /sdcard/ui.xml "D:/path/ui.xml"

# 从 UI 树取某元素的点击中心（唯一可靠的坐标来源）
# 长按：同点 swipe，时长 > 500ms
adb -s "$E" shell input swipe 300 464 300 464 1200
# 输入（仅 ASCII；中文用输入法或跳过）
adb -s "$E" shell input text "Test"
# 截屏
adb -s "$E" exec-out screencap -p > shot.png
# 日志
adb -s "$E" logcat -d -t 200 | grep -iE "FATAL|AndroidRuntime"
```

**铁律：任何 `input tap` 之前先 dump 取 bounds 中心。** 截图只用于判断样式，不用来量坐标。

---

## 四、Compose 特有的三个坑

1. **`Dialog` 是独立窗口**：`windowInsetsPadding(navigationBars)` 在 Dialog 内恒为 0，底部按钮会被手势条裁掉，需固定留白（48dp）。
2. **遮罩点击穿透**：全屏遮罩的 `clickable` 会接住面板自身空白处的点击，导致面板被意外关闭。面板本身必须 `clickable(indication = null) {}` 消费。
3. **Dialog 窗口复用**：同一位置从菜单 Dialog 切到输入 Dialog，新窗口可能不显示。稳妥做法是先关闭、延迟一拍再打开，或改为同一 Window 内的覆盖层。

---

## 五、配色基线（官方实测）

| 元素 | 深色 | 浅色 | 来源 |
|---|---|---|---|
| 品牌主色 | #507BF2 | #426EFE | 资源表 `color/primary` |
| 主页面背景 | #1E1E1E | #F8F8F8 | 截图取色 |
| 卡片 / 搜索框 | #292929 | #FFFFFF | 截图取色 |
| 侧边栏背景 | #0F0F0F | — | 截图取色（比主页面更暗一层） |
| 浮动菜单 | #3C3C3D | #FFFFFF | 截图取色 |
| 主文字 | #F8F8F8 | #0F0F0F | 截图 + 资源 `call_notification_label_primary` |
| 次要文字 / 分组标题 / 右侧值 | #8E9094 | #8E9094 | 截图取色 |
| 启动屏背景 | #0F0F0F | #FFFFFF | 资源表 `splashscreenBackground` |

注意：官方 **App** 用纯中性灰阶（#1E1E1E / #292929），而官方 **Web**（chat-demo 的 dsw token）是带蓝调的 #151517 / #2C2C2E。两者不是同一套，以 App 实测为准。

### 对话流专用色值（真机 1156x2510 @480dpi 实测）

| 元素 | 深色 | 浅色 |
|---|---|---|
| 对话页底 / 侧边栏底 | `#0F0F0F` | `#FFFFFF` |
| 设置页底 | `#1E1E1E` | `#F8F8F8` |
| 设置页卡片 | `#292929` | `#FFFFFF` |
| 输入卡片 | `#242424` | `#FFFFFF` |
| 代码块容器（banner 同色） | `#1E1E1E` | `#F5F5F5` |
| 代码块 banner 分隔线 | `#2D2D2D` 1dp | 同理 |
| 对话正文 | `#E1E2EB`（带蓝调）16sp/行高 26sp | `#111111` |
| 设置页主文字 | `#F8F8F8` | `#111111` |
| 次要文字 | `#8E9094` | `#8E9094` |
| 深色强调（图标 / 胶囊文字） | `#7298F7` | `#426EFE` |
| 胶囊常态底 / 激活底 | `#2A3141` / `#3D4B70` | 浅蓝系 |

补充说明：资源表 `color/primary` = `#426EFE`(浅) / `#507BF2`(深)，但**渲染时**深色强调是 `#7298F7`；截图取色受 Logo 渐变与抗锯齿影响时不可信，优先取资源表 + 实测互校。

---

## 六、图标必须从 APK 提取，不要手绘

手绘无法还原官方的笔形、图钉角度、线条粗细，最终会被一眼看出不是官方。官方图标就在 `res/drawable` 里。

资源名会被混淆成 `res/hv.xml` 这类短名，需要两步定位：

```bash
APK=apk/DeepSeek_2.10.0_com.deepseek.chat.apk
AAPT2=D:/Android/Sdk/build-tools/36.0.0/aapt2.exe

# 1. 按语义名找到资源，再拿到它指向的真实文件
"$AAPT2" dump resources "$APK" | grep -A1 "drawable/ic_edit_outline_20$" \
  | grep -oE "res/[A-Za-z0-9_./-]+\.xml"      # → res/hv.xml

# 2. 解码出矢量路径
"$AAPT2" dump xmltree "$APK" --file res/hv.xml \
  | grep -E "viewport|pathData"
```

拿到 `pathData` 与 `viewport` 后直接构建 Compose 向量，不做任何重绘：

```kotlin
ImageVector.Builder(name, size.dp, size.dp, viewportWidth = size, viewportHeight = size)
    .addPath(pathData = addPathNodes(pathDataString), fill = SolidColor(Color.Black))
    .build()
```

已提取并封装在 `design/icon/OfficialIcons.kt`：

| Compose 名称 | APK 资源 | 文件 |
|---|---|---|
| `OfficialIcons.Edit` | `ic_edit_outline_20` | res/hv.xml |
| `OfficialIcons.Pin` | `ic_pin_outline_20` | res/B1.xml |
| `OfficialIcons.Unpin` | `ic_unpin_outline_20` | res/nd.xml |
| `OfficialIcons.Trash` | `ic_trash_outline_20` | res/S0.xml |
| `OfficialIcons.Checklist` | `ic_checklist_outline_24` | res/Tf.xml |

使用 `Image(rememberVectorPainter(...), colorFilter = ColorFilter.tint(color))` 上色，这样同一份路径可跟随明暗主题。

---

## 七、尺寸基线（截图量取，density 480）
| 元素 | 值 |
|---|---|
| 侧边栏宽度 | 300dp（实测 299dp） |
| 设置页卡片圆角 | 12dp |
| 设置页卡片左右边距 | 14dp |
| 设置/菜单行高 | 44–56dp |
| 顶部栏高度 | 56dp，标题居中 17sp |
| 搜索框 | 高 38dp，胶囊圆角 |
| 会话项行高 | 44dp |
| 分组标题 | 13sp，#8E9094，左缩进 20dp |

---

## 八、文案

`docs/official-strings.zh-CN.json` 是从 `resources.arsc` 导出的官方中文文案基线，键名与 APK 资源键一致。新写界面时优先查表，不要自己编。
