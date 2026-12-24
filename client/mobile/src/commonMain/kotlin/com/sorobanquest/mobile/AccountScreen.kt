package com.sorobanquest.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun AccountScreen(model: QuestController) {
    val user = model.user ?: return
    val profile = model.profile
    val name = profile?.displayName ?: user.displayName
    val enabled = model.busy == null
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    var confirmLogout by rememberSaveable(user.email) { mutableStateOf(false) }

    Heading("Личный кабинет")
    Panel(accent = true) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(60.dp).background(colors.primary, CircleShape).clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                val initials = name.splitToSequence(' ')
                    .mapNotNull { it.firstOrNull(Char::isLetterOrDigit) }
                    .take(2).joinToString("").uppercase()
                Text(initials.ifEmpty { user.email.take(1).uppercase() }, color = colors.onPrimary, style = type.titleLarge)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(name, style = type.titleLarge)
                Secondary(user.email)
            }
        }
        if (profile != null) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.primary.copy(alpha = 0.16f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("Уровень", profile.level.toString(), Modifier.weight(1f))
                Metric("Всего XP", profile.totalXp.toString(), Modifier.weight(1f))
                Metric("Тренировок", profile.totalSessions.toString(), Modifier.weight(1f))
            }
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant),
    ) {
        AccountLink("Дневная цель", Tab.PROGRESS, enabled, model::selectTab) {
            if (profile != null) {
                Secondary("${profile.todayXp} из ${profile.dailyGoalXp} XP")
                LinearProgressIndicator(
                    progress = { (profile.todayXp.toFloat() / profile.dailyGoalXp).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    trackColor = colors.primary.copy(alpha = 0.12f),
                )
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outline.copy(alpha = 0.24f))
        AccountLink("История тренировок", Tab.HISTORY, enabled, model::selectTab)
    }

    val logoutColors = ButtonDefaults.textButtonColors(contentColor = colors.error)
    TextButton(
        onClick = { confirmLogout = true },
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        colors = logoutColors,
    ) { Text("Выйти из аккаунта") }

    if (confirmLogout) {
        ConfirmAction(
            title = "Выйти из аккаунта?",
            text = "Прогресс сохранится. Для продолжения тренировок нужно будет снова войти.",
            confirmText = "Выйти",
            onDismiss = { confirmLogout = false },
            onConfirm = {
                confirmLogout = false
                model.logout()
            },
        )
    }
}

@Composable
internal fun Metric(label: String, value: String, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun AccountLink(
    title: String,
    destination: Tab,
    enabled: Boolean,
    navigate: (Tab) -> Unit,
    details: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = destination.title) { navigate(destination) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(destination.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            details()
        }
        Icon(
            ForwardIcon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
    }
}
