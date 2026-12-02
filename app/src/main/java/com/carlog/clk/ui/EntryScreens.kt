package com.carlog.clk.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlog.clk.LogViewModel
import com.carlog.clk.data.Calc
import com.carlog.clk.data.Entry
import com.carlog.clk.data.EntryType
import com.carlog.clk.data.FUEL_KINDS
import com.carlog.clk.data.SERVICE_CATS
import com.carlog.clk.data.newId
import com.carlog.clk.data.today
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/** Экран вкладки: форма записи сверху, история ниже. */
@Composable
fun EntryScreen(vm: LogViewModel, padding: PaddingValues, type: EntryType) {
    val d = vm.data
    var editing by remember { mutableStateOf<Entry?>(null) }
    var formKey by remember { mutableIntStateOf(0) }
    var toDelete by remember { mutableStateOf<Entry?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val done: () -> Unit = {
        editing = null
        formKey++
    }

    val history = d.entries
        .filter { it.type == type }
        .sortedWith(compareByDescending<Entry> { it.odo }.thenByDescending { it.date }.thenByDescending { it.ts })

    val (formTitle, historyTitle) = when (type) {
        EntryType.ODO -> "Запись пробега" to "История пробега"
        EntryType.FUEL -> "Запись заправки" to "История заправок"
        EntryType.SVC -> "Запись обслуживания" to "История обслуживания"
    }

    LazyColumn(state = listState, contentPadding = padding, modifier = Modifier.imePadding()) {
        item { Hero(d.car.name, Calc.curOdo(d.entries), heroSub(d.entries), compact = true) }
        item { Spacer(Modifier.height(9.dp)) }
        if (type == EntryType.FUEL) {
            item { PricesWidget(vm) }
        }
        item {
            Panel {
                PanelTitle(if (editing != null) "Изменить запись" else formTitle)
                key(formKey) {
                    when (type) {
                        EntryType.ODO -> OdoForm(vm, editing, done)
                        EntryType.FUEL -> FuelForm(vm, editing, done)
                        EntryType.SVC -> ServiceForm(vm, editing, done)
                    }
                }
                if (type == EntryType.FUEL) {
                    Spacer(Modifier.height(10.dp))
                    Hint("Отмечайте «Полный бак», когда заливаете до щелчка: по таким заправкам считается точный расход и уровень топлива.")
                }
            }
        }
        item {
            Panel {
                PanelTitle(historyTitle)
                if (history.isEmpty()) {
                    Text("Здесь появится история.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    history.forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        EntryRow(
                            e,
                            onEdit = {
                                editing = e
                                formKey++
                                scope.launch { listState.animateScrollToItem(0) }
                            },
                            onDelete = { toDelete = e },
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    val del = toDelete
    if (del != null) {
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Удалить запись?") },
            text = { Text(describe(del).let { it.title + "\n" + it.sub }) },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(del.id)
                    if (editing?.id == del.id) done()
                    toDelete = null
                }) { Text("Удалить", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun OdoHint(odoText: String, cur: Int, editing: Entry?) {
    val v = odoText.toIntOrNull()
    if (editing == null && v != null && cur > 0 && v < cur) {
        Hint("Меньше текущего пробега (${fmt(cur)} км). Подойдёт для старой записи.", warn = true)
    }
}

private fun digitsOnly(s: String) = s.filter { it.isDigit() }.take(7)

// ---------- пробег ----------

@Composable
private fun OdoForm(vm: LogViewModel, editing: Entry?, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val cur = Calc.curOdo(vm.data.entries)
    var date by remember { mutableStateOf(editing?.date ?: today()) }
    var odo by remember { mutableStateOf(editing?.odo?.toString() ?: "") }
    // 0 — не указывать, 1 — по стрелке (%), 2 — в литрах
    var fuelMode by remember {
        mutableIntStateOf(
            when {
                editing?.fuelLiters != null -> 2
                editing?.gauge != null -> 1
                else -> 0
            }
        )
    }
    var gauge by remember { mutableFloatStateOf((editing?.gauge ?: 50).toFloat()) }
    var fuelL by remember { mutableStateOf(editing?.fuelLiters?.let { fmtNum(it) } ?: "") }
    val tank = vm.data.car.tank
    var note by remember { mutableStateOf(editing?.note ?: "") }

    fun save() {
        val o = odo.toIntOrNull()
        if (o == null) {
            toast(ctx, "Укажите пробег")
            return
        }
        val liters = if (fuelMode == 2) parseNum(fuelL) else null
        if (fuelMode == 2 && (liters == null || liters < 0)) {
            toast(ctx, "Укажите, сколько литров в баке")
            return
        }
        vm.upsert(
            Entry(
                id = editing?.id ?: newId(),
                type = EntryType.ODO,
                date = date,
                odo = o,
                ts = editing?.ts ?: System.currentTimeMillis(),
                gauge = if (fuelMode == 1) gauge.roundToInt() else null,
                fuelLiters = if (fuelMode == 2) liters?.let { minOf(it, tank) } else null,
                note = note.trim(),
            )
        )
        toast(ctx, if (editing != null) "Запись обновлена" else "Запись добавлена")
        onDone()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            DateButton(date, { date = it }, Modifier.weight(1f))
            Field(
                "Пробег, км", odo, { odo = digitsOnly(it) }, Modifier.weight(1f), KeyboardType.Number,
                placeholder = if (cur > 0) cur.toString() else null,
            )
        }
        OdoHint(odo, cur, editing)
        Column {
            SmallLabel("Уровень топлива")
            Segmented(
                options = listOf("Не указывать", "По стрелке", "В литрах"),
                selected = fuelMode,
                onSelect = { fuelMode = it },
            )
        }
        when (fuelMode) {
            1 -> Column {
                Text(
                    "Уровень: ${gauge.roundToInt()} % (≈ ${fmt(tank * gauge / 100)} л)",
                    fontWeight = FontWeight.SemiBold,
                )
                Slider(value = gauge, onValueChange = { gauge = it }, valueRange = 0f..100f, steps = 19)
            }
            2 -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Field(
                    "Литров в баке", fuelL, { fuelL = it }, keyboard = KeyboardType.Decimal,
                    placeholder = "Например, 34",
                )
                Hint("Как показывает бортовой компьютер. Бак — ${fmt(tank)} л.")
            }
        }
        Field("Заметка", note, { note = it.take(120) }, placeholder = "Например: поездка в Мюнхен")
        FormButtons(editing != null, onSave = { save() }, onCancel = onDone)
    }
}

// ---------- заправка ----------

@Composable
private fun FuelForm(vm: LogViewModel, editing: Entry?, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val cur = Calc.curOdo(vm.data.entries)
    var date by remember { mutableStateOf(editing?.date ?: today()) }
    var odo by remember { mutableStateOf(editing?.odo?.toString() ?: "") }
    var liters by remember { mutableStateOf(editing?.liters?.toString() ?: "") }
    var price by remember { mutableStateOf(editing?.price?.toString() ?: "") }
    var total by remember { mutableStateOf(editing?.total?.toString() ?: "") }
    var full by remember { mutableStateOf(editing?.full ?: true) }
    var kind by remember { mutableStateOf(editing?.kind?.ifBlank { null } ?: FUEL_KINDS[0]) }
    var station by remember { mutableStateOf(editing?.station ?: "") }

    fun recalcTotal() {
        val l = parseNum(liters)
        val p = parseNum(price)
        if (l != null && p != null) total = String.format(Locale.US, "%.2f", l * p)
    }

    fun save() {
        val o = odo.toIntOrNull()
        val l = parseNum(liters)
        if (o == null) { toast(ctx, "Укажите пробег"); return }
        if (l == null || l <= 0) { toast(ctx, "Укажите литры"); return }
        var p = parseNum(price)
        var t = parseNum(total)
        if (t == null && p != null) t = Math.round(p * l * 100) / 100.0
        if (p == null && t != null) p = Math.round(t / l * 1000) / 1000.0
        vm.upsert(
            Entry(
                id = editing?.id ?: newId(),
                type = EntryType.FUEL,
                date = date,
                odo = o,
                ts = editing?.ts ?: System.currentTimeMillis(),
                liters = l,
                price = p,
                total = t,
                full = full,
                kind = kind,
                station = station.trim(),
            )
        )
        toast(ctx, if (editing != null) "Запись обновлена" else "Запись добавлена")
        onDone()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            DateButton(date, { date = it }, Modifier.weight(1f))
            Field(
                "Пробег, км", odo, { odo = digitsOnly(it) }, Modifier.weight(1f), KeyboardType.Number,
                placeholder = if (cur > 0) cur.toString() else null,
            )
        }
        OdoHint(odo, cur, editing)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Литры", liters, { liters = it; recalcTotal() }, Modifier.weight(1f), KeyboardType.Decimal)
            Field("€ за л", price, { price = it; recalcTotal() }, Modifier.weight(1f), KeyboardType.Decimal)
            Field("Сумма, €", total, {
                total = it
                val l = parseNum(liters)
                val t = parseNum(it)
                if (l != null && l > 0 && t != null) price = String.format(Locale.US, "%.3f", t / l)
            }, Modifier.weight(1f), KeyboardType.Decimal)
        }
        Row(
            Modifier.fillMaxWidth().clickable { full = !full },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = full, onCheckedChange = { full = it })
            Text("Полный бак")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            Choice("Топливо", kind, FUEL_KINDS, { kind = it }, Modifier.weight(1f))
            Field("АЗС", station, { station = it.take(40) }, Modifier.weight(1f), placeholder = "Aral, Shell…")
        }
        FormButtons(editing != null, onSave = { save() }, onCancel = onDone)
    }
}

// ---------- обслуживание ----------

@Composable
private fun ServiceForm(vm: LogViewModel, editing: Entry?, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val cur = Calc.curOdo(vm.data.entries)
    var date by remember { mutableStateOf(editing?.date ?: today()) }
    var odo by remember { mutableStateOf(editing?.odo?.toString() ?: "") }
    var cat by remember { mutableStateOf(editing?.cat?.ifBlank { null } ?: SERVICE_CATS[0]) }
    var cost by remember { mutableStateOf(editing?.cost?.toString() ?: "") }
    var desc by remember { mutableStateOf(editing?.desc ?: "") }
    var interval by remember { mutableStateOf(editing?.interval?.toString() ?: "") }

    fun save() {
        val o = odo.toIntOrNull()
        if (o == null) { toast(ctx, "Укажите пробег"); return }
        val iv = interval.toIntOrNull()?.takeIf { it > 0 }
        vm.upsert(
            Entry(
                id = editing?.id ?: newId(),
                type = EntryType.SVC,
                date = date,
                odo = o,
                ts = editing?.ts ?: System.currentTimeMillis(),
                cat = cat,
                desc = desc.trim(),
                cost = parseNum(cost),
                interval = iv,
                nextOdo = iv?.let { o + it },
            )
        )
        toast(ctx, if (editing != null) "Запись обновлена" else "Запись добавлена")
        onDone()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            DateButton(date, { date = it }, Modifier.weight(1f))
            Field(
                "Пробег, км", odo, { odo = digitsOnly(it) }, Modifier.weight(1f), KeyboardType.Number,
                placeholder = if (cur > 0) cur.toString() else null,
            )
        }
        OdoHint(odo, cur, editing)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            Choice("Тип работ", cat, SERVICE_CATS, { cat = it }, Modifier.weight(1f))
            Field("Стоимость, €", cost, { cost = it }, Modifier.weight(1f), KeyboardType.Decimal)
        }
        Field("Что сделано", desc, { desc = it.take(140) }, placeholder = "Масло 5W-30, фильтры")
        Field(
            "Следующий раз через, км", interval, { interval = digitsOnly(it) },
            keyboard = KeyboardType.Number, placeholder = "15000",
        )
        FormButtons(editing != null, onSave = { save() }, onCancel = onDone)
    }
}
