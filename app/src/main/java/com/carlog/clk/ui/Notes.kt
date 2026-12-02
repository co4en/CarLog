package com.carlog.clk.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlog.clk.LogViewModel
import com.carlog.clk.data.Note
import com.carlog.clk.data.newId

/** Блок заметок на главной: «что купить», «что проверить» и т. п. */
@Composable
fun NotesCard(vm: LogViewModel) {
    // null — диалог закрыт; Note с пустым id — новая заметка
    var editing by remember { mutableStateOf<Note?>(null) }
    var toDelete by remember { mutableStateOf<Note?>(null) }
    val notes = vm.data.notes.sortedWith(compareBy<Note> { it.done }.thenByDescending { it.ts })

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Заметки",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { editing = Note(id = "", text = "") }) { Text("+ Новая") }
        }
        if (notes.isEmpty()) {
            Text(
                "Например: «Купить масло 5W-30 и фильтр», «Проверить давление в шинах».",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
            )
        } else {
            notes.forEachIndexed { i, n ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NoteRow(
                    n,
                    onToggle = { vm.upsertNote(n.copy(done = !n.done)) },
                    onOpen = { editing = n },
                    onDelete = { toDelete = n },
                )
            }
        }
    }

    val ed = editing
    if (ed != null) {
        NoteDialog(
            initial = ed.text,
            isNew = ed.id.isEmpty(),
            onDismiss = { editing = null },
            onSave = { text ->
                if (text.isNotBlank()) {
                    vm.upsertNote(
                        if (ed.id.isEmpty()) Note(id = newId(), text = text.trim())
                        else ed.copy(text = text.trim())
                    )
                }
                editing = null
            },
        )
    }

    val del = toDelete
    if (del != null) {
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Удалить заметку?") },
            text = { Text(del.text, maxLines = 4, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton(onClick = { vm.deleteNote(del.id); toDelete = null }) {
                    Text("Удалить", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun NoteRow(n: Note, onToggle: () -> Unit, onOpen: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Checkbox(checked = n.done, onCheckedChange = { onToggle() })
        Column(
            Modifier
                .weight(1f)
                .clickable(onClick = onOpen)
                .padding(top = 12.dp, bottom = 4.dp)
        ) {
            val lines = n.text.lines()
            Text(
                lines.first(),
                fontWeight = FontWeight.Medium,
                textDecoration = if (n.done) TextDecoration.LineThrough else null,
                color = if (n.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            val rest = lines.drop(1).joinToString("\n").trim()
            if (rest.isNotEmpty()) {
                Text(
                    rest,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                fmtDate(java.time.Instant.ofEpochMilli(n.ts).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(4.dp))
        TextButton(onClick = onDelete, modifier = Modifier.padding(top = 2.dp)) {
            Text("✕", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NoteDialog(initial: String, isNew: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Новая заметка" else "Заметка") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(2000) },
                    placeholder = { Text("Что надо купить, сделать, проверить…") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
                )
                Text(
                    "Первая строка станет заголовком.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }, enabled = text.isNotBlank()) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
