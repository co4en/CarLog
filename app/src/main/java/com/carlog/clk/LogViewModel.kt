package com.carlog.clk

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.carlog.clk.data.CarSettings
import com.carlog.clk.data.Entry
import com.carlog.clk.data.LogData
import com.carlog.clk.data.LogRepository

class LogViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = LogRepository(app)

    var data by mutableStateOf(repo.load())
        private set

    private fun commit(d: LogData) {
        data = d
        // Файл маленький (килобайты), пишем сразу — так данные не потеряются.
        try {
            repo.save(d)
        } catch (_: Exception) {
        }
    }

    fun upsert(e: Entry) {
        val list = data.entries.toMutableList()
        val i = list.indexOfFirst { it.id == e.id }
        if (i >= 0) list[i] = e else list.add(e)
        commit(data.copy(entries = list))
    }

    fun delete(id: String) {
        commit(data.copy(entries = data.entries.filterNot { it.id == id }))
    }

    fun saveCar(car: CarSettings) {
        commit(data.copy(car = car))
    }

    fun exportTo(uri: Uri): Boolean = try {
        repo.exportTo(uri, data)
        true
    } catch (_: Exception) {
        false
    }

    /** Добавляет записи из файла (с заменой по id). Возвращает число записей или -1 при ошибке. */
    fun importFrom(uri: Uri): Int = try {
        val incoming = repo.readFrom(uri)
        val byId = LinkedHashMap<String, Entry>()
        data.entries.forEach { byId[it.id] = it }
        incoming.entries.forEach { byId[it.id] = it }
        commit(LogData(car = incoming.car ?: data.car, entries = byId.values.toList()))
        incoming.entries.size
    } catch (_: Exception) {
        -1
    }
}
