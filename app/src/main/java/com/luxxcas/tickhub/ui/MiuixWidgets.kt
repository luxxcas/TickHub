package com.luxxcas.tickhub.ui
/**
 * Thin adapters around Miuix primitives: app-wide haptics, official glass dialogs and shared button/checkbox styles.
 */

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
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
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import androidx.compose.foundation.layout.RowScope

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
        // Self-design: match the 20.dp white thumb inside Miuix's Switch
        // (stock Checkbox is 26.dp, so 20/26 ≈ 0.7692). Keeps stock internal
        // requiredSize/touch target; applied uniformly to every checkbox.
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
    val context = LocalContext.current
    // Small horizontal gap so adjacent round actions (select-all / delete /
    // close) never touch each other in the top bar.
    GlassIconButton(
        onClick = { Haptics.tick(context); onClick() },
        modifier = modifier
            .padding(horizontal = 3.dp)
            .semantics { contentDescription = description },
        content = content,
    )
}

/**
 * Miuix Card with press-ripple clipped to the exact squircle corners.
 * Miuix's `BasicComponent` uses `LocalIndication` (a rectangular ripple) for
 * row clicks; without clipping, pressing a rounded card shows gray square
 * corners. Wrapping the content in `squircleClip(16.dp)` keeps the feedback
 * inside the card's rounded silhouette.
 */
@Composable
fun TickHubCard(
    modifier: Modifier = Modifier,
    colors: top.yukonga.miuix.kmp.basic.CardColors = top.yukonga.miuix.kmp.basic.CardDefaults.defaultColors(),
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    top.yukonga.miuix.kmp.basic.Card(modifier = modifier, colors = colors) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    Modifier.clip(RoundedCornerShape(16.dp)),
                ),
        ) {
            androidx.compose.foundation.layout.Column(content = content)
        }
    }
}

/**
 * Unified section title following the user's established Miuix alignment
 * standard (shared with NotiLab): cards sit 12.dp from the screen edge, card
 * text starts at 28.dp (12 + BasicComponent's 16.dp), and the section title
 * uses Miuix SmallTitle's default horizontal 28.dp so it aligns exactly with
 * card text. Vertical spacing is the established self-design: top 20.dp
 * separates functional groups, bottom 8.dp keeps the title close to its card.
 */
@Composable
fun SectionTitle(text: String) {
    top.yukonga.miuix.kmp.basic.SmallTitle(
        text = text,
        insideMargin = androidx.compose.foundation.layout.PaddingValues(
            start = 28.dp,
            top = 20.dp,
            end = 28.dp,
            bottom = 8.dp,
        ),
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
        Row {
            GlassDialogButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            ) { Text(t("取消"), style = MiuixTheme.textStyles.button) }
            Spacer(Modifier.width(12.dp))
            GlassDialogButton(
                // onConfirm BEFORE onDismiss: callers read state (e.g. confirmWf)
                // that onDismiss clears. Reversing them silently dropped manual triggers.
                onClick = { onConfirm(); onDismiss() },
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
            Row(modifier = Modifier.fillMaxWidth()) {
                GlassDialogButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) { Text(confirmLabel, style = MiuixTheme.textStyles.button) }
                Spacer(Modifier.width(12.dp))
                GlassDialogButton(
                    onClick = { onAction(); onDismiss() },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) { Text(actionLabel, style = MiuixTheme.textStyles.button) }
            }
        } else {
            GlassDialogButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) { Text(confirmLabel, style = MiuixTheme.textStyles.button) }
        }
    }
}
