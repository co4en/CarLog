package com.carlog.clk.data

import kotlin.math.max

object Calc {

    fun sorted(list: List<Entry>): List<Entry> =
        list.sortedWith(compareBy<Entry>({ it.odo }, { it.date }, { it.ts }))

    fun curOdo(list: List<Entry>): Int = list.maxOfOrNull { it.odo } ?: 0

    /** Средний расход по интервалам «полный бак → полный бак», л/100 км. */
    fun avgCons(list: List<Entry>): Double? {
        var liters = 0.0
        var km = 0.0
        var start: Int? = null
        var acc = 0.0
        for (e in sorted(list).filter { it.type == EntryType.FUEL }) {
            val s = start
            if (s != null) {
                acc += e.liters ?: 0.0
                if (e.full) {
                    if (e.odo > s) {
                        liters += acc
                        km += (e.odo - s)
                    }
                    start = e.odo
                    acc = 0.0
                }
            } else if (e.full) {
                start = e.odo
                acc = 0.0
            }
        }
        return if (km > 0) liters / km * 100 else null
    }

    data class FuelState(val liters: Double?, val cons: Double, val tank: Double) {
        val percent: Double? get() = liters?.let { it / tank * 100 }
        val rangeKm: Double? get() = liters?.let { it / cons * 100 }
    }

    /**
     * Оценка уровня топлива: последняя известная точка (полный бак или отметка
     * по стрелке) плюс долитое минус пройденный путь при среднем расходе.
     */
    fun fuel(list: List<Entry>, car: CarSettings): FuelState {
        val cons = avgCons(list) ?: car.cons
        val tank = car.tank
        var lvl: Double? = null
        var prev = 0
        for (e in sorted(list)) {
            val l = lvl
            if (l != null) lvl = max(0.0, l - (e.odo - prev) * cons / 100)
            when (e.type) {
                EntryType.FUEL -> {
                    val cur = lvl
                    lvl = if (e.full) tank else cur?.let { minOf(tank, it + (e.liters ?: 0.0)) }
                }
                EntryType.ODO -> {
                    val fl = e.fuelLiters
                    val g = e.gauge
                    if (fl != null) lvl = minOf(tank, fl)
                    else if (g != null) lvl = tank * g / 100.0
                }
                EntryType.SVC -> Unit
            }
            prev = e.odo
        }
        val end = lvl?.let { (it - (curOdo(list) - prev) * cons / 100).coerceIn(0.0, tank) }
        return FuelState(end, cons, tank)
    }

    fun cost(e: Entry): Double = when (e.type) {
        EntryType.FUEL -> e.total ?: 0.0
        EntryType.SVC -> e.cost ?: 0.0
        EntryType.ODO -> 0.0
    }

    /** Сумма расходов за месяц; ym = "yyyy-MM". */
    fun monthSpend(list: List<Entry>, ym: String): Double =
        list.filter { it.date.startsWith(ym) }.sumOf { cost(it) }

    data class Due(val cat: String, val leftKm: Int)

    /** Ближайшее обслуживание по последней записи каждого типа работ. */
    fun nextService(list: List<Entry>): Due? {
        val cur = curOdo(list)
        val last = LinkedHashMap<String, Entry>()
        for (e in sorted(list)) if (e.type == EntryType.SVC) last[e.cat] = e
        return last.values
            .mapNotNull { e -> e.nextOdo?.let { Due(e.cat, it - cur) } }
            .minByOrNull { it.leftKm }
    }

    fun latestDate(list: List<Entry>): String? = list.maxOfOrNull { it.date }
}
