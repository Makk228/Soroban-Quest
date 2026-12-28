package com.sorobanquest.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.calf.ui.button.AdaptiveButton
import com.mohamedrejeb.calf.ui.dialog.AdaptiveAlertDialog
import com.mohamedrejeb.calf.ui.dialog.uikit.AlertDialogIosActionStyle
import com.mohamedrejeb.calf.ui.progress.AdaptiveCircularProgressIndicator
import kotlinx.coroutines.delay

private val QuestColors = lightColorScheme(
    primary = Color(0xFF007B68),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8F4EB),
    onPrimaryContainer = Color(0xFF103F37),
    background = Color(0xFFF2F4F7),
    onBackground = Color(0xFF152723),
    surface = Color.White,
    surfaceVariant = Color.White,
    onSurface = Color(0xFF152723),
    onSurfaceVariant = Color(0xFF53635F),
    outline = Color(0xFF71837E),
    outlineVariant = Color(0xFFDDE4E3),
    error = Color(0xFF9A2E27),
    errorContainer = Color(0xFFFFE7E1),
    onErrorContainer = Color(0xFF741D18),
)

@Composable
fun QuestApp(model: QuestController) {
    MaterialTheme(colorScheme = QuestColors) {
        val signedIn = model.user != null
        val screen = model.screen
        val home = screen == Screen.HOME
        Scaffold(
            bottomBar = { if (signedIn && home) TabBar(model) },
        ) { insets ->
            val direction = LocalLayoutDirection.current
            val topAndSides = PaddingValues(
                start = insets.calculateStartPadding(direction),
                top = insets.calculateTopPadding(),
                end = insets.calculateEndPadding(direction),
            )
            Column(
                Modifier.fillMaxSize()
                    .dismissKeyboardOnBackgroundTap()
                    .padding(topAndSides)
                    .consumeWindowInsets(topAndSides)
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().weight(1f)) {
                    key(signedIn, screen) {
                        if (signedIn && !home) DetailHeader(model, screen)
                        QuestPage(model, screen, insets.calculateBottomPadding())
                    }
                }
            }
        }
    }
}

@Composable
internal fun Modifier.dismissKeyboardOnBackgroundTap(): Modifier {
    val focus = LocalFocusManager.current
    return pointerInput(focus) {
        awaitEachGesture {
            // Fields and buttons handle their own taps. Leave drags to the scroll view.
            awaitFirstDown(requireUnconsumed = true)
            if (waitForUpOrCancellation() != null) focus.clearFocus()
        }
    }
}

@Composable
private fun ColumnScope.QuestPage(model: QuestController, screen: Screen, bottom: Dp) {
    if (model.user != null) {
        LaunchedEffect(model.user) {
            if (model.drills == null && model.screen == Screen.HOME && model.tab == Tab.TRAINING) model.reload()
        }
    }
    NoticeBanner(model)
    val page = Modifier.weight(1f).fillMaxWidth()
    Box(page) {
        if (model.supportsRefresh) {
            RefreshablePage(model, Modifier.fillMaxSize()) { PageContent(model, screen, bottom) }
        } else {
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { PageContent(model, screen, bottom) }
        }
        model.busy?.takeUnless { model.refreshing }?.let {
            LoadingStatus(it, Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
internal expect fun RefreshablePage(model: QuestController, modifier: Modifier, content: @Composable () -> Unit)

@Composable
private fun PageContent(model: QuestController, screen: Screen, bottom: Dp) {
    val canRefresh = model.canRefresh
    val top = when {
        model.user == null -> 20.dp
        screen == Screen.HOME -> 0.dp
        else -> SubtitleGap
    }
    Column(
        // Let content move behind the native translucent tab bar.
        Modifier.fillMaxWidth()
            .semantics {
                if (canRefresh) {
                    customActions = listOf(CustomAccessibilityAction("Обновить") {
                        model.refresh()
                        true
                    })
                }
            }
            .padding(start = 20.dp, end = 20.dp, top = top, bottom = bottom + 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (model.user == null) AuthScreen(model)
        else when (screen) {
            Screen.HOME -> HomeScreen(model)
            Screen.SETUP -> SetupScreen(model)
            Screen.PRACTICE -> PracticeScreen(model)
            Screen.REVIEW -> ReviewScreen(model)
        }
    }
}

@Composable
private fun LoadingStatus(message: String, modifier: Modifier) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(250)
        visible = true
    }
    if (!visible) return
    Surface(modifier.padding(top = 8.dp), shape = CircleShape, shadowElevation = 4.dp) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AdaptiveCircularProgressIndicator(Modifier.size(20.dp))
            Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun NoticeBanner(model: QuestController) {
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

private val SubtitleGap = 2.dp

@Composable
private fun DetailHeader(model: QuestController, screen: Screen) {
    val title = when (screen) {
        Screen.SETUP -> model.drill?.title ?: return
        Screen.PRACTICE -> model.session?.let { drillTitle(it.kind) } ?: return
        Screen.REVIEW -> "Итог тренировки"
        Screen.HOME -> return
    }
    TitleRow(title, Modifier.padding(start = 12.dp, end = 20.dp)) {
        BackButton(enabled = model.busy == null, onClick = model::back)
    }
}

@Composable
internal fun Heading(title: String, description: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(SubtitleGap)) {
        TitleRow(title)
        description?.let { Secondary(it) }
    }
}

@Composable
private fun TitleRow(title: String, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null) {
    // Both routes reserve the same first line, with or without a back button.
    Row(
        modifier.padding(top = 15.dp).heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        TitleText(title)
    }
}

@Composable
private fun TitleText(title: String) {
    val style = MaterialTheme.typography.headlineLarge.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.8).sp,
        lineHeight = 38.sp,
    )
    val measurer = rememberTextMeasurer()
    BoxWithConstraints {
        // Fit long drill names before the first frame. Allow wrapping at large text sizes.
        val width = measurer.measure(title, style = style, softWrap = false).size.width.coerceAtLeast(1)
        val scale = (constraints.maxWidth.toFloat() / width).coerceIn(0.75f, 1f)
        Text(title, style = style, fontSize = style.fontSize * scale)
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
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = if (accent) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
internal fun Action(text: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    AdaptiveButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            .background(if (enabled) Color.Transparent else colors.outlineVariant, CircleShape),
        colors = ButtonDefaults.buttonColors(
            disabledContainerColor = colors.outlineVariant,
            disabledContentColor = colors.onSurface,
        ),
    ) {
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
    }
}

@Composable
internal fun ConfirmAction(
    title: String,
    text: String,
    confirmText: String,
    dismissText: String = "Отмена",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AdaptiveAlertDialog(
        title = title,
        text = text,
        confirmText = confirmText,
        dismissText = dismissText,
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        iosConfirmButtonStyle = AlertDialogIosActionStyle.Destructive,
        iosDismissButtonStyle = AlertDialogIosActionStyle.Cancel,
    )
}

internal val FieldShape = RoundedCornerShape(16.dp)

@Composable
internal fun fieldColors(containerColor: Color = MaterialTheme.colorScheme.surface) =
    TextFieldDefaults.colors(
        focusedContainerColor = containerColor,
        unfocusedContainerColor = containerColor,
        disabledContainerColor = containerColor,
        errorContainerColor = MaterialTheme.colorScheme.errorContainer,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
    )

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
    containerColor: Color = MaterialTheme.colorScheme.surface,
) {
    TextField(
        shape = FieldShape,
        colors = fieldColors(containerColor),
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

    Column(
        Modifier.fillMaxWidth().padding(top = 30.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DrillIllustration("FLASH_ANZAN", Modifier.size(88.dp))
        TitleText(if (model.register) "Создать аккаунт" else "Soroban Quest")
        Secondary("Тренировки устного счёта")
    }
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
    TextButton(modifier = Modifier.fillMaxWidth(), onClick = {
        model.switchAuthMode()
        checked = false
    }, enabled = enabled) { Text(if (model.register) "Уже есть аккаунт? Войти" else "Создать аккаунт") }
    TextButton(modifier = Modifier.fillMaxWidth(), onClick = { showServer = !showServer }, enabled = enabled) {
        Secondary(if (showServer) "Скрыть адрес сервера" else "Адрес сервера")
    }
    if (showServer) {
        Field(model.url, { model.url = it }, "URL сервера", enabled, urlError.takeIf { checked }, KeyboardType.Uri)
        Secondary("Для локального запуска укажите адрес компьютера, на котором работает backend.")
    }
}
