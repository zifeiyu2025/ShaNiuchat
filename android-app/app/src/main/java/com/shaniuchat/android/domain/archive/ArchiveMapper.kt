package com.shaniuchat.android.domain.archive

import com.shaniuchat.android.domain.model.AssistantMessage
import com.shaniuchat.android.domain.model.Message
import com.shaniuchat.android.domain.model.ReplyBlock
import com.shaniuchat.android.domain.model.ReplyStatus
import com.shaniuchat.android.domain.model.UserMessage
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * 归档格式与内部模型的双向转换。
 *
 * 内部模型的 id 是 UUID 字符串，归档里是会话内自增整数，
 * 因此导出时按创建顺序重新编号，导入时再映射回新的 UUID。
 */
object ArchiveMapper {

    const val ROLE_USER = "USER"
    const val ROLE_ASSISTANT = "ASSISTANT"
    const val STATUS_WIP = "WIP"
    const val STATUS_FINISHED = "FINISHED"
    const val STATUS_FAILED = "FAILED"
    const val STATUS_INCOMPLETE = "INCOMPLETE"
    const val STATUS_CONTENT_FILTER = "CONTENT_FILTER"
    const val STATUS_CONTEXT_LENGTH_EXCEUED = "CONTEXT_LENGTH_EXCEEDED"
    const val STATUS_TIMEOUT = "TIMEOUT"

    /** 会话内消息（导出用） */
    data class SessionMessages(
        val messages: List<ArchiveMessage>,
        /** 原始 id → 归档 id */
        val idMap: Map<String, Int>,
    )

    // ------------------------------------------------------------------ 导出

    /**
     * 导出时解析附件的 ZIP 条目名。
     *
     * 返回 null 表示该附件没有原件可导出（只保留元数据）。
     */
    fun interface ExportImagePath {
        fun resolve(file: com.shaniuchat.android.domain.model.FileAttachmentRef): String?
    }

    fun toArchiveMessages(
        messages: List<Message>,
        exportImage: ExportImagePath = ExportImagePath { null },
    ): SessionMessages {
        val ordered = orderByTree(messages)
        val idMap = HashMap<String, Int>()
        ordered.forEachIndexed { index, message -> idMap[message.id] = index + 1 }

        val archived = ordered.map { message ->
            val id = idMap.getValue(message.id)
            val parent = message.parentId?.let { idMap[it] }
            when (message) {
                is UserMessage -> ArchiveMessage(
                    id = id,
                    parent_id = parent,
                    role = ROLE_USER,
                    status = STATUS_FINISHED,
                    thinking_enabled = false,
                    search_enabled = false,
                    accumulated_token_usage = 0,
                    inserted_at = message.createdAt.toIso8601(),
                    fragments = userFragments(message, exportImage),
                )

                is AssistantMessage -> ArchiveMessage(
                    id = id,
                    parent_id = parent,
                    role = ROLE_ASSISTANT,
                    status = message.status.toArchiveStatus(),
                    thinking_enabled = message.thinking,
                    search_enabled = message.search,
                    accumulated_token_usage = message.usage?.outputTokens ?: 0,
                    inserted_at = message.createdAt.toIso8601(),
                    fragments = assistantFragments(message),
                )
            }
        }
        return SessionMessages(archived, idMap)
    }

    private fun userFragments(
        message: UserMessage,
        exportImage: ExportImagePath,
    ): List<ArchiveFragment> {
        val files = message.files.map { file ->
            FileEntry(
                id = file.id,
                file_name = file.name,
                file_size = file.size,
                token_usage = null,
                inserted_at = message.createdAt.toIso8601(),
                export_path = exportImage.resolve(file),
                is_image = file.isImage,
                width = null,
                height = null,
            )
        }
        return buildList {
            if (files.isNotEmpty()) add(ArchiveFragment.File(files))
            add(ArchiveFragment.Request(message.content))
        }
    }

    private fun assistantFragments(message: AssistantMessage): List<ArchiveFragment> {
        val out = mutableListOf<ArchiveFragment>()
        message.blocks.forEach { block ->
            when (block) {
                is ReplyBlock.Text ->
                    if (block.isTemplate) {
                        out += ArchiveFragment.TemplateResponse(block.text)
                    } else {
                        out += ArchiveFragment.Response(block.text)
                    }

                is ReplyBlock.Thinking -> out += ArchiveFragment.Think(
                    content = block.thinking,
                    elapsed_secs = block.endedAt?.let { ((it - block.startedAt) / 1000).toInt() },
                )

                is ReplyBlock.ServerToolUse -> {
                    val result = message.blocks
                        .filterIsInstance<ReplyBlock.WebSearchResult>()
                        .firstOrNull { it.toolUseId == block.id }
                    out += toolFragment(block, result, message)
                }

                is ReplyBlock.WebSearchResult,
                is ReplyBlock.WebFetchResult,
                -> Unit
            }
        }
        return out
    }

    private fun toolFragment(
        tool: ReplyBlock.ServerToolUse,
        searchResult: ReplyBlock.WebSearchResult?,
        message: AssistantMessage,
    ): ArchiveFragment {
        return when {
            tool.kind.contains("search") -> ArchiveFragment.ToolSearch(
                queries = listOfNotNull(tool.query),
                results = searchResult?.items.orEmpty().map { item ->
                    SearchResult(
                        url = item.url,
                        title = item.title,
                        snippet = item.snippet,
                        published_at = item.pageAge,
                        site_name = item.siteName,
                        site_icon = item.siteIcon,
                    )
                },
                status = if (searchResult == null) {
                    STATUS_WIP
                } else if (searchResult.errorCode != null) {
                    STATUS_FAILED
                } else {
                    STATUS_FINISHED
                },
            )

            tool.kind == "read_link" -> {
                val fetch = message.blocks
                    .filterIsInstance<ReplyBlock.WebFetchResult>()
                    .firstOrNull { it.toolUseId == tool.id }
                ArchiveFragment.ReadLink(
                    results = listOf(
                        ReadLinkResult(
                            url = fetch?.url ?: tool.url,
                            title = fetch?.title,
                            signature = fetch?.signature.orEmpty(),
                        ),
                    ),
                )
            }

            tool.pattern != null -> ArchiveFragment.ToolFind(
                status = STATUS_FINISHED,
                pattern = tool.pattern,
            )

            else -> ArchiveFragment.ToolOpen(
                status = STATUS_FINISHED,
                url = tool.url,
                title = null,
            )
        }
    }

    /** 消息树排序：保证父节点在子节点之前，无父节点的排在最前 */
    private fun orderByTree(messages: List<Message>): List<Message> {
        val byParent = messages.groupBy { it.parentId }
        val out = mutableListOf<Message>()
        val visited = HashSet<String>()

        fun walk(parentId: String?) {
            byParent[parentId].orEmpty().sortedBy { it.createdAt }.forEach { message ->
                if (!visited.add(message.id)) return@forEach
                out += message
                walk(message.id)
            }
        }

        walk(null)
        // 兜底：把父节点不在集合里的孤儿接在末尾
        messages.sortedBy { it.createdAt }.forEach { message ->
            if (visited.add(message.id)) out += message
        }
        return out
    }

    private fun ReplyStatus.toArchiveStatus(): String = when (this) {
        ReplyStatus.STREAMING -> STATUS_WIP
        ReplyStatus.DONE -> STATUS_FINISHED
        ReplyStatus.STOPPED -> STATUS_INCOMPLETE
        ReplyStatus.ERROR -> STATUS_FAILED
    }

    // ------------------------------------------------------------------ 导入

    /**
     * 归档消息 → 内部消息。
     *
     * [idMap] 记录归档 id → 新建的内部 id；父节点先于子节点转换。
     */
    fun fromArchiveMessages(
        archived: List<ArchiveMessage>,
        idMap: MutableMap<Int, String>,
        newId: () -> String,
        /**
         * 归档里的 `export_path` → 本地相对路径。
         *
         * 导入时图片原件会被写回应用私有目录，用它把附件重新接上。
         */
        localPaths: Map<String, String> = emptyMap(),
    ): List<Pair<ArchiveMessage, Message>> {
        val out = mutableListOf<Pair<ArchiveMessage, Message>>()
        val ordered = archived.sortedWith(compareBy({ it.parent_id ?: 0 }, { it.id }))
        ordered.forEach { item ->
            val internalId = newId()
            idMap[item.id] = internalId
            val parentId = item.parent_id?.let { idMap[it] }
            val message = when (item.role) {
                ROLE_USER -> UserMessage(
                    id = internalId,
                    parentId = parentId,
                    createdAt = item.inserted_at.toEpochMillis(),
                    content = item.fragments.filterIsInstance<ArchiveFragment.Request>()
                        .joinToString("\n") { it.content },
                    files = item.fragments.filterIsInstance<ArchiveFragment.File>()
                        .flatMap { it.files }
                        .map { file ->
                            com.shaniuchat.android.domain.model.FileAttachmentRef(
                                id = file.id,
                                name = file.file_name,
                                serverId = null,
                                isImage = file.is_image,
                                // 原件已由调用方落到本地，回填相对路径便于继续展示
                                localPath = localPaths[file.export_path],
                                size = file.file_size,
                            )
                        },
                )

                else -> AssistantMessage(
                    id = internalId,
                    parentId = parentId,
                    createdAt = item.inserted_at.toEpochMillis(),
                    model = "",
                    thinking = item.thinking_enabled,
                    search = item.search_enabled,
                    status = when (item.status) {
                        STATUS_WIP -> ReplyStatus.STREAMING
                        STATUS_FAILED -> ReplyStatus.ERROR
                        STATUS_INCOMPLETE,
                        STATUS_CONTENT_FILTER,
                        STATUS_CONTEXT_LENGTH_EXCEUED,
                        STATUS_TIMEOUT,
                        -> ReplyStatus.STOPPED
                        else -> ReplyStatus.DONE
                    },
                    blocks = item.fragments.toBlocks(),
                    stopReason = null,
                )
            }
            out += item to message
        }
        return out
    }

    private fun List<ArchiveFragment>.toBlocks(): List<ReplyBlock> {
        val blocks = mutableListOf<ReplyBlock>()
        this.forEach { fragment ->
            when (fragment) {
                is ArchiveFragment.Response ->
                    blocks += ReplyBlock.Text(fragment.content)

                is ArchiveFragment.TemplateResponse ->
                    blocks += ReplyBlock.Text(fragment.content, isTemplate = true)

                is ArchiveFragment.Think ->
                    blocks += ReplyBlock.Thinking(
                        thinking = fragment.content,
                        signature = null,
                        startedAt = 0L,
                        endedAt = fragment.elapsed_secs?.let { it * 1000L },
                    )

                is ArchiveFragment.ToolSearch -> {
                    val useId = "imported-search-${blocks.size}"
                    blocks += ReplyBlock.ServerToolUse(
                        id = useId,
                        kind = "search",
                        name = "web_search",
                        query = fragment.queries.firstOrNull(),
                    )
                    blocks += ReplyBlock.WebSearchResult(
                        toolUseId = useId,
                        kind = "web_search",
                        items = fragment.results.map { result ->
                            com.shaniuchat.android.domain.model.SearchItem(
                                url = result.url,
                                title = result.title,
                                snippet = result.snippet,
                                siteName = result.site_name,
                                siteIcon = result.site_icon,
                                pageAge = result.published_at,
                            )
                        },
                    )
                }

                is ArchiveFragment.ToolOpen ->
                    blocks += ReplyBlock.ServerToolUse(
                        id = "imported-open-${blocks.size}",
                        kind = "open_page",
                        name = "web_fetch",
                        url = fragment.url,
                    )

                is ArchiveFragment.ToolFind ->
                    blocks += ReplyBlock.ServerToolUse(
                        id = "imported-find-${blocks.size}",
                        kind = "find_in_page",
                        name = "web_fetch",
                        pattern = fragment.pattern,
                    )

                is ArchiveFragment.ReadLink ->
                    blocks += ReplyBlock.WebFetchResult(
                        toolUseId = "imported-link-${blocks.size}",
                        kind = "read_link",
                        url = fragment.results.firstOrNull()?.url,
                        title = fragment.results.firstOrNull()?.title,
                        signature = fragment.results.firstOrNull()?.signature,
                    )

                is ArchiveFragment.File,
                is ArchiveFragment.Request,
                -> Unit
            }
        }
        return blocks
    }
}

/** 毫秒 → UTC RFC 3339（`2026-11-28T02:33:23.270Z`） */
fun Long.toIso8601(): String {
    val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = this@toIso8601
    }
    return String.format(
        Locale.US,
        "%04d-%02d-%02dT%02d:%02d:%02d.%03dZ",
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
        calendar.get(Calendar.HOUR_OF_DAY),
        calendar.get(Calendar.MINUTE),
        calendar.get(Calendar.SECOND),
        calendar.get(Calendar.MILLISECOND),
    )
}

/** UTC RFC 3339 → 毫秒；解析不了返回 0 */
fun String.toEpochMillis(): Long {
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
    )
    for (pattern in patterns) {
        val format = java.text.SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        val parsed = runCatching { format.parse(this) }.getOrNull()
        if (parsed != null) return parsed.time
    }
    return 0L
}
