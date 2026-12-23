package com.zenflow.app.ui.habits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zenflow.app.ui.theme.ZenTextPrimary

data class HabitSticker(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val bgColor: Color,
    val tintColor: Color
)

val HABIT_STICKERS = listOf(
    HabitSticker("sticker:sprout", "Habit", Icons.Outlined.Spa, Color(0xFFDCE7D5), Color(0xFF3E5942)),
    HabitSticker("sticker:water", "Water", Icons.Outlined.WaterDrop, Color(0xFFDCE8EC), Color(0xFF346478)),
    HabitSticker("sticker:run", "Run", Icons.AutoMirrored.Outlined.DirectionsRun, Color(0xFFF6DCD2), Color(0xFF914F38)),
    HabitSticker("sticker:book", "Read", Icons.AutoMirrored.Outlined.MenuBook, Color(0xFFFAE8C8), Color(0xFF8C6226)),
    HabitSticker("sticker:meditate", "Calm", Icons.Outlined.SelfImprovement, Color(0xFFE7E0EE), Color(0xFF5F4C75)),
    HabitSticker("sticker:sleep", "Sleep", Icons.Outlined.Bedtime, Color(0xFFDDE0EE), Color(0xFF424B73)),
    HabitSticker("sticker:food", "Eat", Icons.Outlined.Restaurant, Color(0xFFE2EAD8), Color(0xFF4B6638)),
    HabitSticker("sticker:write", "Journal", Icons.Outlined.EditNote, Color(0xFFF0E4D4), Color(0xFF6B5238)),
    HabitSticker("sticker:target", "Focus", Icons.Outlined.TrackChanges, Color(0xFFF5D8CE), Color(0xFF8A3E36)),
    HabitSticker("sticker:sun", "Morning", Icons.Outlined.WbSunny, Color(0xFFFDF0C4), Color(0xFF9A7318)),
    HabitSticker("sticker:fitness", "Workout", Icons.Outlined.FitnessCenter, Color(0xFFEAD9CE), Color(0xFF6E4332)),
    HabitSticker("sticker:walk", "Walk", Icons.AutoMirrored.Outlined.DirectionsWalk, Color(0xFFDDE7E0), Color(0xFF3C5F4C)),
    HabitSticker("sticker:music", "Music", Icons.Outlined.MusicNote, Color(0xFFF8DFD4), Color(0xFF91523E)),
    HabitSticker("sticker:heart", "Self-care", Icons.Outlined.FavoriteBorder, Color(0xFFF6DADF), Color(0xFF9B4354)),
    HabitSticker("sticker:code", "Study", Icons.Outlined.LaptopMac, Color(0xFFDCE3EC), Color(0xFF3E5570)),
    HabitSticker("sticker:clean", "Tidy", Icons.Outlined.CleaningServices, Color(0xFFECE6DC), Color(0xFF665A48))
)

private val LEGACY_EMOJI_TO_STICKER = mapOf(
    "🌿" to "sticker:sprout",
    "💧" to "sticker:water",
    "🏃" to "sticker:run",
    "📚" to "sticker:book",
    "🧘" to "sticker:meditate",
    "😴" to "sticker:sleep",
    "🥗" to "sticker:food",
    "✍️" to "sticker:write",
    "🎯" to "sticker:target",
    "☀️" to "sticker:sun"
)

fun habitStickerFor(iconValue: String): HabitSticker {
    val mappedKey = LEGACY_EMOJI_TO_STICKER[iconValue] ?: iconValue
    return HABIT_STICKERS.firstOrNull { it.key == mappedKey } ?: HABIT_STICKERS.first()
}

@Composable
fun HabitStickerBadge(
    iconValue: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val sticker = habitStickerFor(iconValue)
    val corner = RoundedCornerShape((size.value * 0.30f).dp)
    val baseMod = modifier
        .size(size)
        .clip(corner)
        .background(sticker.bgColor)
        .border(
            if (selected) BorderStroke(1.8.dp, ZenTextPrimary)
            else BorderStroke(1.dp, ZenTextPrimary.copy(alpha = 0.22f)),
            corner
        )
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .semantics { contentDescription = sticker.label }

    Box(modifier = baseMod, contentAlignment = Alignment.Center) {
        Icon(
            imageVector = sticker.icon,
            contentDescription = null,
            tint = sticker.tintColor,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}
