package com.omnisuite.pro.data

import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatFileSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder

data class WifiShareState(
    val isRunning: Boolean = false,
    val url: String = "",
    val sharedCount: Int = 0,
    val uploadedCount: Int = 0,
    val lastEvent: String = ""
)

/**
 * Máy chủ truyền tệp Wi-Fi LAN không dây (PC ↔ Điện thoại) qua trình duyệt web nội bộ.
 */
object WifiLanServer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    @Volatile
    private var exposedFiles: List<OmniFileItem> = emptyList()

    @Volatile
    private var uploadDir: File? = null

    private val _state = MutableStateFlow(WifiShareState())
    val state: StateFlow<WifiShareState> = _state.asStateFlow()

    fun updateFiles(files: List<OmniFileItem>) {
        exposedFiles = files.filter { it.path.isNotBlank() && File(it.path).exists() }.take(200)
        if (_state.value.isRunning) {
            _state.value = _state.value.copy(sharedCount = exposedFiles.size)
        }
    }

    fun start(files: List<OmniFileItem>, inboxDir: File, onFileUploaded: () -> Unit) {
        if (_state.value.isRunning) return
        exposedFiles = files.filter { it.path.isNotBlank() && File(it.path).exists() }.take(200)
        uploadDir = inboxDir.apply { mkdirs() }

        acceptJob = scope.launch {
            var boundPort = 8088
            var ss: ServerSocket? = null
            for (p in 8088..8098) {
                val attempt = runCatching { ServerSocket(p) }.getOrNull()
                if (attempt != null) {
                    ss = attempt
                    boundPort = p
                    break
                }
            }
            if (ss == null) {
                _state.value = WifiShareState(isRunning = false, lastEvent = "Không mở được cổng Wi-Fi")
                return@launch
            }
            serverSocket = ss
            val ip = detectLocalIp() ?: "127.0.0.1"
            _state.value = WifiShareState(
                isRunning = true,
                url = "http://$ip:$boundPort",
                sharedCount = exposedFiles.size,
                uploadedCount = 0,
                lastEvent = "Đang chờ kết nối từ trình duyệt cùng mạng Wi-Fi..."
            )

            while (isActive && !ss.isClosed) {
                val client = runCatching { ss.accept() }.getOrNull() ?: break
                launch { handleClient(client, onFileUploaded) }
            }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        _state.value = WifiShareState(isRunning = false, lastEvent = "Đã dừng máy chủ Wi-Fi")
    }

    private fun handleClient(socket: Socket, onFileUploaded: () -> Unit) {
        socket.use { s ->
            s.soTimeout = 30_000
            val input = BufferedInputStream(s.getInputStream())
            val output = BufferedOutputStream(s.getOutputStream())

            val requestLine = readAsciiLine(input) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val fullPath = parts[1]

            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readAsciiLine(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
                }
            }

            when {
                method == "GET" && (fullPath == "/" || fullPath.startsWith("/?")) -> {
                    val html = buildDashboardHtml()
                    writeResponse(output, 200, "text/html; charset=utf-8", html.toByteArray(Charsets.UTF_8))
                }

                method == "GET" && fullPath.startsWith("/download") -> {
                    val idx = extractQueryParam(fullPath, "idx")?.toIntOrNull()
                    val item = idx?.let { exposedFiles.getOrNull(it) }
                    val file = item?.let { File(it.path) }
                    if (file == null || !file.exists()) {
                        writeResponse(output, 404, "text/plain; charset=utf-8", "Khong tim thay tep".toByteArray())
                        return
                    }
                    val encodedName = URLEncoder.encode(file.name, "UTF-8").replace("+", "%20")
                    val hdr = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: application/octet-stream\r\n")
                        append("Content-Disposition: attachment; filename*=UTF-8''$encodedName\r\n")
                        append("Content-Length: ${file.length()}\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    output.write(hdr.toByteArray(Charsets.US_ASCII))
                    FileInputStream(file).use { fis -> fis.copyTo(output, 16 * 1024) }
                    output.flush()
                    _state.value = _state.value.copy(lastEvent = "Đã gửi tải xuống: ${file.name}")
                }

                method == "POST" && fullPath.startsWith("/upload") -> {
                    val contentLength = headers["content-length"]?.toLongOrNull() ?: 0L
                    val rawName = extractQueryParam(fullPath, "name")?.let {
                        URLDecoder.decode(it, "UTF-8")
                    } ?: "upload_${System.currentTimeMillis()}.bin"
                    val safeName = rawName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "upload.bin" }
                    val destDir = uploadDir ?: return
                    val outFile = File(destDir, safeName)

                    if (contentLength > 0L) {
                        FileOutputStream(outFile).use { fos ->
                            val buf = ByteArray(16 * 1024)
                            var remaining = contentLength
                            while (remaining > 0L) {
                                val toRead = minOf(buf.size.toLong(), remaining).toInt()
                                val read = input.read(buf, 0, toRead)
                                if (read <= 0) break
                                fos.write(buf, 0, read)
                                remaining -= read
                            }
                        }
                        _state.value = _state.value.copy(
                            uploadedCount = _state.value.uploadedCount + 1,
                            lastEvent = "Đã nhận tệp từ PC: ${outFile.name}"
                        )
                        onFileUploaded()
                    }
                    writeResponse(output, 200, "application/json; charset=utf-8", """{"ok":true,"name":"$safeName"}""".toByteArray())
                }

                else -> {
                    writeResponse(output, 404, "text/plain", "Not Found".toByteArray())
                }
            }
        }
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val sb = StringBuilder()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) {
                if (prev == '\r'.code && sb.isNotEmpty()) sb.deleteCharAt(sb.length - 1)
                return sb.toString()
            }
            sb.append(b.toChar())
            prev = b
        }
    }

    private fun extractQueryParam(path: String, key: String): String? {
        val q = path.substringAfter('?', "")
        return q.split('&').firstOrNull { it.startsWith("$key=") }?.substringAfter('=')
    }

    private fun writeResponse(out: BufferedOutputStream, status: Int, contentType: String, body: ByteArray) {
        val reason = if (status == 200) "OK" else "Not Found"
        val header = "HTTP/1.1 $status $reason\r\nContent-Type: $contentType\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.US_ASCII))
        out.write(body)
        out.flush()
    }

    private fun buildDashboardHtml(): String {
        val rows = exposedFiles.mapIndexed { idx, f ->
            val safeName = f.name.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            """<div class="row"><div><div class="name">$safeName</div><div class="meta">${f.category.shortBadge} • ${formatFileSize(f.sizeBytes)}</div></div><a class="btn" href="/download?idx=$idx">Tải về</a></div>"""
        }.joinToString("")

        return """<!doctype html>
<html lang="vi"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>OmniSuite Pro • Truyền Tệp Wi-Fi</title>
<style>
body{margin:0;font-family:system-ui,sans-serif;background:#050811;color:#f8fafc;padding:20px}
.wrap{max-width:760px;margin:0 auto}
.card{background:rgba(255,255,255,.07);border:1px solid rgba(255,255,255,.15);border-radius:18px;padding:18px;margin-bottom:16px}
h1{margin:0 0 6px;font-size:22px;background:linear-gradient(90deg,#38bdf8,#a855f7);-webkit-background-clip:text;-webkit-text-fill-color:transparent}
.sub{color:#94a3b8;font-size:13px;margin-bottom:12px}
.row{display:flex;justify-content:space-between;align-items:center;padding:10px 0;border-bottom:1px solid rgba(255,255,255,.08);gap:12px}
.name{font-weight:600;word-break:break-all}.meta{font-size:12px;color:#94a3b8;margin-top:2px}
.btn{background:linear-gradient(135deg,#0284c7,#6366f1);color:#fff;text-decoration:none;padding:8px 14px;border-radius:10px;font-size:13px;font-weight:600;border:none;cursor:pointer;white-space:nowrap}
input[type=file]{color:#cbd5e1;margin-right:8px}
#st{font-size:13px;color:#38bdf8;margin-top:8px}
</style></head><body><div class="wrap">
<div class="card"><h1>OmniSuite Pro • Wi-Fi Transfer</h1>
<div class="sub">Gửi tệp từ Máy tính lên Điện thoại (lưu tại Documents/OmniSuitePro/WiFi_Inbox)</div>
<input id="f" type="file" multiple><button class="btn" onclick="up()">Tải lên điện thoại</button><div id="st"></div></div>
<div class="card"><div class="sub">Tệp trên điện thoại (${exposedFiles.size} mục)</div>$rows</div></div>
<script>
async function up(){
  const files=document.getElementById('f').files;
  const st=document.getElementById('st');
  if(!files.length){st.textContent='Chưa chọn tệp nào';return;}
  for(const file of files){
    st.textContent='Đang gửi: '+file.name+'...';
    await fetch('/upload?name='+encodeURIComponent(file.name),{method:'POST',body:file});
  }
  st.textContent='Đã gửi thành công '+files.length+' tệp! Hãy tải lại trang nếu cần.';
}
</script></body></html>"""
    }

    private fun detectLocalIp(): String? {
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()
                ?.filter { it.isUp && !it.isLoopback }
                ?.flatMap { it.inetAddresses.toList() }
                ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                ?.hostAddress
        }.getOrNull()
    }
}
