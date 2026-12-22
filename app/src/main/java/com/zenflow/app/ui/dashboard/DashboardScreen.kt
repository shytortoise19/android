package com.zenflow.app.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.ui.theme.ZEN_MOODS
import com.zenflow.app.ui.theme.ZenCard
import com.zenflow.app.ui.theme.ZenForest
import com.zenflow.app.ui.theme.ZenGold
import com.zenflow.app.ui.theme.ZenOlive
import com.zenflow.app.ui.theme.ZenProgressRing
import com.zenflow.app.ui.theme.ZenSage
import com.zenflow.app.ui.theme.ZenSurfaceVariant
import com.zenflow.app.ui.theme.ZenTerracotta
import com.zenflow.app.ui.theme.ZenTextMuted
import com.zenflow.app.ui.theme.moodOptionFor

@Composable
fun DashboardScreen(
    onNavigateToPomodoro: () -> Unit,
    onNavigateToHabits: () -> Unit,
    onNavigateToGoals: () -> Unit,
    onNavigateToJournal: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val todayMoodMeta = moodOptionFor(state.todayMood)
    var showStarred by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Greeting & Date
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(state.greeting, style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(state.formattedDate, style = MaterialTheme.typography.bodyMedium, color = ZenTextMuted)
                }
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(com.zenflow.app.R.drawable.reading_nook),
                    contentDescription = null,
                    modifier = Modifier.size(80.dp, 56.dp)
                )
            }
        }

        // Word of the Day & Daily Affirmation side-by-side at top of Dashboard
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ZenCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Word of the Day", style = MaterialTheme.typography.labelMedium)
                        IconButton(
                            onClick = { viewModel.loadWordOfTheDay(forceRefresh = true) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh word", modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (state.isWotdLoading && state.wordOfTheDay == null) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    } else {
                        state.wordOfTheDay?.let { wotd ->
                            Text(
                                text = wotd.word,
                                style = MaterialTheme.typography.titleMedium,
                                color = ZenTerracotta
                            )
                            if (wotd.partOfSpeech.isNotBlank()) {
                                Text(wotd.partOfSpeech, style = MaterialTheme.typography.labelMedium, fontStyle = FontStyle.Italic)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(wotd.definition, style = MaterialTheme.typography.bodyMedium, maxLines = 4)
                        }
                    }
                }

                ZenCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Affirmation", style = MaterialTheme.typography.labelMedium)
                        Row {
                            IconButton(
                                onClick = viewModel::toggleStarCurrentAffirmation,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.isAffirmationStarred) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "Star affirmation",
                                    tint = if (state.isAffirmationStarred) ZenGold else ZenTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.loadAffirmation(forceRefresh = true) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh affirmation", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (state.isAffirmationLoading && state.affirmation == null) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    } else {
                        state.affirmation?.let { aff ->
                            Text(
                                "\"${aff.text}\"",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                maxLines = 5
                            )
                            if (aff.author.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("— ${aff.author}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    if (state.starredAffirmations.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (showStarred) "Hide starred (${state.starredAffirmations.size})" else "★ ${state.starredAffirmations.size} starred",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZenGold,
                            modifier = Modifier.clickable { showStarred = !showStarred }
                        )
                    }
                }
            }
        }

        // Collapsible Starred Affirmations list
        item {
            AnimatedVisibility(
                visible = showStarred && state.starredAffirmations.isNotEmpty(),
                enter = fadeIn(tween(400)) + expandVertically(tween(400)),
                exit = fadeOut(tween(320)) + shrinkVertically(tween(320))
            ) {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Starred Affirmations", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    state.starredAffirmations.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("\"${item.text}\"", style = MaterialTheme.typography.bodyMedium)
                                if (item.author.isNotBlank()) {
                                    Text("— ${item.author}", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            IconButton(onClick = { viewModel.removeStarredAffirmation(item) }) {
                                Icon(Icons.Default.Star, contentDescription = "Unstar", tint = ZenGold)
                            }
                        }
                    }
                }
            }
        }

        // Centered Start Focus Session button
        item {
            Button(
                onClick = onNavigateToPomodoro,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Start Focus Session", style = MaterialTheme.typography.titleMedium.copy(color = androidx.compose.ui.graphics.Color.White))
            }
        }

        // 2x2 Clickable Summary Cards
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ZenCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onNavigateToHabits() }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ZenProgressRing(percent = state.habitPercent, color = ZenSage, size = 54.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Habits", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${state.completedHabitsCount}/${state.totalHabitsCount} today",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
                ZenCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onNavigateToGoals() }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ZenProgressRing(percent = state.goalPercent, color = ZenOlive, size = 54.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Goals", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${state.completedGoalsCount}/${state.totalGoalsCount} done",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ZenCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onNavigateToJournal() }
                ) {
                    Text("Today's Mood", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    if (todayMoodMeta != null) {
                        Text(
                            "${todayMoodMeta.emoji} ${todayMoodMeta.label}",
                            style = MaterialTheme.typography.titleLarge,
                            color = todayMoodMeta.color
                        )
                    } else {
                        Text("Not logged yet", style = MaterialTheme.typography.bodyMedium, color = ZenTextMuted)
                    }
                }
                ZenCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onNavigateToPomodoro() }
                ) {
                    Text("Focus Time", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${state.focusMinutesToday} min",
                        style = MaterialTheme.typography.titleLarge,
                        color = ZenGold
                    )
                    Text(
                        "${state.focusSessionsToday} sessions",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // Quick Mood Log when not logged yet
        if (todayMoodMeta == null) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("How are you feeling today?", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ZEN_MOODS.forEach { mood ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.logQuickMood(mood.score) }
                                    .padding(8.dp)
                            ) {
                                Text(mood.emoji, fontSize = 26.sp)
                                Text(mood.label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // 7-day Habit Bar Summary
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("7-Day Habit Consistency", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onNavigateToHabits) {
                        Text("Open Habits →")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    state.habit7DayBars.forEach { bar ->
                        val frac = (bar.value / 100f).coerceIn(0.06f, 1f)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${bar.value.toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height((56 * frac).dp)
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(if (bar.value >= 70f) ZenSage else ZenTerracotta)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(bar.shortLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Bedtime-aware Day/Night Routine Checklist
        if (state.activeRoutineSteps.isNotEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (state.activeRoutinePeriod == "night") "🌙 Evening Wind-Down Routine" else "☀️ Morning Routine",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    state.activeRoutineSteps.forEach { rItem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleRoutineStep(rItem.step.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (rItem.completedToday) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (rItem.completedToday) ZenOlive else ZenTextMuted
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(rItem.step.icon, fontSize = 18.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = rItem.step.title,
                                textDecoration = if (rItem.completedToday) TextDecoration.LineThrough else TextDecoration.None
                            )
                        }
                    }
                }
            }
        }

        // Today's Habits Checklist
        if (state.todayHabits.isNotEmpty()) {
            item {
                Text("Today's Habits", style = MaterialTheme.typography.titleMedium)
            }
            items(state.todayHabits, key = { it.habit.id }) { item ->
                ZenCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.toggleHabitToday(item.habit.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (item.completedToday) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (item.completedToday) ZenOlive else ZenTextMuted
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(item.habit.icon, fontSize = 20.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.habit.name,
                            modifier = Modifier.weight(1f),
                            textDecoration = if (item.completedToday) TextDecoration.LineThrough else TextDecoration.None
                        )
                        if (item.streak > 0) {
                            Surface(
                                shape = CircleShape,
                                color = ZenSurfaceVariant
                            ) {
                                Text(
                                    "🔥 ${item.streak}d",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
