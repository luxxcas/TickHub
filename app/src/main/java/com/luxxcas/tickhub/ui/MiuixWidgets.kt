package com.luxxcas.tickhub.ui
/**
 * Thin adapters around Miuix primitives: app-wide haptics, official glass dialogs and shared button/checkbox styles.
 */

import androidx.compose.ui.unit.dp
import com.luxxcas.tickhub.util.t

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import com.luxxcas.tickhub.util.Haptics
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton

/**
 * Thin adapters around Miuix components: TickHub only adds its app-wide haptic
 * preference and accessibility labels. Sizing and colors follow Miuix/HyperOS
 * defaults (40dp button height, 16dp corner radius) unless a specific control
 * needs a neutral color override.
 */

@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    val stateLabel = if (checked) t("开") else t("关")
    Switch(
        checked = checked,
        // Miuix Switch has its own haptic; no manual tick (would double).
        onCheckedChange = onCheckedChange,
        modifier = modifier.semantics {
            contentDescription = description
            stateDescription = stateLabel
        },
    )
}

@Composable
fun AppCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Checkbox(
        state = if (checked) ToggleableState.On else ToggleableState.Off,
        // Miuix Checkbox performs its own haptic (routed through TickHubHapticFeedback);
        // no manual tick here — that would vibrate twice.
        onClick = { onCheckedChange(!checked) },
        // The ONLY approved visual exception across projects: user finds stock
        // 26.dp Checkbox/RadioButton too large, so scale it to 20.dp to match
        // the 20.dp white thumb inside Miuix's Switch (stock internal requiredSize
        // and touch target remain untouched). Not a precedent for other overrides.
        modifier = modifier.graphicsLayer(scaleX = 20f / 26f, scaleY = 20f / 26f),
    )
}

/** Dialog/action button with Miuix's stock size. */
@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    cornerRadius: androidx.compose.ui.unit.Dp = ButtonDefaults.CornerRadius,
    minHeight: androidx.compose.ui.unit.Dp = ButtonDefaults.MinHeight,
    insideMargin: androidx.compose.foundation.layout.PaddingValues = ButtonDefaults.InsideMargin,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = {
            Haptics.tick()
            onClick()
        },
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        cornerRadius = cornerRadius,
        minHeight = minHeight,
        insideMargin = insideMargin,
        content = content,
    )
}

/** Text button with Miuix's stock size. */
@Composable
fun AppTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: top.yukonga.miuix.kmp.basic.TextButtonColors = ButtonDefaults.textButtonColors(),
    textStyle: androidx.compose.ui.text.TextStyle? = null,
) {
    TextButton(
        text = text,
        onClick = {
            Haptics.tick()
            onClick()
        },
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        textStyle = textStyle,
    )
}

/**
 * Weekday selection chip. Miuix has no chip component, so this composes the
 * official Button with its default unselected/primary colors; only the
 * horizontal/vertical inside margin is compacted so seven chips fit one row.
 */
@Composable
fun ChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        // The caller owns the haptic (see RuleEditScreen) — no double tick.
        onClick = onClick,
        insideMargin = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 9.dp),
        modifier = modifier,
        colors = if (selected) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
    ) {
        Text(
            text,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            style = MiuixTheme.textStyles.body2,
        )
    }
}

/** Inline text action link for edits placed immediately next to their value. */
@Composable
fun ActionText(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Text(
        text,
        modifier = modifier.clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button) {
            onClick()
            Haptics.tick()
        }
            .padding(horizontal = 6.dp),
        color = if (enabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.disabledPrimary,
        style = MiuixTheme.textStyles.body2,
    )
}

/**
 * Unified card design language, based on Miuix's official `BasicComponent`:
 * `InsideMargin = 16.dp`, title `headline1` Medium, summary `body2`
 * `onSurfaceVariantSummary`, 8.dp bottomAction spacer. Title→summary uses a
 * 4.dp visual gap (user-approved refinement over BasicComponent's 0.dp).
 * Collapsed cards have a fixed height and vertically centered content (equal
 * top/bottom whitespace); long names are always ellipsized on one line and may
 * use the full width up to the adjacent right-side element.
 */
object TickHubCardSpec {
    val InsidePadding = 16.dp
    val TitleToSummary = 4.dp
    val SummaryToBottom = 8.dp
    /** Three-line card (title + summary + bottom row). */
    val RowHeight = 108.dp
    /** Two-line card (title + summary, collapsed repo card). */
    val CompactRowHeight = 80.dp
    /** Four-line card (workflow + repo + planned + actual). */
    val HistoryRowHeight = 128.dp
    /** Exact width reserved on the right of a card title for label + 8.dp gap + official Switch. */
    val SwitchAreaWidth = 92.dp
}

/** Official BasicComponent title style: `headline1` 17sp Medium, single-line ellipsis. */
@Composable
fun CardTitle(
    text: String,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = MiuixTheme.colorScheme.onSurface,
) {
    Text(
        text,
        style = MiuixTheme.textStyles.headline1.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
        color = color,
        maxLines = 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** Official BasicComponent summary style: `body2` 14sp, single-line ellipsis. */
@Composable
fun CardSummary(
    text: String,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
) {
    Text(
        text,
        style = MiuixTheme.textStyles.body2,
        color = color,
        maxLines = 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** Official GlassTopAppBar actions spacing (example `GlassPage.kt`: spacedBy(8.dp)). */
@Composable
fun GlassTopBarActions(
    content: @Composable RowScope.() -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/**
 * Glass top-bar action. Inside a GlassTopAppBar, an ordinary IconButton reads
 * as a flat cut-out; the official GlassIconButton inherits the bar's material
 * so actions share the same light and refraction as the bar itself.
 */
@Composable
fun GlassBarAction(
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    GlassIconButton(
        onClick = { Haptics.tick(); onClick() },
        modifier = modifier.semantics { contentDescription = description },
        content = content,
    )
}

/** Miuix glass confirmation dialog. */
@Composable
fun ConfirmDialog(
    show: Boolean,
    title: String,
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: String = t("确定"),
    danger: Boolean = false,
) {
    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = LocalGlassBackdrop.current,
        title = title,
        summary = text,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassDialogButton(
                onClick = { Haptics.tick(); onDismiss() },
                modifier = Modifier.weight(1f),
            ) { Text(t("取消"), style = MiuixTheme.textStyles.button) }
            GlassDialogButton(
                // onConfirm BEFORE onDismiss: callers read state (e.g. confirmWf)
                // that onDismiss clears. Reversing them silently dropped manual triggers.
                onClick = { Haptics.tick(); onConfirm(); onDismiss() },
                modifier = Modifier.weight(1f),
                role = if (danger) GlassDialogButtonRole.Destructive else GlassDialogButtonRole.Primary,
            ) { Text(confirmLabel, style = MiuixTheme.textStyles.button) }
        }
    }
}

/** Miuix glass informational dialog (release notes). */
@Composable
fun MessageDialog(
    show: Boolean,
    title: String,
    text: String,
    onDismiss: () -> Unit,
    confirmLabel: String = t("确定"),
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = LocalGlassBackdrop.current,
        title = title,
        summary = text,
    ) {
        if (actionLabel != null && onAction != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = { Haptics.tick(); onDismiss() },
                    modifier = Modifier.weight(1f),
                ) { Text(confirmLabel, style = MiuixTheme.textStyles.button) }
                GlassDialogButton(
                    onClick = { Haptics.tick(); onAction(); onDismiss() },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) { Text(actionLabel, style = MiuixTheme.textStyles.button) }
            }
        } else {
            GlassDialogButton(
                onClick = { Haptics.tick(); onDismiss() },
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) { Text(confirmLabel, style = MiuixTheme.textStyles.button) }
        }
    }
}
