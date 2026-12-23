package com.zenflow.app.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class MoodOption(
    val score: Int,
    val emoji: String,
    val label: String,
    val color: Color,
    val cardTint: Color
)

val ZEN_MOODS = listOf(
    MoodOption(1, "😢", "Rough", ZenRose, PastelCoral),
    MoodOption(2, "😐", "Low", Color(0xFF9E8A78), PastelLavender),
    MoodOption(3, "🙂", "Okay", ZenGold, PastelHoney),
    MoodOption(4, "😊", "Good", ZenSage, PastelMint),
    MoodOption(5, "🤩", "Great", ZenTerracotta, PastelCoral)
)

fun moodOptionFor(score: Int?): MoodOption? = ZEN_MOODS.firstOrNull { it.score == score }

data class CheckInMood(
    val key: String,
    val emoji: String,
    val label: String,
    val tileColor: Color
)

val CHECK_IN_MOODS = listOf(
    CheckInMood("energized", "✨", "Energized", Color(0xFFFAE6C8)),
    CheckInMood("stressed", "🌊", "Stressed", Color(0xFFF5D8CE)),
    CheckInMood("peaceful", "🌿", "Peaceful", Color(0xFFDDE6D5)),
    CheckInMood("uneasy", "☁️", "Uneasy", Color(0xFFE3E4E0))
)

fun checkInMoodFor(key: String?): CheckInMood? = CHECK_IN_MOODS.firstOrNull { it.key == key }

fun priorityColor(priority: String): Color = when (priority) {
    "high" -> ZenRose
    "medium" -> ZenGold
    else -> ZenSage
}

fun parseHexColor(hex: String, fallback: Color = ZenSage): Color {
    return runCatching {
        val clean = hex.removePrefix("#")
        Color(android.graphics.Color.parseColor("#$clean"))
    }.getOrDefault(fallback)
}

fun Modifier.notebookShadow(
    cornerRadius: Dp = 18.dp,
    offsetX: Dp = 2.dp,
    offsetY: Dp = 3.dp,
    color: Color = ZenTextPrimary
): Modifier = drawBehind {
    val r = cornerRadius.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(offsetX.toPx(), offsetY.toPx()),
        size = size,
        cornerRadius = CornerRadius(r, r)
    )
}

@Composable
fun NotebookCard(
    modifier: Modifier = Modifier,
    containerColor: Color = ZenSurface,
    cornerRadius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .padding(end = 2.dp, bottom = 3.dp)
            .notebookShadow(cornerRadius = cornerRadius, offsetX = 2.dp, offsetY = 3.dp)
    ) {
        if (onClick != null) {
            Surface(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(cornerRadius),
                color = containerColor,
                border = BorderStroke(1.2.dp, ZenTextPrimary)
            ) {
                Column(modifier = Modifier.padding(16.dp), content = content)
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(cornerRadius),
                color = containerColor,
                border = BorderStroke(1.2.dp, ZenTextPrimary)
            ) {
                Column(modifier = Modifier.padding(16.dp), content = content)
            }
        }
    }
}

@Composable
fun ZenCard(
    modifier: Modifier = Modifier,
    containerColor: Color = ZenSurface,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, ZenBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun ZenProgressRing(
    percent: Int,
    color: Color = ZenSage,
    trackColor: Color = ZenSurfaceVariant,
    textColor: Color = ZenTextPrimary,
    size: Dp = 64.dp,
    strokeWidth: Dp = 6.dp,
    label: String = "$percent%"
) {
    val animatedPercent by animateFloatAsState(
        targetValue = percent.coerceIn(0, 100).toFloat(),
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "ring_progress"
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = (animatedPercent / 100f) * 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (size >= 140.dp) 28.sp else 13.sp,
                color = textColor
            )
        )
    }
}

@Composable
fun PriorityBadge(priority: String) {
    val color = priorityColor(priority)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = priority.replaceFirstChar { it.uppercase() },
            color = color,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/**
 * GitHub-style Activity Map (weeks as columns, 7 days as rows) shaded by completion intensity (0f..1f).
 */
@Composable
fun ActivityHeatmapGrid(
    daysWithIntensity: List<Pair<String, Float>>,
    accentColor: Color = ZenForest
) {
    val weeks = daysWithIntensity.chunked(7)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        ) {
            weeks.forEach { weekDays ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    weekDays.forEach { (_, intensity) ->
                        val cellColor = when {
                            intensity <= 0f -> ZenSurfaceVariant
                            intensity < 0.35f -> accentColor.copy(alpha = 0.28f)
                            intensity < 0.7f -> accentColor.copy(alpha = 0.58f)
                            else -> accentColor
                        }
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(cellColor)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Less ", style = MaterialTheme.typography.labelMedium)
            listOf(0f, 0.25f, 0.55f, 1f).forEach { level ->
                val c = if (level == 0f) ZenSurfaceVariant else accentColor.copy(alpha = level.coerceAtLeast(0.28f))
                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .size(11.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(c)
                )
            }
            Text(" More", style = MaterialTheme.typography.labelMedium)
        }
    }
}


@Composable
fun ZenSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        action?.invoke()
    }
}

@Composable
fun ZenEmptyState(
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    ZenCard(modifier = modifier.fillMaxWidth()) {
        Text(message, color = ZenTextMuted, style = MaterialTheme.typography.bodyMedium)
        if (action != null) {
            Spacer(Modifier.height(8.dp))
            action()
        }
    }
}

@Composable
fun ZenChecklistRow(
    checked: Boolean,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: String? = null,
    accentColor: Color = ZenOlive,
    subtitle: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (checked) accentColor else ZenTextMuted
        )
        Spacer(Modifier.width(10.dp))
        if (icon != null) {
            Text(icon, fontSize = 20.sp)
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
            )
            subtitle?.invoke()
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun ZenFormWrapper(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(400)) + expandVertically(tween(400)),
        exit = fadeOut(tween(320)) + shrinkVertically(tween(320))
    ) {
        ZenCard(modifier = modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun ZenPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = ZenForest,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = containerColor),
        shape = RoundedCornerShape(50)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text)
    }
}

@Composable
fun ZenPillOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50)
    ) {
        Text(text)
    }
}

/**
 * Trash icon that asks for confirmation before running [onConfirm], so a stray tap
 * next to the edit button can't silently destroy data.
 */
@Composable
fun ZenDeleteButton(
    contentDescription: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }
    IconButton(onClick = { showDialog = true }, modifier = modifier) {
        Icon(Icons.Default.Delete, contentDescription = contentDescription, tint = ZenRose)
    }
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("$contentDescription?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDialog = false
                    onConfirm()
                }) { Text("Delete", color = ZenRose) }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel") }
            }
        )
    }
}
