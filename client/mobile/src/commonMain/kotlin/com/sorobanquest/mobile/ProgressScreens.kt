package com.sorobanquest.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun HistoryScreen(model: QuestController, enabled: Boolean) {
    Heading("История")
    val history = model.history ?: return
    if (history.items.isEmpty()) Secondary("Тренировок пока нет. Начните первую в разделе «Тренировки».")
    for (item in history.items) {
        HistoryCard(item, enabled) { model.openSession(item.sessionId) }
    }
    if (history.totalPages > 1) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { model.loadHistory(model.historyPage - 1) },
                enabled = enabled && model.historyPage > 0) { Text("Назад") }
            Secondary("${model.historyPage + 1} / ${history.totalPages}")
            TextButton(onClick = { model.loadHistory(model.historyPage + 1) },
                enabled = enabled && model.historyPage + 1 < history.totalPages) { Text("Далее") }
        }
    }
}

@Composable
private fun HistoryCard(item: Session, enabled: Boolean, onClick: () -> Unit) {
    val active = item.status == SessionStatus.IN_PROGRESS
    val colors = MaterialTheme.colorScheme
    val date = item.startedAt.take(10).split('-').asReversed().joinToString(".")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = if (active) "Продолжить" else "Посмотреть итог",
                onClick = onClick,
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DrillIllustration(item.kind)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(drillTitle(item.kind), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Secondary("$date · Сложность ${item.difficulty}")
            Secondary("Задания ${item.answeredCount}/${item.taskCount} · Очки ${item.score}")
            FlowRow(
                modifier = Modifier.padding(top = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                SessionStatusBadge(item.status)
                if (active) Text(
                    "Продолжить",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                )
            }
        }
        Icon(
            ForwardIcon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
        )
    }
}

@Composable
internal fun SessionStatusBadge(status: SessionStatus) {
    val colors = MaterialTheme.colorScheme
    val (background, foreground) = when (status) {
        SessionStatus.IN_PROGRESS -> Color(0xFFE4F0FF) to Color(0xFF155CA6)
        SessionStatus.COMPLETED -> colors.primaryContainer to Color(0xFF006854)
        SessionStatus.ABANDONED -> colors.errorContainer to TrainingRed
    }
    Row(
        Modifier.background(background, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).background(foreground, CircleShape))
        Text(status.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = foreground)
    }
}

@Composable
internal fun ProgressScreen(model: QuestController, enabled: Boolean) {
    var checked by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Heading("Мой прогресс")
    val profile = model.profile ?: return
    Panel(accent = true) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Уровень ${profile.level}", Modifier.weight(1f), style = type.titleLarge)
            Text("${profile.totalXp} XP", style = type.titleMedium, color = colors.onPrimaryContainer)
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.primary.copy(alpha = 0.16f))
        Row(Modifier.fillMaxWidth()) {
            Metric("Точность", "${(profile.accuracy * 100).roundToInt()}%", Modifier.weight(1f))
            Metric("Серия", "${profile.currentStreakDays} дн.", Modifier.weight(1f))
            Metric("Тренировок", profile.totalSessions.toString(), Modifier.weight(1f))
        }
    }
    Panel {
        Text("Дневная цель", style = type.titleLarge)
        Secondary("${profile.todayXp} из ${profile.dailyGoalXp} XP")
        LinearProgressIndicator(
            progress = { (profile.todayXp.toFloat() / profile.dailyGoalXp).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            trackColor = colors.primary.copy(alpha = 0.12f),
        )
        val goalError = if (model.goal.toIntOrNull()?.let { it in 20..5000 } == true) null else "Укажите от 20 до 5000 XP."
        Field(model.goal, { model.goal = it }, "Цель в XP", enabled, goalError.takeIf { checked },
            KeyboardType.Number, containerColor = colors.background)
        Action("Сохранить цель", enabled && model.goal != profile.dailyGoalXp.toString()) {
            checked = true
            if (goalError == null) {
                focus.clearFocus()
                model.saveGoal()
            }
        }
    }
    val achievements = model.achievements ?: return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Достижения", Modifier.weight(1f), style = type.titleLarge)
        if (achievements.isNotEmpty()) Secondary("${achievements.count { it.unlocked }} из ${achievements.size}")
    }
    if (achievements.isEmpty()) Secondary("Достижений пока нет.")
    else GroupedRows(achievements.sortedByDescending { it.unlocked }) { AchievementRow(it) }
}

@Composable
private fun AchievementRow(item: Achievement) {
    val colors = MaterialTheme.colorScheme
    val tint = if (item.unlocked) colors.primary else colors.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Tab.RANKING.icon,
            contentDescription = null,
            modifier = Modifier.background(tint.copy(alpha = 0.1f), CircleShape).padding(10.dp).size(22.dp),
            tint = tint,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            Secondary(item.description)
            Text(if (item.unlocked) "Открыто" else "Закрыто", style = MaterialTheme.typography.labelMedium, color = tint)
        }
    }
}

@Composable
internal fun RankingScreen(model: QuestController, enabled: Boolean) {
    val colors = MaterialTheme.colorScheme
    Heading("Рейтинг")
    Row(
        Modifier.fillMaxWidth().selectableGroup()
            .background(colors.onSurface.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (period in Period.entries) {
            val selected = model.period == period
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if (selected) colors.surface else Color.Transparent)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.Tab,
                        onClick = { if (!selected) model.loadRanking(period) },
                    )
                    .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    period.title,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) colors.primary else colors.onSurfaceVariant,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
    val ranking = model.ranking ?: return
    if (ranking.entries.isEmpty()) Secondary("За этот период ещё никто не набрал опыт.")
    else GroupedRows(ranking.entries) { RankRow(it) }
    ranking.viewerEntry?.takeIf { ranking.entries.none(RankEntry::currentUser) }?.let {
        Text("Ваше место", style = MaterialTheme.typography.titleMedium)
        GroupedRows(listOf(it)) { entry -> RankRow(entry) }
    }
}

@Composable
private fun RankRow(entry: RankEntry) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val (medal, ink) = when (entry.rank) {
        1 -> Color(0xFFFFEDB7) to Color(0xFF815300)
        2 -> Color(0xFFE6EBF2) to Color(0xFF42536D)
        3 -> Color(0xFFFFE1CE) to Color(0xFF924613)
        else -> Color.Transparent to colors.onSurfaceVariant
    }
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
            .background(if (entry.currentUser) colors.primaryContainer else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.sizeIn(minWidth = 36.dp, minHeight = 36.dp).background(medal, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(entry.rank.toString(), color = ink, style = type.titleMedium, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text(entry.displayName, style = type.titleMedium)
            if (entry.currentUser) Text("Это вы", style = type.labelMedium, color = colors.onPrimaryContainer)
        }
        Text("${entry.xp} XP", style = type.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun <T> GroupedRows(items: List<T>, row: @Composable (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), color = colors.surface, shape = RoundedCornerShape(22.dp)) {
        Column {
            items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outline.copy(alpha = 0.2f))
                row(item)
            }
        }
    }
}
