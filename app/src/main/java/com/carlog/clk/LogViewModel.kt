package com.carlog.clk

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carlog.clk.data.FuelPrices
import com.carlog.clk.data.LuxPrices
import com.carlog.clk.data.Station
import kotlinx.coroutines.launch
import com.carlog.clk.data.CarSettings
import com.carlog.clk.data.Entry
import com.carlog.clk.data.LogData
import com.carlog.clk.data.LogRepository
import com.carlog.clk.data.Note

class LogViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = LogRepository(app)
    private val prefs = app.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)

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

    // ---------- заметки ----------

    fun upsertNote(n: Note) {
        val list = data.notes.toMutableList()
        val i = list.indexOfFirst { it.id == n.id }
        if (i >= 0) list[i] = n else list.add(0, n)
        commit(data.copy(notes = list))
    }

    fun deleteNote(id: String) {
        commit(data.copy(notes = data.notes.filterNot { it.id == id }))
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
        val notesById = LinkedHashMap<String, Note>()
        data.notes.forEach { notesById[it.id] = it }
        incoming.notes.forEach { notesById[it.id] = it }
        commit(LogData(car = incoming.car ?: data.car, entries = byId.values.toList(), notes = notesById.values.toList()))
        incoming.entries.size
    } catch (_: Exception) {
        -1
    }

    // ---------- цены на топливо ----------

    data class PricesState(
        val loading: Boolean = false,
        val stations: List<Station> = emptyList(),
        val stationsError: String? = null,
        val lux: LuxPrices? = null,
        val luxError: String? = null,
        val updatedAt: Long = 0L,
    )

    var prices by mutableStateOf(PricesState())
        private set

    /** Личный ключ Tankerkönig хранится только на телефоне и не попадает в экспорт. */
    var tankerKey by mutableStateOf(prefs.getString("tk_key", "") ?: "")
        private set

    fun saveTankerKey(key: String) {
        tankerKey = key.trim()
        prefs.edit().putString("tk_key", tankerKey).apply()
        prices = prices.copy(updatedAt = 0L)
        refreshPrices(force = true)
    }

    /** Обновляет цены не чаще раза в 5 минут (правило Tankerkönig), если не force. */
    fun refreshPrices(force: Boolean = false) {
        val p = prices
        if (p.loading) return
        if (!force && p.updatedAt > 0 && System.currentTimeMillis() - p.updatedAt < 5 * 60_000) return
        if (force && p.updatedAt > 0 && System.currentTimeMillis() - p.updatedAt < 60_000) return
        prices = p.copy(loading = true)
        viewModelScope.launch {
            val key = tankerKey
            var stations = prices.stations
            var stErr: String? = null
            if (key.isBlank()) {
                stErr = "NO_KEY"
            } else {
                try {
                    stations = FuelPrices.trier(key)
                } catch (e: Exception) {
                    stErr = e.message ?: "нет связи"
                }
            }
            var lux = prices.lux
            var luxErr: String? = null
            try {
                lux = FuelPrices.luxembourg()
            } catch (e: Exception) {
                luxErr = e.message ?: "нет связи"
            }
            prices = PricesState(
                loading = false,
                stations = stations,
                stationsError = stErr,
                lux = lux,
                luxError = luxErr,
                updatedAt = System.currentTimeMillis(),
            )
        }
    }
}
