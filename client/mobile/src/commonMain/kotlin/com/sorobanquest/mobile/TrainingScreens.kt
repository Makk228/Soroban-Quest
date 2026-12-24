package com.sorobanquest.mobile

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.calf.ui.slider.AdaptiveSlider
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

internal val TrainingRed = Color(0xFFBD2230)

@Composable
internal fun HomeScreen(model: QuestController) {
    Crossfade(targetState = model.tab, animationSpec = tween(150), label = "Tab") { tab ->
        // Crossfade keeps the previous tab composed until it fades out.
        val enabled = tab == model.tab && model.busy == null
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (tab) {
                Tab.TRAINING -> CatalogueScreen(model, enabled)
                Tab.HISTORY -> HistoryScreen(model, enabled)
                Tab.PROGRESS -> ProgressScreen(model, enabled)
                Tab.RANKING -> RankingScreen(model, enabled)
                Tab.ACCOUNT -> AccountScreen(model, enabled)
            }
        }
    }
}

@Composable
private fun CatalogueScreen(model: QuestController, enabled: Boolean) {
    Heading("Тренировки", "Выберите упражнение для устного счёта.")
    if (model.drills?.isEmpty() == true) Secondary("На сервере пока нет доступных упражнений.")
    model.drills.orEmpty().forEach { drill ->
        DrillCard(drill, enabled) { model.choose(drill) }
    }
}

@Composable
private fun DrillCard(drill: Drill, enabled: Boolean, onClick: () -> Unit) {
    val hint = when (drill.kind) {
        "FLASH_ANZAN" -> "Сложите числа на скорость"
        "ADD_SUB_CHAIN" -> "Складывайте и вычитайте"
        "MULTIPLICATION" -> "Найдите произведение двух чисел"
        "DIVISION" -> "Разделите число без остатка"
        "MIXED" -> "Примеры на четыре действия"
        else -> drill.description
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .testTag("drill_${drill.kind}")
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Настроить тренировку", onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DrillIllustration(drill.kind)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                drill.title,
                style = MaterialTheme.typography.titleMedium,
                fontSize = 18.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
            )
            Secondary(hint)
        }
        Icon(
            ForwardIcon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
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
            AdaptiveSlider(
                value = model.difficulty.toFloat(),
                onValueChange = { model.difficulty = it.roundToInt() },
                enabled = enabled,
                valueRange = drill.minDifficulty.toFloat()..drill.maxDifficulty.toFloat(),
                steps = (drill.maxDifficulty - drill.minDifficulty - 1).coerceAtLeast(0),
            )
        }
        Field(model.taskCount, { model.taskCount = it }, "Количество заданий", enabled,
            countError.takeIf { checked }, KeyboardType.Number, containerColor = MaterialTheme.colorScheme.background)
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
        TextButton(
            onClick = { model.selectTab(Tab.HISTORY) },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
        ) { Text("Открыть историю") }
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
                val validAnswer = model.answer.text.toString().toLongOrNull() != null
                val showError = checked && !validAnswer
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val editable = enabled && model.submitted == null
                    TextField(
                        state = model.answer,
                        modifier = Modifier.weight(1f),
                        label = { Text("Ваш ответ") },
                        shape = FieldShape,
                        colors = fieldColors(),
                        enabled = editable,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        isError = showError,
                        supportingText = if (showError) ({ Text("Введите целое число.") }) else null,
                    )
                    OutlinedButton(onClick = model::toggleAnswerSign, enabled = editable) { Text("± Знак") }
                }
                val action = if (model.submitted != null && enabled) "Повторить отправку" else "Проверить ответ"
                Action(action, enabled) {
                    checked = true
                    if (validAnswer) {
                        focus.clearFocus()
                        model.submit()
                    }
                }
            }
        }
        TextButton(
            onClick = { confirm = true },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.textButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = TrainingRed,
            ),
        ) {
            Text("Прервать тренировку", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
    if (confirm) {
        ConfirmAction(
            title = "Прервать тренировку?",
            text = "Ответы останутся в истории. Продолжить эту тренировку будет нельзя.",
            confirmText = "Прервать",
            dismissText = "Продолжить",
            onDismiss = { confirm = false },
            onConfirm = {
                confirm = false
                focus.clearFocus()
                model.abandon()
            },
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
    Heading("Итог тренировки")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Secondary(drillTitle(session.kind))
        SessionStatusBadge(session.status)
    }
    Panel(accent = true) {
        Text("${session.score} очков", style = MaterialTheme.typography.headlineSmall)
        Text("Верных ответов: ${session.correctCount} из ${session.answeredCount}")
        Secondary("Выполнено ${session.answeredCount} из ${session.taskCount} · лучшая серия ${session.bestCombo}")
    }
    Action("К истории тренировок", model.busy == null, model::back)
    Text("Разбор ответов", style = MaterialTheme.typography.titleLarge)
    model.records?.let { if (it.isEmpty()) Secondary("Ответов в этой тренировке пока нет.") }
    for (record in model.records.orEmpty()) {
        Panel {
            Text("Задание ${record.taskIndex + 1} · ${if (record.correct) "верно" else "ошибка"}",
                style = MaterialTheme.typography.titleMedium)
            Secondary("Ваш ответ ${record.givenAnswer} · правильный ${record.expectedAnswer}")
            Secondary("${record.elapsedMs} мс · +${record.awardedPoints} очков")
        }
    }
}
