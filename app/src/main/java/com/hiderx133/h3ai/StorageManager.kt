package com.hiderx133.h3ai

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class ChatThread(val id: Long, val title: String, val updatedAt: Long)
data class Notebook(val id: Long, val title: String, val count: Int)
data class ChatMsg(
    val id: Long = 0,
    val threadId: Long,
    val isUser: Boolean,
    val text: String,
    val attachmentCount: Int = 0,
    val imageUrl: String? = null,
    val sources: List<String> = emptyList(),
    val timeLabel: String = ""
)

class StorageManager(context: Context) : SQLiteOpenHelper(context, "h3ai_memory.db", null, 1) {

    private val prefs = context.getSharedPreferences("h3ai_prefs", Context.MODE_PRIVATE)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE threads (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, updated_at INTEGER)")
        db.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, thread_id INTEGER, is_user INTEGER, text TEXT, att_count INTEGER, image_url TEXT, sources TEXT, time_label TEXT)")
        db.execSQL("CREATE TABLE notebooks (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, item_count INTEGER)")
        db.execSQL("INSERT INTO notebooks (title, item_count) VALUES ('أنمي ومانغا', 12), ('مشاريع البرمجة', 7), ('Yukino', 4)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun getUserEmail(): String = prefs.getString("user_email", "") ?: ""
    fun saveUserEmail(email: String) = prefs.edit().putString("user_email", email).apply()
    fun getApiKey(): String = prefs.getString("api_key", "") ?: ""
    fun saveApiKey(key: String) = prefs.edit().putString("api_key", key).apply()
    fun getApiBaseUrl(): String = prefs.getString("api_base", "https://openrouter.ai/api/v1") ?: "https://openrouter.ai/api/v1"
    fun getModelName(): String = prefs.getString("model_name", "google/gemini-2.0-flash-001") ?: "google/gemini-2.0-flash-001"
    fun saveModelConfig(base: String, model: String) = prefs.edit().putString("api_base", base).putString("model_name", model).apply()

    fun createThread(title: String): Long {
        val cv = ContentValues().apply {
            put("title", title)
            put("updated_at", System.currentTimeMillis())
        }
        return writableDatabase.insert("threads", null, cv)
    }

    fun getThreads(query: String = ""): List<ChatThread> {
        val list = mutableListOf<ChatThread>()
        val sql = if (query.isBlank()) "SELECT * FROM threads ORDER BY updated_at DESC"
        else "SELECT * FROM threads WHERE title LIKE ? ORDER BY updated_at DESC"
        val args = if (query.isBlank()) null else arrayOf("%$query%")
        readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list.add(ChatThread(c.getLong(0), c.getString(1), c.getLong(2)))
            }
        }
        return list
    }

    fun saveMessage(msg: ChatMsg) {
        val cv = ContentValues().apply {
            put("thread_id", msg.threadId)
            put("is_user", if (msg.isUser) 1 else 0)
            put("text", msg.text)
            put("att_count", msg.attachmentCount)
            put("image_url", msg.imageUrl)
            put("sources", msg.sources.joinToString("||"))
            put("time_label", msg.timeLabel)
        }
        writableDatabase.insert("messages", null, cv)
        writableDatabase.execSQL("UPDATE threads SET updated_at = ? WHERE id = ?", arrayOf(System.currentTimeMillis(), msg.threadId))
    }

    fun getMessages(threadId: Long): List<ChatMsg> {
        val list = mutableListOf<ChatMsg>()
        readableDatabase.rawQuery("SELECT * FROM messages WHERE thread_id = ? ORDER BY id ASC", arrayOf(threadId.toString())).use { c ->
            while (c.moveToNext()) {
                val srcRaw = c.getString(6) ?: ""
                val srcList = if (srcRaw.isBlank()) emptyList() else srcRaw.split("||")
                list.add(ChatMsg(c.getLong(0), c.getLong(1), c.getInt(2) == 1, c.getString(3), c.getInt(4), c.getString(5), srcList, c.getString(7) ?: ""))
            }
        }
        return list
    }

    fun getNotebooks(): List<Notebook> {
        val list = mutableListOf<Notebook>()
        readableDatabase.rawQuery("SELECT * FROM notebooks ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) {
                list.add(Notebook(c.getLong(0), c.getString(1), c.getInt(2)))
            }
        }
        return list
    }

    fun addNotebook(title: String) {
        val cv = ContentValues().apply {
            put("title", title)
            put("item_count", 0)
        }
        writableDatabase.insert("notebooks", null, cv)
    }
}
