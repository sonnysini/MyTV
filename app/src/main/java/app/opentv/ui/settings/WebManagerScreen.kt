/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.opentv.R
import app.opentv.pairing.ManagerServer
import app.opentv.pairing.QrCodes
import app.opentv.ui.WebManagerViewModel

/**
 * "Manage your channels from your phone or laptop."
 *
 * Shows a QR code and a short URL pointing at a web server running on this television. Opening it on
 * a phone or laptop on the same wifi gives a proper page — real keyboard and mouse — to browse,
 * hide, favourite, rename and reorder channels, writing straight to this device's database. See
 * [ManagerServer] for why it works locally rather than through a website, and for the security
 * model (192-bit URL token, LAN-only, only ever shown on this screen).
 */
@Composable
fun WebManagerScreen(
    viewModel: WebManagerViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        viewModel.start()
        onDispose {
            // Never leave a socket listening on someone's home network after they've left.
            viewModel.stop()
        }
    }

    // A section of its own in the settings menu: one card, focusable so OK in the menu can enter the
    // page (and ◀ or Back leave it). Back on it goes to the menu.
    var focused by remember { mutableStateOf(false) }
    val first = LocalSettingsFirstFocus.current
    Box(
        Modifier
            .fillMaxWidth()
            .then(if (first != null) Modifier.focusRequester(first) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clip(RoundedCornerShape(16.dp))
            .background(if (focused) SetFocus else SetCard)
            .padding(28.dp),
    ) {
        when (val current = state) {
            is ManagerServer.State.Listening -> Listening(current.session)

            is ManagerServer.State.Failed -> Column {
                Text(stringResource(R.string.webmanager_stopped), fontSize = 22.sp, color = SetOn)
                Spacer(Modifier.height(8.dp))
                Text(current.reason, fontSize = 15.sp, color = SetDim)
                Spacer(Modifier.height(20.dp))
                Pill(stringResource(R.string.common_try_again), on = true, onClick = { viewModel.start() })
            }

            ManagerServer.State.Idle -> Box(Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun Listening(session: ManagerServer.Session) {
    // Generated once per session — encoding is not free and the content does not change.
    val qr = remember(session.url) { QrCodes.render(session.url, QR_SIZE_PX) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(36.dp),
    ) {
        if (qr != null) {
            Image(
                bitmap = qr.asImageBitmap(),
                contentDescription = stringResource(R.string.webmanager_qr_desc),
                modifier = Modifier
                    .size(250.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(14.dp),
            )
        }

        Column {
            Text(stringResource(R.string.webmanager_desc), fontSize = 18.sp, lineHeight = 25.sp, color = SetOn)
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.webmanager_open_browser), fontSize = 15.sp, color = SetDim)
            Spacer(Modifier.height(4.dp))
            // The FULL url, token and all — this is the address that actually works when typed. The
            // bare host:port would 404, because every route on the server requires the token.
            Text(session.url, fontSize = 25.sp, color = SetOn, maxLines = 1)
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                Text(stringResource(R.string.set_phone_live), fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private const val QR_SIZE_PX = 600
