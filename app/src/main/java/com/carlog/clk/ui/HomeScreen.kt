package com.carlog.clk.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlog.clk.LogViewModel
import com.carlog.clk.data.Calc
import com.carlog.clk.data.CarSettings
import com.carlog.clk.data.Entry
import com.carlog.clk.data.today
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.abs
import kotlin.math.roundToInt

fun heroSub(entries: List<Entry>): String =
    Calc.latestDate(entries)?.let { "Последняя запись: ${fmtDate(it)}" } ?: "Добавьте первую запись пробега"

@Composable
fun HomeScreen(vm: LogViewModel, padding: PaddingValues) {
    val d = vm.data
    val list = d.entries
    LazyColumn(contentPadding = padding, modifier = Modifier.imePadding()) {
        item { Hero(d.car.name, Calc.curOdo(list), heroSub(list), compact = false) }
        item { Spacer(Modifier.height(9.dp)) }
        item { FuelCard(list, d.car) }
        item { StatsRow(list) }
        item {
            Panel {
                PanelTitle("Последние записи")
                val recent = list.sortedWith(
                    compareByDescending<Entry> { it.date }.thenByDescending { it.odo }.thenByDescending { it.ts }
                ).take(6)
                if (recent.isEmpty()) {
                    Text(
                        "Записей пока нет. Начните с вкладки «Пробег» или «Заправка».",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    recent.forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        EntryRow(e)
                    }
                }
            }
        }
        item { NotesCard(vm) }
        item { SettingsCard(vm) }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun FuelCard(list: List<Entry>, car: CarSettings) {
    val f = Calc.fuel(list, car)
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("Топливо", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                Text(
                    f.liters?.let { "≈ ${fmt(it)} л" } ?: "—",
                    fontSize = 34.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            val pct = f.percent
            val range = f.rangeKm
            if (pct != null && range != null) {
                Text(
                    "${fmt(pct)} % · запас ~${fmt(range)} км",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        val on = f.percent?.let { (it / 5).roundToInt() } ?: 0
        val low = (f.percent ?: 100.0) < 15
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(20) { i ->
                val color = when {
                    i >= on -> MaterialTheme.colorScheme.outlineVariant
                    low -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color)
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            val c = MaterialTheme.colorScheme.onSurfaceVariant
            Text("E", color = c, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Text("½", color = c, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Text("F", color = c, fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (f.liters == null)
                "Уровень пока неизвестен. Отметьте заправку до полного бака или уровень по стрелке в записи пробега."
            else
                "Оценка: последняя известная точка минус пройденный путь при расходе ${fmt(f.cons, 1)} л/100 км, бак ${fmt(f.tank)} л.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
        )
    }
}

@Composable
private fun StatsRow(list: List<Entry>) {
    val avg = Calc.avgCons(list)
    val ym = today().substring(0, 7)
    val monthName = LocalDate.now().month.getDisplayName(TextStyle.FULL_STANDALONE, RU)
    val due = Calc.nextService(list)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Stat("Средний расход", avg?.let { fmt(it, 1) } ?: "—", "л/100 км", Modifier.weight(1f))
        Stat("Расходы, $monthName", eur(Calc.monthSpend(list, ym)), "топливо + сервис", Modifier.weight(1f))
        Stat(
            "Следующий сервис",
            due?.let { (if (it.leftKm < 0) "−" else "") + fmt(abs(it.leftKm)) + " км" } ?: "—",
            due?.let { (if (it.leftKm < 0) "просрочено: " else "") + it.cat } ?: "не запланирован",
            Modifier.weight(1f),
            warn = due != null && due.leftKm < 1000,
        )
    }
}

@Composable
private fun Stat(label: String, value: String, foot: String, modifier: Modifier, warn: Boolean = false) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(12.dp)
    ) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, minLines = 2)
        Text(
            value,
            fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
            overflow = TextOverflow.Ellipsis,
            color = if (warn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Text(foot, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

@Composable
private fun SettingsCard(vm: LogViewModel) {
    val ctx = LocalContext.current
    val car = vm.data.car
    var open by rememberSaveable { mutableStateOf(false) }
    var name by remember(car) { mutableStateOf(car.name) }
    var tank by remember(car) { mutableStateOf(fmtPlain(car.tank)) }
    var cons by remember(car) { mutableStateOf(fmtPlain(car.cons)) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) toast(ctx, if (vm.exportTo(uri)) "Данные сохранены в файл" else "Не удалось сохранить файл")
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val n = vm.importFrom(uri)
            toast(ctx, if (n >= 0) "Импортировано записей: $n" else "Не получилось прочитать файл")
        }
    }

    Panel {
        TextButton(onClick = { open = !open }, contentPadding = PaddingValues(0.dp)) {
            Text(
                (if (open) "▾ " else "▸ ") + "Настройки и данные",
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp,
            )
        }
        if (open) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("Название", name, { name = it.take(40) })
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field("Объём бака, л", tank, { tank = it }, Modifier.weight(1f), KeyboardType.Decimal)
                    Field("Расход, л/100", cons, { cons = it }, Modifier.weight(1f), KeyboardType.Decimal)
                }
                FormButtons(isEdit = false, onSave = {
                    vm.saveCar(
                        CarSettings(
                            name = name.trim().ifBlank { CarSettings.DEFAULT_NAME },
                            tank = parseNum(tank)?.takeIf { it in 10.0..200.0 } ?: car.tank,
                            cons = parseNum(cons)?.takeIf { it in 1.0..40.0 } ?: car.cons,
                        )
                    )
                    toast(ctx, "Настройки сохранены")
                }, onCancel = {})
                Text(
                    "Данные хранятся на телефоне и попадают в резервную копию Google, если она включена. " +
                        "Для переноса на другой телефон сохраните файл и загрузите его там.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { exportLauncher.launch("clk-journal-${today()}.json") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Сохранить в файл", color = MaterialTheme.colorScheme.onSurface) }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Загрузить", color = MaterialTheme.colorScheme.onSurface) }
                }
            }
        }
    }
}

private fun fmtPlain(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
