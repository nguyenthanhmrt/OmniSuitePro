package com.omnisuite.pro.office

import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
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

enum class SlideTheme(
    val labelVi: String,
    val bgTopHex: String,
    val bgBottomHex: String,
    val titleHex: String,
    val bodyHex: String,
    val accentHex: String
) {
    MIDNIGHT_GLASS("Đêm Kính", "#0B1120", "#1E1B4B", "#F8FAFC", "#CBD5E1", "#38BDF8"),
    AURORA_INDIGO("Cực Quang", "#111827", "#312E81", "#FFFFFF", "#E0E7FF", "#A855F7"),
    EMERALD_SLATE("Ngọc Lục", "#052E16", "#0F172A", "#F0FDF4", "#BBF7D0", "#10B981"),
    EXECUTIVE_LIGHT("Tối Giản Sáng", "#F8FAFC", "#E2E8F0", "#0F172A", "#334155", "#2563EB")
}

enum class SlideLayoutType(val labelVi: String) {
    TITLE_BODY("Tiêu đề + Ý chính"),
    TITLE_COVER("Trang bìa trung tâm"),
    TWO_COLUMN("Chia 2 cột"),
    BIG_QUOTE("Trích dẫn nổi bật")
}

data class SlideItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val bodyLines: List<String>,
    val notes: String = "",
    val theme: SlideTheme = SlideTheme.MIDNIGHT_GLASS,
    val layout: SlideLayoutType = SlideLayoutType.TITLE_BODY
)

data class PresentationModel(
    val title: String,
    val slides: List<SlideItem>
)

object PptxEngine {

    suspend fun load(file: File): Result<PresentationModel> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = mutableMapOf<String, String>()
            ZipInputStream(FileInputStream(file)).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    if (e.name.endsWith(".xml") || e.name.endsWith(".json")) {
                        entries[e.name] = zis.readBytes().toString(Charsets.UTF_8)
                    }
                    zis.closeEntry()
                    e = zis.nextEntry
                }
            }

            val slidePaths = entries.keys
                .filter { it.startsWith("ppt/slides/slide") && it.endsWith(".xml") }
                .sortedBy { Regex("slide([0-9]+)\\.xml").find(it)?.groupValues?.get(1)?.toIntOrNull() ?: 999 }
            val metaList = entries["ppt/omnisuite_slides_meta.json"]?.let { parseSlidesMeta(it) }

            val slides = slidePaths.mapIndexed { idx, path ->
                val texts = extractParagraphTexts(entries[path] ?: "")
                val slideNo = idx + 1
                val notesXml = entries["ppt/notesSlides/notesSlide$slideNo.xml"]
                val xmlNotes = notesXml?.let { extractParagraphTexts(it).joinToString("\n") } ?: ""
                val title = texts.firstOrNull().orEmpty().ifBlank { "Trang trình chiếu $slideNo" }
                val body = if (texts.size > 1) texts.drop(1) else emptyList()
                val meta = metaList?.getOrNull(idx)
                SlideItem(
                    title = title,
                    bodyLines = body,
                    notes = meta?.first?.ifBlank { xmlNotes } ?: xmlNotes,
                    theme = meta?.second ?: SlideTheme.MIDNIGHT_GLASS,
                    layout = meta?.third ?: SlideLayoutType.TITLE_BODY
                )
            }.ifEmpty {
                listOf(SlideItem(title = file.nameWithoutExtension, bodyLines = listOf("Chạm để chỉnh sửa nội dung slide")))
            }

            PresentationModel(file.nameWithoutExtension, slides)
        }
    }

    private fun extractParagraphTexts(xml: String): List<String> {
        val list = mutableListOf<String>()
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        var inP = false
        var inT = false
        var inFld = false
        val pBuf = StringBuilder()
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':') ?: ""
            when (ev) {
                XmlPullParser.START_TAG -> when (tag) {
                    "p" -> {
                        inP = true
                        pBuf.clear()
                    }
                    "fld" -> inFld = true
                    "t" -> if (inP && !inFld) inT = true
                    "br" -> if (inP) pBuf.append("\n")
                }
                XmlPullParser.TEXT -> if (inP && inT && !inFld) pBuf.append(parser.text ?: "")
                XmlPullParser.END_TAG -> when (tag) {
                    "t" -> inT = false
                    "fld" -> inFld = false
                    "p" -> {
                        val txt = pBuf.toString().replace(Regex("\\s{2,}"), " ").trim()
                        if (txt.isNotEmpty()) list.add(txt)
                        inP = false
                    }
                }
            }
            ev = parser.next()
        }
        return list
    }

    private fun buildSlidesMeta(slides: List<SlideItem>): String {
        val arr = JSONArray()
        slides.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("notes", s.notes)
                    put("theme", s.theme.name)
                    put("layout", s.layout.name)
                }
            )
        }
        return arr.toString()
    }

    private fun parseSlidesMeta(jsonStr: String): List<Triple<String, SlideTheme, SlideLayoutType>>? {
        return runCatching {
            val arr = JSONArray(jsonStr)
            List(arr.length()) { idx ->
                val o = arr.getJSONObject(idx)
                val notes = o.optString("notes", "")
                val theme = runCatching { SlideTheme.valueOf(o.optString("theme")) }.getOrDefault(SlideTheme.MIDNIGHT_GLASS)
                val layout = runCatching { SlideLayoutType.valueOf(o.optString("layout")) }.getOrDefault(SlideLayoutType.TITLE_BODY)
                Triple(notes, theme, layout)
            }
        }.getOrNull()
    }

    suspend fun save(file: File, model: PresentationModel): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            file.parentFile?.mkdirs()
            val count = model.slides.size.coerceAtLeast(1)
            ZipOutputStream(FileOutputStream(file)).use { zos ->
                writeEntry(zos, "[Content_Types].xml", buildContentTypes(count))
                writeEntry(zos, "_rels/.rels", ROOT_RELS)
                writeEntry(zos, "ppt/presentation.xml", buildPresentationXml(count))
                writeEntry(zos, "ppt/_rels/presentation.xml.rels", buildPresentationRels(count))
                writeEntry(zos, "ppt/omnisuite_slides_meta.json", buildSlidesMeta(model.slides))
                model.slides.forEachIndexed { idx, slide ->
                    writeEntry(zos, "ppt/slides/slide${idx + 1}.xml", buildSlideXml(slide))
                }
            }
            file
        }
    }

    fun createDefaultTemplate(title: String): PresentationModel = PresentationModel(
        title = title,
        slides = listOf(
            SlideItem(
                title = title,
                bodyLines = listOf("Bài thuyết trình được tạo bằng OmniSuite Pro", "Hỗ trợ trình chiếu toàn màn hình 120Hz"),
                notes = "Mở đầu bài thuyết trình ngắn gọn và ấn tượng.",
                theme = SlideTheme.MIDNIGHT_GLASS
            ),
            SlideItem(
                title = "Nội dung chính",
                bodyLines = listOf("Điểm nhấn 1: Nhanh chóng & trực quan", "Điểm nhấn 2: Xuất trực tiếp sang PPTX & PDF", "Điểm nhấn 3: Chỉnh sửa mọi lúc mọi nơi"),
                notes = "Giải thích chi tiết từng điểm.",
                theme = SlideTheme.AURORA_INDIGO
            )
        )
    )

    suspend fun exportToPdf(model: PresentationModel, outPdf: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            outPdf.parentFile?.mkdirs()
            val pdf = PdfDocument()
            val w = 960
            val h = 540

            model.slides.forEachIndexed { index, slide ->
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, index + 1).create())
                val canvas = page.canvas
                val bgPaint = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, w.toFloat(), h.toFloat(),
                        Color.parseColor(slide.theme.bgTopHex),
                        Color.parseColor(slide.theme.bgBottomHex),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

                val accentPaint = Paint().apply { color = Color.parseColor(slide.theme.accentHex) }
                canvas.drawRect(56f, 64f, 140f, 70f, accentPaint)

                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor(slide.theme.titleHex)
                    textSize = if (slide.layout == SlideLayoutType.TITLE_COVER) 44f else 36f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val titleAlign = if (slide.layout == SlideLayoutType.TITLE_COVER || slide.layout == SlideLayoutType.BIG_QUOTE) {
                    Layout.Alignment.ALIGN_CENTER
                } else Layout.Alignment.ALIGN_NORMAL
                val titleLayout = StaticLayout.Builder.obtain(slide.title, 0, slide.title.length, titlePaint, w - 112)
                    .setAlignment(titleAlign)
                    .build()
                val titleTop = if (slide.layout == SlideLayoutType.TITLE_COVER) 180f else 88f
                canvas.save()
                canvas.translate(56f, titleTop)
                titleLayout.draw(canvas)
                canvas.restore()

                val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor(slide.theme.bodyHex)
                    textSize = if (slide.layout == SlideLayoutType.BIG_QUOTE) 25f else 21f
                    typeface = Typeface.create(Typeface.SANS_SERIF, if (slide.layout == SlideLayoutType.BIG_QUOTE) Typeface.ITALIC else Typeface.NORMAL)
                }
                var y = titleTop + titleLayout.height + 28f
                if (slide.layout == SlideLayoutType.TWO_COLUMN && slide.bodyLines.size >= 2) {
                    val mid = (slide.bodyLines.size + 1) / 2
                    val leftLines = slide.bodyLines.take(mid)
                    val rightLines = slide.bodyLines.drop(mid)
                    val colW = (w - 150) / 2
                    var ly = y
                    leftLines.forEach { line ->
                        val l = StaticLayout.Builder.obtain("•  $line", 0, line.length + 3, bodyPaint, colW).setLineSpacing(4f, 1.18f).build()
                        if (ly + l.height < h - 48f) {
                            canvas.save(); canvas.translate(56f, ly); l.draw(canvas); canvas.restore()
                            ly += l.height + 12f
                        }
                    }
                    var ry = y
                    rightLines.forEach { line ->
                        val l = StaticLayout.Builder.obtain("•  $line", 0, line.length + 3, bodyPaint, colW).setLineSpacing(4f, 1.18f).build()
                        if (ry + l.height < h - 48f) {
                            canvas.save(); canvas.translate(56f + colW + 38f, ry); l.draw(canvas); canvas.restore()
                            ry += l.height + 12f
                        }
                    }
                } else {
                    for (line in slide.bodyLines) {
                        val prefix = if (slide.layout == SlideLayoutType.TITLE_COVER || slide.layout == SlideLayoutType.BIG_QUOTE) "" else "•  "
                        val txt = "$prefix$line"
                        val layout = StaticLayout.Builder.obtain(txt, 0, txt.length, bodyPaint, w - 128)
                            .setAlignment(titleAlign)
                            .setLineSpacing(4f, 1.2f)
                            .build()
                        if (y + layout.height < h - 48f) {
                            canvas.save()
                            canvas.translate(64f, y)
                            layout.draw(canvas)
                            canvas.restore()
                            y += layout.height + 14f
                        }
                    }
                }

                val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor(slide.theme.bodyHex)
                    alpha = 150
                    textSize = 13f
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText("${index + 1} / ${model.slides.size}", w - 42f, h - 24f, footer)
                pdf.finishPage(page)
            }

            FileOutputStream(outPdf).use { pdf.writeTo(it) }
            pdf.close()
            outPdf
        }
    }

    private fun buildContentTypes(count: Int): String {
        val overrides = (1..count).joinToString("") {
            """<Override PartName="/ppt/slides/slide$it.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  $overrides
</Types>"""
    }

    private fun buildPresentationXml(count: Int): String {
        val ids = (1..count).joinToString("") {
            """<p:sldId id="${255 + it}" r:id="rId$it"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldIdLst>$ids</p:sldIdLst>
  <p:sldSz cx="12192000" cy="6858000"/>
</p:presentation>"""
    }

    private fun buildPresentationRels(count: Int): String {
        val rels = (1..count).joinToString("") {
            """<Relationship Id="rId$it" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$it.xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$rels</Relationships>"""
    }

    private fun buildSlideXml(slide: SlideItem): String {
        val bodyParas = slide.bodyLines.joinToString("") { line ->
            """<a:p><a:r><a:rPr lang="vi-VN" sz="2000"/><a:t>${DocxEngine.xmlEscape(line)}</a:t></a:r></a:p>"""
        }.ifEmpty { """<a:p><a:endParaRPr lang="vi-VN"/></a:p>""" }

        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
       xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr/>
      <p:sp>
        <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr><a:xfrm><a:off x="685800" y="457200"/><a:ext cx="10820400" cy="1143000"/></a:xfrm></p:spPr>
        <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:rPr lang="vi-VN" sz="3600" b="1"/><a:t>${DocxEngine.xmlEscape(slide.title)}</a:t></a:r></a:p></p:txBody>
      </p:sp>
      <p:sp>
        <p:nvSpPr><p:cNvPr id="3" name="Content"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr><a:xfrm><a:off x="685800" y="1828800"/><a:ext cx="10820400" cy="4343400"/></a:xfrm></p:spPr>
        <p:txBody><a:bodyPr/><a:lstStyle/>$bodyParas</p:txBody>
      </p:sp>
    </p:spTree>
  </p:cSld>
</p:sld>"""
    }

    private fun writeEntry(zos: ZipOutputStream, name: String, text: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(text.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private const val ROOT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""
}
