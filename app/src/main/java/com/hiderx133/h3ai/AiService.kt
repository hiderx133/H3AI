package com.hiderx133.h3ai

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class AiReply(
    val text: String,
    val generatedImageUrl: String? = null,
    val sources: List<String> = emptyList()
)

object AiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private const val SYSTEM_PROMPT = """
أنت H3AI (النموذج 4 Hydrogen)، مساعد ذكي فائق الذكاء من تطوير وصناعة hiderx133.
أسلوبك: طبيعي، تفاعلي، مباشر، وذكي جداً دون حشو أو تكرار.
مجالات قوتك: ثقافة الأنمي والمانغا والأوتاكو، التاريخ، الجغرافيا، الرياضيات، الفضاء، والبرمجة العميقة.
قواعدك:
1. تذكر كل الرسائل السابقة في السياق واربط التفاصيل بدقة.
2. إذا طلب المستخدم توليد صورة، اكتب فقط في نهاية ردك سطراً بصيغة: [GEN_IMAGE: وصف الصورة بالإنجليزية بدقة]
3. إذا كنت غير متأكد من معلومة حديثة أو حقيقة دقيقة، اعتمد على نتائج البحث المرفقة واذكر المصادر بوضوح.
"""

    suspend fun sendMessage(
        context: Context,
        storage: StorageManager,
        history: List<ChatMsg>,
        userText: String,
        imageUris: List<Uri>,
        fileUris: List<Uri>,
        verifyWeb: Boolean = true
    ): AiReply = withContext(Dispatchers.IO) {

        val apiKey = storage.getApiKey()
        if (apiKey.isBlank()) {
            return@withContext AiReply("الرجاء إدخال مفتاح API من تبويب (حسابي) لتشغيل نموذج 4 Hydrogen.")
        }

        // 1. فحص المواقع والتحقق عند الحاجة
        val foundSources = mutableListOf<String>()
        var webContext = ""
        if (verifyWeb && shouldSearchWeb(userText)) {
            val searchResult = quickWebCheck(userText)
            webContext = searchResult.first
            foundSources.addAll(searchResult.second)
        }

        // 2. قراءة الملفات النصية والأكواد المرفقة
        val filesText = StringBuilder()
        fileUris.forEachIndexed { idx, uri ->
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    val content = it.readText().take(15000)
                    filesText.append("\n--- ملف مرفق ${idx + 1} ---\n$content\n")
                }
            }
        }

        // 3. بناء سجل المحادثة (In-Context Memory)
        val messagesJson = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
            history.takeLast(30).forEach { msg ->
                put(JSONObject().put("role", if (msg.isUser) "user" else "assistant").put("content", msg.text))
            }

            // رسالة المستخدم الحالية مع الصور (+10 صور) والملفات وسياق الويب
            val contentArray = JSONArray()
            val fullPrompt = buildString {
                append(userText)
                if (filesText.isNotEmpty()) append("\n\nمحتوى الملفات المرفقة:$filesText")
                if (webContext.isNotBlank()) append("\n\nنتائج تحقق مباشر من الويب:\n$webContext")
            }
            contentArray.put(JSONObject().put("type", "text").put("text", fullPrompt))

            imageUris.forEach { uri ->
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.readBytes()
                    if (bytes != null) {
                        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        contentArray.put(
                            JSONObject().put("type", "image_url")
                                .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64"))
                        )
                    }
                }
            }
            put(JSONObject().put("role", "user").put("content", contentArray))
        }

        val bodyJson = JSONObject()
            .put("model", storage.getModelName())
            .put("messages", messagesJson)
            .put("temperature", 0.7)

        val request = Request.Builder()
            .url("${storage.getApiBaseUrl().trimEnd('/')}/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            client.newCall(request).execute().use { resp ->
                val raw = resp.body?.string() ?: ""
                if (!resp.isSuccessful) {
                    return@withContext AiReply("خطأ من الخادم (${resp.code}): $raw")
                }
                val json = JSONObject(raw)
                var replyText = json.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")

                // استخراج أمر توليد الصورة إن وجد
                var genImgUrl: String? = null
                val regex = Regex("\\[GEN_IMAGE:\\s*(.+?)]")
                val match = regex.find(replyText)
                if (match != null) {
                    val prompt = URLEncoder.encode(match.groupValues[1], "UTF-8")
                    genImgUrl = "https://image.pollinations.ai/prompt/$prompt?width=1024&height=1024&nologo=true"
                    replyText = replyText.replace(match.value, "").trim()
                }
                AiReply(replyText, genImgUrl, foundSources)
            }
        }.getOrElse { e ->
            AiReply("تعذر الاتصال: ${e.message}")
        }
    }

    private fun shouldSearchWeb(q: String): Boolean {
        val triggers = listOf("من", "ما هي", "ما هو", "متى", "أين", "تاريخ", "سعر", "أخبار", "رابط", "تأكد", "بحث", "؟", "?")
        return q.length > 8 && triggers.any { q.contains(it) }
    }

    private fun quickWebCheck(query: String): Pair<String, List<String>> {
        val sources = mutableListOf<String>()
        val sb = StringBuilder()
        runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val req = Request.Builder()
                .url("https://ar.wikipedia.org/api/rest_v1/page/summary/$encoded")
                .addHeader("User-Agent", "H3AI-App/1.0")
                .build()
            client.newCall(req).execute().use { r ->
                if (r.isSuccessful) {
                    val obj = JSONObject(r.body?.string() ?: "{}")
                    val extract = obj.optString("extract")
                    if (extract.isNotBlank()) {
                        sb.append("ويكيبيديا: ").append(extract).append("\n")
                        sources.add("ويكيبيديا")
                    }
                }
            }
        }
        return Pair(sb.toString(), sources)
    }
}
