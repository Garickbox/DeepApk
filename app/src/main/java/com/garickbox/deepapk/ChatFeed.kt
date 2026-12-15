package com.garickbox.deepapk

/**
 * Построение ленты чата (T1: вынесено из ChatScreen без смены поведения).
 * Чистая функция от списка сообщений и видимого сектора: user-пузыри, reasoning,
 * markdown-блоки, «генерация документа» и футеры сообщений.
 */
internal fun buildChatFeed(
    messages: List<Message>,
    safeStart: Int,
    safeEnd: Int,
    streaming: Boolean
): List<ChatFeedItem> = buildList {
    for (i in safeStart until safeEnd) {
        val msg = messages[i]
        if (msg.role == "user") {
            add(ChatFeedItem.UserBubble(i, msg))
        } else {
            if (msg.reasoning.isNotBlank()) add(ChatFeedItem.AssistantReasoning(i, msg))
            val stripped = WebToolsPolicy.stripWebTags(stripSubagentTags(stripTermuxTags(stripDocReportForMarkdown(msg.content)), ""), "")
            val docRep = extractDocReport(msg.content)
            if (msg.content.isBlank() && streaming && i == messages.size - 1) {
                add(ChatFeedItem.AssistantPending(i, msg))
            } else {
                if (stripped.isNotBlank()) {
                    val blocks = parseMarkdownBlocksCached(stripped)
                    blocks.forEachIndexed { bIdx, b ->
                        add(ChatFeedItem.AssistantBlock(i, msg, bIdx, b))
                    }
                }
                if (docRep != null && !docRep.isComplete) {
                    add(ChatFeedItem.AssistantBlock(i, msg, 9000, MdBlock.Paragraph("📄 Генерирую документ «${docRep.title}» (${msg.content.length} симв.)…")))
                }
            }
            if ((msg.content.isNotBlank() || msg.reasoning.isNotBlank()) && !(streaming && i == messages.size - 1)) {
                add(ChatFeedItem.AssistantFooter(i, msg))
            }
        }
    }
}
