/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opentv.R
import app.opentv.core.AppSettings
import app.opentv.core.ServiceLocator
import app.opentv.core.vpn.VpnManager
import app.opentv.core.vpn.WireGuardConf

/**
 * Settings › Sources › VPN: the switch, and under it the token (or WireGuard file) — a row that
 * cannot even be reached while the switch is off. Then what the tunnel is doing right now.
 */
@Composable
fun VpnSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { AppSettings.get(context) }
    val vpn = remember { ServiceLocator.get(context).vpn }
    val enabled by settings.vpnEnabled.collectAsStateWithLifecycle()
    val secret by settings.vpnSecret.collectAsStateWithLifecycle()
    val state by vpn.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    val savedMessage = stringResource(R.string.vpn_saved)

    SettingsPage(stringResource(R.string.settings_vpn_title), onBack) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            SetNote(stringResource(R.string.vpn_note))
            SetSwitchRow(
                stringResource(R.string.vpn_switch),
                checked = enabled,
                icon = R.drawable.ic_set_shield_check,
                modifier = LocalSettingsFirstFocus.current?.let { Modifier.focusRequester(it) } ?: Modifier,
                onToggle = settings::setVpnEnabled,
            )
            val secretValue = when {
                secret.isBlank() -> stringResource(R.string.vpn_secret_none)
                WireGuardConf.looksLikeConf(secret) -> stringResource(R.string.vpn_secret_conf)
                else -> stringResource(R.string.vpn_secret_token)
            }
            SetActionRow(
                stringResource(R.string.vpn_secret_label),
                subtitle = stringResource(R.string.vpn_secret_hint),
                value = secretValue,
                icon = R.drawable.ic_set_lock_simple,
                enabled = enabled,
                modifier = Modifier
                    .focusProperties { canFocus = enabled }
                    .alpha(if (enabled) 1f else 0.4f),
            ) { editing = true }
            if (enabled && secret.isNotBlank()) {
                when (val s = state) {
                    is VpnManager.State.Connected -> SetStatus(
                        s.load?.let { stringResource(R.string.vpn_state_connected_load, s.label, it) }
                            ?: stringResource(R.string.vpn_state_connected, s.label),
                    )
                    VpnManager.State.Connecting -> SetStatus(stringResource(R.string.vpn_state_connecting))
                    is VpnManager.State.Failed -> SetStatus(
                        stringResource(
                            when (s.reason) {
                                VpnManager.Reason.BAD_TOKEN -> R.string.vpn_bad_token
                                VpnManager.Reason.BAD_CONFIG -> R.string.vpn_bad_config
                                VpnManager.Reason.UNREACHABLE -> R.string.vpn_unreachable
                            },
                        ),
                        error = true,
                    )
                    VpnManager.State.Off -> Unit
                }
                SetActionRow(
                    stringResource(R.string.vpn_change_server),
                    subtitle = stringResource(R.string.vpn_change_server_hint),
                    icon = R.drawable.ic_set_arrows_clockwise,
                    enabled = state !is VpnManager.State.Connecting,
                ) { vpn.changeServer() }
            }
        }
    }

    if (editing && enabled) {
        // A token is short enough to type; a whole WireGuard file is pasted from the phone page.
        var field by remember { mutableStateOf(if (WireGuardConf.looksLikeConf(secret)) "" else secret) }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        val save = {
            if (field.isNotBlank()) {
                settings.setVpnSecret(field.trim())
                Toast.makeText(context, savedMessage, Toast.LENGTH_SHORT).show()
            }
            editing = false
        }
        SetDialog(stringResource(R.string.vpn_secret_label), onDismiss = { editing = false }) {
            SetTextField(field, { field = it.trim() }, stringResource(R.string.vpn_token_label), Modifier.focusRequester(focus), onDone = save)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill(stringResource(R.string.vpn_save), on = true, onClick = save)
                Pill(stringResource(R.string.common_cancel), on = false) { editing = false }
            }
        }
    }
}
