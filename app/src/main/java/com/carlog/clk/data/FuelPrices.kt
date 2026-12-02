package com.carlog.clk.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Точка поиска: Трир, 54290 (центр). */
const val SEARCH_LAT = 49.7560
const val SEARCH_LNG = 6.6400
const val SEARCH_RADIUS_KM = 4.0
const val SEARCH_LABEL = "Трир 54290"

data class Station(
    val name: String,
    val brand: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val distKm: Double,
    val price: Double,
    val isOpen: Boolean,
)

data class LuxPrices(
    val e10: Double?,      // Petrol 95 oct. — в Люксембурге это E10
    val sp98: Double?,
    val diesel: Double?,
    val validFrom: String?,
)

object FuelPrices {

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "CLK-Journal/0.2 (Android)")
        try {
            val code = c.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /**
     * Цены E10 вокруг точки поиска, по возрастанию цены.
     * Данные: MTS-K через Tankerkönig (CC BY 4.0). Нужен личный API-ключ.
     */
    suspend fun trier(apiKey: String): List<Station> = withContext(Dispatchers.IO) {
        val url = String.format(
            Locale.US,
            "https://creativecommons.tankerkoenig.de/json/list.php?lat=%.4f&lng=%.4f&rad=%.1f&sort=price&type=e10&apikey=%s",
            SEARCH_LAT, SEARCH_LNG, SEARCH_RADIUS_KM, apiKey.trim(),
        )
        val o = JSONObject(get(url))
        if (!o.optBoolean("ok", false)) {
            throw IllegalStateException(o.optString("message", "ошибка сервиса"))
        }
        val arr = o.optJSONArray("stations") ?: return@withContext emptyList()
        (0 until arr.length()).mapNotNull { i ->
            val s = arr.optJSONObject(i) ?: return@mapNotNull null
            val price = s.optDouble("price")
            if (price.isNaN() || price <= 0) return@mapNotNull null
            val street = listOf(s.optString("street"), s.optString("houseNumber"))
                .filter { it.isNotBlank() && it != "null" }.joinToString(" ")
            Station(
                name = s.optString("name").trim(),
                brand = s.optString("brand").takeIf { it != "null" }?.trim() ?: "",
                address = listOf(street, s.optString("place").takeIf { it != "null" } ?: "")
                    .filter { it.isNotBlank() }.joinToString(", "),
                lat = s.optDouble("lat"),
                lng = s.optDouble("lng"),
                distKm = s.optDouble("dist", 0.0),
                price = price,
                isOpen = s.optBoolean("isOpen", true),
            )
        }.sortedBy { it.price }
    }

    /**
     * Официальные максимальные цены Люксембурга (одинаковы на всех АЗС).
     * Источник: guichet.public.lu (Министерство экономики).
     */
    suspend fun luxembourg(): LuxPrices = withContext(Dispatchers.IO) {
        val html = get("https://guichet.public.lu/en/citoyens/outils/prix-prod-petrol.html")
        val text = html
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&#160;", " ")
            .replace(Regex("\\s+"), " ")

        // строка таблицы: «Petrol 95 oct. (EUR/l) 1.3325 1.559 …» → берём цену с НДС (второе число)
        fun row(label: String): Double? =
            Regex(Regex.escape(label) + "[^0-9]{0,40}?(\\d+[.,]\\d{3,4})\\s+(\\d+[.,]\\d{3})")
                .find(text)?.groupValues?.get(2)?.replace(',', '.')?.toDoubleOrNull()

        val from = Regex("applicable from\\s+(\\d{1,2}\\s+\\p{L}+\\s+\\d{4})", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.get(1)

        val p = LuxPrices(
            e10 = row("Petrol 95 oct."),
            sp98 = row("Petrol 98 oct."),
            diesel = row("Diesel fuel"),
            validFrom = from,
        )
        if (p.e10 == null && p.diesel == null) throw IllegalStateException("не удалось прочитать цены")
        p
    }
}
