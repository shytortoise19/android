package com.zenflow.app.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patrykandpatrick.vico.compose.axis.horizontal.rememberBottomAxis
import com.patrykandpatrick.vico.compose.axis.vertical.rememberStartAxis
import com.patrykandpatrick.vico.compose.chart.Chart
import com.patrykandpatrick.vico.compose.chart.column.columnChart
import com.patrykandpatrick.vico.compose.chart.line.lineChart
import com.patrykandpatrick.vico.compose.m3.style.m3ChartStyle
import com.patrykandpatrick.vico.compose.style.ProvideChartStyle
import com.patrykandpatrick.vico.core.axis.AxisPosition
import com.patrykandpatrick.vico.core.axis.formatter.AxisValueFormatter
import com.patrykandpatrick.vico.core.entry.ChartEntryModelProducer
import com.patrykandpatrick.vico.core.entry.entryOf
import com.zenflow.app.domain.analytics.DailyMetricPoint
import com.zenflow.app.ui.theme.ZenCard
import com.zenflow.app.ui.theme.ZenGold
import com.zenflow.app.ui.theme.ZenOlive
import com.zenflow.app.ui.theme.ZenSage
import com.zenflow.app.ui.theme.ZenSurfaceVariant
import com.zenflow.app.ui.theme.ZenTerracotta
import com.zenflow.app.ui.theme.ZenTextMuted

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel = hiltViewModel()) {
    val summary by viewModel.uiState.collectAsStateWithLifecycle()

    val moodProducer = remember(summary.moodPoints) {
        ChartEntryModelProducer(
            summary.moodPoints.mapIndexed { idx, pt -> entryOf(idx.toFloat(), pt.value) }
        )
    }
    val goalProducer = remember(summary.goalPoints) {
        ChartEntryModelProducer(
            summary.goalPoints.mapIndexed { idx, pt -> entryOf(idx.toFloat(), pt.value) }
        )
    }
    val focusProducer = remember(summary.focusPoints) {
        ChartEntryModelProducer(
            summary.focusPoints.mapIndexed { idx, pt -> entryOf(idx.toFloat(), pt.value) }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = summary.rangeDays == 7,
                    onClick = { viewModel.setRangeDays(7) },
                    label = { Text("Last 7 Days") }
                )
                FilterChip(
                    selected = summary.rangeDays == 30,
                    onClick = { viewModel.setRangeDays(30) },
                    label = { Text("Last 30 Days") }
                )
            }
        }

        // Highlights 2x2
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ZenCard(modifier = Modifier.weight(1f)) {
                    Text("Best Streak", style = MaterialTheme.typography.labelMedium)
                    Text("${summary.bestStreak} days", style = MaterialTheme.typography.titleLarge, color = ZenTerracotta)
                }
                ZenCard(modifier = Modifier.weight(1f)) {
                    Text("Avg Mood", style = MaterialTheme.typography.labelMedium)
                    Text(
                        summary.averageMood?.let { "$it / 5" } ?: "—",
                        style = MaterialTheme.typography.titleLarge,
                        color = ZenGold
                    )
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ZenCard(modifier = Modifier.weight(1f)) {
                    Text("Goal Completion", style = MaterialTheme.typography.labelMedium)
                    Text("${summary.avgGoalPct}%", style = MaterialTheme.typography.titleLarge, color = ZenOlive)
                }
                ZenCard(modifier = Modifier.weight(1f)) {
                    Text("Focus Time", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "${summary.totalFocusMinutes}m · ${summary.totalFocusSessions}x",
                        style = MaterialTheme.typography.titleLarge,
                        color = ZenSage
                    )
                }
            }
        }

        // Mood Trend (Vico Line Chart)
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Text("Mood Trend (1–5)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                ProvideChartStyle(m3ChartStyle(entityColors = listOf(ZenTerracotta))) {
                    Chart(
                        chart = lineChart(),
                        chartModelProducer = moodProducer,
                        startAxis = rememberStartAxis(),
                        bottomAxis = rememberBottomAxis(
                            valueFormatter = dateAxisFormatter(summary.moodPoints)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )
                }
            }
        }

        // Goal Completion (Vico Bar Chart)
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Text("Goal Completion (%)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                ProvideChartStyle(m3ChartStyle(entityColors = listOf(ZenSage))) {
                    Chart(
                        chart = columnChart(),
                        chartModelProducer = goalProducer,
                        startAxis = rememberStartAxis(),
                        bottomAxis = rememberBottomAxis(
                            valueFormatter = dateAxisFormatter(summary.goalPoints)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )
                }
            }
        }

        // Focus Sessions (Vico Bar Chart)
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Text("Focus Sessions", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                ProvideChartStyle(m3ChartStyle(entityColors = listOf(ZenGold))) {
                    Chart(
                        chart = columnChart(),
                        chartModelProducer = focusProducer,
                        startAxis = rememberStartAxis(),
                        bottomAxis = rememberBottomAxis(
                            valueFormatter = dateAxisFormatter(summary.focusPoints)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )
                }
            }
        }

        // Habit Consistency Heatmap
        item {
            Text("Habit Consistency (${summary.overallHabitPct}%)", style = MaterialTheme.typography.titleMedium)
        }
        if (summary.habitRows.isEmpty()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Add habits to see consistency analytics.", color = ZenTextMuted)
                }
            }
        } else {
            items(summary.habitRows, key = { it.habit.id }) { row ->
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${row.habit.icon} ${row.habit.name}", style = MaterialTheme.typography.titleMedium)
                        Text("${row.periodPct}% · Best ${row.longestStreak}d", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        summary.periodDays.takeLast(14).forEach { day ->
                            val done = day in row.completedDates
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (done) ZenSage else ZenSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            ) {}
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

private fun dateAxisFormatter(points: List<DailyMetricPoint>): AxisValueFormatter<AxisPosition.Horizontal.Bottom> {
    return AxisValueFormatter { value, _ ->
        val idx = value.toInt()
        if (idx in points.indices && (points.size <= 7 || idx % 5 == 0)) {
            points[idx].shortLabel
        } else {
            ""
        }
    }
}
