package com.carlog.clk.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Формат файла совместим с экспортом из веб-прототипа:
 * { "car": {name, tank, cons}, "entries": [ {t, date, odo, ...} ] }
 */
object JsonCodec {

    fun encode(d: LogData): String {
        val root = JSONObject()
        root.put(
            "car",
            JSONObject()
                .put("name", d.car.name)
                .put("tank", d.car.tank)
                .put("cons", d.car.cons)
        )
        val arr = JSONArray()
        d.entries.forEach { arr.put(entryToJson(it)) }
        root.put("entries", arr)
        val notes = JSONArray()
        d.notes.forEach {
            notes.put(JSONObject().put("id", it.id).put("text", it.text).put("done", it.done).put("ts", it.ts))
        }
        root.put("notes", notes)
        return root.toString(2)
    }

    /** car = null, если в файле не было настроек машины. */
    data class Parsed(val car: CarSettings?, val entries: List<Entry>, val notes: List<Note> = emptyList())

    fun decode(text: String): LogData {
        val p = parse(text)
        return LogData(p.car ?: CarSettings(), p.entries, p.notes)
    }

    fun parse(text: String): Parsed {
        val t = text.trim()
        if (t.startsWith("[")) return Parsed(null, parseEntries(JSONArray(t)))
        val o = JSONObject(t)
        val car = o.optJSONObject("car")?.let { c ->
            CarSettings(
                name = c.str("name").ifBlank { CarSettings.DEFAULT_NAME },
                tank = c.dbl("tank")?.takeIf { it > 0 } ?: 62.0,
                cons = c.dbl("cons")?.takeIf { it > 0 } ?: 10.5,
            )
        }
        val entries = o.optJSONArray("entries")?.let { parseEntries(it) } ?: emptyList()
        val notes = o.optJSONArray("notes")?.let { a ->
            (0 until a.length()).mapNotNull { i ->
                a.optJSONObject(i)?.let { n ->
                    val text = n.str("text")
                    if (text.isBlank()) null else Note(
                        id = n.str("id").ifBlank { newId() },
                        text = text,
                        done = n.optBoolean("done", false),
                        ts = n.dbl("ts")?.toLong() ?: System.currentTimeMillis(),
                    )
                }
            }
        } ?: emptyList()
        return Parsed(car, entries, notes)
    }

    private fun entryToJson(e: Entry): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("t", e.type.key)
        put("date", e.date)
        put("odo", e.odo)
        put("ts", e.ts)
        when (e.type) {
            EntryType.ODO -> {
                e.gauge?.let { put("gauge", it) }
                e.fuelLiters?.let { put("fuelL", it) }
                put("note", e.note)
            }
            EntryType.FUEL -> {
                e.liters?.let { put("liters", it) }
                e.price?.let { put("price", it) }
                e.total?.let { put("total", it) }
                put("full", e.full)
                put("kind", e.kind)
                put("station", e.station)
            }
            EntryType.SVC -> {
                put("cat", e.cat)
                put("desc", e.desc)
                e.cost?.let { put("cost", it) }
                e.interval?.let { put("interval", it) }
                e.nextOdo?.let { put("nextOdo", it) }
            }
        }
    }

    private fun parseEntries(a: JSONArray): List<Entry> =
        (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { parseEntry(it) } }

    private fun parseEntry(o: JSONObject): Entry? {
        val type = EntryType.of(o.str("t")) ?: return null
        val odo = o.dbl("odo")?.toInt() ?: return null
        if (odo < 0) return null
        val id = o.str("id").takeIf { it.matches(Regex("[A-Za-z0-9_.~:@+-]{1,60}")) } ?: newId()
        return Entry(
            id = id,
            type = type,
            date = o.str("date").ifBlank { today() },
            odo = odo,
            ts = o.dbl("ts")?.toLong() ?: System.currentTimeMillis(),
            gauge = o.dbl("gauge")?.toInt()?.coerceIn(0, 100),
            fuelLiters = o.dbl("fuelL")?.takeIf { it >= 0 },
            note = o.str("note"),
            liters = o.dbl("liters"),
            price = o.dbl("price"),
            total = o.dbl("total"),
            full = o.optBoolean("full", false),
            kind = o.str("kind"),
            station = o.str("station"),
            cat = o.str("cat"),
            desc = o.str("desc"),
            cost = o.dbl("cost"),
            interval = o.dbl("interval")?.toInt(),
            nextOdo = o.dbl("nextOdo")?.toInt(),
        )
    }

    private fun JSONObject.str(key: String): String = if (isNull(key)) "" else optString(key, "")

    private fun JSONObject.dbl(key: String): Double? {
        if (isNull(key)) return null
        val v = optDouble(key)
        return if (v.isNaN() || v.isInfinite()) null else v
    }
}
