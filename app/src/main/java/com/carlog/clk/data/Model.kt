package com.carlog.clk.data

import java.time.LocalDate
import kotlin.random.Random

enum class EntryType(val key: String) {
    ODO("odo"), FUEL("fuel"), SVC("svc");

    companion object {
        fun of(key: String): EntryType? = values().firstOrNull { it.key == key }
    }
}

/** Одна запись журнала. Поля, не относящиеся к типу записи, остаются пустыми. */
data class Entry(
    val id: String,
    val type: EntryType,
    val date: String,           // yyyy-MM-dd
    val odo: Int,               // пробег, км
    val ts: Long,               // время создания, для сортировки
    // пробег
    val gauge: Int? = null,     // уровень топлива по стрелке, %
    val fuelLiters: Double? = null, // уровень топлива в литрах (по бортовому компьютеру)
    val note: String = "",
    // заправка
    val liters: Double? = null,
    val price: Double? = null,  // € за литр
    val total: Double? = null,  // € всего
    val full: Boolean = false,
    val kind: String = "",
    val station: String = "",
    // обслуживание
    val cat: String = "",
    val desc: String = "",
    val cost: Double? = null,
    val interval: Int? = null,  // следующий раз через, км
    val nextOdo: Int? = null,
)

data class CarSettings(
    val name: String = DEFAULT_NAME,
    val tank: Double = 62.0,    // объём бака, л
    val cons: Double = 10.5,    // расход по умолчанию, л/100 км
) {
    companion object {
        const val DEFAULT_NAME = "Mercedes CLK"
    }
}

data class Note(
    val id: String,
    val text: String,
    val done: Boolean = false,
    val ts: Long = System.currentTimeMillis(),
)

data class LogData(
    val car: CarSettings = CarSettings(),
    val entries: List<Entry> = emptyList(),
    val notes: List<Note> = emptyList(),
)

fun newId(): String =
    "e-" + System.currentTimeMillis().toString(36) + "-" + Random.nextInt(0, Int.MAX_VALUE).toString(36)

fun today(): String = LocalDate.now().toString()

val FUEL_KINDS = listOf("Super 95", "Super Plus 98", "E10", "Diesel")

val SERVICE_CATS = listOf(
    "Масло и фильтры", "Плановое ТО", "Тормоза", "Шины",
    "Аккумулятор", "Ремонт", "Покупка запчастей", "Аренда подъёмника",
    "Покупка инструмента", "Мойка и уход", "Другое",
)
