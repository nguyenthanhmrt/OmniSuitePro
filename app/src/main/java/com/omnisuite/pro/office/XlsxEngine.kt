package com.omnisuite.pro.office

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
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
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt

enum class CellNumberFormat(val labelVi: String, val badge: String) {
    AUTO("Tự động", "Auto"),
    VND("Tiền VNĐ", "₫"),
    USD("Tiền USD", "$"),
    PERCENT("Phần trăm", "%"),
    DECIMAL("Số thập phân", "#,##")
}

enum class CellAlign(val labelVi: String) {
    LEFT("Trái"),
    CENTER("Giữa"),
    RIGHT("Phải")
}

data class CellStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val textColorHex: String = "",
    val bgColorHex: String = "",
    val alignment: CellAlign = CellAlign.LEFT,
    val numberFormat: CellNumberFormat = CellNumberFormat.AUTO
)

data class SheetModel(
    val name: String,
    val rowCount: Int,
    val colCount: Int,
    val cells: Map<Pair<Int, Int>, String>, // (row, col) -> raw value or "=SUM(A1:A5)"
    val styles: Map<Pair<Int, Int>, CellStyle> = emptyMap(),
    val colWidthsDp: Map<Int, Int> = emptyMap()
)

data class WorkbookModel(
    val title: String,
    val sheets: List<SheetModel>
)

data class FormulaDocItem(
    val name: String,
    val syntax: String,
    val descriptionVi: String,
    val template: String
)

object XlsxEngine {

    val formulaCatalog: List<FormulaDocItem> = listOf(
        FormulaDocItem("SUM", "=SUM(A1:A5)", "Tính tổng vùng số", "=SUM(A2:A6)"),
        FormulaDocItem("AVERAGE", "=AVERAGE(A1:A5)", "Tính trung bình cộng", "=AVERAGE(A2:A6)"),
        FormulaDocItem("MIN", "=MIN(A1:A5)", "Tìm giá trị nhỏ nhất", "=MIN(A2:A6)"),
        FormulaDocItem("MAX", "=MAX(A1:A5)", "Tìm giá trị lớn nhất", "=MAX(A2:A6)"),
        FormulaDocItem("COUNT", "=COUNT(A1:A5)", "Đếm số ô chứa số", "=COUNT(A2:A6)"),
        FormulaDocItem("COUNTA", "=COUNTA(A1:A5)", "Đếm số ô không trống", "=COUNTA(A2:A6)"),
        FormulaDocItem("MEDIAN", "=MEDIAN(A1:A5)", "Tìm trung vị dãy số", "=MEDIAN(A2:A6)"),
        FormulaDocItem("PRODUCT", "=PRODUCT(A1:A5)", "Nhân các giá trị số", "=PRODUCT(B2:C2)"),
        FormulaDocItem("IF", "=IF(B2>=10, Đạt, Chưa)", "Điều kiện Đúng/Sai", "=IF(D2>=500000, Cao, Thường)"),
        FormulaDocItem("ROUND", "=ROUND(A1, 2)", "Làm tròn n chữ số thập phân", "=ROUND(D2, 0)"),
        FormulaDocItem("ABS", "=ABS(A1)", "Lấy giá trị tuyệt đối", "=ABS(B2-C2)"),
        FormulaDocItem("SQRT", "=SQRT(A1)", "Tính căn bậc hai", "=SQRT(B2)"),
        FormulaDocItem("POWER", "=POWER(A1, 2)", "Tính lũy thừa mũ n", "=POWER(B2, 2)"),
        FormulaDocItem("CONCAT", "=CONCAT(A2, \" - \", B2)", "Nối nhiều chuỗi / ô", "=CONCAT(A2, \" \", B2)"),
        FormulaDocItem("UPPER", "=UPPER(A2)", "Chuyển sang CHỮ IN HOA", "=UPPER(A2)"),
        FormulaDocItem("LOWER", "=LOWER(A2)", "Chuyển sang chữ thường", "=LOWER(A2)"),
        FormulaDocItem("LEN", "=LEN(A2)", "Đếm độ dài ký tự", "=LEN(A2)"),
        FormulaDocItem("TODAY", "=TODAY()", "Hiển thị ngày hôm nay", "=TODAY()")
    )

    fun colIndexToLetters(colIndex: Int): String {
        var idx = colIndex
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.insert(0, ('A' + (idx % 26)))
            idx = idx / 26 - 1
        }
        return sb.toString()
    }

    fun lettersToColIndex(letters: String): Int {
        var res = 0
        for (ch in letters.uppercase(Locale.ROOT)) {
            if (ch in 'A'..'Z') res = res * 26 + (ch - 'A' + 1)
        }
        return (res - 1).coerceAtLeast(0)
    }

    fun parseCellRef(ref: String): Pair<Int, Int>? {
        val m = Regex("^([A-Za-z]+)([0-9]+)$").matchEntire(ref.trim()) ?: return null
        val col = lettersToColIndex(m.groupValues[1])
        val row = (m.groupValues[2].toIntOrNull() ?: return null) - 1
        return if (row >= 0 && col >= 0) row to col else null
    }

    /**
     * Dịch tự động tham chiếu hàng trong công thức khi kéo/điền xuống (Fill-Down).
     * VD: "=B2*C2" với deltaRow = +1 -> "=B3*C3"
     */
    fun shiftFormulaRow(raw: String, deltaRow: Int): String {
        if (!raw.startsWith("=") || deltaRow == 0) return raw
        return "=" + Regex("([A-Za-z]+)([0-9]+)").replace(raw.drop(1)) { m ->
            val colLetters = m.groupValues[1]
            val oldRow = m.groupValues[2].toIntOrNull() ?: 1
            val newRow = (oldRow + deltaRow).coerceAtLeast(1)
            "$colLetters$newRow"
        }
    }

    fun insertRow(sheet: SheetModel, atRow: Int): SheetModel {
        val newCells = mutableMapOf<Pair<Int, Int>, String>()
        sheet.cells.forEach { (pos, v) ->
            val nr = if (pos.first >= atRow) pos.first + 1 else pos.first
            newCells[nr to pos.second] = v
        }
        val newStyles = mutableMapOf<Pair<Int, Int>, CellStyle>()
        sheet.styles.forEach { (pos, s) ->
            val nr = if (pos.first >= atRow) pos.first + 1 else pos.first
            newStyles[nr to pos.second] = s
        }
        return sheet.copy(rowCount = sheet.rowCount + 1, cells = newCells, styles = newStyles)
    }

    fun deleteRow(sheet: SheetModel, atRow: Int): SheetModel {
        if (sheet.rowCount <= 2) return sheet
        val newCells = mutableMapOf<Pair<Int, Int>, String>()
        sheet.cells.forEach { (pos, v) ->
            when {
                pos.first < atRow -> newCells[pos] = v
                pos.first > atRow -> newCells[(pos.first - 1) to pos.second] = v
            }
        }
        val newStyles = mutableMapOf<Pair<Int, Int>, CellStyle>()
        sheet.styles.forEach { (pos, s) ->
            when {
                pos.first < atRow -> newStyles[pos] = s
                pos.first > atRow -> newStyles[(pos.first - 1) to pos.second] = s
            }
        }
        return sheet.copy(rowCount = (sheet.rowCount - 1).coerceAtLeast(10), cells = newCells, styles = newStyles)
    }

    fun insertColumn(sheet: SheetModel, atCol: Int): SheetModel {
        val newCells = mutableMapOf<Pair<Int, Int>, String>()
        sheet.cells.forEach { (pos, v) ->
            val nc = if (pos.second >= atCol) pos.second + 1 else pos.second
            newCells[pos.first to nc] = v
        }
        val newStyles = mutableMapOf<Pair<Int, Int>, CellStyle>()
        sheet.styles.forEach { (pos, s) ->
            val nc = if (pos.second >= atCol) pos.second + 1 else pos.second
            newStyles[pos.first to nc] = s
        }
        val newWidths = mutableMapOf<Int, Int>()
        sheet.colWidthsDp.forEach { (c, w) ->
            newWidths[if (c >= atCol) c + 1 else c] = w
        }
        return sheet.copy(colCount = sheet.colCount + 1, cells = newCells, styles = newStyles, colWidthsDp = newWidths)
    }

    fun deleteColumn(sheet: SheetModel, atCol: Int): SheetModel {
        if (sheet.colCount <= 2) return sheet
        val newCells = mutableMapOf<Pair<Int, Int>, String>()
        sheet.cells.forEach { (pos, v) ->
            when {
                pos.second < atCol -> newCells[pos] = v
                pos.second > atCol -> newCells[pos.first to (pos.second - 1)] = v
            }
        }
        val newStyles = mutableMapOf<Pair<Int, Int>, CellStyle>()
        sheet.styles.forEach { (pos, s) ->
            when {
                pos.second < atCol -> newStyles[pos] = s
                pos.second > atCol -> newStyles[pos.first to (pos.second - 1)] = s
            }
        }
        return sheet.copy(colCount = (sheet.colCount - 1).coerceAtLeast(5), cells = newCells, styles = newStyles)
    }

    fun formatDisplayValue(sheet: SheetModel, row: Int, col: Int, globalVnd: Boolean = false): String {
        val evaluated = evaluateCell(sheet, row, col)
        val style = sheet.styles[row to col]
        val fmt = when {
            style != null && style.numberFormat != CellNumberFormat.AUTO -> style.numberFormat
            globalVnd && row > 0 -> CellNumberFormat.VND
            else -> CellNumberFormat.AUTO
        }
        val num = evaluated.toDoubleOrNull() ?: return evaluated
        return when (fmt) {
            CellNumberFormat.AUTO -> evaluated
            CellNumberFormat.VND -> NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(num.toLong()) + " ₫"
            CellNumberFormat.USD -> "$" + NumberFormat.getNumberInstance(Locale.US).format(num)
            CellNumberFormat.PERCENT -> formatNumber(num * 100.0) + "%"
            CellNumberFormat.DECIMAL -> String.format(Locale.forLanguageTag("vi-VN"), "%,.2f", num)
        }
    }

    fun evaluateCell(sheet: SheetModel, row: Int, col: Int, depth: Int = 0): String {
        val raw = sheet.cells[row to col] ?: return ""
        if (!raw.startsWith("=") || depth > 8) return raw
        val expr = raw.drop(1).trim()
        return runCatching {
            evaluateExpression(sheet, expr, depth + 1)
        }.getOrDefault("#ERR")
    }

    private fun evaluateExpression(sheet: SheetModel, expr: String, depth: Int): String {
        val upper = expr.uppercase(Locale.ROOT)
        return when {
            upper == "TODAY()" -> SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
            upper.startsWith("SUM(") && upper.endsWith(")") -> {
                formatNumber(collectRangeNumbers(sheet, innerArg(expr), depth).sum())
            }
            (upper.startsWith("AVERAGE(") || upper.startsWith("AVG(")) && upper.endsWith(")") -> {
                val nums = collectRangeNumbers(sheet, innerArg(expr), depth)
                if (nums.isEmpty()) "0" else formatNumber(nums.average())
            }
            upper.startsWith("MIN(") && upper.endsWith(")") -> {
                val nums = collectRangeNumbers(sheet, innerArg(expr), depth)
                if (nums.isEmpty()) "0" else formatNumber(nums.min())
            }
            upper.startsWith("MAX(") && upper.endsWith(")") -> {
                val nums = collectRangeNumbers(sheet, innerArg(expr), depth)
                if (nums.isEmpty()) "0" else formatNumber(nums.max())
            }
            upper.startsWith("COUNT(") && upper.endsWith(")") -> {
                collectRangeNumbers(sheet, innerArg(expr), depth).size.toString()
            }
            upper.startsWith("COUNTA(") && upper.endsWith(")") -> {
                collectRangeStrings(sheet, innerArg(expr), depth).count { it.isNotBlank() }.toString()
            }
            upper.startsWith("PRODUCT(") && upper.endsWith(")") -> {
                val nums = collectRangeNumbers(sheet, innerArg(expr), depth)
                if (nums.isEmpty()) "0" else formatNumber(nums.fold(1.0) { acc, d -> acc * d })
            }
            upper.startsWith("MEDIAN(") && upper.endsWith(")") -> {
                val nums = collectRangeNumbers(sheet, innerArg(expr), depth).sorted()
                when {
                    nums.isEmpty() -> "0"
                    nums.size % 2 == 1 -> formatNumber(nums[nums.size / 2])
                    else -> formatNumber((nums[nums.size / 2 - 1] + nums[nums.size / 2]) / 2.0)
                }
            }
            upper.startsWith("IF(") && upper.endsWith(")") -> {
                val args = splitTopLevelArgs(innerArg(expr))
                if (args.size < 3) "#ERR" else {
                    val condTrue = evalCondition(sheet, args[0], depth)
                    val branch = (if (condTrue) args[1] else args[2]).trim().trim('"')
                    if (parseCellRef(branch) != null) {
                        val ref = parseCellRef(branch)!!
                        evaluateCell(sheet, ref.first, ref.second, depth)
                    } else branch
                }
            }
            upper.startsWith("ROUND(") && upper.endsWith(")") -> {
                val args = splitTopLevelArgs(innerArg(expr))
                val v = resolveNumericArg(sheet, args.getOrNull(0) ?: "0", depth)
                val digits = resolveNumericArg(sheet, args.getOrNull(1) ?: "0", depth).toInt().coerceIn(0, 6)
                val factor = 10.0.pow(digits)
                formatNumber(round(v * factor) / factor)
            }
            upper.startsWith("ABS(") && upper.endsWith(")") -> {
                formatNumber(abs(resolveNumericArg(sheet, innerArg(expr), depth)))
            }
            upper.startsWith("SQRT(") && upper.endsWith(")") -> {
                val v = resolveNumericArg(sheet, innerArg(expr), depth)
                if (v < 0.0) "#NUM!" else formatNumber(sqrt(v))
            }
            upper.startsWith("POWER(") && upper.endsWith(")") -> {
                val args = splitTopLevelArgs(innerArg(expr))
                val base = resolveNumericArg(sheet, args.getOrNull(0) ?: "0", depth)
                val exp = resolveNumericArg(sheet, args.getOrNull(1) ?: "1", depth)
                formatNumber(base.pow(exp))
            }
            upper.startsWith("CONCAT(") && upper.endsWith(")") -> {
                splitTopLevelArgs(innerArg(expr)).joinToString("") { resolveTextArg(sheet, it, depth) }
            }
            upper.startsWith("UPPER(") && upper.endsWith(")") -> {
                resolveTextArg(sheet, innerArg(expr), depth).uppercase(Locale.getDefault())
            }
            upper.startsWith("LOWER(") && upper.endsWith(")") -> {
                resolveTextArg(sheet, innerArg(expr), depth).lowercase(Locale.getDefault())
            }
            upper.startsWith("LEN(") && upper.endsWith(")") -> {
                resolveTextArg(sheet, innerArg(expr), depth).length.toString()
            }
            else -> {
                val replaced = Regex("[A-Za-z]+[0-9]+").replace(expr) { m ->
                    val ref = parseCellRef(m.value)
                    val v = if (ref != null) evaluateCell(sheet, ref.first, ref.second, depth) else "0"
                    v.toDoubleOrNull()?.toString() ?: "0"
                }
                formatNumber(evalSimpleArithmetic(replaced))
            }
        }
    }

    private fun innerArg(expr: String): String {
        val open = expr.indexOf('(')
        val close = expr.lastIndexOf(')')
        return if (open in 0 until close) expr.substring(open + 1, close) else ""
    }

    private fun splitTopLevelArgs(s: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var depth = 0
        var inQuotes = false
        for (ch in s) {
            when {
                ch == '"' -> {
                    inQuotes = !inQuotes
                    cur.append(ch)
                }
                ch == '(' && !inQuotes -> {
                    depth++
                    cur.append(ch)
                }
                ch == ')' && !inQuotes -> {
                    depth--
                    cur.append(ch)
                }
                ch == ',' && depth == 0 && !inQuotes -> {
                    out.add(cur.toString().trim())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
        }
        if (cur.isNotEmpty()) out.add(cur.toString().trim())
        return out
    }

    private fun resolveNumericArg(sheet: SheetModel, token: String, depth: Int): Double {
        val t = token.trim()
        val ref = parseCellRef(t)
        if (ref != null) return evaluateCell(sheet, ref.first, ref.second, depth).toDoubleOrNull() ?: 0.0
        t.toDoubleOrNull()?.let { return it }
        return evaluateExpression(sheet, t, depth).toDoubleOrNull() ?: 0.0
    }

    private fun resolveTextArg(sheet: SheetModel, token: String, depth: Int): String {
        val t = token.trim()
        if (t.startsWith("\"") && t.endsWith("\"") && t.length >= 2) return t.substring(1, t.length - 1)
        val ref = parseCellRef(t)
        return if (ref != null) evaluateCell(sheet, ref.first, ref.second, depth) else t
    }

    private fun evalCondition(sheet: SheetModel, cond: String, depth: Int): Boolean {
        val ops = listOf(">=", "<=", "<>", "!=", "=", ">", "<")
        val op = ops.firstOrNull { cond.contains(it) } ?: return false
        val idx = cond.indexOf(op)
        val leftRaw = cond.substring(0, idx).trim()
        val rightRaw = cond.substring(idx + op.length).trim()
        val leftStr = resolveTextArg(sheet, leftRaw, depth)
        val rightStr = resolveTextArg(sheet, rightRaw, depth)
        val ln = leftStr.toDoubleOrNull()
        val rn = rightStr.toDoubleOrNull()
        if (ln != null && rn != null) {
            return when (op) {
                ">=" -> ln >= rn
                "<=" -> ln <= rn
                "<>", "!=" -> ln != rn
                "=" -> ln == rn
                ">" -> ln > rn
                "<" -> ln < rn
                else -> false
            }
        }
        return when (op) {
            "=" -> leftStr.equals(rightStr, ignoreCase = true)
            "<>", "!=" -> !leftStr.equals(rightStr, ignoreCase = true)
            else -> false
        }
    }

    private fun collectRangeStrings(sheet: SheetModel, arg: String, depth: Int): List<String> {
        val result = mutableListOf<String>()
        for (part in splitTopLevelArgs(arg)) {
            val trimmed = part.trim()
            if (trimmed.contains(":")) {
                val bounds = trimmed.split(":")
                val start = parseCellRef(bounds.getOrNull(0) ?: "")
                val end = parseCellRef(bounds.getOrNull(1) ?: "")
                if (start != null && end != null) {
                    for (r in minOf(start.first, end.first)..maxOf(start.first, end.first)) {
                        for (c in minOf(start.second, end.second)..maxOf(start.second, end.second)) {
                            result.add(evaluateCell(sheet, r, c, depth))
                        }
                    }
                }
            } else {
                result.add(resolveTextArg(sheet, trimmed, depth))
            }
        }
        return result
    }

    private fun collectRangeNumbers(sheet: SheetModel, arg: String, depth: Int): List<Double> {
        return collectRangeStrings(sheet, arg, depth).mapNotNull { it.toDoubleOrNull() }
    }

    private class ArithmeticParser(private val tokens: String) {
        private var idx = 0

        fun parseExpr(): Double {
            var left = parseTerm()
            while (idx < tokens.length && (tokens[idx] == '+' || tokens[idx] == '-')) {
                val op = tokens[idx++]
                val right = parseTerm()
                left = if (op == '+') left + right else left - right
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parseFactor()
            while (idx < tokens.length && (tokens[idx] == '*' || tokens[idx] == '/')) {
                val op = tokens[idx++]
                val right = parseFactor()
                left = if (op == '*') left * right else if (right != 0.0) left / right else 0.0
            }
            return left
        }

        private fun parseFactor(): Double {
            if (idx < tokens.length && tokens[idx] == '(') {
                idx++
                val v = parseExpr()
                if (idx < tokens.length && tokens[idx] == ')') idx++
                return v
            }
            val start = idx
            if (idx < tokens.length && (tokens[idx] == '-' || tokens[idx] == '+')) idx++
            while (idx < tokens.length && (tokens[idx].isDigit() || tokens[idx] == '.')) idx++
            return tokens.substring(start, idx).toDoubleOrNull() ?: 0.0
        }
    }

    private fun evalSimpleArithmetic(expr: String): Double {
        val tokens = expr.replace(" ", "")
        if (tokens.isEmpty()) return 0.0
        return ArithmeticParser(tokens).parseExpr()
    }

    private fun formatNumber(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "#ERR"
        return if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
    }

    suspend fun load(file: File): Result<WorkbookModel> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = file.extension.lowercase(Locale.ROOT)
            if (ext == "csv" || ext == "tsv") {
                val delim = if (ext == "tsv") '\t' else ','
                val lines = file.readLines(Charsets.UTF_8)
                val map = mutableMapOf<Pair<Int, Int>, String>()
                var maxCol = 8
                lines.forEachIndexed { r, line ->
                    val cells = parseCsvLine(line, delim)
                    maxCol = maxOf(maxCol, cells.size)
                    cells.forEachIndexed { c, value ->
                        if (value.isNotEmpty()) map[r to c] = value
                    }
                }
                return@runCatching WorkbookModel(
                    title = file.nameWithoutExtension,
                    sheets = listOf(SheetModel("Trang 1", maxOf(25, lines.size + 5), maxOf(10, maxCol + 2), map))
                )
            }

            val entries = mutableMapOf<String, String>()
            ZipInputStream(FileInputStream(file)).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    if (e.name.endsWith(".xml") || e.name.endsWith(".rels") || e.name.endsWith(".json")) {
                        entries[e.name] = zis.readBytes().toString(Charsets.UTF_8)
                    }
                    zis.closeEntry()
                    e = zis.nextEntry
                }
            }

            val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
            val sheetNames = entries["xl/workbook.xml"]?.let { parseSheetNames(it) } ?: emptyList()
            val savedMeta = entries["xl/omnisuite_meta.json"]?.let { parseOmniMeta(it) }
            val sheetFiles = entries.keys
                .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
                .sortedBy { Regex("sheet([0-9]+)\\.xml").find(it)?.groupValues?.get(1)?.toIntOrNull() ?: 999 }

            val sheets = sheetFiles.mapIndexed { index, path ->
                val xml = entries[path] ?: ""
                val cells = parseWorksheetXml(xml, sharedStrings)
                val maxR = (cells.keys.maxOfOrNull { it.first } ?: 0) + 12
                val maxC = (cells.keys.maxOfOrNull { it.second } ?: 0) + 4
                val metaPair = savedMeta?.getOrNull(index)
                SheetModel(
                    name = sheetNames.getOrNull(index) ?: "Sheet ${index + 1}",
                    rowCount = maxOf(25, maxR),
                    colCount = maxOf(10, maxC),
                    cells = cells,
                    styles = metaPair?.first ?: emptyMap(),
                    colWidthsDp = metaPair?.second ?: emptyMap()
                )
            }.ifEmpty {
                listOf(SheetModel("Sheet 1", 25, 10, emptyMap()))
            }

            WorkbookModel(file.nameWithoutExtension, sheets)
        }
    }

    private fun parseCsvLine(line: String, delim: Char): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delim && !inQuotes -> {
                    out.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val list = mutableListOf<String>()
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        var inSi = false
        var inT = false
        var inRPh = false
        val sb = StringBuilder()
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':') ?: ""
            when (ev) {
                XmlPullParser.START_TAG -> when (tag) {
                    "si" -> {
                        inSi = true
                        sb.clear()
                    }
                    "rPh" -> inRPh = true
                    "t" -> if (inSi && !inRPh) inT = true
                }
                XmlPullParser.TEXT -> if (inSi && inT && !inRPh) sb.append(parser.text ?: "")
                XmlPullParser.END_TAG -> when (tag) {
                    "t" -> inT = false
                    "rPh" -> inRPh = false
                    "si" -> {
                        list.add(sb.toString().trim())
                        inSi = false
                    }
                }
            }
            ev = parser.next()
        }
        return list
    }

    private fun buildOmniMeta(sheets: List<SheetModel>): String {
        val root = JSONArray()
        sheets.forEach { sheet ->
            val obj = JSONObject()
            val stylesArr = JSONArray()
            sheet.styles.forEach { (pos, st) ->
                stylesArr.put(
                    JSONObject().apply {
                        put("r", pos.first)
                        put("c", pos.second)
                        put("b", st.bold)
                        put("i", st.italic)
                        put("tc", st.textColorHex)
                        put("bg", st.bgColorHex)
                        put("al", st.alignment.name)
                        put("nf", st.numberFormat.name)
                    }
                )
            }
            obj.put("styles", stylesArr)
            val widthsObj = JSONObject()
            sheet.colWidthsDp.forEach { (c, w) -> widthsObj.put(c.toString(), w) }
            obj.put("widths", widthsObj)
            root.put(obj)
        }
        return root.toString()
    }

    private fun parseOmniMeta(jsonStr: String): List<Pair<Map<Pair<Int, Int>, CellStyle>, Map<Int, Int>>>? {
        return runCatching {
            val arr = JSONArray(jsonStr)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                val stylesMap = mutableMapOf<Pair<Int, Int>, CellStyle>()
                val sArr = obj.optJSONArray("styles") ?: JSONArray()
                for (k in 0 until sArr.length()) {
                    val o = sArr.getJSONObject(k)
                    stylesMap[o.getInt("r") to o.getInt("c")] = CellStyle(
                        bold = o.optBoolean("b", false),
                        italic = o.optBoolean("i", false),
                        textColorHex = o.optString("tc", ""),
                        bgColorHex = o.optString("bg", ""),
                        alignment = runCatching { CellAlign.valueOf(o.optString("al")) }.getOrDefault(CellAlign.LEFT),
                        numberFormat = runCatching { CellNumberFormat.valueOf(o.optString("nf")) }.getOrDefault(CellNumberFormat.AUTO)
                    )
                }
                val widthsMap = mutableMapOf<Int, Int>()
                val wObj = obj.optJSONObject("widths")
                wObj?.keys()?.forEach { key ->
                    key.toIntOrNull()?.let { c -> widthsMap[c] = wObj.optInt(key, 102) }
                }
                stylesMap to widthsMap
            }
        }.getOrNull()
    }

    private fun parseSheetNames(xml: String): List<String> {
        val names = mutableListOf<String>()
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && parser.name?.substringAfter(':') == "sheet") {
                val n = parser.getAttributeValue(null, "name")
                if (!n.isNullOrBlank()) names.add(n)
            }
            ev = parser.next()
        }
        return names
    }

    private fun parseWorksheetXml(xml: String, sharedStrings: List<String>): Map<Pair<Int, Int>, String> {
        val map = mutableMapOf<Pair<Int, Int>, String>()
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        var currentRef: Pair<Int, Int>? = null
        var cellType = ""
        var inV = false
        var inF = false
        var inT = false
        val vBuf = StringBuilder()
        val fBuf = StringBuilder()

        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':') ?: ""
            when (ev) {
                XmlPullParser.START_TAG -> when (tag) {
                    "c" -> {
                        currentRef = parseCellRef(parser.getAttributeValue(null, "r") ?: "")
                        cellType = parser.getAttributeValue(null, "t") ?: ""
                        vBuf.clear()
                        fBuf.clear()
                    }
                    "v" -> inV = true
                    "f" -> inF = true
                    "t" -> inT = true
                }
                XmlPullParser.TEXT -> {
                    val t = parser.text ?: ""
                    if (inF) fBuf.append(t)
                    else if (inV || inT) vBuf.append(t)
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "v" -> inV = false
                    "f" -> inF = false
                    "t" -> inT = false
                    "c" -> {
                        val ref = currentRef
                        if (ref != null) {
                            val value = when {
                                fBuf.isNotEmpty() -> "=${fBuf}"
                                cellType == "s" -> sharedStrings.getOrNull(vBuf.toString().toIntOrNull() ?: -1) ?: ""
                                else -> vBuf.toString()
                            }
                            if (value.isNotEmpty()) map[ref] = value
                        }
                        currentRef = null
                    }
                }
            }
            ev = parser.next()
        }
        return map
    }

    suspend fun save(file: File, model: WorkbookModel): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            file.parentFile?.mkdirs()
            if (file.extension.equals("csv", ignoreCase = true)) {
                val sheet = model.sheets.firstOrNull() ?: return@runCatching file
                val maxR = sheet.cells.keys.maxOfOrNull { it.first } ?: 0
                val maxC = sheet.cells.keys.maxOfOrNull { it.second } ?: 0
                val sb = StringBuilder()
                for (r in 0..maxR) {
                    val row = (0..maxC).map { c ->
                        val raw = sheet.cells[r to c].orEmpty()
                        if (raw.contains(',') || raw.contains('"') || raw.contains('\n')) {
                            "\"${raw.replace("\"", "\"\"")}\""
                        } else raw
                    }
                    sb.appendLine(row.joinToString(","))
                }
                file.writeText(sb.toString(), Charsets.UTF_8)
                return@runCatching file
            }

            ZipOutputStream(FileOutputStream(file)).use { zos ->
                writeEntry(zos, "[Content_Types].xml", buildContentTypes(model.sheets.size))
                writeEntry(zos, "_rels/.rels", ROOT_RELS)
                writeEntry(zos, "xl/workbook.xml", buildWorkbookXml(model.sheets))
                writeEntry(zos, "xl/_rels/workbook.xml.rels", buildWorkbookRels(model.sheets.size))
                writeEntry(zos, "xl/omnisuite_meta.json", buildOmniMeta(model.sheets))
                model.sheets.forEachIndexed { idx, sheet ->
                    writeEntry(zos, "xl/worksheets/sheet${idx + 1}.xml", buildSheetXml(sheet))
                }
            }
            file
        }
    }

    fun createDefaultTemplate(title: String): WorkbookModel {
        val cells = mapOf(
            (0 to 0) to "Hạng mục",
            (0 to 1) to "Số lượng",
            (0 to 2) to "Đơn giá",
            (0 to 3) to "Thành tiền",
            (0 to 4) to "Phân loại",
            (1 to 0) to "Sản phẩm A",
            (1 to 1) to "5",
            (1 to 2) to "120000",
            (1 to 3) to "=B2*C2",
            (1 to 4) to "=IF(D2>=500000, Cao, Thường)",
            (2 to 0) to "Sản phẩm B",
            (2 to 1) to "3",
            (2 to 2) to "250000",
            (2 to 3) to "=B3*C3",
            (2 to 4) to "=IF(D3>=500000, Cao, Thường)",
            (3 to 0) to "Tổng cộng",
            (3 to 1) to "=SUM(B2:B3)",
            (3 to 3) to "=SUM(D2:D3)"
        )
        val styles = mapOf(
            (0 to 0) to CellStyle(bold = true, bgColorHex = "DBEAFE"),
            (0 to 1) to CellStyle(bold = true, bgColorHex = "DBEAFE", alignment = CellAlign.RIGHT),
            (0 to 2) to CellStyle(bold = true, bgColorHex = "DBEAFE", alignment = CellAlign.RIGHT),
            (0 to 3) to CellStyle(bold = true, bgColorHex = "DBEAFE", alignment = CellAlign.RIGHT),
            (0 to 4) to CellStyle(bold = true, bgColorHex = "DBEAFE", alignment = CellAlign.CENTER),
            (3 to 0) to CellStyle(bold = true, bgColorHex = "D1FAE5"),
            (3 to 3) to CellStyle(bold = true, bgColorHex = "D1FAE5", numberFormat = CellNumberFormat.VND, alignment = CellAlign.RIGHT)
        )
        return WorkbookModel(title, listOf(SheetModel("Bảng tính 1", 25, 10, cells, styles)))
    }

    suspend fun exportToPdf(model: WorkbookModel, outPdf: File, globalVnd: Boolean = false): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                outPdf.parentFile?.mkdirs()
                val pdf = PdfDocument()
                val pageW = 842 // A4 Landscape
                val pageH = 595
                val margin = 32f
                var pageNo = 1

                val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#0F172A")
                    textSize = 14f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1E293B")
                    textSize = 10f
                }
                val borderPaint = Paint().apply {
                    color = Color.parseColor("#CBD5E1")
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                }
                val fillHeader = Paint().apply { color = Color.parseColor("#ECFDF5") }

                for (sheet in model.sheets) {
                    val usedMaxR = (sheet.cells.keys.maxOfOrNull { it.first } ?: 4).coerceAtMost(80)
                    val usedMaxC = (sheet.cells.keys.maxOfOrNull { it.second } ?: 5).coerceIn(3, 12)
                    val colCount = usedMaxC + 1
                    val colW = (pageW - margin * 2) / colCount
                    val rowH = 22f

                    var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo++).create())
                    var canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    canvas.drawText("${model.title} — ${sheet.name}", margin, margin + 12f, headerPaint)
                    var y = margin + 28f

                    for (r in 0..usedMaxR) {
                        if (y + rowH > pageH - margin) {
                            pdf.finishPage(page)
                            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo++).create())
                            canvas = page.canvas
                            canvas.drawColor(Color.WHITE)
                            y = margin
                        }
                        if (r == 0) canvas.drawRect(margin, y, margin + colW * colCount, y + rowH, fillHeader)
                        for (c in 0 until colCount) {
                            val left = margin + c * colW
                            val st = sheet.styles[r to c]
                            if (st != null && st.bgColorHex.length == 6) {
                                runCatching {
                                    val bg = Paint().apply { color = Color.parseColor("#${st.bgColorHex}") }
                                    canvas.drawRect(left, y, left + colW, y + rowH, bg)
                                }
                            }
                            canvas.drawRect(left, y, left + colW, y + rowH, borderPaint)

                            val bold = r == 0 || st?.bold == true
                            val italic = st?.italic == true
                            cellPaint.typeface = Typeface.create(
                                Typeface.SANS_SERIF,
                                when {
                                    bold && italic -> Typeface.BOLD_ITALIC
                                    bold -> Typeface.BOLD
                                    italic -> Typeface.ITALIC
                                    else -> Typeface.NORMAL
                                }
                            )
                            cellPaint.color = if (st != null && st.textColorHex.length == 6) {
                                runCatching { Color.parseColor("#${st.textColorHex}") }.getOrDefault(Color.parseColor("#1E293B"))
                            } else Color.parseColor("#1E293B")

                            val text = formatDisplayValue(sheet, r, c, globalVnd).take(22)
                            cellPaint.textAlign = when (st?.alignment) {
                                CellAlign.CENTER -> Paint.Align.CENTER
                                CellAlign.RIGHT -> Paint.Align.RIGHT
                                else -> Paint.Align.LEFT
                            }
                            val tx = when (st?.alignment) {
                                CellAlign.CENTER -> left + colW / 2f
                                CellAlign.RIGHT -> left + colW - 5f
                                else -> left + 5f
                            }
                            canvas.drawText(text, tx, y + 15f, cellPaint)
                        }
                        y += rowH
                    }
                    pdf.finishPage(page)
                }

                FileOutputStream(outPdf).use { pdf.writeTo(it) }
                pdf.close()
                outPdf
            }
        }

    private fun buildContentTypes(sheetCount: Int): String {
        val overrides = (1..sheetCount).joinToString("") {
            """<Override PartName="/xl/worksheets/sheet$it.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  $overrides
</Types>"""
    }

    private fun buildWorkbookXml(sheets: List<SheetModel>): String {
        val nodes = sheets.mapIndexed { idx, s ->
            """<sheet name="${DocxEngine.xmlEscape(s.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
        }.joinToString("")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>$nodes</sheets>
</workbook>"""
    }

    private fun buildWorkbookRels(sheetCount: Int): String {
        val rels = (1..sheetCount).joinToString("") {
            """<Relationship Id="rId$it" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$it.xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$rels</Relationships>"""
    }

    private fun buildSheetXml(sheet: SheetModel): String {
        val rowsGrouped = sheet.cells.entries.groupBy { it.key.first }.toSortedMap()
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        for ((rowIdx, entries) in rowsGrouped) {
            sb.append("""<row r="${rowIdx + 1}">""")
            for ((pos, value) in entries.sortedBy { it.key.second }) {
                val ref = "${colIndexToLetters(pos.second)}${rowIdx + 1}"
                when {
                    value.startsWith("=") -> {
                        val evaluated = evaluateCell(sheet, pos.first, pos.second)
                        val cachedVal = evaluated.toDoubleOrNull()?.let { "<v>$evaluated</v>" } ?: ""
                        sb.append("""<c r="$ref"><f>${DocxEngine.xmlEscape(value.drop(1))}</f>$cachedVal</c>""")
                    }
                    value.toDoubleOrNull() != null -> {
                        sb.append("""<c r="$ref"><v>$value</v></c>""")
                    }
                    else -> {
                        sb.append("""<c r="$ref" t="inlineStr"><is><t>${DocxEngine.xmlEscape(value)}</t></is></c>""")
                    }
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun writeEntry(zos: ZipOutputStream, name: String, text: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(text.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private const val ROOT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
}
