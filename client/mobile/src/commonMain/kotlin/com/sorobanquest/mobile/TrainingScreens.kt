package com.sorobanquest.mobile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun HomeScreen(model: QuestController) {
    when (model.tab) {
        Tab.TRAINING -> CatalogueScreen(model)
        Tab.HISTORY -> HistoryScreen(model)
        Tab.PROGRESS -> ProgressScreen(model)
        Tab.RANKING -> RankingScreen(model)
    }
}

@Composable
private fun CatalogueScreen(model: QuestController) {
    Heading("Тренировки", "${model.user?.displayName.orEmpty()}, выберите упражнение для устного счёта.")
    if (model.drills == null || model.drills?.isEmpty() == true) {
        if (model.drills?.isEmpty() == true) Secondary("На сервере пока нет доступных упражнений.")
        if (model.busy == null) OutlinedButton(model::reload) { Text("Загрузить упражнения") }
    }
    model.drills.orEmpty().forEach { drill ->
        Panel {
            Text(drill.title, style = MaterialTheme.typography.titleLarge)
            Secondary(drill.description)
            Action("Настроить тренировку", model.busy == null) { model.choose(drill) }
        }
    }
}

@Composable
internal fun SetupScreen(model: QuestController) {
    val drill = model.drill ?: return
    val enabled = model.busy == null
    val focus = LocalFocusManager.current
    var checked by rememberSaveable { mutableStateOf(false) }
    val count = model.taskCount.toIntOrNull()
    val countError = if (count == null || count !in 5..50) "Укажите от 5 до 50 заданий." else null
    Heading(drill.title, drill.description)
    Panel {
        Text("Сложность · ${model.difficulty}", style = MaterialTheme.typography.titleMedium)
        if (drill.maxDifficulty > drill.minDifficulty) {
            Slider(
                value = model.difficulty.toFloat(),
                onValueChange = { model.difficulty = it.roundToInt() },
                enabled = enabled,
                valueRange = drill.minDifficulty.toFloat()..drill.maxDifficulty.toFloat(),
                steps = (drill.maxDifficulty - drill.minDifficulty - 1).coerceAtLeast(0),
            )
        }
        Field(model.taskCount, { model.taskCount = it }, "Количество заданий", enabled,
            countError.takeIf { checked }, KeyboardType.Number)
    }
    if (model.startUncertain) {
        Action("Проверить историю", enabled) { model.selectTab(Tab.HISTORY) }
    } else {
        Action("Начать тренировку", enabled) {
            checked = true
            if (countError == null) {
                focus.clearFocus()
                model.start()
            }
        }
        OutlinedButton(onClick = { model.selectTab(Tab.HISTORY) }, enabled = enabled) { Text("Открыть историю") }
    }
}

@Composable
internal fun PracticeScreen(model: QuestController) {
    val session = model.session ?: return
    val task = session.currentTask ?: return
    val enabled = model.busy == null
    var confirm by rememberSaveable(session.sessionId) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Heading(drillTitle(session.kind), "Задание ${task.index + 1} из ${session.taskCount}")
    LinearProgressIndicator(
        progress = { (session.answeredCount.toFloat() / session.taskCount).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth(),
    )
    val feedback = model.feedback
    if (feedback != null) {
        Panel(accent = feedback.correct) {
            Text(if (feedback.correct) "Верно" else "Есть ошибка", style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Text("Ваш ответ · ${feedback.givenAnswer}\nПравильный ответ · ${feedback.expectedAnswer}")
            Secondary("+${feedback.awardedPoints} очков · всего ${feedback.session.score}")
        }
        val completed = feedback.session.status != SessionStatus.IN_PROGRESS
        Action(if (completed) "Посмотреть итог" else "Следующее задание", enabled, model::nextTask)
    } else {
        key(session.sessionId, task.index) {
            PromptPanel(task, model)
            if (model.promptReady) {
                var checked by rememberSaveable { mutableStateOf(false) }
                val answerError = if (model.answer.toLongOrNull() == null) "Введите целое число." else null
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val editable = enabled && model.submitted == null
                    Field(model.answer, { model.answer = it }, "Ваш ответ", editable,
                        answerError.takeIf { checked }, KeyboardType.Number, modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = {
                            model.answer = if (model.answer.startsWith("-")) model.answer.drop(1) else "-${model.answer}"
                        },
                        enabled = editable,
                    ) { Text("± Знак") }
                }
                val action = if (model.submitted != null && enabled) "Повторить отправку" else "Проверить ответ"
                Action(action, enabled) {
                    checked = true
                    if (answerError == null) {
                        focus.clearFocus()
                        model.submit()
                    }
                }
            }
        }
        TextButton(onClick = { confirm = true }, enabled = enabled) { Text("Прервать тренировку") }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Прервать тренировку?") },
            text = { Text("Ответы останутся в истории. Продолжить эту тренировку будет нельзя.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    focus.clearFocus()
                    model.abandon()
                }) { Text("Прервать") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Продолжить") } },
        )
    }
}

@Composable
private fun PromptPanel(task: Task, model: QuestController) {
    when (val prompt = task.prompt) {
        is Prompt.Binary -> {
            LaunchedEffect(task.index) {
                model.startPrompt()
                model.finishPrompt()
            }
            Panel(accent = true) {
                Box(Modifier.fillMaxWidth().heightIn(min = 100.dp), contentAlignment = Alignment.Center) {
                    Text("${prompt.left} ${prompt.operator} ${prompt.right}",
                        style = MaterialTheme.typography.displaySmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
        is Prompt.Sequence -> {
            val start = model.promptStarted
            var visible by rememberSaveable { mutableStateOf<Int?>(null) }
            LaunchedEffect(start) {
                if (start != null && !model.promptReady) {
                    val interval = prompt.flashIntervalMs.toLong().coerceAtLeast(1)
                    while (true) {
                        val elapsed = start.elapsedNow().inWholeMilliseconds
                        val index = elapsed / interval
                        if (index >= prompt.numbers.size) break
                        visible = prompt.numbers[index.toInt()]
                        delay(interval - elapsed % interval)
                    }
                    visible = null
                    model.finishPrompt()
                }
            }
            Panel(accent = true) {
                Box(Modifier.fillMaxWidth().heightIn(min = 100.dp), contentAlignment = Alignment.Center) {
                    val number = visible
                    if (number != null && !model.promptReady) {
                        Text(number.toString(), style = MaterialTheme.typography.displayMedium, fontFamily = FontFamily.Monospace,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    } else {
                        Text(if (model.promptReady) "Введите сумму" else "Запомните сумму чисел",
                            style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            if (start == null) Action("Показать числа", model.busy == null, model::startPrompt)
        }
    }
    Secondary("Ориентир на задание · ${(task.timeLimitMs + 999) / 1000} сек.")
}

@Composable
internal fun ReviewScreen(model: QuestController) {
    val session = model.session ?: return
    Heading("Итог тренировки", "${drillTitle(session.kind)} · ${session.status.title}")
    Panel(accent = true) {
        Text("${session.score} очков", style = MaterialTheme.typography.headlineSmall)
        Text("Верных ответов: ${session.correctCount} из ${session.answeredCount}")
        Secondary("Выполнено ${session.answeredCount} из ${session.taskCount} · лучшая серия ${session.bestCombo}")
    }
    Action("К истории тренировок", model.busy == null, model::back)
    Text("Разбор ответов", style = MaterialTheme.typography.titleLarge)
    model.records?.let { if (it.isEmpty()) Secondary("Ответов в этой тренировке пока нет.") }
    if (model.records == null && model.busy == null) OutlinedButton(model::reload) { Text("Загрузить ответы") }
    for (record in model.records.orEmpty()) {
        Panel {
            Text("Задание ${record.taskIndex + 1} · ${if (record.correct) "верно" else "ошибка"}",
                style = MaterialTheme.typography.titleMedium)
            Secondary("Ваш ответ ${record.givenAnswer} · правильный ${record.expectedAnswer}")
            Secondary("${record.elapsedMs} мс · +${record.awardedPoints} очков")
        }
    }
}
