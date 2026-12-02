package com.carlog.clk.ui

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlog.clk.R
import com.carlog.clk.data.Entry
import com.carlog.clk.data.EntryType
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------- форматирование ----------

val RU: Locale = Locale.forLanguageTag("ru-RU")

fun fmt(v: Double, digits: Int = 0): String {
    val nf = NumberFormat.getNumberInstance(RU)
    nf.minimumFractionDigits = digits
    nf.maximumFractionDigits = digits
    return nf.format(v)
}

fun fmt(v: Int): String = fmt(v.toDouble())

fun eur(v: Double): String = fmt(v, if (v >= 1000) 0 else 2) + " €"

fun fmtDate(s: String): String = try {
    LocalDate.parse(s).format(DateTimeFormatter.ofPattern("d MMM yyyy", RU))
} catch (_: Exception) {
    s
}

/** Число без лишних нулей для полей ввода: 34.0 → "34", 34.5 → "34.5". */
fun fmtNum(v: Double): String =
    if (v == Math.floor(v) && !v.isInfinite()) v.toLong().toString() else v.toString()

fun parseNum(s: String): Double? =
    s.trim().replace(',', '.').replace(" ", "").replace(" ", "").toDoubleOrNull()

fun toast(ctx: android.content.Context, msg: String) =
    Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

fun iconFor(t: EntryType): Int = when (t) {
    EntryType.ODO -> R.drawable.ic_gauge
    EntryType.FUEL -> R.drawable.ic_fuel
    EntryType.SVC -> R.drawable.ic_wrench
}

data class EntryText(val title: String, val sub: String, val right: String)

fun describe(e: Entry): EntryText = when (e.type) {
    EntryType.ODO -> EntryText(
        "${fmt(e.odo)} км",
        listOfNotNull(
            fmtDate(e.date),
            e.fuelLiters?.let { "топливо ${fmt(it, if (it % 1.0 == 0.0) 0 else 1)} л" }
                ?: e.gauge?.let { "топливо $it %" },
            e.note.ifBlank { null },
        )
            .joinToString(" · "),
        "",
    )
    EntryType.FUEL -> EntryText(
        listOfNotNull(e.liters?.let { "${fmt(it, 2)} л" }, e.kind.ifBlank { null }).joinToString(" · "),
        listOfNotNull(
            fmtDate(e.date), "${fmt(e.odo)} км",
            if (e.full) "полный бак" else "неполный", e.station.ifBlank { null },
        ).joinToString(" · "),
        e.total?.let { eur(it) } ?: "",
    )
    EntryType.SVC -> EntryText(
        e.cat.ifBlank { "Обслуживание" },
        listOfNotNull(fmtDate(e.date), "${fmt(e.odo)} км", e.desc.ifBlank { null }).joinToString(" · "),
        e.cost?.let { eur(it) } ?: "",
    )
}

// ---------- шапка с машиной ----------

@Composable
fun Hero(name: String, odo: Int, sub: String, compact: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Graphite)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = if (compact) 12.dp else 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!compact) {
            val carPainter = painterResource(R.drawable.car_clk)
            val ratio = carPainter.intrinsicSize.let { if (it.height > 0f) it.width / it.height else 3f }
            Image(
                painter = carPainter,
                contentDescription = name,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .drawBehind {
                        // мягкая тень под колёсами
                        val c = Offset(size.width / 2f, size.height * 0.975f)
                        val r = size.width * 0.5f
                        scale(scaleX = 1f, scaleY = 0.07f, pivot = c) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent),
                                    center = c, radius = r,
                                ),
                                radius = r, center = c,
                            )
                        }
                    },
            )
            Spacer(Modifier.height(6.dp))
        }
        Text(
            name,
            color = HeroText,
            fontSize = if (compact) 22.sp else 32.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
        OdoDigits(odo, compact)
        Spacer(Modifier.height(6.dp))
        Text(sub, color = HeroMuted, fontSize = 13.sp)
    }
}

@Composable
fun OdoDigits(odo: Int, compact: Boolean) {
    val digits = odo.toString().padStart(6, '0')
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        digits.forEach { d ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF0A0C0E))
                    .border(1.dp, Color(0xFF2C3137), RoundedCornerShape(5.dp))
                    .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    d.toString(),
                    color = Color.White,
                    fontSize = if (compact) 18.sp else 28.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text("км", color = HeroMuted, fontSize = 14.sp)
    }
}

// ---------- общие блоки ----------

val ScreenPad = PaddingValues(horizontal = 16.dp, vertical = 9.dp)

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .padding(ScreenPad)
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun PanelTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 10.dp),
    )
}

@Composable
fun EntryRow(e: Entry, onEdit: (() -> Unit)? = null, onDelete: (() -> Unit)? = null) {
    val t = describe(e)
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(iconFor(e.type)), contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (onEdit != null || onDelete != null) {
                Row {
                    if (onEdit != null) TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Text("Изменить", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(16.dp))
                    if (onDelete != null) TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Text("Удалить", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        if (t.right.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(t.right, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

// ---------- поля формы ----------

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    placeholder: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = placeholder?.let { p -> @Composable { Text(p) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun SmallLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 4.dp),
    )
}

@Composable
fun DateButton(date: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Column(modifier) {
        SmallLabel("Дата")
        OutlinedButton(
            onClick = {
                val d = try { LocalDate.parse(date) } catch (_: Exception) { LocalDate.now() }
                DatePickerDialog(
                    ctx,
                    { _, y, m, day -> onChange(LocalDate.of(y, m + 1, day).toString()) },
                    d.year, d.monthValue - 1, d.dayOfMonth,
                ).show()
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(fmtDate(date), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
fun Choice(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        SmallLabel(label)
        Box {
            OutlinedButton(
                onClick = { open = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(
                    value,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text("▾", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { o ->
                    DropdownMenuItem(text = { Text(o) }, onClick = { onSelect(o); open = false })
                }
            }
        }
    }
}

@Composable
fun FormButtons(isEdit: Boolean, onSave: () -> Unit, onCancel: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onSave,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).height(50.dp),
        ) { Text(if (isEdit) "Сохранить" else "Добавить", fontWeight = FontWeight.SemiBold) }
        if (isEdit) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(50.dp),
            ) { Text("Отмена", color = MaterialTheme.colorScheme.onSurface) }
        }
    }
}

@Composable
fun Hint(text: String?, warn: Boolean = false) {
    if (text.isNullOrEmpty()) return
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (warn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, label ->
            val shape = RoundedCornerShape(10.dp)
            if (i == selected) {
                Button(
                    onClick = { onSelect(i) },
                    shape = shape,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                ) { Text(label, maxLines = 1, fontSize = 13.sp) }
            } else {
                OutlinedButton(
                    onClick = { onSelect(i) },
                    shape = shape,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                ) { Text(label, maxLines = 1, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface) }
            }
        }
    }
}
