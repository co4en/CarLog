package com.carlog.clk.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlog.clk.LogViewModel
import com.carlog.clk.data.SEARCH_LABEL
import com.carlog.clk.data.SEARCH_RADIUS_KM
import com.carlog.clk.data.Station
import java.util.Locale

private fun openNavigation(ctx: android.content.Context, s: Station) {
    val url = String.format(
        Locale.US,
        "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f&travelmode=driving",
        s.lat, s.lng,
    )
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    try {
        intent.setPackage("com.google.android.apps.maps")
        ctx.startActivity(intent)
    } catch (_: Exception) {
        // Google Maps не установлен — откроем в браузере
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private fun price3(v: Double) = fmt(v, 3) + " €"

@Composable
fun PricesWidget(vm: LogViewModel) {
    val ctx = LocalContext.current
    val p = vm.prices
    LaunchedEffect(Unit) { vm.refreshPrices() }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Цены E10", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "$SEARCH_LABEL, до ${fmt(SEARCH_RADIUS_KM)} км",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (p.loading) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                TextButton(onClick = { vm.refreshPrices(force = true) }) { Text("Обновить") }
            }
        }
        Spacer(Modifier.height(10.dp))

        when {
            p.stationsError == "NO_KEY" -> KeyForm(vm)
            p.stationsError != null && p.stations.isEmpty() -> {
                Hint("Не удалось загрузить цены: ${p.stationsError}", warn = true)
                Spacer(Modifier.height(8.dp))
                KeyForm(vm)
            }
            p.stations.isEmpty() && p.loading -> Hint("Загружаю…")
            p.stations.isEmpty() -> Hint("В радиусе ${fmt(SEARCH_RADIUS_KM)} км нет данных по E10.")
            else -> StationsBlock(p.stations, onRoute = { openNavigation(ctx, it) })
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))

        // ---- Люксембург ----
        Text("Люксембург", fontWeight = FontWeight.SemiBold)
        val lux = p.lux
        if (lux == null) {
            Hint(if (p.luxError != null) "Не удалось загрузить: ${p.luxError}" else "Загружаю…", warn = p.luxError != null)
        } else {
            Text(
                "Одна максимальная цена на всех АЗС" + (lux.validFrom?.let { ", действует с $it" } ?: ""),
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LuxCell("95 E10", lux.e10, Modifier.weight(1f), highlight = true)
                LuxCell("98", lux.sp98, Modifier.weight(1f))
                LuxCell("Дизель", lux.diesel, Modifier.weight(1f))
            }
            val cheapestDe = p.stations.firstOrNull { it.isOpen } ?: p.stations.firstOrNull()
            val luxE10 = lux.e10
            if (cheapestDe != null && luxE10 != null) {
                val diffCents = (cheapestDe.price - luxE10) * 100
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        diffCents > 0.5 -> "В Люксембурге E10 дешевле на ${fmt(diffCents, 1)} ц/л — " +
                            "на полный бак (${fmt(vm.data.car.tank)} л) ≈ ${eur(diffCents / 100 * vm.data.car.tank)}."
                        diffCents < -0.5 -> "В Трире E10 дешевле на ${fmt(-diffCents, 1)} ц/л."
                        else -> "Цены почти одинаковые."
                    },
                    fontSize = 14.sp,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            "Данные: MTS-K через tankerkoenig.de (CC BY 4.0); Люксембург — guichet.lu.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StationsBlock(stations: List<Station>, onRoute: (Station) -> Unit) {
    val best = stations.firstOrNull { it.isOpen } ?: stations.first()
    // самая дешёвая открытая
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp)
    ) {
        Text("Самый дешёвый", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(price3(best.price), fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    best.brand.ifBlank { best.name },
                    fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${best.address} · ${fmt(best.distKm, 1)} км",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { onRoute(best) },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) { Text("Маршрут") }
        }
    }
    // остальные
    val others = stations.filter { it !== best }.take(4)
    if (others.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        others.forEach { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(price3(s.price), fontWeight = FontWeight.Medium, modifier = Modifier.width(86.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        s.brand.ifBlank { s.name } + if (!s.isOpen) " · закрыта" else "",
                        fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (s.isOpen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${fmt(s.distKm, 1)} км · ${s.address}",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = { onRoute(s) }) { Text("Маршрут") }
            }
        }
    }
}

@Composable
private fun LuxCell(label: String, value: Double?, modifier: Modifier, highlight: Boolean = false) {
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value?.let { price3(it) } ?: "—",
            fontSize = 16.sp,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun KeyForm(vm: LogViewModel) {
    var key by remember { mutableStateOf(vm.tankerKey) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Цены немецких АЗС берутся из официальной базы MTS-K через сервис Tankerkönig. " +
                "Нужен бесплатный личный ключ: зарегистрируйтесь на onboarding.tankerkoenig.de " +
                "и вставьте ключ сюда. Ключ хранится только на телефоне.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Field("API-ключ Tankerkönig", key, { key = it.trim() }, placeholder = "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx")
        OutlinedButton(
            onClick = { vm.saveTankerKey(key) },
            enabled = key.length >= 30,
            shape = RoundedCornerShape(12.dp),
        ) { Text("Сохранить ключ", color = MaterialTheme.colorScheme.onSurface) }
    }
}
