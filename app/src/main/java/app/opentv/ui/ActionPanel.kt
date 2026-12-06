package app.opentv.ui

import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import app.opentv.R

val ACTION_PANEL_WIDTH = 440.dp

/** Panels, cards and the side menu share these: away from the screen's edge, same corners. */
val PANEL_MARGIN = 7.dp
val PANEL_RADIUS = 28.dp

/** Entries and chips: the home cards' corners. */
private val ROW_RADIUS = 10.dp

/** Which side of the screen a panel comes in from. */
enum class PanelSide { START, END }

/** Red of the "record" dot, as on the recordings' badges. */
val RecordRed = Color(0xFFFF5A4E)

internal val PanelOswald = FontFamily(Font(R.font.oswald_bold, FontWeight.Bold))

/**
 * Hold OK on something: what you can do with it, in a panel down the right; the page darkens
 * behind. A small kicker over a big Oswald title, maybe a thin progress bar, then the entries.
 * Back closes it (there's no "Cancel").
 *
 * [onDismiss] given = the panel opens in a window of its own over the whole app (the side menu
 * too), and Back reaches [onDismiss]; null = drawn in place, the caller handles Back.
 * [content] gets the entry the focus starts on: put it on one of them (see [ActionRow]'s modifier).
 */
@Composable
fun ActionPanel(
    kicker: String?,
    title: String,
    onDismiss: (() -> Unit)?,
    progress: Float? = null,
    progressLabel: String? = null,
    width: Dp = ACTION_PANEL_WIDTH,
    side: PanelSide = PanelSide.END,
    /** To open scrolled to the entry the focus starts on, when it's far down. */
    listState: LazyListState? = null,
    content: LazyListScope.(first: FocusRequester) -> Unit,
) {
    if (onDismiss == null) {
        PanelBody(kicker, title, progress, progressLabel, width, side, listState, content)
        return
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(window) {
            window?.setWindowAnimations(0)
            window?.setDimAmount(0f)
            window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        PanelBody(kicker, title, progress, progressLabel, width, side, listState, content)
    }
}

@Composable
private fun PanelBody(
    kicker: String?,
    title: String,
    progress: Float?,
    progressLabel: String?,
    width: Dp,
    side: PanelSide,
    listState: LazyListState?,
    content: LazyListScope.(first: FocusRequester) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val surface = scheme.surface
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    // Opened by holding OK, the same press keeps repeating into the panel and its release would
    // tap the first entry. Ignore OK until a fresh press.
    var armed by remember { mutableStateOf(false) }
    val shown = remember { MutableTransitionState(false) }.apply { targetState = true }
    val start = side == PanelSide.START
    // Darker on the panel's side.
    val dim = Color(0xFF08090A)
    val veil = if (start) Brush.horizontalGradient(0.4f to dim.copy(alpha = 0.8f), 1f to dim.copy(alpha = 0.55f))
    else Brush.horizontalGradient(0f to dim.copy(alpha = 0.55f), 0.6f to dim.copy(alpha = 0.8f))
    Box(Modifier.fillMaxSize().background(veil)) {
        AnimatedVisibility(
            visibleState = shown,
            modifier = Modifier.align(if (start) Alignment.CenterStart else Alignment.CenterEnd).fillMaxHeight(),
            enter = slideInHorizontally(tween(220)) { if (start) -it else it } + fadeIn(tween(220)),
        ) {
            // The side menu's twin: solid, off the edge, as tall as the screen, its corners.
            Box(Modifier.fillMaxHeight().padding(PANEL_MARGIN)) {
                Column(
                    Modifier
                        .width(width)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(PANEL_RADIUS))
                        .background(surface)
                        .onPreviewKeyEvent { e ->
                            val ok = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
                            when {
                                armed || !ok -> false
                                e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0 -> { armed = true; false }
                                e.type == KeyEventType.KeyUp -> { armed = true; true }
                                else -> true
                            }
                        }
                        .padding(start = 28.dp, end = 28.dp, top = 30.dp),
                ) {
                    if (!kicker.isNullOrBlank()) Text(
                        kicker.uppercase(),
                        color = scheme.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        title.uppercase(),
                        Modifier.padding(top = 4.dp, bottom = if (progress != null) 10.dp else 16.dp),
                        fontFamily = PanelOswald,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        lineHeight = 28.sp,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (progress != null) ProgressLine(progress, progressLabel)
                    LazyColumn(
                        Modifier.weight(1f),
                        state = listState ?: rememberLazyListState(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        content(first)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressLine(progress: Float, label: String?) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(scheme.surfaceVariant)) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(2.dp)).background(scheme.primary),
            )
        }
        if (label != null) Text(label, color = scheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1)
    }
}

/** "PIÙ TARDI", "CANALE": small spaced capitals over a part of the panel. */
@Composable
fun ActionLabel(text: String) {
    Text(
        text.uppercase(),
        Modifier.padding(start = 11.dp, top = 9.dp, bottom = 4.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        fontSize = 8.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.5.sp,
    )
}

/**
 * One entry: an icon (or a time, for a later programme) then the label. Focused = the theme's
 * pill, as everywhere else. [iconTint] colours the icon while not focused (the red record dot).
 */
@Composable
fun ActionRow(
    label: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    iconTint: Color? = null,
    time: String? = null,
    /** The choice in force: teal, with a ✓ on the right. */
    selected: Boolean = false,
    /** Small grey capitals on the right (a feed's source). */
    badge: String? = null,
    /** A second, smaller line under the label. */
    subtitle: String? = null,
    /** Outlined boxes right after the label ("1080p", "50 fps"), like the player's bar. */
    badges: List<String> = emptyList(),
    /** Plain text at the far right (a match feed's source); takes the ✓'s place. */
    trailing: String? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val fg = if (focused || selected) scheme.primary else scheme.onSurface
    val faint = if (focused) scheme.primary else scheme.onSurfaceVariant
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ROW_RADIUS))
            .background(if (focused) focusVeil(Color.Transparent) else Color.Transparent)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        when {
            time != null -> Text(
                time,
                Modifier.width(38.dp),
                color = faint,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            icon != null -> Icon(
                painterResource(icon),
                contentDescription = null,
                tint = if (focused || selected) scheme.primary else iconTint ?: scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    label,
                    Modifier.weight(1f, fill = false),
                    color = fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                badges.forEach { b ->
                    Text(
                        b,
                        color = fg.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .border(1.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
            if (subtitle != null) Text(
                subtitle,
                color = faint,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (badge != null) Text(
            badge.uppercase(),
            color = faint,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            maxLines = 1,
        )
        if (trailing != null) Text(
            trailing,
            color = if (focused || selected) scheme.primary else scheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        if (selected && trailing == null) Icon(
            painterResource(R.drawable.ic_act_check),
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** A row of small choices (the qualities to record in): outlined, the chosen one filled. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionChips(content: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 11.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

@Composable
fun ActionChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val (bg, fg, edge) = when {
        focused -> Triple(focusVeil(), scheme.primary, scheme.primary)
        selected -> Triple(Color.Transparent, scheme.primary, scheme.primary)
        else -> Triple(Color.Transparent, Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.45f))
    }
    Text(
        label,
        color = fg,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(ROW_RADIUS))
            .border(1.dp, edge, RoundedCornerShape(ROW_RADIUS))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/**
 * The centred card for a question that needs a straight answer (watching live would stop a
 * recording): kicker, Oswald title, a line of text, then entries as in [ActionPanel].
 */
@Composable
fun ActionCard(
    kicker: String,
    title: String,
    text: String,
    onDismiss: () -> Unit,
    content: @Composable (first: FocusRequester) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        val scheme = MaterialTheme.colorScheme
        val first = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
        Column(
            Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(PANEL_RADIUS))
                .background(scheme.surface)
                .padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(kicker.uppercase(), color = scheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
            Text(
                title.uppercase(),
                Modifier.padding(top = 4.dp, bottom = 8.dp),
                fontFamily = PanelOswald,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                lineHeight = 28.sp,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text, Modifier.padding(bottom = 14.dp), color = scheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp)
            content(first)
        }
    }
}

/** Puts the panel's starting focus on this entry. */
fun Modifier.startFocus(first: FocusRequester, on: Boolean = true): Modifier =
    if (on) focusRequester(first) else this

/**
 * Holding OK on this (while [isFocused]) calls [onHold] once; the rest of that press — repeats and
 * the release that would also click it — is swallowed.
 */
fun Modifier.holdOk(isFocused: () -> Boolean, onHold: () -> Unit): Modifier = composed {
    var held by remember { mutableStateOf(false) }
    onPreviewKeyEvent { e ->
        val ok = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
        when {
            !ok -> false
            // A fresh press: the last one may have ended in a panel that took its release.
            e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0 -> { held = false; false }
            e.type == KeyEventType.KeyDown && e.nativeKeyEvent.isLongPress && isFocused() -> {
                held = true
                onHold()
                true
            }
            held && e.type == KeyEventType.KeyUp -> { held = false; true }
            else -> held
        }
    }
}

/**
 * A stream that won't play, over the darkened picture: the panels' heading — what it is small on
 * top, what happened big in Oswald — then why, and "↻ Try again" as the home's hero buttons.
 */
@Composable
fun PlayerError(kicker: String, title: String, message: String, onRetry: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(Color(0xFF08090A).copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(48.dp).width(560.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (kicker.isNotBlank()) Text(
                kicker.replace(" — ", " · ").uppercase(),
                color = scheme.onSurfaceVariant,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                title.uppercase(),
                Modifier.padding(top = 4.dp, bottom = 8.dp),
                fontFamily = PanelOswald,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                lineHeight = 34.sp,
                color = scheme.onSurface,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                message,
                color = scheme.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (onRetry == null) return@Column
            var focused by remember { mutableStateOf(false) }
            Row(
                Modifier
                    .padding(top = 20.dp)
                    .clip(RoundedCornerShape(ROW_RADIUS))
                    .background(if (focused) focusVeil(scheme.surfaceVariant) else scheme.surfaceVariant)
                    .onFocusChanged { focused = it.isFocused }
                    .clickable(interactionSource = null, indication = null, onClick = onRetry)
                    .padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val fg = if (focused) scheme.primary else scheme.onSurface
                Icon(painterResource(R.drawable.ic_act_restart), contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                Text(androidx.compose.ui.res.stringResource(R.string.common_try_again), color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
