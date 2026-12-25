package com.luxxcas.tickhub.ui
/**
 * Time/date/interval pickers used by the rule editor. Uses Miuix's official NumberPicker with wrapAround = true.
 */

import com.luxxcas.tickhub.util.t

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luxxcas.tickhub.domain.RuleEngine
import com.luxxcas.tickhub.util.Haptics

import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import java.time.LocalDate
import java.time.YearMonth

@Composable
private fun PickerActions(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassDialogButton(
            onClick = { Haptics.tick(); onDismiss() },
            modifier = Modifier.weight(1f),
        ) { Text(t("取消"), style = MiuixTheme.textStyles.button) }
        GlassDialogButton(
            onClick = { Haptics.tick(); onConfirm() },
            modifier = Modifier.weight(1f),
            role = GlassDialogButtonRole.Primary,
        ) { Text(t("确定"), style = MiuixTheme.textStyles.button) }
    }
}

/** Time picker in a dialog (hour:minute wheels). */
@Composable
fun TimePickerDialog(show: Boolean, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val parts = initial.split(":")
    var h by remember { mutableIntStateOf((parts.getOrNull(0)?.toIntOrNull() ?: 8).coerceIn(0, 23)) }
    var m by remember { mutableIntStateOf((parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)) }
    LaunchedEffect(show) {
        if (show) {
            h = (parts.getOrNull(0)?.toIntOrNull() ?: 8).coerceIn(0, 23)
            m = (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)
        }
    }
    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = LocalGlassBackdrop.current,
        title = t("选择时间"),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            NumberPicker(
                value = h,
                onValueChange = { h = it },
                range = 0..23,
                wrapAround = true,
                label = { it.toString().padStart(2, '0') },
                modifier = Modifier.weight(1f),
            )
            Text(":", style = MiuixTheme.textStyles.title1, modifier = Modifier.padding(horizontal = 8.dp))
            NumberPicker(
                value = m,
                onValueChange = { m = it },
                range = 0..59,
                wrapAround = true,
                label = { it.toString().padStart(2, '0') },
                modifier = Modifier.weight(1f),
            )
        }
        PickerActions(
            onConfirm = { onConfirm("${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}") },
            onDismiss = onDismiss,
        )
    }
}

/** Interval-days picker in a dialog (1-30). */
@Composable
fun IntervalDialog(show: Boolean, initial: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var n by remember { mutableIntStateOf(initial.coerceIn(1, 30)) }
    LaunchedEffect(show) { if (show) n = initial.coerceIn(1, 30) }
    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = LocalGlassBackdrop.current,
        title = t("间隔天数"),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            NumberPicker(
                value = n,
                onValueChange = { n = it },
                range = 1..30,
                wrapAround = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        PickerActions(onConfirm = { onConfirm(n) }, onDismiss = onDismiss)
    }
}

/**
 * Date picker in a dialog (year/month/day wheels).
 * [autoRange] is true only when creating a new rule's start date: it offers
 * the current year through the next 4 years (5 years total). When viewing or
 * editing an existing rule, the range expands to include the stored date so
 * the displayed start date is never coerced or altered.
 */
@Composable
fun DatePickerDialog(
    show: Boolean,
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    autoRange: Boolean = false,
) {
    val today = LocalDate.now()
    val parsed = RuleEngine.parseDate(initial) ?: today
    val yearRange = if (autoRange) {
        today.year..(today.year + 4)
    } else {
        minOf(today.year, parsed.year)..maxOf(today.year + 4, parsed.year)
    }
    var y by remember { mutableIntStateOf(parsed.year.coerceIn(yearRange)) }
    var mo by remember { mutableIntStateOf(parsed.monthValue.coerceIn(1, 12)) }
    var d by remember { mutableIntStateOf(parsed.dayOfMonth.coerceIn(1, YearMonth.of(parsed.year, parsed.monthValue).lengthOfMonth())) }
    val maxDay = YearMonth.of(y, mo).lengthOfMonth()
    LaunchedEffect(y, mo) { d = d.coerceAtMost(YearMonth.of(y, mo).lengthOfMonth()) }
    LaunchedEffect(show) {
        if (show) {
            val p = RuleEngine.parseDate(initial) ?: today
            y = p.year.coerceIn(yearRange)
            mo = p.monthValue.coerceIn(1, 12)
            d = p.dayOfMonth.coerceAtMost(YearMonth.of(y, mo).lengthOfMonth())
        }
    }
    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = LocalGlassBackdrop.current,
        title = t("选择日期"),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            NumberPicker(
                value = y,
                onValueChange = { y = it },
                range = yearRange,
                wrapAround = true,
                modifier = Modifier.weight(1f),
            )
            NumberPicker(
                value = mo,
                onValueChange = { mo = it },
                range = 1..12,
                wrapAround = true,
                modifier = Modifier.weight(1f),
            )
            NumberPicker(
                value = d,
                onValueChange = { d = it },
                range = 1..maxDay,
                wrapAround = true,
                modifier = Modifier.weight(1f),
            )
        }
        PickerActions(
            onConfirm = { onConfirm("$y-${mo.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}") },
            onDismiss = onDismiss,
        )
    }
}
