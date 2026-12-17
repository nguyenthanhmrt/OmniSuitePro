package com.omnisuite.pro.ai

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID

data class TtsState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val speechRate: Float = 1.0f,
    val statusNote: String = ""
)

/**
 * Bộ đọc văn bản giọng nói (TTS) tiếng Việt / Anh chạy nền toàn app.
 */
object OmniTtsController {
    private var tts: TextToSpeech? = null
    private val _state = MutableStateFlow(TtsState())
    val state: StateFlow<TtsState> = _state.asStateFlow()

    fun speak(context: Context, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val existing = tts
        if (existing != null && _state.value.isReady) {
            dispatchSpeak(existing, clean)
            return
        }
        val appCtx = context.applicationContext
        tts = TextToSpeech(appCtx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val viRes = engine.setLanguage(Locale("vi", "VN"))
                if (viRes == TextToSpeech.LANG_MISSING_DATA || viRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.getDefault())
                }
                engine.setSpeechRate(_state.value.speechRate)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.update { it.copy(isSpeaking = true) }
                    }

                    override fun onDone(utteranceId: String?) {
                        _state.update { it.copy(isSpeaking = false) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.update { it.copy(isSpeaking = false) }
                    }
                })
                _state.update { it.copy(isReady = true) }
                dispatchSpeak(engine, clean)
            } else {
                _state.update { it.copy(statusNote = "Không khởi tạo được bộ đọc TTS trên thiết bị") }
            }
        }
    }

    private fun dispatchSpeak(engine: TextToSpeech, text: String) {
        engine.stop()
        engine.setSpeechRate(_state.value.speechRate)
        // Chunk long text into <= 3500-char segments for Android TTS limit
        val chunks = text.chunked(3200)
        chunks.forEachIndexed { idx, chunk ->
            val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(chunk, mode, null, "omni_tts_${UUID.randomUUID()}")
        }
        _state.update { it.copy(isSpeaking = true) }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 2.0f)
        tts?.setSpeechRate(clamped)
        _state.update { it.copy(speechRate = clamped) }
    }

    fun stop() {
        tts?.stop()
        _state.update { it.copy(isSpeaking = false) }
    }
}

enum class AiProvider(val labelVi: String, val defaultBaseUrl: String, val defaultModel: String) {
    GEMINI("Google Gemini", "https://generativelanguage.googleapis.com", "gemini-2.5-flash"),
    OPENAI_COMPAT("OpenAI / Tương thích", "https://api.openai.com/v1", "gpt-4o-mini"),
    LOCAL_OLLAMA("Local Ollama (Offline)", "http://127.0.0.1:11434", "qwen2.5:3b")
}

enum class AiDocAction(val labelVi: String, val promptPrefix: String) {
    SUMMARIZE("Tóm tắt ngắn gọn", "Hãy tóm tắt ngắn gọn, rõ ràng bằng tiếng Việt các ý chính của tài liệu sau dưới dạng gạch đầu dòng:\n\n"),
    TRANSLATE_EN("Dịch sang tiếng Anh", "Hãy dịch tự nhiên, chuyên nghiệp đoạn nội dung sau sang tiếng Anh (chỉ trả về bản dịch):\n\n"),
    TRANSLATE_VI("Dịch sang tiếng Việt", "Hãy dịch tự nhiên, chuẩn xác đoạn nội dung sau sang tiếng Việt (chỉ trả về bản dịch):\n\n"),
    PROOFREAD("Sửa chính tả & Chuẩn hóa", "Hãy sửa lỗi chính tả, ngữ pháp và làm mượt văn phong tiếng Việt cho nội dung sau mà giữ nguyên ý nghĩa:\n\n"),
    CONTINUE_WRITING("Viết tiếp nội dung", "Hãy viết tiếp 1–2 đoạn văn mạch lạc, cùng giọng văn với tài liệu sau:\n\n")
}

data class AiConfig(
    val provider: AiProvider = AiProvider.GEMINI,
    val apiKey: String = "",
    val baseUrl: String = AiProvider.GEMINI.defaultBaseUrl,
    val model: String = AiProvider.GEMINI.defaultModel
)

/**
 * Trợ lý AI đa nhà cung cấp (Gemini / OpenAI-Compatible / Local Ollama) thuần Kotlin.
 */
class AiAssistantEngine(context: Context) {
    private val prefs = context.getSharedPreferences("omnisuite_ai_prefs", Context.MODE_PRIVATE)

    fun loadConfig(): AiConfig {
        val prov = runCatching {
            AiProvider.valueOf(prefs.getString("provider", AiProvider.GEMINI.name) ?: "")
        }.getOrDefault(AiProvider.GEMINI)
        return AiConfig(
            provider = prov,
            apiKey = prefs.getString("api_key", "") ?: "",
            baseUrl = prefs.getString("base_url", prov.defaultBaseUrl)?.ifBlank { prov.defaultBaseUrl } ?: prov.defaultBaseUrl,
            model = prefs.getString("model", prov.defaultModel)?.ifBlank { prov.defaultModel } ?: prov.defaultModel
        )
    }

    fun saveConfig(config: AiConfig) {
        prefs.edit()
            .putString("provider", config.provider.name)
            .putString("api_key", config.apiKey.trim())
            .putString("base_url", config.baseUrl.trim())
            .putString("model", config.model.trim())
            .apply()
    }

    suspend fun runAction(action: AiDocAction, documentText: String, customQuestion: String? = null): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cfg = loadConfig()
                val clipped = documentText.trim().take(12_000)
                require(clipped.isNotEmpty()) { "Tài liệu đang trống" }

                val prompt = if (!customQuestion.isNullOrBlank()) {
                    "Dựa vào nội dung tài liệu sau, hãy trả lời bằng tiếng Việt câu hỏi: \"$customQuestion\"\n\n--- TÀI LIỆU ---\n$clipped"
                } else {
                    action.promptPrefix + clipped
                }

                // Fallback offline extractive summary if Gemini/OpenAI key is not configured yet
                if (cfg.provider != AiProvider.LOCAL_OLLAMA && cfg.apiKey.isBlank()) {
                    if (action == AiDocAction.SUMMARIZE && customQuestion.isNullOrBlank()) {
                        return@runCatching offlineQuickSummary(clipped)
                    }
                    error("Chưa nhập API Key cho ${cfg.provider.labelVi}. Vào tab Công cụ → Cấu hình Trợ lý AI để nhập khóa (hoặc dùng Local Ollama).")
                }

                when (cfg.provider) {
                    AiProvider.GEMINI -> callGemini(cfg, prompt)
                    AiProvider.OPENAI_COMPAT -> callOpenAiCompat(cfg, prompt)
                    AiProvider.LOCAL_OLLAMA -> callOllama(cfg, prompt)
                }
            }
        }

    private fun offlineQuickSummary(text: String): String {
        val lines = text.lines().map { it.trim() }.filter { it.length >= 12 }
        val words = text.split(Regex("\\s+")).count { it.isNotBlank() }
        val topLines = lines.take(5).joinToString("\n") { "• ${it.take(140)}" }
        return "⚡ Tóm tắt nhanh (Chế độ Offline — chưa cài API Key):\n• Quy mô: ~$words từ (${lines.size} đoạn nội dung)\n$topLines\n\n(Mẹo: Nhập API Key Gemini/OpenAI hoặc chọn Local Ollama ở tab Công cụ để dùng AI đầy đủ.)"
    }

    private fun callGemini(cfg: AiConfig, prompt: String): String {
        val base = cfg.baseUrl.trimEnd('/')
        val url = URL("$base/v1beta/models/${cfg.model}:generateContent?key=${cfg.apiKey}")
        val body = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                )
            )
        }
        val resp = postJson(url, body.toString(), emptyMap())
        val root = JSONObject(resp)
        val candidates = root.optJSONArray("candidates") ?: error("Gemini không trả về kết quả")
        val parts = candidates.getJSONObject(0).getJSONObject("content").getJSONArray("parts")
        return parts.getJSONObject(0).optString("text", "").trim().ifBlank { "Không có nội dung phản hồi" }
    }

    private fun callOpenAiCompat(cfg: AiConfig, prompt: String): String {
        val base = cfg.baseUrl.trimEnd('/')
        val url = URL("$base/chat/completions")
        val body = JSONObject().apply {
            put("model", cfg.model)
            put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", "Bạn là trợ lý biên tập tài liệu thông minh của OmniSuite Pro."))
                    .put(JSONObject().put("role", "user").put("content", prompt))
            )
            put("temperature", 0.4)
        }
        val resp = postJson(url, body.toString(), mapOf("Authorization" to "Bearer ${cfg.apiKey}"))
        val root = JSONObject(resp)
        val choices = root.optJSONArray("choices") ?: error("API không trả về lựa chọn")
        return choices.getJSONObject(0).getJSONObject("message").optString("content", "").trim()
    }

    private fun callOllama(cfg: AiConfig, prompt: String): String {
        val base = cfg.baseUrl.trimEnd('/')
        val url = URL("$base/api/generate")
        val body = JSONObject().apply {
            put("model", cfg.model)
            put("prompt", prompt)
            put("stream", false)
        }
        val resp = postJson(url, body.toString(), emptyMap())
        return JSONObject(resp).optString("response", "").trim()
    }

    private fun postJson(url: URL, jsonBody: String, headers: Map<String, String>): String {
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(jsonBody) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        conn.disconnect()
        if (code !in 200..299) {
            error("HTTP $code: ${text.take(220)}")
        }
        return text
    }
}
