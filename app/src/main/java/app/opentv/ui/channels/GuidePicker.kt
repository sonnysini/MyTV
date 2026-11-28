/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.ui.channels

import androidx.compose.foundation.background
import app.opentv.ui.focusVeil
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.opentv.R
import app.opentv.data.model.shownName
import app.opentv.data.repo.EpgRepository
import app.opentv.ui.ActionPanel
import app.opentv.ui.ActionRow
import app.opentv.ui.ChannelsViewModel
import kotlinx.coroutines.delay

/**
 * Channel menu › Find guide: searches the enabled guide feeds' channel lists (prefilled with the
 * channel's name) and shows each hit with its feed, programme count and what is on now, so the
 * right one is obvious. The pick goes on every copy of the channel and beats the automatic
 * match; Automatic drops it.
 */
@Composable
fun GuidePickerDialog(
    row: ChannelsViewModel.Row,
    epg: EpgRepository,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val channel = row.primary
    val current = channel.epgOverrideId
    var query by remember(row) { mutableStateOf(channel.shownName) }
    var results by remember { mutableStateOf<List<EpgRepository.GuideHit>?>(null) }
    LaunchedEffect(query) {
        delay(350)
        results = epg.searchGuides(query)
    }
    val fieldFocus = remember { FocusRequester() }
    val firstFocus = remember { FocusRequester() }
    // On a TV the field opens the keyboard as soon as it takes focus, so start on the results.
    var focusedOnce by remember(row) { mutableStateOf(false) }
    LaunchedEffect(results) {
        val hits = results ?: return@LaunchedEffect
        if (focusedOnce) return@LaunchedEffect
        focusedOnce = true
        delay(50)
        runCatching { if (hits.isNotEmpty()) firstFocus.requestFocus() else fieldFocus.requestFocus() }
    }

    // Down the right like the channel panel it comes from; Back closes it.
    ActionPanel(
        kicker = channel.shownName,
        title = stringResource(R.string.guide_picker_action),
        onDismiss = onDismiss,
    ) { _ ->
        item(key = "field") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text(stringResource(R.string.guide_picker_search)) },
                shape = RoundedCornerShape(10.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runCatching { firstFocus.requestFocus() } }),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).focusRequester(fieldFocus),
            )
        }
        if (current != null) item(key = "auto") {
            ActionRow(stringResource(R.string.guide_picker_automatic), icon = R.drawable.ic_act_auto_switch) { onPick(null) }
        }
        val hits = results
        when {
            hits == null -> item(key = "hint") { Hint(stringResource(R.string.guide_picker_searching)) }
            hits.isEmpty() -> item(key = "hint") { Hint(stringResource(R.string.guide_picker_empty)) }
            else -> itemsIndexed(hits, key = { _, hit -> hit.epgId }) { index, hit ->
                GuideHitRow(
                    hit = hit,
                    selected = hit.epgId == current,
                    modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    onClick = { onPick(hit.epgId) },
                )
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        modifier = Modifier.padding(start = 11.dp, top = 8.dp, bottom = 8.dp),
    )
}

@Composable
private fun GuideHitRow(hit: EpgRepository.GuideHit, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val teal = focused || selected
    val onColor = if (teal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val subColor = if (focused) MaterialTheme.colorScheme.primary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) focusVeil(Color.Transparent) else Color.Transparent)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(hit.iconUrl, hit.name, Modifier.size(36.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                hit.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = onColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.guide_picker_details, hit.epgId, hit.feedName, hit.programmes),
                fontSize = 11.sp,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                hit.nowTitle?.let { stringResource(R.string.guide_now_title, it) }
                    ?: stringResource(R.string.guide_picker_nothing_now),
                fontSize = 11.sp,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) Icon(
            painterResource(R.drawable.ic_act_check),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 9.dp).size(16.dp),
        )
    }
}
