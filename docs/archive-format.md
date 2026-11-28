# 归档格式（deepseek_data-*.zip）

本文档描述本应用导出的会话归档结构。它与官方 DeepSeek App / chat-demo 的
`export_format_version = 3` 一致，因此导出的文件既能被本应用导入，也能被
chat-demo 与官方读取。

代码位置：
- `domain/archive/ArchiveFormat.kt` —— schema 定义
- `domain/archive/ArchiveMapper.kt` —— 内部模型 ↔ 归档模型双向映射
- `data/archive/ArchiveIo.kt` —— ZIP 读写与校验
- `data/repo/ArchiveRepository.kt` —— 与 Room 的对接

## 产物结构

```
manifest.json                       第一个条目，声明格式版本
chat_sessions/{session_id}.json     每个会话一个文件
chat_session_index.json             会话索引（位于全部会话 JSON 之后、图片之前）
chat_sessions/{id}_files/…          图片原件
```

条目顺序固定：**manifest → 全部会话 JSON → index → 图片**。

### manifest.json

```json
{ "export_format_version": 3 }
```

首个条目必须是 manifest，否则视为无法识别的归档（`UNRECOGNIZED`）。
版本号大于 3 视为「更新的版本」，不等于 3 视为「版本不匹配」。

### chat_sessions/{id}.json

```json
{
  "id": "会话 id",
  "title": "标题或 null",
  "pinned": false,
  "current_message_id": 12,
  "inserted_at": "2026-11-28T00:04:51.867Z",
  "updated_at": "2026-11-28T00:05:32.363Z",
  "messages": [ … ]
}
```

- `current_message_id`：**用户当前停留的消息**（会话内自增 id），
  导入时据此回填每个祖先节点的 `selectedChildId`，从而还原分支选择。
- 时间统一 UTC RFC 3339（Z 结尾、毫秒精度）。

### 消息

```json
{
  "id": 1,
  "parent_id": null,
  "role": "USER",
  "status": "FINISHED",
  "thinking_enabled": false,
  "search_enabled": false,
  "accumulated_token_usage": 0,
  "inserted_at": "2026-11-28T00:04:51.867Z",
  "fragments": [ { "type": "REQUEST", "content": "你好" } ]
}
```

- `id` 是**会话内自增整数**，`parent_id` 为 null 表示该会话的第一条。
  消息树靠 `parent_id` 表达分支（同一提问下的多个回答是兄弟节点）。
- `role`：`USER` / `ASSISTANT`。
- `status`：`WIP` / `FINISHED` / `CONTENT_FILTER` / `FAILED` / `INCOMPLETE` /
  `CONTEXT_LENGTH_EXCEEDED` / `TIMEOUT`。

### 片段（fragments）

判别字段是 `type`，与官方一致。

| type | 字段 | 对应内部模型 |
|---|---|---|
| `REQUEST` | `content` | 用户提问正文 |
| `RESPONSE` | `content` | 模型回答（引用标记已剥除） |
| `THINK` | `content`, `elapsed_secs` | 思考内容与耗时 |
| `TEMPLATE_RESPONSE` | `content` | 服务端模板提示，不进入上下文 |
| `FILE` | `files[]` | 附件元数据（图片原件走 ZIP 条目） |
| `TOOL_SEARCH` | `queries[]`, `results[]`, `status` | 搜索片段 |
| `TOOL_OPEN` | `status`, `url`, `title` | 打开页面 |
| `TOOL_FIND` | `status`, `pattern` | 页面内查找 |
| `READ_LINK` | `results[]` | 阅读链接结果 |

### 图片本体

图片附件的原件按官方约定写在会话自己的目录下：

```
chat_sessions/{会话 id}_files/{附件 id}_{原始文件名}
```

文件名里的路径分隔符（`/` 与 `\`）映射为 `_`，空值、`.`、`..` 映射为 `unnamed`。
`FILE` 片段里的 `export_path` 指向这个条目名，导入时据此把原件写回应用私有目录。

条目顺序固定为 **manifest → 全部会话 JSON → index → 图片**（图片在最后），
官方与 chat-demo 的读取端都依赖这个顺序。

非图片附件（PDF / Word / PPT 等）**只导出元数据**，不导出原件 ——
本应用的归档格式与官方一致，官方同样只保留图片本体。

导入后的图片会参与后续对话：`serverId` 是服务端概念，换端点即失效，
所以本地有原件的附件会在构造请求前**重新上传**换取 `file_id`，
并把新的 `serverId` 写回数据库避免重复上传；本地没有原件的附件只展示、不进请求。

## 内部模型 ↔ 归档的差异

内部模型的 id 是 UUID 字符串，归档里是会话内自增整数，因此：

- **导出**：按消息树顺序（父节点在前）重新编号。
- **导入**：重新生成 UUID，并维护「归档 id → 内部 id」映射，
  `parent_id` 通过映射转成新的内部 id。

导入时若某个父节点的 `selectedChildId` 没有被 `current_message_id` 的链覆盖，
取它**第一个子节点**作为默认，否则导入后消息树只剩根节点、看不到后续回复。

导入对同 id 会话采用**覆盖**而非新建，重复导入同一份归档是幂等的。

## 实现注意

- kotlinx.serialization 的 `explicitNulls = false` 会省略 `parent_id` 这类可空字段，
  而官方 schema 要求它们**显式为 null** —— 归档用的 `Json` 必须保持 `explicitNulls = true`。
- 解包/打包用 `java.util.zip`，条目名与 JSON 都必须是 UTF-8。
- 附件原件在应用私有目录里用**相对 `filesDir` 的路径**记录（`attachments/xxx.png`），
  这样应用数据整体搬迁后路径依然有效。
- 补传（重新上传）必须在 IO 线程执行 —— 主线程调网络会抛
  `NetworkOnMainThreadException`。
