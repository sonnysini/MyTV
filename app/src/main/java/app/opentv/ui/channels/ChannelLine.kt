package app.opentv.ui.channels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One channel line, the same everywhere a list of channels shows (the home's live list, the
 * player's side panel): no frame, logo, name, what's on now, its progress. The caller's row
 * gives the focus veil and the padding; focused = name and programme in teal.
 */
@Composable
internal fun RowScope.ChannelLine(
    logoUrl: String?,
    name: String,
    programme: String?,
    progress: Float?,
    focused: Boolean,
    playing: Boolean = false,
    leadingLabel: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val fg = if (focused || playing) scheme.primary else scheme.onSurface
    val faint = if (focused) scheme.primary else scheme.onSurfaceVariant
    ChannelLogo(
        logoUrl = logoUrl,
        name = name,
        modifier = Modifier.size(width = CHANNEL_LOGO_WIDTH, height = CHANNEL_LOGO_HEIGHT).clip(RoundedCornerShape(6.dp)),
    )
    Spacer(Modifier.width(16.dp))
    Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (playing) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(scheme.primary))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                name,
                fontSize = 20.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (leadingLabel != null) {
                Spacer(Modifier.width(10.dp))
                Text(
                    leadingLabel.uppercase(),
                    color = faint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                )
            }
        }
        if (programme != null) {
            Text(
                programme,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                color = faint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (progress != null) {
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(scheme.surfaceVariant),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(scheme.primary),
                )
            }
        }
    }
}

internal val CHANNEL_LOGO_WIDTH = 96.dp
internal val CHANNEL_LOGO_HEIGHT = 44.dp

/** The padding inside a channel line's row, the same in every list. */
internal val CHANNEL_LINE_H_PAD = 12.dp
internal val CHANNEL_LINE_V_PAD = 7.dp
