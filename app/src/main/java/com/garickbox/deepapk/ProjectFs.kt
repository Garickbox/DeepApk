package com.garickbox.deepapk

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import kotlin.coroutines.cancellation.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

sealed class FsReadOp {
    data class Tree(val path: String) : FsReadOp()
    data class Grep(val pattern: String, val path: String) : FsReadOp()
    data class Read(val path: String, val start: Int, val end: Int) : FsReadOp()
    data class Map(val path: String = "") : FsReadOp()
}

sealed class FsWriteOp {
    abstract val path: String
    data class Patch(override val path: String, val replacements: List<Pair<String, String>>) : FsWriteOp()
    data class Write(override val path: String, val content: String) : FsWriteOp()
}

data class FsApplyResult(
    val ok: Boolean,
    val message: String,
    val modifiedFiles: List<String> = emptyList(),
    val backupId: String = ""
)

private data class DocEntry(
    val docId: String,
    val name: String,
    val isDir: Boolean,
    val size: Long
)

object ProjectFs {
    private const val PREF = "deepapk_project_fs"
    private const val KEY_URI = "tree_uri"
    private const val KEY_LABEL = "tree_label"
    private const val KEY_ENABLED = "auto_enabled"
    private const val KEY_AUTO_TERMUX = "auto_termux"

    private val IGNORED_DIRS = setOf(".git", ".gradle", "build", ".idea", "apk", "node_modules", "__pycache__", ".cxx", ".ocr")
    private val BINARY_EXTS = setOf(
        "png", "jpg", "jpeg", "webp", "gif", "ico", "jar", "apk", "aab",
        "so", "dex", "class", "zip", "ttf", "otf", "pdf", "docx", "xlsx", "pptx"
    )

    fun saveTree(ctx: Context, uri: Uri): String {
        val rootId = DocumentsContract.getTreeDocumentId(uri)
        val label = rootId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Проект" }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(KEY_URI, uri.toString())
            .putString(KEY_LABEL, label)
            .putBoolean(KEY_ENABLED, true)
            .apply()
        return label
    }

    fun clearTree(ctx: Context) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .remove(KEY_URI)
            .remove(KEY_LABEL)
            .putBoolean(KEY_ENABLED, false)
            .apply()
    }

    fun setEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun isEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun setAutoTermux(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_AUTO_TERMUX, enabled)
            .apply()
    }

    fun isAutoTermux(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_TERMUX, true)

    fun getLabel(ctx: Context): String =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_LABEL, "").orEmpty()

    fun getTreeUri(ctx: Context): Uri? {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_URI, null) ?: return null
        val uri = Uri.parse(raw)
        val hasPerm = ctx.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
        return if (hasPerm) uri else null
    }

    fun isReady(ctx: Context): Boolean = getTreeUri(ctx) != null

    fun termuxAddendum(): String =
        "TERMUX-АВТОЗАПУСК: можно выполнять команды самому без подтверждения (до 2 за ход, до 10 шагов подряд): " +
        "СТРОГО парный <termux_run>КОМАНДА</termux_run> (без cmd-атрибута, без бэктиков; лимит 4000 симв., длинные команды должны печатать прогресс — stallTimeout 120с). Вывод и exit-код вернутся автоматически."

    fun systemPromptAddendum(ctx: Context, autoTermux: Boolean = false): String {
        val label = getLabel(ctx).ifBlank { "Проект" }
        val base = "ДОСТУП К ПРОЕКТУ (SAF, папка «$label»): подключены реальные исходники.\n" +
            "Не гадай и не гоняй чтение в Termux — сразу выводи до 4 тегов за ход (пути реальные из fs_tree/fs_grep):\n" +
            "- <fs_tree/> или <fs_tree path=\"РЕАЛЬНАЯ_ПАПКА\"/>\n" +
            "- <fs_map/> или <fs_map path=\"РЕАЛЬНАЯ_ПАПКА\"/> (карта классов/функций с номерами строк)\n" +
            "- <fs_grep pattern=\"ТЕКСТ\" path=\"РЕАЛЬНАЯ_ПАПКА\"/>\n" +
            "- <fs_read path=\"РЕАЛЬНЫЙ_ФАЙЛ\" start=\"1\" end=\"180\"/>\n" +
            "Правка в SAF применяется МГНОВЕННО (без кнопки ОК), а статус вернётся тебе в следующий ход:\n" +
            "<fs_patch path=\"РЕАЛЬНЫЙ_ФАЙЛ\"><old>ТОЧНЫЙ_ФРАГМЕНТ</old><new>НОВЫЙ_КОД</new></fs_patch> или <fs_write path=\"РЕАЛЬНЫЙ_ФАЙЛ\">КОД</fs_write>.\n" +
            "🤖 СУБАГЕНТЫ (до 3 параллельно, read-only SAF): <subagent name=\"scout\" role=\"scout\">ЗАДАЧА</subagent>.\n" +
            "📋 ТРЕКЕР ЗАДАЧ (для многошаговой работы): выведи план <task_plan>шаг 1\nшаг 2</task_plan> и отмечай выполненное тегом <task_done:1/> — прогресс будет виден пользователю в панели.\n" +
            "📚 КНИГИ/OCR: при вопросе про книгу/PDF сначала проверь \".ocr\" через <fs_tree path=\".ocr\"/> и <fs_grep pattern=\"СЛОВО\" path=\".ocr\"/> (внутри _name.txt и page_NNNNN.md)."
        return if (autoTermux) base + "\n" + termuxAddendum() else base
    }

    internal fun sanitizeRelPath(raw: String): String? {
        val clean = raw.trim().replace('\\', '/').trimStart('/')
        if (clean.isBlank()) return ""
        val segs = clean.split('/').filter { it.isNotBlank() && it != "." }
        if (segs.any { it == ".." || it.contains('\u0000') }) return null
        return segs.joinToString("/")
    }

    private fun listChildren(ctx: Context, treeUri: Uri, parentDocId: String): List<DocEntry> {
        val out = mutableListOf<DocEntry>()
        val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val proj = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        try {
            ctx.contentResolver.query(childUri, proj, null, null, null)?.use { c ->
                val iId = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val iName = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val iMime = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val iSize = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (c.moveToNext()) {
                    val id = if (iId >= 0) c.getString(iId).orEmpty() else continue
                    val name = if (iName >= 0) c.getString(iName).orEmpty() else continue
                    val mime = if (iMime >= 0) c.getString(iMime).orEmpty() else ""
                    val size = if (iSize >= 0 && !c.isNull(iSize)) c.getLong(iSize) else 0L
                    out.add(DocEntry(id, name, mime == DocumentsContract.Document.MIME_TYPE_DIR, size))
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (se: SecurityException) {
            Log.e("DeepApk", "listChildren($parentDocId) SecurityException", se)
        } catch (te: Throwable) {
            Log.e("DeepApk", "listChildren($parentDocId) failed: ${te.javaClass.simpleName}: ${te.message}", te)
        }
        return out.sortedWith(compareBy<DocEntry> { !it.isDir }.thenBy { it.name.lowercase() })
    }

    private fun findDoc(ctx: Context, treeUri: Uri, relPath: String): DocEntry? {
        val clean = sanitizeRelPath(relPath) ?: return null
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        if (clean.isEmpty()) return DocEntry(rootId, getLabel(ctx), true, 0L)
        var curId = rootId
        var found: DocEntry? = null
        for (seg in clean.split('/')) {
            val children = listChildren(ctx, treeUri, curId)
            val match = children.firstOrNull { it.name == seg }
                ?: children.firstOrNull { it.name.equals(seg, ignoreCase = true) }
                ?: return null
            found = match
            curId = match.docId
        }
        return found
    }

    private fun ensureFileDoc(ctx: Context, treeUri: Uri, relPath: String): Pair<DocEntry, Boolean>? {
        val existing = findDoc(ctx, treeUri, relPath)
        if (existing != null) return if (existing.isDir) null else (existing to true)
        val clean = sanitizeRelPath(relPath)?.takeIf { it.isNotEmpty() } ?: return null
        val segs = clean.split('/')
        var curId = DocumentsContract.getTreeDocumentId(treeUri)
        for (idx in 0 until segs.lastIndex) {
            val dirName = segs[idx]
            val children = listChildren(ctx, treeUri, curId)
            val next = children.firstOrNull { it.isDir && it.name == dirName }
            curId = if (next != null) {
                next.docId
            } else {
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, curId)
                val created = DocumentsContract.createDocument(
                    ctx.contentResolver,
                    parentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    dirName
                ) ?: return null
                DocumentsContract.getDocumentId(created)
            }
        }
        val fileName = segs.last()
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, curId)
        val createdFile = DocumentsContract.createDocument(ctx.contentResolver, parentUri, "text/plain", fileName)
            ?: return null
        return DocEntry(DocumentsContract.getDocumentId(createdFile), fileName, false, 0L) to false
    }

    private fun readBytesDoc(ctx: Context, treeUri: Uri, docId: String): ByteArray? {
        val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        return try {
            ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (ce: CancellationException) {
            throw ce
        } catch (se: SecurityException) {
            Log.e("DeepApk", "readBytesDoc($docId) SecurityException", se)
            null
        } catch (te: Throwable) {
            Log.e("DeepApk", "readBytesDoc($docId) failed: ${te.javaClass.simpleName}: ${te.message}", te)
            null
        }
    }

    private fun writeBytesDoc(ctx: Context, treeUri: Uri, docId: String, bytes: ByteArray): Boolean {
        val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        val os = try {
            ctx.contentResolver.openOutputStream(uri, "wt")
        } catch (ce1: CancellationException) {
            throw ce1
        } catch (e1: Exception) {
            try {
                ctx.contentResolver.openOutputStream(uri, "w")
            } catch (ce2: CancellationException) {
                throw ce2
            } catch (e2: Exception) {
                Log.e("DeepApk", "writeBytesDoc($docId) both modes failed: wt=${e1.message}, w=${e2.message}")
                null
            }
        } ?: return false
        os.use { it.write(bytes); it.flush() }
        return true
    }

    internal fun isTextFile(name: String, size: Long): Boolean {
        if (size > 350_000L) return false
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext !in BINARY_EXTS
    }

    fun listTree(ctx: Context, relPath: String = "", maxEntries: Int = 180): String {
        val treeUri = getTreeUri(ctx) ?: return "[SAF: папка проекта не подключена]"
        val start = findDoc(ctx, treeUri, relPath) ?: return "[SAF: путь не найден: $relPath]"
        if (!start.isDir) return "${sanitizeRelPath(relPath)} (${start.size} B)"
        val out = mutableListOf<String>()
        val basePrefix = sanitizeRelPath(relPath).orEmpty()

        fun walk(docId: String, prefix: String) {
            if (out.size >= maxEntries) return
            for (c in listChildren(ctx, treeUri, docId)) {
                if (out.size >= maxEntries) return
                if (c.isDir && c.name in IGNORED_DIRS) continue
                val full = if (prefix.isEmpty()) c.name else "$prefix/${c.name}"
                if (c.isDir) {
                    out.add("$full/")
                    walk(c.docId, full)
                } else {
                    out.add("$full (${c.size} B)")
                }
            }
        }
        walk(start.docId, basePrefix)
        if (out.isEmpty()) return "[Пусто]"
        val suffix = if (out.size >= maxEntries) "\n... [показано первых $maxEntries элементов]" else ""
        return out.joinToString("\n") + suffix
    }

    fun grepProject(ctx: Context, pattern: String, relPath: String = "", maxHits: Int = 45): String {
        val treeUri = getTreeUri(ctx) ?: return "[SAF: папка проекта не подключена]"
        if (pattern.isBlank()) return "[SAF: пустой шаблон поиска]"
        val start = findDoc(ctx, treeUri, relPath) ?: return "[SAF: путь не найден: $relPath]"
        val rx = try { Regex(pattern) } catch (_: Exception) { null }
        val hits = mutableListOf<String>()
        val basePrefix = sanitizeRelPath(relPath).orEmpty()

        fun scanFile(docId: String, fullPath: String, name: String, size: Long) {
            if (hits.size >= maxHits || !isTextFile(name, size)) return
            val bytes = try { readBytesDoc(ctx, treeUri, docId) } catch (ce: CancellationException) {
                throw ce
            } catch (se: SecurityException) {
                Log.e("DeepApk", "grep read $fullPath SecurityException", se); null
            } catch (te: Throwable) {
                Log.e("DeepApk", "grep read $fullPath failed: ${te.javaClass.simpleName}: ${te.message}", te); null
            } ?: return
            val lines = String(bytes, Charsets.UTF_8).replace("\r\n", "\n").split('\n')
            for ((idx, line) in lines.withIndex()) {
                if (hits.size >= maxHits) break
                val matched = rx?.containsMatchIn(line) ?: line.contains(pattern, ignoreCase = true)
                if (matched) {
                    hits.add("$fullPath:${idx + 1}: ${line.trimEnd().take(180)}")
                }
            }
        }

        if (!start.isDir) {
            scanFile(start.docId, basePrefix, start.name, start.size)
        } else {
            fun walk(docId: String, prefix: String) {
                if (hits.size >= maxHits) return
                for (c in listChildren(ctx, treeUri, docId)) {
                    if (hits.size >= maxHits) break
                    if (c.isDir && c.name in IGNORED_DIRS) continue
                    val full = if (prefix.isEmpty()) c.name else "$prefix/${c.name}"
                    if (c.isDir) walk(c.docId, full) else scanFile(c.docId, full, c.name, c.size)
                }
            }
            walk(start.docId, basePrefix)
        }
        if (hits.isEmpty()) return "[Совпадений не найдено для: $pattern]"
        val suffix = if (hits.size >= maxHits) "\n... [показано первых $maxHits совпадений]" else ""
        return hits.joinToString("\n") + suffix
    }

    fun readRawContent(ctx: Context, relPath: String): String? {
        val treeUri = getTreeUri(ctx) ?: return null
        val entry = findDoc(ctx, treeUri, relPath) ?: return null
        if (entry.isDir) return null
        if (!isTextFile(entry.name, entry.size)) return null
        val bytes = readBytesDoc(ctx, treeUri, entry.docId) ?: return null
        return String(bytes, Charsets.UTF_8).replace("\r\n", "\n")
    }

    fun writeRelFile(ctx: Context, relPath: String, text: String): Boolean {
        val treeUri = getTreeUri(ctx) ?: return false
        return try {
            val (doc, _) = ensureFileDoc(ctx, treeUri, relPath) ?: return false
            writeBytesDoc(ctx, treeUri, doc.docId, text.toByteArray(Charsets.UTF_8))
        } catch (ce: CancellationException) { throw ce }
        catch (te: Throwable) {
            Log.e("DeepApk", "writeRelFile($relPath): ${te.javaClass.simpleName}: ${te.message}", te)
            false
        }
    }

    fun readRelFile(ctx: Context, relPath: String): String? {
        val treeUri = getTreeUri(ctx) ?: return null
        return try {
            val doc = findDoc(ctx, treeUri, relPath) ?: return null
            if (doc.isDir) return null
            val bytes = readBytesDoc(ctx, treeUri, doc.docId) ?: return null
            String(bytes, Charsets.UTF_8)
        } catch (ce: CancellationException) { throw ce }
        catch (_: Throwable) { null }
    }

    fun deleteRelPath(ctx: Context, relPath: String): Boolean {
        val treeUri = getTreeUri(ctx) ?: return false
        return try {
            val doc = findDoc(ctx, treeUri, relPath) ?: return false
            val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, doc.docId)
            DocumentsContract.deleteDocument(ctx.contentResolver, uri)
        } catch (ce: CancellationException) { throw ce }
        catch (te: Throwable) {
            Log.e("DeepApk", "deleteRelPath($relPath): ${te.javaClass.simpleName}", te)
            false
        }
    }

    fun listRelChildren(ctx: Context, relPath: String): List<Triple<String, Boolean, Long>> {
        val treeUri = getTreeUri(ctx) ?: return emptyList()
        return try {
            val doc = findDoc(ctx, treeUri, relPath) ?: return emptyList()
            if (!doc.isDir) return emptyList()
            listChildren(ctx, treeUri, doc.docId).map { Triple(it.name, it.isDir, it.size) }
        } catch (ce: CancellationException) { throw ce }
        catch (_: Throwable) { emptyList() }
    }

    fun readFileLines(ctx: Context, relPath: String, start: Int = 1, end: Int = 150): String {
        val treeUri = getTreeUri(ctx) ?: return "[SAF: папка проекта не подключена]"
        val entry = findDoc(ctx, treeUri, relPath) ?: return "[SAF: файл не найден: $relPath]"
        if (entry.isDir) return listTree(ctx, relPath)
        if (!isTextFile(entry.name, entry.size)) return "[SAF: бинарный или слишком большой файл: $relPath (${entry.size} B)]"
        val bytes = try { readBytesDoc(ctx, treeUri, entry.docId) } catch (ce: CancellationException) {
            throw ce
        } catch (se: SecurityException) {
            Log.e("DeepApk", "readFileLines($relPath) SecurityException", se); null
        } catch (te: Throwable) {
            Log.e("DeepApk", "readFileLines($relPath) failed: ${te.javaClass.simpleName}: ${te.message}", te); null
        } ?: return "[SAF: ошибка чтения $relPath]"
        val lines = String(bytes, Charsets.UTF_8).replace("\r\n", "\n").split('\n')
        if (lines.isEmpty()) return "[Пустой файл: $relPath]"
        val s = start.coerceIn(1, lines.size)
        val e = end.coerceIn(s, (s + 179).coerceAtMost(lines.size))
        val sb = StringBuilder("=== $relPath ($s..$e из ${lines.size}) ===\n")
        for (i in s..e) {
            sb.append(i).append(": ").append(lines[i - 1]).append('\n')
        }
        return sb.toString().trimEnd()
    }

    internal fun parseAttrs(attrStr: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val rx = Regex("""(\w+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")
        rx.findAll(attrStr).forEach { m ->
            val k = m.groupValues[1].lowercase()
            val v = m.groupValues[2].ifEmpty { m.groupValues[3] }
            map[k] = v
        }
        return map
    }

    fun extractReadOps(rawText: String): List<FsReadOp> {
        val text = normalizeDsml(rawText)
        val ops = mutableListOf<Pair<Int, FsReadOp>>()
        Regex("""<fs_tree([^>]*?)(?:/>|>[\s\S]*?</fs_tree>)""", RegexOption.IGNORE_CASE).findAll(text).forEach { m ->
            val attrs = parseAttrs(m.groupValues[1])
            val _p = attrs["path"].orEmpty()
            if (!isPlaceholderPath(_p)) ops.add(m.range.first to FsReadOp.Tree(_p))
        }
        Regex("""<fs_grep([^>]*?)(?:/>|>[\s\S]*?</fs_grep>)""", RegexOption.IGNORE_CASE).findAll(text).forEach { m ->
            val attrs = parseAttrs(m.groupValues[1])
            val pat = attrs["pattern"].orEmpty()
            val _gp = attrs["path"].orEmpty()
            if (pat.isNotBlank() && !isPlaceholderPath(_gp)) ops.add(m.range.first to FsReadOp.Grep(pat, _gp))
        }
        Regex("""<fs_read([^>]*?)(?:/>|>[\s\S]*?</fs_read>)""", RegexOption.IGNORE_CASE).findAll(text).forEach { m ->
            val attrs = parseAttrs(m.groupValues[1])
            val p = attrs["path"].orEmpty()
            val s = attrs["start"]?.toIntOrNull() ?: 1
            val e = attrs["end"]?.toIntOrNull() ?: (s + 149)
            if (p.isNotBlank() && !isPlaceholderPath(p)) ops.add(m.range.first to FsReadOp.Read(p, s, e))
        }
        Regex("""<fs_map([^>]*?)(?:/>|>[\s\S]*?</fs_map>)""", RegexOption.IGNORE_CASE).findAll(text).forEach { m ->
            val attrs = parseAttrs(m.groupValues[1])
            val _p = attrs["path"].orEmpty()
            if (!isPlaceholderPath(_p)) ops.add(m.range.first to FsReadOp.Map(_p))
        }
        return ops.sortedBy { it.first }.map { it.second }.take(4)
    }

    fun stripReadTags(rawText: String, summary: String): String {
        var cleaned = normalizeDsml(rawText)
            .replace(Regex("""<fs_tree[^>]*?(?:/>|>[\s\S]*?</fs_tree>)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<fs_grep[^>]*?(?:/>|>[\s\S]*?</fs_grep>)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<fs_read[^>]*?(?:/>|>[\s\S]*?</fs_read>)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<fs_map[^>]*?(?:/>|>[\s\S]*?</fs_map>)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<termux_run\b[^>]*?(?:/>|>[\s\S]*?</termux_run>)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
        // Авто-заметка только в chipLabel payload'а (executeReadOps),
        // чтобы модель не копировала "> 🔍 Запрос к проекту:" из своего же контекста.
        if (cleaned.isBlank() && summary.isNotBlank()) cleaned = "— прочитано: $summary"
        return cleaned
    }

    fun executeReadOps(ctx: Context, ops: List<FsReadOp>): Pair<String, String> {
        val labels = mutableListOf<String>()
        val body = StringBuilder()
        ops.forEach { op ->
            when (op) {
                is FsReadOp.Tree -> {
                    val p = op.path.ifBlank { "/" }
                    labels.add("дерево $p")
                    body.append("=== TREE ").append(p).append(" ===\n")
                    body.append(listTree(ctx, op.path)).append("\n\n")
                }
                is FsReadOp.Grep -> {
                    labels.add("поиск «${op.pattern.take(24)}»")
                    body.append("=== GREP ").append(op.pattern).append(" ===\n")
                    body.append(grepProject(ctx, op.pattern, op.path)).append("\n\n")
                }
                is FsReadOp.Read -> {
                    val fName = op.path.substringAfterLast('/')
                    labels.add("$fName (${op.start}..${op.end})")
                    body.append(readFileLines(ctx, op.path, op.start, op.end)).append("\n\n")
                }
                is FsReadOp.Map -> {
                    val p = op.path.ifBlank { "/" }
                    labels.add("карта $p")
                    body.append(buildRepoMap(ctx, op.path, 60)).append("\n\n")
                }
            }
        }
        val chipLabel = "Прочитан: " + labels.joinToString(" · ").take(64)
        val rawText = body.toString().trim()
        val fence = if (rawText.contains("```")) "````" else "```"
        val payload = "[Файл: $chipLabel]\n${fence}text\n$rawText\n$fence"
        return chipLabel to payload
    }

    fun buildRepoMap(ctx: Context, relPath: String = "", maxFiles: Int = 60): String {
        RepoMapCache.get(relPath)?.let { return it }
        val treeUri = getTreeUri(ctx) ?: return "> SAF не подключён"
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        val clean = sanitizeRelPath(relPath) ?: return "> неверный путь"
        val startId = if (clean.isEmpty()) rootId else findDoc(ctx, treeUri, clean)?.docId ?: return "> не найдено: $clean"

        val textExts = setOf("kt", "java", "py", "ts", "js", "md", "kts")
        val symRe = Regex("""^((?:(?:public|private|internal|protected|open|abstract|sealed|data|enum|annotation|value|suspend|inline|override|tailrec|operator|infix|external|const)\s+)*(?:class|object|interface|fun|def|function)\b.+|#\s+.+)""")
        val out = StringBuilder()
        var fileCount = 0
        val maxChars = 12_000

        fun scan(parentDocId: String, prefix: String) {
            if (fileCount >= maxFiles || out.length >= maxChars) return
            val children = listChildren(ctx, treeUri, parentDocId)
            for (child in children) {
                if (fileCount >= maxFiles || out.length >= maxChars) break
                val childRel = if (prefix.isEmpty()) child.name else "$prefix/${child.name}"
                if (child.isDir) {
                    if (!IGNORED_DIRS.contains(child.name) && !child.name.startsWith(".")) {
                        scan(child.docId, childRel)
                    }
                } else {
                    val ext = child.name.substringAfterLast('.', "").lowercase()
                    if (ext in textExts) {
                        fileCount++
                        val raw = readRawContent(ctx, childRel) ?: continue
                        val symbols = mutableListOf<String>()
                        raw.lineSequence().take(1600).forEachIndexed { idx, line ->
                            if (symbols.size >= 14) return@forEachIndexed
                            val trimmed = line.trim()
                            if (symRe.containsMatchIn(trimmed)) {
                                symbols.add("  L${idx + 1}: ${trimmed.take(85)}")
                            }
                        }
                        if (symbols.isNotEmpty()) {
                            out.append(childRel).append(":\n")
                            symbols.forEach { out.append(it).append('\n') }
                        }
                    }
                }
            }
        }

        scan(startId, clean)
        val res = out.toString().trim()
        val final = if (res.isEmpty()) "Символы не найдены (или папка пуста/игнорируется)"
        else if (res.length > maxChars) res.take(maxChars) + "\n... [обрезано]" else res
        if (res.isNotEmpty()) RepoMapCache.put(relPath, final)
        return final
    }

    fun extractWriteOps(rawText: String): List<FsWriteOp> {
        val text = normalizeDsml(rawText)
        val out = mutableListOf<Pair<Int, FsWriteOp>>()
        Regex("""<fs_patch([^>]*)>([\s\S]*?)</fs_patch>""", RegexOption.IGNORE_CASE).findAll(text).forEach { m ->
            val path = parseAttrs(m.groupValues[1])["path"].orEmpty().trim()
            if (path.isNotBlank() && !isPlaceholderPath(path)) {
                val inner = m.groupValues[2]
                val pairs = Regex("""<old>([\s\S]*?)</old>\s*<new>([\s\S]*?)</new>(?=\s*(?:<old>|$))""").findAll(inner)
                    .map { pm -> pm.groupValues[1].trim('\r', '\n') to pm.groupValues[2].trim('\r', '\n') }
                    .toList()
                if (pairs.isNotEmpty()) out.add(m.range.first to FsWriteOp.Patch(path, pairs))
            }
        }
        Regex("""<fs_write([^>]*)>([\s\S]*?)</fs_write>""", RegexOption.IGNORE_CASE).findAll(text).forEach { m ->
            val path = parseAttrs(m.groupValues[1])["path"].orEmpty().trim()
            if (path.isNotBlank() && !isPlaceholderPath(path)) {
                val body = m.groupValues[2].trim('\r', '\n')
                out.add(m.range.first to FsWriteOp.Write(path, body))
            }
        }
        return out.sortedBy { it.first }.map { it.second }
    }

    internal fun countOccurrences(haystack: String, needle: String): Int {
        if (needle.isEmpty()) return 0
        var count = 0
        var idx = 0
        while (true) {
            val found = haystack.indexOf(needle, idx)
            if (found < 0) break
            count++
            idx = found + needle.length
        }
        return count
    }

    internal fun applyFuzzyReplacement(haystack: String, oldNorm: String, newNorm: String): Pair<String?, Int> {
        val exactCnt = countOccurrences(haystack, oldNorm)
        if (exactCnt == 1) return haystack.replaceFirst(oldNorm, newNorm) to 1
        if (exactCnt > 1) return null to exactCnt

        val stripNl = oldNorm.endsWith("\n")
        val oldEff = if (stripNl) oldNorm.dropLast(1) else oldNorm
        val newEff = if (stripNl && newNorm.endsWith("\n")) newNorm.dropLast(1) else newNorm
        val oldLines = oldEff.split("\n")
        val hayLines = haystack.split("\n")
        if (oldLines.isEmpty() || oldEff.isBlank()) return null to 0

        fun matchAt(start: Int, trimFn: (String) -> String): Boolean {
            if (start + oldLines.size > hayLines.size) return false
            for (i in oldLines.indices) {
                if (trimFn(hayLines[start + i]) != trimFn(oldLines[i])) return false
            }
            return true
        }

        fun findMatches(trimFn: (String) -> String): Pair<Int, Int> {
            var matches = 0
            var lastMatchStart = -1
            for (s in 0..(hayLines.size - oldLines.size)) {
                if (matchAt(s, trimFn)) {
                    matches++
                    lastMatchStart = s
                }
            }
            return matches to lastMatchStart
        }

        fun replaceSlice(startIdx: Int): String {
            val res = hayLines.toMutableList()
            val sub = res.subList(startIdx, startIdx + oldLines.size)
            sub.clear()
            sub.addAll(newEff.split("\n"))
            return res.joinToString("\n")
        }

        val (cntEnd, idxEnd) = findMatches { it.trimEnd() }
        if (cntEnd == 1) return replaceSlice(idxEnd) to 1
        if (cntEnd > 1) return null to cntEnd

        if (oldLines.any { it.isNotBlank() }) {
            val (cntTrim, idxTrim) = findMatches { it.trim() }
            if (cntTrim == 1) return replaceSlice(idxTrim) to 1
            if (cntTrim > 1) return null to cntTrim
        }

        return null to 0
    }

    fun applyDirect(ctx: Context, ops: List<FsWriteOp>): FsApplyResult = try {
        applyDirectInternal(ctx, ops)
    } catch (e: Throwable) {
        Log.e("DeepApk", "applyDirect crashed: " + e.javaClass.simpleName + ": " + e.message, e)
        FsApplyResult(false, "Ошибка применения: " + (e.message ?: e.javaClass.simpleName))
    }

    private fun applyDirectInternal(ctx: Context, ops: List<FsWriteOp>): FsApplyResult {
        val treeUri = getTreeUri(ctx) ?: return FsApplyResult(false, "Папка проекта не подключена")
        if (ops.isEmpty()) return FsApplyResult(false, "Нет операций для применения")

        val newContents = mutableMapOf<String, String>()
        val originalContents = mutableMapOf<String, String?>()

        // 1. Dry-run & validate all anchors before touching a single file
        for (op in ops) {
            val cleanPath = sanitizeRelPath(op.path)?.takeIf { it.isNotEmpty() }
                ?: return FsApplyResult(false, "Небезопасный путь: ${op.path}")
            when (op) {
                is FsWriteOp.Patch -> {
                    val doc = findDoc(ctx, treeUri, cleanPath)
                        ?: return FsApplyResult(false, "Файл не найден: $cleanPath")
                    if (doc.isDir) return FsApplyResult(false, "Это папка: $cleanPath")
                    val origBytes = readBytesDoc(ctx, treeUri, doc.docId)
                        ?: return FsApplyResult(false, "Не удалось прочитать: $cleanPath")
                    val origText = String(origBytes, Charsets.UTF_8)
                    if (!originalContents.containsKey(cleanPath)) originalContents[cleanPath] = origText
                    var curText = newContents[cleanPath] ?: origText
                    val norm = curText.replace("\r\n", "\n")
                    var working = norm
                    for ((idx, pair) in op.replacements.withIndex()) {
                        val oldNorm = pair.first.replace("\r\n", "\n")
                        val newNorm = pair.second.replace("\r\n", "\n")
                        val (replaced, cnt) = applyFuzzyReplacement(working, oldNorm, newNorm)
                        if (replaced == null) {
                            return FsApplyResult(
                                false,
                                "Промах якоря #${idx + 1} в $cleanPath (совпадений: $cnt, нужно 1). Файлы НЕ тронуты."
                            )
                        }
                        working = replaced
                    }
                    newContents[cleanPath] = working
                }
                is FsWriteOp.Write -> {
                    if (!originalContents.containsKey(cleanPath)) {
                        val doc = findDoc(ctx, treeUri, cleanPath)
                        originalContents[cleanPath] = doc?.takeIf { !it.isDir }?.let {
                            readBytesDoc(ctx, treeUri, it.docId)?.let { bytes -> String(bytes, Charsets.UTF_8) }
                        }
                    }
                    newContents[cleanPath] = op.content.replace("\r\n", "\n")
                }
            }
        }

        // 2. Создаём чекпоинт (backup) перед записью
        val backupId = "bak_${System.currentTimeMillis()}"
        val backupDir = File(ctx.filesDir, "saf_backups/$backupId")
        backupDir.mkdirs()
        val manifest = JSONArray()
        originalContents.forEach { (path, orig) ->
            val existed = orig != null
            val json = JSONObject()
                .put("path", path)
                .put("existed", existed)
            if (existed) json.put("content", orig)
            manifest.put(json)
        }
        File(backupDir, "manifest.json").writeText(manifest.toString(2))
        // чистим старые бэкапы (оставляем последние 15)
        File(ctx.filesDir, "saf_backups").listFiles()?.sortedBy { it.lastModified() }?.let { files ->
            if (files.size > 15) files.take(files.size - 15).forEach { it.deleteRecursively() }
        }

        // 3. Apply changes
        val applied = mutableListOf<String>()
        for ((relPath, content) in newContents) {
            val ensured = ensureFileDoc(ctx, treeUri, relPath)
                ?: return FsApplyResult(false, "Не удалось создать/открыть: $relPath")
            val ok = writeBytesDoc(ctx, treeUri, ensured.first.docId, content.toByteArray(Charsets.UTF_8))
            if (!ok) return FsApplyResult(false, "Ошибка записи в SAF: $relPath")
            applied.add(relPath)
        }
        if (applied.isNotEmpty()) RepoMapCache.invalidate()
        return FsApplyResult(true, "Применено (${applied.size} файл.)", applied, backupId)
    }

    internal fun formatBackupSummary(items: List<Pair<String, Boolean>>): String {
        if (items.isEmpty()) return ""
        val filesDesc = items.take(5).map { (path, existed) ->
            if (existed) path else "$path (новый)"
        }
        return if (items.size > 5) filesDesc.joinToString(", ") + " …" else filesDesc.joinToString(", ")
    }

    fun rollbackBackup(ctx: Context, backupId: String): FsApplyResult {
        return try {
        val backupDir = File(ctx.filesDir, "saf_backups/$backupId")
        if (!backupDir.exists()) return FsApplyResult(false, "Чекпоинт не найден: $backupId")
        val manifest = JSONArray(File(backupDir, "manifest.json").readText())
        val treeUri = getTreeUri(ctx) ?: return FsApplyResult(false, "Папка проекта не подключена")
        for (i in 0 until manifest.length()) {
            val obj = manifest.getJSONObject(i)
            val path = obj.getString("path")
            val existed = obj.getBoolean("existed")
            val cleanPath = sanitizeRelPath(path)?.takeIf { it.isNotEmpty() } ?: continue
            if (existed) {
                val content = obj.getString("content")
                val ensured = ensureFileDoc(ctx, treeUri, cleanPath)
                    ?: return FsApplyResult(false, "Файл не найден для отката: $cleanPath")
                val ok = writeBytesDoc(ctx, treeUri, ensured.first.docId, content.toByteArray(Charsets.UTF_8))
                if (!ok) return FsApplyResult(false, "Ошибка отката: $cleanPath")
            } else {
                val doc = findDoc(ctx, treeUri, cleanPath)
                if (doc != null && !doc.isDir) {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, doc.docId)
                    DocumentsContract.deleteDocument(ctx.contentResolver, docUri)
                }
            }
        }
        backupDir.deleteRecursively()
            RepoMapCache.invalidate()
            FsApplyResult(true, "Откат выполнен (${manifest.length()} файл.)")
        } catch (e: Throwable) {
            FsApplyResult(false, "Ошибка отката: " + (e.message ?: e.javaClass.simpleName))
        }
    }

    data class CheckpointInfo(val id: String, val timestamp: Long, val files: List<Pair<String, Boolean>>)

    fun listBackups(ctx: Context): List<CheckpointInfo> {
        val backupRoot = File(ctx.filesDir, "saf_backups")
        if (!backupRoot.exists()) return emptyList()
        val dirs = backupRoot.listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.lastModified() }
            ?: return emptyList()
        return dirs.mapNotNull { dir ->
            val manifestFile = File(dir, "manifest.json")
            if (!manifestFile.exists()) return@mapNotNull null
            val manifest = try { JSONArray(manifestFile.readText()) } catch (_: Throwable) { return@mapNotNull null }
            val files = (0 until manifest.length()).mapNotNull { i ->
                val obj = manifest.optJSONObject(i) ?: return@mapNotNull null
                val path = obj.optString("path")
                if (path.isBlank()) null else path to obj.optBoolean("existed", true)
            }
            CheckpointInfo(dir.name, dir.lastModified(), files)
        }
    }

    fun latestBackupId(ctx: Context): Pair<String, String>? {
        val latest = listBackups(ctx).firstOrNull() ?: return null
        return latest.id to formatBackupSummary(latest.files)
    }

}

// ===== DSML tolerance (DeepSeek tool-call tokens) =====
internal fun normalizeDsml(input: String): String {
    if (!input.contains("DSML")) return input
    val bar = "[\uFF5C|]{2,3}"
    val invokeRe = Regex(
        "<\\s*" + bar + "\\s*DSML\\s*" + bar + "\\s*invoke\\s+name=\"(\\w+)\">([\\s\\S]*?)</\\s*" + bar + "\\s*DSML\\s*" + bar + "\\s*invoke>",
        RegexOption.IGNORE_CASE
    )
    val paramRe = Regex(
        "<\\s*" + bar + "\\s*DSML\\s*" + bar + "\\s*parameter\\s+name=\"(\\w+)\"[^>]*>([\\s\\S]*?)</\\s*" + bar + "\\s*DSML\\s*" + bar + "\\s*parameter>",
        RegexOption.IGNORE_CASE
    )
    return invokeRe.replace(input) { m ->
        val name = m.groupValues[1].lowercase()
        val ps = paramRe.findAll(m.groupValues[2]).associate { it.groupValues[1] to it.groupValues[2].trim() }
        when (name) {
            "fs_read" -> {
                val pa = ps["path"] ?: return@replace m.value
                val st = ps["start"] ?: "1"
                val en = ps["end"] ?: "150"
                "<fs_read path=\"$pa\" start=\"$st\" end=\"$en\"/>"
            }
            "fs_tree" -> {
                val pa = ps["path"] ?: ""
                if (pa.isBlank()) "<fs_tree/>" else "<fs_tree path=\"$pa\"/>"
            }
            "fs_grep" -> {
                val pat = ps["pattern"] ?: return@replace m.value
                val pa = ps["path"] ?: ""
                if (pa.isBlank()) "<fs_grep pattern=\"$pat\"/>" else "<fs_grep pattern=\"$pat\" path=\"$pa\"/>"
            }
            "fs_patch", "fs_write" -> {
                val pa = ps["path"] ?: return@replace m.value
                val body = ps["content"] ?: ps["text"] ?: ps["body"] ?: ""
                "<" + name + " path=\"$pa\">" + body + "</" + name + ">"
            }
            "termux_run" -> {
                val cmd = ps["cmd"] ?: ps["command"] ?: return@replace m.value
                "<termux_run>$cmd</termux_run>"
            }
            else -> m.value
        }
    }
}

// Blank = валидная (root для tree, весь проект для grep).
// true — только очевидный мусор: "X", "...", ".", "??".
internal fun isPlaceholderPath(input: String): Boolean {
    val s = input.trim()
    if (s.isEmpty()) return false
    // Заглушка = ТОЛЬКО из точек/звёздочек/знаков вопроса ('..', '...', '???')
    // Короткие имена ('a', 'b', 'X') — валидные имена файлов без расширения.
    if (s.all { it == '.' || it == '\u2026' || it == '*' || it == '?' || it == '_' }) return true
    return false

// ===== Termux run =====

}

data class TermuxCmd(val cmd: String, val rangeStart: Int)

fun extractTermuxCmds(raw: String): List<TermuxCmd> {
    if (!raw.contains("<termux_run", ignoreCase = true) && !raw.contains("DSML")) return emptyList()
    val text = normalizeDsml(raw)
    if (!text.contains("<termux_run", ignoreCase = true)) return emptyList()
    val out = mutableListOf<TermuxCmd>()
    val cmdLimit = 4000
    val pairedRanges = mutableListOf<IntRange>()
    Regex("""<termux_run((?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?)\s*>([\s\S]*?)</termux_run>""", RegexOption.IGNORE_CASE)
        .findAll(text).forEach { m ->
            pairedRanges.add(m.range)
            val c = m.groupValues[2].trim()
            if (c.isNotBlank()) out.add(TermuxCmd(if (c.length > cmdLimit) "echo 'TERMUX CMD TOO LONG: ${c.length} chars > $cmdLimit limit'" else c, m.range.first))
        }
    Regex("""<termux_run((?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?)\s*/>""", RegexOption.IGNORE_CASE)
        .findAll(text).forEach { m ->
            if (pairedRanges.any { it.contains(m.range.first) }) return@forEach
            val c = ProjectFs.parseAttrs(m.groupValues[1])["cmd"].orEmpty().trim()
            if (c.isNotBlank()) out.add(TermuxCmd(if (c.length > cmdLimit) "echo 'TERMUX CMD TOO LONG: ${c.length} chars > $cmdLimit limit'" else c, m.range.first))
        }
    return out.sortedBy { it.rangeStart }.distinctBy { it.cmd }
}

fun stripTermuxTags(input: String): String =
    input.replace(Regex("""<termux_run(?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?\s*(?:/>|>[\s\S]*?</termux_run>)""",
        RegexOption.IGNORE_CASE), "")

data class SubagentTask(val name: String, val role: String, val task: String)

fun extractSubagentTasks(rawText: String): List<SubagentTask> {
    if (!rawText.contains("<subagent", ignoreCase = true) && !rawText.contains("DSML")) return emptyList()
    val text = normalizeDsml(rawText)
    if (!text.contains("<subagent", ignoreCase = true)) return emptyList()
    val out = mutableListOf<Pair<Int, SubagentTask>>()
    val pairedRanges = mutableListOf<IntRange>()

    Regex("""<subagent((?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?)\s*>([\s\S]*?)</subagent>""", RegexOption.IGNORE_CASE)
        .findAll(text).forEach { m ->
            pairedRanges.add(m.range)
            val attrs = ProjectFs.parseAttrs(m.groupValues[1])
            val name = attrs["name"].orEmpty().trim().ifBlank { "sub" }
            val role = attrs["role"].orEmpty().trim().ifBlank { "scout" }
            val task = m.groupValues[2].trim()
            if (task.isNotBlank()) out.add(m.range.first to SubagentTask(name, role, task))
        }

    Regex("""<subagent((?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?)\s*/>""", RegexOption.IGNORE_CASE)
        .findAll(text).forEach { m ->
            if (pairedRanges.any { it.contains(m.range.first) }) return@forEach
            val attrs = ProjectFs.parseAttrs(m.groupValues[1])
            val name = attrs["name"].orEmpty().trim().ifBlank { "sub" }
            val role = attrs["role"].orEmpty().trim().ifBlank { "scout" }
            val task = attrs["task"].orEmpty().trim()
            if (task.isNotBlank()) out.add(m.range.first to SubagentTask(name, role, task))
        }

    return out.sortedBy { it.first }.map { it.second }.take(3)
}

fun stripSubagentTags(rawText: String, summary: String): String {
    var cleaned = normalizeDsml(rawText)
        .replace(Regex("""<subagent(?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?\s*(?:/>|>[\s\S]*?</subagent>)""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()
    if (cleaned.isBlank() && summary.isNotBlank()) cleaned = "— субагенты: $summary"
    return cleaned
}
