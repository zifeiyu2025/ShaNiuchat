package com.shaniuchat.android.domain.markdown

/**
 * Markdown 文档模型。
 *
 * 只覆盖 LLM 实际会输出的 CommonMark + GFM 子集：标题、段落、列表（含任务项）、
 * 围栏代码块、引用、表格、分割线、公式块；行内覆盖粗体、斜体、删除线、行内代码、
 * 链接、引用角标、换行。
 *
 * 不引入第三方解析库的理由：解析对象是受控子集，自己实现才能精确处理流式场景——
 * 例如代码围栏尚未闭合时仍要按代码块渲染，而不是退化成段落。
 */
sealed interface MdBlock {

    data class Paragraph(val inlines: List<MdInline>) : MdBlock

    data class Heading(val level: Int, val inlines: List<MdInline>) : MdBlock

    /** 围栏代码块。[info] 为语言标识（可能为空） */
    data class CodeBlock(val info: String, val code: String) : MdBlock

    data class Quote(val blocks: List<MdBlock>) : MdBlock

    data class BulletList(val items: List<MdListItem>) : MdBlock

    data class OrderedList(val start: Int, val items: List<MdListItem>) : MdBlock

    data class Table(
        val header: List<List<MdInline>>,
        val aligns: List<MdAlign>,
        val rows: List<List<List<MdInline>>>,
    ) : MdBlock

    data class Math(val latex: String) : MdBlock

    data object Rule : MdBlock
}

/** 列表项。[task] 非空表示 GFM 任务项（true 已勾选） */
data class MdListItem(
    val blocks: List<MdBlock>,
    val task: Boolean? = null,
)

enum class MdAlign { Start, Center, End }

sealed interface MdInline {

    data class Text(val text: String) : MdInline

    data class Code(val text: String) : MdInline

    data class Link(val href: String, val label: List<MdInline>) : MdInline

    data class Strong(val children: List<MdInline>) : MdInline

    data class Emph(val children: List<MdInline>) : MdInline

    data class Deleted(val children: List<MdInline>) : MdInline

    /** 联网搜索引用角标，[index] 从 1 开始 */
    data class Citation(val index: Int) : MdInline

    data class Math(val latex: String) : MdInline

    data object Break : MdInline
}
