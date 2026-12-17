package com.sorobanquest.mobile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun HistoryScreen(model: QuestController) {
    val enabled = model.busy == null
    Heading("История", "Вернитесь к незаконченной тренировке или откройте разбор ответов.")
    OutlinedButton(model::reload, enabled = enabled) { Text("Обновить историю") }
    val history = model.history ?: return
    if (history.items.isEmpty()) Secondary("Тренировок пока нет. Начните первую в разделе «Тренировки».")
    for (item in history.items) {
        Panel {
            Text(drillTitle(item.kind), style = MaterialTheme.typography.titleLarge)
            Secondary("${item.status.title} · ${item.startedAt.take(10)} · сложность ${item.difficulty}")
            Text("${item.answeredCount}/${item.taskCount} заданий · ${item.score} очков")
            OutlinedButton(onClick = { model.openSession(item.sessionId) }, enabled = enabled) {
                Text(if (item.status == SessionStatus.IN_PROGRESS) "Продолжить" else "Посмотреть итог")
            }
        }
    }
    if (history.totalPages > 1) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { model.loadHistory(model.historyPage - 1) },
                enabled = enabled && model.historyPage > 0) { Text("Назад") }
            Secondary("${model.historyPage + 1} / ${history.totalPages}")
            OutlinedButton(onClick = { model.loadHistory(model.historyPage + 1) },
                enabled = enabled && model.historyPage + 1 < history.totalPages) { Text("Далее") }
        }
    }
}

@Composable
internal fun ProgressScreen(model: QuestController) {
    val enabled = model.busy == null
    var checked by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Heading("Мой прогресс", model.user?.displayName)
    OutlinedButton(model::reload, enabled = enabled) { Text("Обновить прогресс") }
    val profile = model.profile ?: return
    Panel(accent = true) {
        Text("Уровень ${profile.level}", style = MaterialTheme.typography.headlineSmall)
        Text("${profile.totalXp} XP · тренировок ${profile.totalSessions}")
        Secondary("Точность ${(profile.accuracy * 100).roundToInt()}% · серия ${profile.currentStreakDays} дн.")
    }
    Panel {
        Text("Дневная цель", style = MaterialTheme.typography.titleLarge)
        Text("${profile.todayXp} из ${profile.dailyGoalXp} XP")
        LinearProgressIndicator(progress = {
            (profile.todayXp.toFloat() / profile.dailyGoalXp).coerceIn(0f, 1f)
        }, modifier = Modifier.fillMaxWidth())
        val goalError = if (model.goal.toIntOrNull()?.let { it in 20..5000 } == true) null else "Укажите от 20 до 5000 XP."
        Field(model.goal, { model.goal = it }, "Цель в XP", enabled, goalError.takeIf { checked }, KeyboardType.Number)
        Action("Сохранить цель", enabled && model.goal != profile.dailyGoalXp.toString()) {
            checked = true
            if (goalError == null) {
                focus.clearFocus()
                model.saveGoal()
            }
        }
    }
    Text("Достижения", style = MaterialTheme.typography.titleLarge)
    model.achievements?.let { if (it.isEmpty()) Secondary("Достижений пока нет.") }
    for (achievement in model.achievements.orEmpty().sortedByDescending { it.unlocked }) {
        Panel(accent = achievement.unlocked) {
            Text(achievement.title, style = MaterialTheme.typography.titleMedium)
            Secondary(achievement.description)
            Text(if (achievement.unlocked) "Открыто" else "Ещё закрыто", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun RankingScreen(model: QuestController) {
    val enabled = model.busy == null
    Heading("Рейтинг", "Участники по набранному опыту.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (period in Period.entries) {
            OutlinedButton(onClick = { model.loadRanking(period) },
                modifier = Modifier.weight(1f), enabled = enabled && model.period != period) { Text(period.title) }
        }
    }
    OutlinedButton(model::reload, enabled = enabled) { Text("Обновить рейтинг") }
    val ranking = model.ranking ?: return
    if (ranking.entries.isEmpty()) Secondary("За этот период ещё никто не набрал опыт.")
    for (entry in ranking.entries) RankCard(entry)
    ranking.viewerEntry?.takeIf { ranking.entries.none(RankEntry::currentUser) }?.let {
        Text("Ваше место", style = MaterialTheme.typography.titleMedium)
        RankCard(it)
    }
}

@Composable
private fun RankCard(entry: RankEntry) {
    Panel(accent = entry.currentUser) {
        Text("${entry.rank}. ${entry.displayName}", style = MaterialTheme.typography.titleMedium)
        Secondary(if (entry.currentUser) "${entry.xp} XP · это вы" else "${entry.xp} XP")
    }
}
