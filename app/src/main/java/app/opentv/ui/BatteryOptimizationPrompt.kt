/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.opentv.R
import app.opentv.core.isIgnoringBatteryOptimizations

/**
 * A once-per-session nudge shown the first time the user records or schedules while OpenTV still
 * isn't exempt from battery optimisation. It doesn't block the recording — that has already
 * started — it just offers to grant the exemption so the capture survives standby, the way a
 * set-top box does. Once granted (or once shown this session) it stays out of the way.
 */
object RecordingBackgroundPrompt {

    @Volatile private var shownThisSession = false

    /** True at most once per app session, and only while OpenTV still isn't Doze-exempt. */
    fun shouldShow(context: Context): Boolean =
        !shownThisSession && !context.isIgnoringBatteryOptimizations()

    fun markShown() {
        shownThisSession = true
    }
}

/**
 * The dialog itself. [onAllow] should fire the system battery-optimisation request; [onDismiss] is
 * "Not now". Focus lands on Allow so a single OK press on the remote grants it.
 */
@Composable
fun RecordingBackgroundDialog(onAllow: () -> Unit, onDismiss: () -> Unit) {
    // A straight question: the app's card in the middle.
    ActionCard(
        kicker = stringResource(R.string.nav_recordings),
        title = stringResource(R.string.rec_background_prompt_title),
        text = stringResource(R.string.rec_background_prompt_body),
        onDismiss = onDismiss,
    ) { first ->
        ActionRow(stringResource(R.string.rec_background_prompt_allow), Modifier.startFocus(first), icon = R.drawable.ic_act_check, onClick = onAllow)
        ActionRow(stringResource(R.string.rec_background_prompt_not_now), icon = R.drawable.ic_act_back, onClick = onDismiss)
    }
}
