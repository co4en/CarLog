package com.carlog.clk.data

import android.content.Context
import android.net.Uri
import java.io.File

/** Хранит журнал одним JSON-файлом во внутренней памяти приложения. */
class LogRepository(private val context: Context) {

    private val file = File(context.filesDir, "carlog.json")

    fun load(): LogData {
        if (!file.exists()) return LogData()
        return try {
            JsonCodec.decode(file.readText())
        } catch (e: Exception) {
            // Файл повреждён: откладываем его в сторону, чтобы не затереть.
            file.renameTo(File(context.filesDir, "carlog-broken-${System.currentTimeMillis()}.json"))
            LogData()
        }
    }

    fun save(d: LogData) {
        val tmp = File(context.filesDir, "carlog.json.tmp")
        tmp.writeText(JsonCodec.encode(d))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }

    fun exportTo(uri: Uri, d: LogData) {
        val out = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IllegalStateException("Не удалось открыть файл")
        out.use { it.write(JsonCodec.encode(d).toByteArray(Charsets.UTF_8)) }
    }

    fun readFrom(uri: Uri): JsonCodec.Parsed {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Не удалось открыть файл")
        return input.use { JsonCodec.parse(it.readBytes().toString(Charsets.UTF_8)) }
    }
}
