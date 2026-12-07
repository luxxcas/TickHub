package com.luxxcas.tickhub.ui

import com.luxxcas.tickhub.util.t

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.luxxcas.tickhub.util.Haptics
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.CheckboxDefaults
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.SwitchColors
import top.yukonga.miuix.kmp.basic.SwitchDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * Thin adapters around Miuix components: TickHub only adds its app-wide haptic
 * preference and accessibility labels. Sizing and colors follow Miuix/HyperOS
 * defaults (40dp button height, 16dp corner radius) unless a specific control
 * needs a neutral color override.
 */
/**
 * TickHub's switch colors: Miuix defaults the OFF track to `secondary`, but
 * TickHub uses blue as `secondary` elsewhere, so pin OFF to a neutral gray.
 * Shared by raw Switch and official SwitchPreference.
 */
@Composable
fun tickHubSwitchColors(): SwitchColors = SwitchDefaults.switchColors(
    uncheckedTrackColor = MiuixTheme.colorScheme.surfaceContainerHighest,
)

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
        colors = tickHubSwitchColors(),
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
        // Miuix defaults BOTH checkbox states to `secondary` (blue here);
        // an unchecked box must read as neutral, not as a selected one.
        colors = CheckboxDefaults.checkboxColors(
            uncheckedBackgroundColor = MiuixTheme.colorScheme.surfaceContainerHighest,
            uncheckedForegroundColor = MiuixTheme.colorScheme.surface,
        ),
        // Stock Checkbox is 26dp; scale visually to 20dp without breaking its
        // fixed internal requiredSize and touch target.
        modifier = modifier.graphicsLayer(scaleX = 0.78f, scaleY = 0.78f),
    )
}

/** Dialog/action button with Miuix's stock size. */
@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val context = LocalContext.current
    Button(
        onClick = {
            Haptics.tick(context)
            onClick()
        },
        modifier = modifier,
        enabled = enabled,
        colors = colors,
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
    val context = LocalContext.current
    top.yukonga.miuix.kmp.basic.TextButton(
        text = text,
        onClick = {
            Haptics.tick(context)
            onClick()
        },
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        textStyle = textStyle,
    )
}

/**
 * HyperOS-style selectable option: a filled rounded block whose background
 * makes it obviously tappable. Selected uses the primary tint; unselected a
 * clearly visible neutral gray. Uses Miuix's stock 40dp/16dp sizing.
 */
@Composable
fun ChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    Button(
        // The caller owns the haptic (see RuleEditScreen) — no double tick.
        onClick = onClick,
        // Miuix Button defaults to 16dp horizontal padding, far too wide for
        // seven chips sharing one row. Compact it so labels fit.
        insideMargin = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 9.dp),
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            color = if (selected) scheme.primary else scheme.secondaryVariant,
            contentColor = if (selected) scheme.onPrimary else scheme.onSecondaryVariant,
        ),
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
    val context = LocalContext.current
    Text(
        text,
        modifier = modifier.clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button) {
            onClick()
            Haptics.tick(context)
        }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        color = if (enabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.disabledPrimary,
        style = MiuixTheme.textStyles.body2,
    )
}

/** Miuix window-level confirmation dialog. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: String = t("确定"),
    danger: Boolean = false,
) {
    WindowDialog(
        show = true,
        title = title,
        summary = text,
        onDismissRequest = onDismiss,
    ) {
        val dismiss = LocalDismissState.current
        val scheme = MiuixTheme.colorScheme
        Row(modifier = Modifier.fillMaxWidth()) {
            AppTextButton(
                text = t("取消"),
                onClick = { dismiss?.invoke(); onDismiss() },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            AppTextButton(
                text = confirmLabel,
                onClick = { dismiss?.invoke(); onConfirm() },
                modifier = Modifier.weight(1f),
                colors = if (danger) {
                    ButtonDefaults.textButtonColorsPrimary(
                        color = scheme.error,
                        textColor = scheme.onError,
                    )
                } else {
                    ButtonDefaults.textButtonColorsPrimary()
                },
            )
        }
    }
}

/** Miuix window-level informational dialog (used for release notes). */
@Composable
fun MessageDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit,
    confirmLabel: String = t("确定"),
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    WindowDialog(
        show = true,
        title = title,
        summary = text,
        onDismissRequest = onDismiss,
    ) {
        val dismiss = LocalDismissState.current
        if (actionLabel != null && onAction != null) {
            Row(modifier = Modifier.fillMaxWidth()) {
                AppTextButton(
                    text = confirmLabel,
                    onClick = { dismiss?.invoke(); onDismiss() },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.padding(12.dp))
                AppTextButton(
                    text = actionLabel,
                    onClick = { dismiss?.invoke(); onAction() },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            AppTextButton(
                text = confirmLabel,
                onClick = { dismiss?.invoke(); onDismiss() },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
