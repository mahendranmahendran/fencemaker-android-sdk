package app.fencemaker.sdk.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fencemaker.sdk.FencemakerStatus
import app.fencemaker.sdk.FencemakerTracker
import kotlinx.coroutines.delay

enum class FencemakerChipState { Tracking, Paused, PermissionNeeded }

/** Tracking / Paused / Permission needed, derived from [getStatus][FencemakerTracker.getStatus]. */
fun FencemakerStatus.toChipState(): FencemakerChipState = when {
    permissionNeeded || locationOff -> FencemakerChipState.PermissionNeeded
    tracking -> FencemakerChipState.Tracking
    else -> FencemakerChipState.Paused
}

/**
 * Reads [FencemakerTracker.getStatus] on first composition and then every [pollMillis]. No listener:
 * the poll stops when the composable leaves composition.
 */
@Composable
fun rememberFencemakerStatus(pollMillis: Long = 5_000, read: suspend () -> FencemakerStatus = FencemakerTracker::getStatus): FencemakerStatus {
    var status by remember { mutableStateOf(FencemakerStatus.IDLE) }
    LaunchedEffect(pollMillis) {
        while (true) {
            status = runCatching { read() }.getOrDefault(FencemakerStatus.IDLE)
            delay(pollMillis)
        }
    }
    return status
}

/** Pure rendering of one chip state. */
@Composable
fun FencemakerStatusChip(
    state: FencemakerChipState,
    modifier: Modifier = Modifier,
    label: String = when (state) {
        FencemakerChipState.Tracking -> "Tracking"
        FencemakerChipState.Paused -> "Paused"
        FencemakerChipState.PermissionNeeded -> "Permission needed"
    },
) {
    val c = Fm.colors
    val (bg, border, fg, dot) = when (state) {
        FencemakerChipState.Tracking -> listOf(c.accentWash, c.accentDim, c.accent, c.accent)
        FencemakerChipState.Paused -> listOf(c.sunken, c.lineStrong, c.textDim, c.textFaint)
        FencemakerChipState.PermissionNeeded -> listOf(c.errWash, c.err, c.err, c.err)
    }
    Row(
        modifier
            .semantics { contentDescription = "Tracking status: $label" }
            .defaultMinSize(minHeight = 32.dp)
            .background(bg, CircleShape)
            .border(1.dp, border, CircleShape)
            .padding(horizontal = 13.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(7.dp).background(dot, CircleShape))
        Text(label, color = fg, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fm.sans)
    }
}

/** Self-updating chip: reads [FencemakerTracker.getStatus] on a timer. */
@Composable
fun FencemakerStatusChip(modifier: Modifier = Modifier, pollMillis: Long = 5_000) {
    FencemakerStatusChip(rememberFencemakerStatus(pollMillis).toChipState(), modifier)
}

/**
 * Compact permission card. The host owns the permission request: [onAllow] is where it triggers it.
 */
@Composable
fun FencemakerPermissionCard(
    onAllow: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Enable location tracking",
    subtitle: String = "Needed to record delivery stops",
    actionLabel: String = "Allow",
) {
    val c = Fm.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(c.raised, RoundedCornerShape(14.dp))
            .border(BorderStroke(1.dp, c.line), RoundedCornerShape(14.dp))
            .padding(22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(FmIcons.Pin, contentDescription = null, tint = c.textDim, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = c.textFaint, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
        TextButton(
            onClick = onAllow,
            modifier = Modifier.defaultMinSize(minHeight = 44.dp).background(c.accent, CircleShape),
        ) { Text(actionLabel, color = c.onAccent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold) }
    }
}
