/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.ui.channels

import androidx.compose.foundation.background
import app.opentv.ui.focusVeil
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.opentv.R
import app.opentv.core.LogoPack
import app.opentv.data.model.logo
import app.opentv.data.model.shownName
import app.opentv.data.repo.CatalogRepository
import app.opentv.ui.ActionPanel
import app.opentv.ui.ActionRow
import app.opentv.ui.ChannelsViewModel
import app.opentv.ui.startFocus

/**
 * Channel menu › Change logo: every logo this channel could wear — each merged source's, the
 * guide's, the logo pack's, then those of channels named like it — as a grid. The pick is kept
 * per group key and beats everything else (see [LogoPack.custom]); Automatic drops it.
 */
@Composable
fun LogoPickerDialog(
    row: ChannelsViewModel.Row,
    catalog: CatalogRepository,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val pack = LocalLogoPack.current
    val source = LocalLogoSource.current
    val groupKey = row.primary.groupKey
    val current = row.primary.logo(source, pack)
    val similar by produceState(emptyList<String>(), groupKey) { value = catalog.similarLogos(groupKey) }
    val choices = remember(row, pack, similar) {
        buildList {
            pack.custom[groupKey]?.let(::add)
            row.variants.forEach { add(it.logoUrl); add(it.guideLogoUrl) }
            add(pack.packFor(groupKey))
            addAll(similar)
        }.filterNotNull().filter { it.isNotBlank() }.distinct()
    }
    val currentIndex = choices.indexOf(current).coerceAtLeast(0)
    val automatic = groupKey !in pack.custom

    // The channel panel's own kind: down the right, Back closes it.
    ActionPanel(
        kicker = row.primary.shownName,
        title = stringResource(R.string.logo_picker_action),
        onDismiss = onDismiss,
    ) { first ->
        item(key = "auto") {
            ActionRow(
                stringResource(R.string.logo_picker_automatic),
                Modifier.startFocus(first, choices.isEmpty()),
                icon = R.drawable.ic_act_auto_switch,
                selected = automatic,
            ) { onPick(null) }
        }
        if (choices.isEmpty()) item(key = "empty") {
            Text(
                stringResource(R.string.logo_picker_empty),
                Modifier.padding(start = 11.dp, top = 10.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        } else {
            // Four to a row: the panel's width. The focus starts on the logo worn now.
            val rows = choices.withIndex().chunked(LOGOS_PER_ROW)
            items(rows.size, key = { "row$it" }) { r ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rows[r].forEach { (index, url) ->
                        Box(Modifier.weight(1f)) {
                            LogoTile(
                                url = url,
                                name = row.primary.shownName,
                                selected = url == current && !automatic,
                                modifier = Modifier.startFocus(first, index == currentIndex),
                                onClick = { onPick(url) },
                            )
                        }
                    }
                    repeat(LOGOS_PER_ROW - rows[r].size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private const val LOGOS_PER_ROW = 4

@Composable
private fun LogoTile(url: String, name: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val border = when {
        focused -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        else -> Color.Transparent
    }
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) focusVeil(MaterialTheme.colorScheme.surfaceVariant) else MaterialTheme.colorScheme.surfaceVariant)
            .border(2.dp, border, RoundedCornerShape(10.dp))
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        ChannelLogo(url, name, Modifier.fillMaxSize())
        if (selected) {
            Text(
                "✓",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 6.dp),
            )
        }
    }
}
