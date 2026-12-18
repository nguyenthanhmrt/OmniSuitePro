package com.omnisuite.pro.ebook

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileInputStream
import java.io.StringReader
import java.util.zip.ZipInputStream

data class EpubChapter(
    val title: String,
    val paragraphs: List<String>
)

data class EpubBookModel(
    val title: String,
    val author: String,
    val chapters: List<EpubChapter>
)

/**
 * Trình đọc sách điện tử EPUB thuần Kotlin (hỗ trợ OPF spine, mục lục chương, giải mã HTML tiếng Việt UTF-8).
 */
object EpubEngine {

    suspend fun load(file: File): Result<EpubBookModel> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = mutableMapOf<String, String>()
            ZipInputStream(FileInputStream(file)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val lower = entry.name.lowercase()
                    if (!entry.isDirectory && (lower.endsWith(".xml") || lower.endsWith(".opf") || lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm") || lower.endsWith(".ncx"))) {
                        entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            // Locate OPF path from META-INF/container.xml
            val opfPath = entries["META-INF/container.xml"]?.let { extractOpfPath(it) }
                ?: entries.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }

            var bookTitle = file.nameWithoutExtension
            var bookAuthor = "Chưa rõ tác giả"
            val orderedChapterPaths = mutableListOf<String>()

            if (opfPath != null && entries.containsKey(opfPath)) {
                val opfXml = entries[opfPath]!!
                val baseDir = opfPath.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
                val parsed = parseOpf(opfXml)
                if (parsed.title.isNotBlank()) bookTitle = parsed.title
                if (parsed.author.isNotBlank()) bookAuthor = parsed.author
                parsed.spineIds.forEach { idRef ->
                    val href = parsed.manifest[idRef]
                    if (!href.isNullOrBlank()) {
                        val full = (baseDir + href).replace("//", "/")
                        val match = entries.keys.firstOrNull { it.equals(full, ignoreCase = true) }
                            ?: entries.keys.firstOrNull { it.endsWith(href, ignoreCase = true) }
                        if (match != null) orderedChapterPaths.add(match)
                    }
                }
            }

            if (orderedChapterPaths.isEmpty()) {
                orderedChapterPaths.addAll(
                    entries.keys
                        .filter { it.endsWith(".xhtml", true) || it.endsWith(".html", true) || it.endsWith(".htm", true) }
                        .sorted()
                )
            }

            val chapters = orderedChapterPaths.mapIndexedNotNull { idx, path ->
                val html = entries[path] ?: return@mapIndexedNotNull null
                val title = extractHtmlTitle(html) ?: "Chương ${idx + 1}"
                val paras = htmlToCleanParagraphs(html)
                if (paras.isEmpty()) null else EpubChapter(title, paras)
            }.ifEmpty {
                listOf(EpubChapter("Nội dung", listOf("Không tìm thấy văn bản đọc được trong tệp EPUB này.")))
            }

            EpubBookModel(bookTitle, bookAuthor, chapters)
        }
    }

    private fun extractOpfPath(containerXml: String): String? {
        return Regex("""full-path\s*=\s*"([^"]+)"""").find(containerXml)?.groupValues?.getOrNull(1)
    }

    private data class OpfInfo(
        val title: String,
        val author: String,
        val manifest: Map<String, String>,
        val spineIds: List<String>
    )

    private fun parseOpf(xml: String): OpfInfo {
        var title = ""
        var author = ""
        val manifest = mutableMapOf<String, String>()
        val spine = mutableListOf<String>()

        runCatching {
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(StringReader(xml))
            var currentTag = ""
            var ev = parser.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                val tag = parser.name?.substringAfter(':') ?: ""
                when (ev) {
                    XmlPullParser.START_TAG -> {
                        currentTag = tag
                        when (tag) {
                            "item" -> {
                                val id = parser.getAttributeValue(null, "id")
                                val href = parser.getAttributeValue(null, "href")
                                if (!id.isNullOrBlank() && !href.isNullOrBlank()) manifest[id] = href
                            }
                            "itemref" -> {
                                val idref = parser.getAttributeValue(null, "idref")
                                if (!idref.isNullOrBlank()) spine.add(idref)
                            }
                        }
                    }
                    XmlPullParser.TEXT -> {
                        val txt = parser.text?.trim().orEmpty()
                        if (txt.isNotEmpty()) {
                            if (currentTag == "title" && title.isEmpty()) title = txt
                            if (currentTag == "creator" && author.isEmpty()) author = txt
                        }
                    }
                    XmlPullParser.END_TAG -> currentTag = ""
                }
                ev = parser.next()
            }
        }
        return OpfInfo(title, author, manifest, spine)
    }

    private fun extractHtmlTitle(html: String): String? {
        val h1 = Regex("<h[1-3][^>]*>(.*?)</h[1-3]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)
            ?.replace(Regex("<[^>]+>"), "")
            ?.let(::decodeEntities)?.trim()
        if (!h1.isNullOrBlank()) return h1.take(80)
        val t = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)
            ?.let(::decodeEntities)?.trim()
        return t?.takeIf { it.isNotBlank() }?.take(80)
    }

    private fun htmlToCleanParagraphs(html: String): List<String> {
        val body = Regex("<body[^>]*>(.*)</body>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1) ?: html
        val cleaned = body
            .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("</(p|div|h[1-6]|li|blockquote|tr)>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), " ")

        return decodeEntities(cleaned)
            .lines()
            .map { it.replace(Regex("\\s{2,}"), " ").trim() }
            .filter { it.isNotEmpty() }
    }

    private fun decodeEntities(s: String): String = s
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")
        .replace("&hellip;", "...")
        .replace(Regex("&#(\\d+);")) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
        }
}
