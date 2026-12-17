package com.omnisuite.pro.office

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.StringReader
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class DocBlockType(val labelVi: String) {
    PARAGRAPH("Đoạn văn"),
    HEADING1("Tiêu đề 1"),
    HEADING2("Tiêu đề 2"),
    BULLET("Gạch đầu dòng"),
    NUMBERED("Danh sách số"),
    QUOTE("Trích dẫn"),
    DIVIDER("Đường kẻ"),
    TABLE("Bảng"),
    IMAGE("Hình ảnh")
}

enum class WordTemplateType(val labelVi: String, val subtitleVi: String) {
    BLANK("Văn bản trống", "Bắt đầu soạn thảo tự do"),
    CV("CV Xin Việc Hiện Đại", "Hồ sơ ứng tuyển chuyên nghiệp"),
    CONTRACT("Hợp Đồng Dịch Vụ", "Mẫu hợp đồng chuẩn đầy đủ điều khoản"),
    MEETING("Biên Bản Cuộc Họp", "Ghi nhận nội dung, phân công & deadline"),
    LEAVE_REQUEST("Đơn Xin Nghỉ Phép", "Mẫu đơn hành chính gọn gàng")
}

enum class DocAlignment(val labelVi: String, val xmlValue: String) {
    LEFT("Trái", "left"),
    CENTER("Giữa", "center"),
    RIGHT("Phải", "right")
}

data class DocBlock(
    val id: String = UUID.randomUUID().toString(),
    val type: DocBlockType = DocBlockType.PARAGRAPH,
    val text: String = "",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val colorHex: String = "FFFFFF",
    val highlightHex: String = "",
    val fontSizeSp: Int = 0, // 0 = auto theo loại khối
    val alignment: DocAlignment = DocAlignment.LEFT,
    val tableRows: List<List<String>> = emptyList(),
    val imagePath: String = ""
)

data class DocxDocumentModel(
    val title: String,
    val blocks: List<DocBlock>
)

object DocxEngine {

    suspend fun load(file: File): Result<DocxDocumentModel> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = file.extension.lowercase()
            if (ext == "doc" || ext == "rtf") {
                val rawText = extractReadableStrings(file)
                val blocks = rawText.lines().filter { it.isNotBlank() }.map {
                    DocBlock(type = DocBlockType.PARAGRAPH, text = it.trim())
                }.ifEmpty { listOf(DocBlock(text = "")) }
                return@runCatching DocxDocumentModel(file.nameWithoutExtension, blocks)
            }

            var documentXml: String? = null
            ZipInputStream(FileInputStream(file)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        documentXml = zis.readBytes().toString(Charsets.UTF_8)
                        break
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val xml = documentXml ?: return@runCatching DocxDocumentModel(
                file.nameWithoutExtension,
                listOf(DocBlock(text = ""))
            )
            val blocks = parseDocumentXml(xml).ifEmpty { listOf(DocBlock(text = "")) }
            DocxDocumentModel(file.nameWithoutExtension, blocks)
        }
    }

    private fun parseDocumentXml(xml: String): List<DocBlock> {
        val blocks = mutableListOf<DocBlock>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var inBody = false
        var skipDepth = 0 // Bỏ qua Fallback / del / instrText / drawing metadata để tránh rác & khoảng trắng thừa
        var inTable = false
        val currentTableRows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        var inCell = false
        val cellText = StringBuilder()
        var cellHasContent = false

        var inParagraph = false
        var inPPr = false
        var inRun = false
        var inRunPr = false
        var inTextTag = false

        val pText = StringBuilder()
        var pType = DocBlockType.PARAGRAPH
        var pAlign = DocAlignment.LEFT
        var pHighlight = ""

        // Theo dõi định dạng theo từng run để 1 từ in đậm/màu không làm hỏng cả đoạn văn
        var runBold = false
        var runItalic = false
        var runUnderline = false
        var runStrike = false
        var runColor = "FFFFFF"
        var runFontSize = 0

        var totalChars = 0
        var boldChars = 0
        var italicChars = 0
        var underlineChars = 0
        var strikeChars = 0
        val colorCharCounts = mutableMapOf<String, Int>()
        val fontSizeCounts = mutableMapOf<Int, Int>()

        var consecutiveEmptyParas = 0

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':') ?: ""
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (skipDepth > 0) {
                        skipDepth++
                    } else if (tag in setOf("Fallback", "del", "delText", "instrText", "fldData", "drawing", "pict", "txbxContent")) {
                        skipDepth = 1
                    } else {
                        when (tag) {
                            "body" -> inBody = true
                            "tbl" -> if (inBody) {
                                inTable = true
                                currentTableRows.clear()
                                consecutiveEmptyParas = 0
                            }
                            "tr" -> if (inTable) {
                                currentRow = mutableListOf()
                            }
                            "tc" -> if (inTable) {
                                inCell = true
                                cellText.clear()
                                cellHasContent = false
                            }
                            "p" -> if (inBody && inTable && inCell) {
                                if (cellHasContent && cellText.isNotEmpty() && !cellText.endsWith("\n")) {
                                    cellText.append("\n")
                                }
                            } else if (inBody && !inTable) {
                                inParagraph = true
                                inPPr = false
                                inRun = false
                                inRunPr = false
                                inTextTag = false
                                pText.clear()
                                pType = DocBlockType.PARAGRAPH
                                pAlign = DocAlignment.LEFT
                                pHighlight = ""
                                totalChars = 0
                                boldChars = 0
                                italicChars = 0
                                underlineChars = 0
                                strikeChars = 0
                                colorCharCounts.clear()
                                fontSizeCounts.clear()
                            }
                            "pPr" -> if (inParagraph) inPPr = true
                            "r" -> if (inParagraph && !inPPr) {
                                inRun = true
                                inRunPr = false
                                runBold = false
                                runItalic = false
                                runUnderline = false
                                runStrike = false
                                runColor = "FFFFFF"
                                runFontSize = 0
                            }
                            "rPr" -> if (inRun && !inPPr) inRunPr = true
                            "t" -> if (inParagraph || inCell) inTextTag = true
                            "pStyle" -> if (inParagraph && inPPr) {
                                val v = parser.getAttributeValue(null, "w:val")
                                    ?: parser.getAttributeValue(null, "val") ?: ""
                                when {
                                    v.contains("Heading1", true) || v.equals("Title", true) -> pType = DocBlockType.HEADING1
                                    v.contains("Heading2", true) || v.contains("Heading3", true) || v.equals("Subtitle", true) -> pType = DocBlockType.HEADING2
                                    v.contains("Quote", true) -> pType = DocBlockType.QUOTE
                                    v.contains("List", true) -> pType = DocBlockType.BULLET
                                }
                            }
                            "numPr" -> if (inParagraph && inPPr && pType == DocBlockType.PARAGRAPH) {
                                pType = DocBlockType.BULLET
                            }
                            "jc" -> if (inParagraph && inPPr) {
                                val v = parser.getAttributeValue(null, "w:val")
                                    ?: parser.getAttributeValue(null, "val") ?: ""
                                pAlign = when (v.lowercase()) {
                                    "center" -> DocAlignment.CENTER
                                    "right" -> DocAlignment.RIGHT
                                    else -> DocAlignment.LEFT
                                }
                            }
                            "shd" -> if (inParagraph && inPPr) {
                                val fill = parser.getAttributeValue(null, "w:fill") ?: parser.getAttributeValue(null, "fill")
                                if (!fill.isNullOrBlank() && !fill.equals("auto", true) && !fill.equals("FFFFFF", true) && fill.length == 6) {
                                    pHighlight = fill.uppercase()
                                }
                            }
                            "b" -> if (inRunPr) {
                                val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val")
                                if (v != "0" && v != "false") runBold = true
                            }
                            "i" -> if (inRunPr) {
                                val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val")
                                if (v != "0" && v != "false") runItalic = true
                            }
                            "u" -> if (inRunPr) {
                                val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val")
                                if (v != "none" && v != "0") runUnderline = true
                            }
                            "strike" -> if (inRunPr) {
                                val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val")
                                if (v != "0" && v != "false") runStrike = true
                            }
                            "sz" -> if (inRunPr) {
                                val v = (parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val"))?.toIntOrNull()
                                if (v != null && v in 18..64) runFontSize = v / 2
                            }
                            "color" -> if (inRunPr) {
                                val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val")
                                if (!v.isNullOrBlank() && !v.equals("auto", true) && v.length == 6) {
                                    runColor = v.uppercase()
                                }
                            }
                            "br", "cr" -> {
                                if (inParagraph) pText.append("\n")
                                else if (inCell) cellText.append("\n")
                            }
                            "tab" -> {
                                if (inParagraph) pText.append("    ")
                                else if (inCell) cellText.append(" ")
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    // CHỈ nhận chữ nằm thực sự bên trong thẻ <w:t> (chặn hoàn toàn khoảng trắng thụt lề XML!)
                    if (skipDepth == 0 && inTextTag) {
                        val txt = parser.text ?: ""
                        if (inCell) {
                            cellText.append(txt)
                            if (txt.isNotBlank()) cellHasContent = true
                        } else if (inParagraph) {
                            pText.append(txt)
                            val nonWsLen = txt.count { !it.isWhitespace() }
                            if (nonWsLen > 0) {
                                totalChars += nonWsLen
                                if (runBold) boldChars += nonWsLen
                                if (runItalic) italicChars += nonWsLen
                                if (runUnderline) underlineChars += nonWsLen
                                if (runStrike) strikeChars += nonWsLen
                                if (runColor != "FFFFFF" && runColor != "000000") {
                                    colorCharCounts[runColor] = (colorCharCounts[runColor] ?: 0) + nonWsLen
                                }
                                if (runFontSize > 0) {
                                    fontSizeCounts[runFontSize] = (fontSizeCounts[runFontSize] ?: 0) + nonWsLen
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (skipDepth > 0) {
                        skipDepth--
                    } else {
                        when (tag) {
                            "body" -> inBody = false
                            "t" -> inTextTag = false
                            "rPr" -> inRunPr = false
                            "r" -> inRun = false
                            "pPr" -> inPPr = false
                            "tc" -> if (inTable && inCell) {
                                currentRow.add(normalizeCellText(cellText.toString()))
                                inCell = false
                            }
                            "tr" -> if (inTable) {
                                if (currentRow.isNotEmpty()) currentTableRows.add(currentRow.toList())
                            }
                            "tbl" -> if (inTable) {
                                if (currentTableRows.isNotEmpty()) {
                                    blocks.add(
                                        DocBlock(
                                            type = DocBlockType.TABLE,
                                            tableRows = currentTableRows.toList()
                                        )
                                    )
                                }
                                inTable = false
                            }
                            "p" -> if (inParagraph && !inTable) {
                                val normalized = normalizeParagraphText(pText.toString())
                                if (normalized == "---") {
                                    blocks.add(DocBlock(type = DocBlockType.DIVIDER))
                                    consecutiveEmptyParas = 0
                                } else if (normalized.isBlank()) {
                                    // Bỏ qua các đoạn trống liên tiếp gây khoảng trống lớn trong văn bản Word
                                    consecutiveEmptyParas++
                                } else {
                                    consecutiveEmptyParas = 0
                                    val resolvedType = if (pType == DocBlockType.PARAGRAPH && Regex("^\\d+\\.\\s+").containsMatchIn(normalized)) {
                                        DocBlockType.NUMBERED
                                    } else pType
                                    val cleanedTxt = when (resolvedType) {
                                        DocBlockType.NUMBERED -> normalized.replaceFirst(Regex("^\\d+\\.\\s+"), "")
                                        DocBlockType.BULLET -> normalized.removePrefix("• ").removePrefix("•").trimStart()
                                        else -> normalized
                                    }
                                    val threshold = (totalChars * 0.55f).coerceAtLeast(1f)
                                    val dominantColor = colorCharCounts.maxByOrNull { it.value }
                                        ?.takeIf { it.value >= threshold }?.key ?: "FFFFFF"
                                    val dominantSize = fontSizeCounts.maxByOrNull { it.value }
                                        ?.takeIf { it.value >= threshold && it.key !in 11..12 }?.key ?: 0

                                    blocks.add(
                                        DocBlock(
                                            type = resolvedType,
                                            text = cleanedTxt,
                                            bold = boldChars >= threshold,
                                            italic = italicChars >= threshold,
                                            underline = underlineChars >= threshold,
                                            strikethrough = strikeChars >= threshold,
                                            colorHex = dominantColor,
                                            highlightHex = pHighlight,
                                            fontSizeSp = dominantSize,
                                            alignment = pAlign
                                        )
                                    )
                                }
                                inParagraph = false
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return blocks
    }

    private fun normalizeParagraphText(raw: String): String {
        return raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun normalizeCellText(raw: String): String {
        return raw
            .replace("\r\n", "\n")
            .replace(Regex("\n{2,}"), "\n")
            .trim()
    }

    suspend fun save(file: File, model: DocxDocumentModel): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            file.parentFile?.mkdirs()
            val documentXml = buildDocumentXml(model.blocks)
            ZipOutputStream(FileOutputStream(file)).use { zos ->
                writeZipText(zos, "[Content_Types].xml", CONTENT_TYPES_XML)
                writeZipText(zos, "_rels/.rels", ROOT_RELS_XML)
                writeZipText(zos, "word/_rels/document.xml.rels", WORD_RELS_XML)
                writeZipText(zos, "word/styles.xml", STYLES_XML)
                writeZipText(zos, "word/document.xml", documentXml)
            }
            file
        }
    }

    fun createFromTemplate(template: WordTemplateType, title: String): DocxDocumentModel = when (template) {
        WordTemplateType.BLANK -> createDefaultTemplate(title)
        WordTemplateType.CV -> DocxDocumentModel(
            title = title,
            blocks = listOf(
                DocBlock(type = DocBlockType.HEADING1, text = "NGUYỄN VĂN A", bold = true, alignment = DocAlignment.CENTER),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Kỹ sư Phần mềm / Chuyên viên Kinh doanh  •  0901 234 567  •  email@example.com", alignment = DocAlignment.CENTER),
                DocBlock(type = DocBlockType.HEADING2, text = "1. MỤC TIÊU NGHỀ NGHIỆP", bold = true),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Ứng dụng kinh nghiệm chuyên môn và tư duy tối ưu để mang lại giá trị đột phá cho đội ngũ và khách hàng."),
                DocBlock(type = DocBlockType.HEADING2, text = "2. KINH NGHIỆM LÀM VIỆC", bold = true),
                DocBlock(type = DocBlockType.BULLET, text = "2023 – Nay | Công ty ABC — Trưởng nhóm dự án: Tăng hiệu suất vận hành 35%."),
                DocBlock(type = DocBlockType.BULLET, text = "2021 – 2023 | Công ty XYZ — Chuyên viên phát triển sản phẩm."),
                DocBlock(type = DocBlockType.HEADING2, text = "3. KỸ NĂNG & HỌC VẤN", bold = true),
                DocBlock(
                    type = DocBlockType.TABLE,
                    tableRows = listOf(
                        listOf("Kỹ năng", "Mức độ", "Chứng chỉ"),
                        listOf("Quản lý dự án", "Thành thạo", "Agile / Scrum"),
                        listOf("Tiếng Anh giao tiếp", "Tốt", "IELTS 7.0")
                    )
                )
            )
        )
        WordTemplateType.CONTRACT -> DocxDocumentModel(
            title = title,
            blocks = listOf(
                DocBlock(type = DocBlockType.HEADING2, text = "CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM", bold = true, alignment = DocAlignment.CENTER),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Độc lập – Tự do – Hạnh phúc", italic = true, alignment = DocAlignment.CENTER),
                DocBlock(type = DocBlockType.HEADING1, text = "HỢP ĐỒNG CUNG CẤP DỊCH VỤ", bold = true, alignment = DocAlignment.CENTER),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Số: .../2026/HĐDV — Hôm nay, ngày ... tháng ... năm 2026, chúng tôi gồm:"),
                DocBlock(type = DocBlockType.BULLET, text = "BÊN A (Bên thuê dịch vụ): ........................................................."),
                DocBlock(type = DocBlockType.BULLET, text = "BÊN B (Bên cung cấp dịch vụ): ....................................................."),
                DocBlock(type = DocBlockType.HEADING2, text = "Điều 1. Nội dung công việc & Giá trị hợp đồng", bold = true),
                DocBlock(
                    type = DocBlockType.TABLE,
                    tableRows = listOf(
                        listOf("Hạng mục", "Đơn vị", "Thành tiền (VNĐ)"),
                        listOf("Tư vấn & Triển khai", "Gói", "15.000.000"),
                        listOf("Bảo hành & Hỗ trợ", "12 tháng", "0")
                    )
                ),
                DocBlock(type = DocBlockType.HEADING2, text = "Điều 2. Cam kết chung", bold = true),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Hai bên cam kết thực hiện đúng các điều khoản đã thỏa thuận. Hợp đồng lập thành 02 bản có giá trị pháp lý như nhau.")
            )
        )
        WordTemplateType.MEETING -> DocxDocumentModel(
            title = title,
            blocks = listOf(
                DocBlock(type = DocBlockType.HEADING1, text = "BIÊN BẢN CUỘC HỌP", bold = true, alignment = DocAlignment.CENTER),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Thời gian: ...h... ngày .../..../2026  •  Địa điểm: Phòng họp A"),
                DocBlock(type = DocBlockType.HEADING2, text = "1. Thành phần tham dự", bold = true),
                DocBlock(type = DocBlockType.BULLET, text = "Chủ trì: ........................................"),
                DocBlock(type = DocBlockType.BULLET, text = "Thư ký & Thành viên: ............................"),
                DocBlock(type = DocBlockType.HEADING2, text = "2. Kế hoạch hành động (Action Items)", bold = true),
                DocBlock(
                    type = DocBlockType.TABLE,
                    tableRows = listOf(
                        listOf("Đầu việc", "Phụ trách", "Hạn chót"),
                        listOf("Hoàn thiện tài liệu thiết kế", "Nhóm Sản phẩm", "Thứ 6"),
                        listOf("Kiểm thử & Bàn giao", "Nhóm QA", "Thứ 2")
                    )
                )
            )
        )
        WordTemplateType.LEAVE_REQUEST -> DocxDocumentModel(
            title = title,
            blocks = listOf(
                DocBlock(type = DocBlockType.HEADING2, text = "CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM", bold = true, alignment = DocAlignment.CENTER),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Độc lập – Tự do – Hạnh phúc", italic = true, alignment = DocAlignment.CENTER),
                DocBlock(type = DocBlockType.HEADING1, text = "ĐƠN XIN NGHỈ PHÉP", bold = true, alignment = DocAlignment.CENTER),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Kính gửi: Ban Giám Đốc và Trưởng phòng Nhân sự,"),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Tôi tên là: .....................................  Chức vụ: ......................."),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Nay tôi viết đơn này kính xin Ban Lãnh Đạo cho phép tôi được nghỉ phép từ ngày .../.../2026 đến hết ngày .../.../2026."),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Lý do nghỉ phép: Giải quyết việc gia đình. Công việc trong thời gian nghỉ đã được bàn giao đầy đủ."),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Trân trọng cảm ơn!", alignment = DocAlignment.RIGHT)
            )
        )
    }

    fun createDefaultTemplate(title: String): DocxDocumentModel = DocxDocumentModel(
        title = title,
        blocks = listOf(
            DocBlock(type = DocBlockType.HEADING1, text = title, bold = true),
            DocBlock(type = DocBlockType.PARAGRAPH, text = "Bắt đầu soạn thảo tài liệu Word chuyên nghiệp ngay trên OmniSuite Pro."),
            DocBlock(type = DocBlockType.BULLET, text = "Hỗ trợ định dạng in đậm, in nghiêng, gạch chân, căn lề và bảng biểu."),
            DocBlock(type = DocBlockType.BULLET, text = "Lưu chuẩn OOXML (.docx) tương thích hoàn toàn Microsoft Word và Google Docs.")
        )
    )

    suspend fun exportToPdf(model: DocxDocumentModel, outPdf: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            outPdf.parentFile?.mkdirs()
            val pdf = PdfDocument()
            val pageW = 595 // A4 72dpi
            val pageH = 842
            val margin = 48f
            val contentW = (pageW - margin * 2).toInt()

            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            var canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            var y = margin

            fun nextPage() {
                drawFooter(canvas, pageW, pageH, pageNum)
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                y = margin
            }

            var numberedCounter = 0
            for (block in model.blocks) {
                if (block.type != DocBlockType.NUMBERED) numberedCounter = 0
                if (block.type == DocBlockType.DIVIDER) {
                    if (y + 18f > pageH - margin) nextPage()
                    val divPaint = Paint().apply {
                        color = Color.parseColor("#CBD5E1")
                        strokeWidth = 1.5f
                    }
                    canvas.drawLine(margin, y + 6f, pageW - margin, y + 6f, divPaint)
                    y += 18f
                    continue
                }
                if (block.type == DocBlockType.IMAGE && block.imagePath.isNotBlank()) {
                    val imgFile = File(block.imagePath)
                    if (imgFile.exists()) {
                        val bmp = BitmapFactory.decodeFile(imgFile.absolutePath)
                        if (bmp != null) {
                            val maxW = contentW.toFloat()
                            val maxH = 260f
                            val ratio = minOf(maxW / bmp.width.coerceAtLeast(1), maxH / bmp.height.coerceAtLeast(1))
                            val dw = bmp.width * ratio
                            val dh = bmp.height * ratio
                            if (y + dh > pageH - margin) nextPage()
                            val left = margin + (contentW - dw) / 2f
                            canvas.drawBitmap(bmp, null, RectF(left, y, left + dw, y + dh), null)
                            bmp.recycle()
                            y += dh + 14f
                        }
                    }
                    continue
                }
                if (block.type == DocBlockType.TABLE && block.tableRows.isNotEmpty()) {
                    val cols = block.tableRows.maxOf { it.size }.coerceAtLeast(1)
                    val colW = contentW.toFloat() / cols
                    val borderPaint = Paint().apply {
                        color = Color.parseColor("#CBD5E1")
                        style = Paint.Style.STROKE
                        strokeWidth = 1f
                    }
                    val headerBg = Paint().apply { color = Color.parseColor("#EFF6FF") }
                    val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#0F172A")
                        textSize = 10.5f
                    }
                    block.tableRows.forEachIndexed { rIdx, row ->
                        val rowH = 26f
                        if (y + rowH > pageH - margin) nextPage()
                        if (rIdx == 0) {
                            canvas.drawRect(margin, y, margin + contentW, y + rowH, headerBg)
                            cellPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        } else {
                            cellPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                        }
                        for (cIdx in 0 until cols) {
                            val left = margin + cIdx * colW
                            canvas.drawRect(left, y, left + colW, y + rowH, borderPaint)
                            val txt = row.getOrNull(cIdx).orEmpty().take(36)
                            canvas.drawText(txt, left + 6f, y + 17f, cellPaint)
                        }
                        y += rowH
                    }
                    y += 12f
                    continue
                }

                val textSize = when {
                    block.fontSizeSp in 10..32 -> block.fontSizeSp.toFloat() * 0.85f
                    block.type == DocBlockType.HEADING1 -> 20f
                    block.type == DocBlockType.HEADING2 -> 15.5f
                    block.type == DocBlockType.QUOTE -> 12.5f
                    else -> 12f
                }
                val isItalic = block.italic || block.type == DocBlockType.QUOTE
                val isBold = block.bold || block.type == DocBlockType.HEADING1 || block.type == DocBlockType.HEADING2
                val style = when {
                    isBold && isItalic -> Typeface.BOLD_ITALIC
                    isBold -> Typeface.BOLD
                    isItalic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.textSize = textSize
                    typeface = Typeface.create(Typeface.SANS_SERIF, style)
                    isUnderlineText = block.underline
                    isStrikeThruText = block.strikethrough
                    color = parsePdfColor(block.colorHex)
                }

                val displayTxt = when (block.type) {
                    DocBlockType.BULLET -> "•  ${block.text}"
                    DocBlockType.NUMBERED -> {
                        numberedCounter++
                        "$numberedCounter.  ${block.text}"
                    }
                    else -> block.text
                }
                val leftPad = if (block.type == DocBlockType.QUOTE) 16f else 0f
                val align = when (block.alignment) {
                    DocAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
                    DocAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                    DocAlignment.LEFT -> Layout.Alignment.ALIGN_NORMAL
                }
                val layout = StaticLayout.Builder.obtain(displayTxt, 0, displayTxt.length, paint, (contentW - leftPad).toInt().coerceAtLeast(100))
                    .setAlignment(align)
                    .setLineSpacing(4f, 1.15f)
                    .build()

                if (y + layout.height > pageH - margin - 18f) {
                    nextPage()
                }
                if (block.highlightHex.length == 6) {
                    runCatching {
                        val hiPaint = Paint().apply { color = Color.parseColor("#${block.highlightHex}") }
                        canvas.drawRoundRect(margin + leftPad - 3f, y - 2f, pageW - margin + 3f, y + layout.height + 3f, 4f, 4f, hiPaint)
                    }
                }
                if (block.type == DocBlockType.QUOTE) {
                    val barPaint = Paint().apply { color = Color.parseColor("#38BDF8") }
                    canvas.drawRect(margin + 2f, y, margin + 6f, y + layout.height, barPaint)
                }
                canvas.save()
                canvas.translate(margin + leftPad, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + when (block.type) {
                    DocBlockType.HEADING1 -> 14f
                    DocBlockType.HEADING2 -> 10f
                    else -> 8f
                }
            }

            drawFooter(canvas, pageW, pageH, pageNum)
            pdf.finishPage(page)
            FileOutputStream(outPdf).use { pdf.writeTo(it) }
            pdf.close()
            outPdf
        }
    }

    private fun drawFooter(canvas: android.graphics.Canvas, pageW: Int, pageH: Int, pageNum: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Trang $pageNum • Xuất từ OmniSuite Pro", pageW / 2f, pageH - 22f, p)
    }

    private fun parsePdfColor(hex: String): Int {
        val clean = hex.trimStart('#').uppercase()
        if (clean == "FFFFFF" || clean.length != 6) return Color.parseColor("#0F172A")
        return runCatching { Color.parseColor("#$clean") }.getOrDefault(Color.parseColor("#0F172A"))
    }

    private fun buildDocumentXml(blocks: List<DocBlock>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
        var numIdx = 0
        for (b in blocks) {
            if (b.type != DocBlockType.NUMBERED) numIdx = 0
            if (b.type == DocBlockType.DIVIDER) {
                sb.append("""<w:p><w:pPr><w:pBdr><w:bottom w:val="single" w:sz="6" w:space="1" w:color="CBD5E1"/></w:pBdr></w:pPr><w:r><w:t>---</w:t></w:r></w:p>""")
            } else if (b.type == DocBlockType.IMAGE) {
                val caption = b.text.ifBlank { "[Hình ảnh: ${File(b.imagePath).name}]" }
                sb.append("<w:p><w:r><w:t xml:space=\"preserve\">${xmlEscape(caption)}</w:t></w:r></w:p>")
            } else if (b.type == DocBlockType.TABLE && b.tableRows.isNotEmpty()) {
                sb.append("<w:tbl><w:tblPr><w:tblBorders>")
                listOf("top", "left", "bottom", "right", "insideH", "insideV").forEach { side ->
                    sb.append("""<w:$side w:val="single" w:sz="4" w:space="0" w:color="CBD5E1"/>""")
                }
                sb.append("</w:tblBorders></w:tblPr>")
                for (row in b.tableRows) {
                    sb.append("<w:tr>")
                    for (cell in row) {
                        sb.append("<w:tc><w:p><w:r><w:t xml:space=\"preserve\">${xmlEscape(cell)}</w:t></w:r></w:p></w:tc>")
                    }
                    sb.append("</w:tr>")
                }
                sb.append("</w:tbl>")
            } else {
                sb.append("<w:p><w:pPr>")
                when (b.type) {
                    DocBlockType.HEADING1 -> sb.append("""<w:pStyle w:val="Heading1"/>""")
                    DocBlockType.HEADING2 -> sb.append("""<w:pStyle w:val="Heading2"/>""")
                    DocBlockType.BULLET, DocBlockType.NUMBERED -> sb.append("""<w:pStyle w:val="ListParagraph"/>""")
                    DocBlockType.QUOTE -> sb.append("""<w:pStyle w:val="Quote"/><w:pBdr><w:left w:val="single" w:sz="18" w:space="8" w:color="38BDF8"/></w:pBdr>""")
                    else -> Unit
                }
                sb.append("""<w:jc w:val="${b.alignment.xmlValue}"/>""")
                if (b.highlightHex.length == 6) {
                    sb.append("""<w:shd w:val="clear" w:color="auto" w:fill="${b.highlightHex}"/>""")
                }
                sb.append("</w:pPr><w:r><w:rPr>")
                if (b.bold || b.type == DocBlockType.HEADING1 || b.type == DocBlockType.HEADING2) sb.append("<w:b/>")
                if (b.italic || b.type == DocBlockType.QUOTE) sb.append("<w:i/>")
                if (b.underline) sb.append("""<w:u w:val="single"/>""")
                if (b.strikethrough) sb.append("<w:strike/>")
                val sz = when {
                    b.fontSizeSp in 10..32 -> b.fontSizeSp * 2
                    b.type == DocBlockType.HEADING1 -> 36
                    b.type == DocBlockType.HEADING2 -> 28
                    else -> 22
                }
                sb.append("""<w:sz w:val="$sz"/>""")
                if (b.colorHex.length == 6 && b.colorHex != "FFFFFF") {
                    sb.append("""<w:color w:val="${b.colorHex}"/>""")
                }
                sb.append("</w:rPr>")
                val text = when (b.type) {
                    DocBlockType.BULLET -> if (!b.text.startsWith("•")) "• ${b.text}" else b.text
                    DocBlockType.NUMBERED -> {
                        numIdx++
                        "$numIdx. ${b.text}"
                    }
                    else -> b.text
                }
                sb.append("""<w:t xml:space="preserve">${xmlEscape(text)}</w:t>""")
                sb.append("</w:r></w:p>")
            }
        }
        sb.append("<w:sectPr/></w:body></w:document>")
        return sb.toString()
    }

    private fun writeZipText(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun extractReadableStrings(file: File): String {
        val bytes = file.readBytes()
        val text = String(bytes, Charsets.UTF_8)
        return text.replace(Regex("[^\\p{L}\\p{N}\\p{P}\\s]"), " ")
            .replace(Regex(" {3,}"), "\n")
            .trim()
    }

    internal fun xmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    private const val WORD_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>
  <w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:rPr><w:b/><w:sz w:val="36"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:rPr><w:b/><w:sz w:val="28"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="ListParagraph"><w:name w:val="List Paragraph"/></w:style>
</w:styles>"""
}
