package com.sorobanquest.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val QuestColors = lightColorScheme(
    primary = Color(0xFF245B50),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEDE5),
    onPrimaryContainer = Color(0xFF173E36),
    background = Color(0xFFFAF8F1),
    surface = Color(0xFFFAF8F1),
    surfaceVariant = Color(0xFFECEFE7),
    onSurface = Color(0xFF202C26),
    onSurfaceVariant = Color(0xFF46564E),
    outline = Color(0xFF68766D),
    error = Color(0xFF9A2E27),
    errorContainer = Color(0xFFFFE7E1),
    onErrorContainer = Color(0xFF741D18),
)

@Composable
fun QuestApp(model: QuestController) {
    MaterialTheme(colorScheme = QuestColors) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().imePadding().windowInsetsPadding(WindowInsets.safeDrawing),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().weight(1f)) {
                    key(model.user != null, model.screen, model.tab) {
                        QuestPage(model)
                    }
                    if (model.user != null && model.screen == Screen.HOME) TabBar(model)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.QuestPage(model: QuestController) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    if (model.user != null) {
        AppHeader(model) {
            focus.clearFocus()
            if (model.canGoBack) model.selectTab(Tab.TRAINING)
            else scope.launch { scroll.animateScrollTo(0) }
        }
        LaunchedEffect(model.user) {
            if (model.drills == null && model.screen == Screen.HOME && model.tab == Tab.TRAINING) model.reload()
        }
    }
    OperationStatus(model)
    val canRefresh = model.canRefresh
    PullToRefreshBox(
        isRefreshing = model.refreshing,
        onRefresh = model::refresh,
        enabled = canRefresh,
        modifier = Modifier.weight(1f).fillMaxWidth().semantics {
            if (canRefresh) {
                customActions = listOf(CustomAccessibilityAction("Обновить") {
                    model.refresh()
                    true
                })
            }
        },
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (model.user == null) AuthScreen(model)
            else when (model.screen) {
                Screen.HOME -> HomeScreen(model)
                Screen.SETUP -> SetupScreen(model)
                Screen.PRACTICE -> PracticeScreen(model)
                Screen.REVIEW -> ReviewScreen(model)
            }
        }
    }
}

@Composable
private fun AppHeader(model: QuestController, onHome: () -> Unit) {
    val enabled = model.busy == null
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (model.screen == Screen.HOME) {
            Wordmark(Modifier.weight(1f, fill = false).clickable(
                enabled = enabled, onClickLabel = "На главную", onClick = onHome,
            ).heightIn(min = 48.dp))
        } else {
            TextButton(onClick = model::back, enabled = enabled) { Text("‹  Назад") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (model.screen == Screen.HOME) {
                TextButton(onClick = model::logout, enabled = enabled) { Text("Выйти") }
            }
            IconButton(
                onClick = onHome,
                enabled = enabled,
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            ) {
                Icon(HomeIcon, contentDescription = "На главную")
            }
        }
    }
}

private val HomeIcon = ImageVector.Builder("Home", 24.dp, 24.dp, 24f, 24f).apply {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(2.5f, 10.5f)
        lineTo(12f, 2.5f)
        lineTo(21.5f, 10.5f)
        moveTo(5f, 8.5f)
        verticalLineTo(21f)
        horizontalLineTo(10f)
        verticalLineTo(14f)
        horizontalLineTo(14f)
        verticalLineTo(21f)
        horizontalLineTo(19f)
        verticalLineTo(8.5f)
    }
}.build()

@Composable
private fun OperationStatus(model: QuestController) {
    model.busy?.takeUnless { model.refreshing }?.let {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(it, Modifier.padding(horizontal = 20.dp, vertical = 8.dp).semantics {
            liveRegion = LiveRegionMode.Polite
        }, style = MaterialTheme.typography.bodySmall)
    }
    model.notice?.let { notice ->
        val colors = MaterialTheme.colorScheme
        Surface(
            color = if (notice.error) colors.errorContainer else colors.primaryContainer,
            contentColor = if (notice.error) colors.onErrorContainer else colors.onPrimaryContainer,
        ) {
            Text(notice.message, Modifier.fillMaxWidth().padding(12.dp).semantics {
                liveRegion = LiveRegionMode.Polite
            }, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun TabBar(model: QuestController) {
    HorizontalDivider()
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
        for (tab in Tab.entries) {
            val active = model.tab == tab
            TextButton(
                onClick = { if (!active) model.selectTab(tab) },
                enabled = model.busy == null,
                modifier = Modifier.weight(1f).semantics { selected = active },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(2.dp),
            ) {
                Text(
                    tab.title,
                    color = if (active) MaterialTheme.colorScheme.primary else Color.Unspecified,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun Wordmark(modifier: Modifier = Modifier) {
    Row(modifier.padding(start = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(Modifier.size(13.dp, 5.dp).background(Color(0xFF9A592B), CircleShape))
            repeat(2) { Box(Modifier.size(13.dp, 5.dp).background(MaterialTheme.colorScheme.primary, CircleShape)) }
        }
        Text("Soroban Quest", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun Heading(title: String, description: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif)
        description?.let { Secondary(it) }
    }
}

@Composable
internal fun Secondary(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun Panel(accent: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (accent) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
internal fun Action(text: String, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth(), enabled = enabled) { Text(text) }
}

@Composable
internal fun Field(
    value: String,
    change: (String) -> Unit,
    label: String,
    enabled: Boolean,
    error: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    secret: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    OutlinedTextField(
        value = value,
        onValueChange = change,
        modifier = modifier,
        label = { Text(label) },
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
    )
}

@Composable
private fun AuthScreen(model: QuestController) {
    val enabled = model.busy == null
    val focus = LocalFocusManager.current
    var showServer by rememberSaveable { mutableStateOf(false) }
    var checked by rememberSaveable { mutableStateOf(false) }
    val emailError = if (!Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(model.email.trim()) ||
        model.email.trim().length > 254) "Введите email в формате name@example.com." else null
    val nameError = if (model.register && model.name.trim().length !in 2..32) "Введите от 2 до 32 символов." else null
    val passwordError = when {
        model.password.isEmpty() -> "Введите пароль."
        model.register && (model.password.length < 8 || model.password.encodeToByteArray().size > 72 ||
            model.password.none(Char::isLetter) || model.password.none(Char::isDigit)) ->
            "Нужно от 8 символов, минимум буква и цифра. Максимум 72 байта."
        else -> null
    }
    val urlError = if (serverUrl(model.url) == null) "Введите адрес с http:// или https://." else null

    Wordmark()
    Heading(if (model.register) "Создать аккаунт" else "Войти", "Тренируйте устный счёт и следите за прогрессом.")
    if (model.register) Field(model.name, { model.name = it }, "Имя", enabled, nameError.takeIf { checked })
    Field(model.email, { model.email = it }, "Email", enabled, emailError.takeIf { checked }, KeyboardType.Email)
    Field(model.password, { model.password = it }, "Пароль", enabled, passwordError.takeIf { checked },
        KeyboardType.Password, secret = true)
    Action(if (model.register) "Зарегистрироваться" else "Войти", enabled) {
        checked = true
        if (urlError != null) showServer = true
        if (listOf(emailError, nameError, passwordError, urlError).all { it == null }) {
            focus.clearFocus()
            model.authenticate()
        }
    }
    TextButton(onClick = {
        model.switchAuthMode()
        checked = false
    }, enabled = enabled) { Text(if (model.register) "Уже есть аккаунт? Войти" else "Создать аккаунт") }
    HorizontalDivider()
    OutlinedButton(onClick = { showServer = !showServer }, enabled = enabled) {
        Text(if (showServer) "Скрыть адрес сервера" else "Адрес сервера")
    }
    if (showServer) {
        Field(model.url, { model.url = it }, "URL сервера", enabled, urlError.takeIf { checked }, KeyboardType.Uri)
        Secondary("Для локального запуска укажите адрес компьютера, на котором работает backend.")
    }
}
