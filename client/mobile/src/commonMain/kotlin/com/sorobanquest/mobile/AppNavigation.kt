package com.sorobanquest.mobile

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mohamedrejeb.calf.ui.ExperimentalCalfUiApi
import com.mohamedrejeb.calf.ui.navigation.AdaptiveNavigationBar
import com.mohamedrejeb.calf.ui.navigation.AdaptiveTopBar
import com.mohamedrejeb.calf.ui.navigation.UIKitTabBarConfiguration
import com.mohamedrejeb.calf.ui.navigation.UIKitUIBarButtonItem
import com.mohamedrejeb.calf.ui.navigation.UIKitUITabBarItem
import com.mohamedrejeb.calf.ui.uikit.UIKitImage

private val iosTabs = Tab.entries.map { tab ->
    val symbol = when (tab) {
        Tab.TRAINING -> "square.grid.2x2"
        Tab.HISTORY -> "clock"
        Tab.PROGRESS -> "chart.bar"
        Tab.RANKING -> "trophy"
        Tab.ACCOUNT -> "person.crop.circle"
    }
    UIKitUITabBarItem(
        title = if (tab == Tab.TRAINING) "Занятия" else tab.title,
        image = UIKitImage.SystemName(symbol),
        selectedImage = UIKitImage.SystemName("$symbol.fill"),
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalCalfUiApi::class)
@Composable
internal fun BackBar(model: QuestController) {
    val enabled = model.busy == null
    AdaptiveTopBar(
        iosLeadingItems = listOf(
            UIKitUIBarButtonItem.image(UIKitImage.SystemName("chevron.backward"), enabled, model::back),
        ),
        navigationIcon = {
            IconButton(onClick = model::back, enabled = enabled) {
                Icon(BackIcon, contentDescription = "Назад")
            }
        },
    )
}

@OptIn(ExperimentalCalfUiApi::class)
@Composable
internal fun TabBar(model: QuestController) {
    val colors = MaterialTheme.colorScheme
    // UIKit selects immediately even while the previous tab's request is in flight.
    var pending by remember { mutableStateOf<Tab?>(null) }
    LaunchedEffect(model.busy, pending) {
        val next = pending ?: return@LaunchedEffect
        if (model.busy != null) return@LaunchedEffect
        pending = null
        model.selectTab(next)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = maxWidth.value / LocalDensity.current.fontScale
        AdaptiveNavigationBar(
            containerColor = colors.surface,
            iosItems = iosTabs,
            iosSelectedIndex = (pending ?: model.tab).ordinal,
            iosOnItemSelected = { index ->
                val next = Tab.entries[index]
                if (model.busy == null) {
                    pending = null
                    model.selectTab(next)
                } else {
                    pending = next
                }
            },
            iosConfiguration = UIKitTabBarConfiguration(selectedItemColor = colors.primary),
        ) {
            for (tab in Tab.entries) {
                val active = tab == model.tab
                NavigationBarItem(
                    selected = active,
                    onClick = { if (!active) model.selectTab(tab) },
                    enabled = model.busy == null,
                    modifier = Modifier.semantics { contentDescription = tab.title },
                    icon = { Icon(tab.icon, contentDescription = null) },
                    label = if (width < 310) null else ({
                        Text(
                            if (tab == Tab.TRAINING && width < 410) "Занятия" else tab.title,
                            modifier = Modifier.clearAndSetSemantics {},
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }),
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.onPrimaryContainer,
                        selectedTextColor = colors.primary,
                        indicatorColor = colors.primaryContainer,
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

internal val Tab.icon: ImageVector
    get() = when (this) {
        Tab.TRAINING -> Abacus
        Tab.HISTORY -> History
        Tab.PROGRESS -> Progress
        Tab.RANKING -> Trophy
        Tab.ACCOUNT -> Person
    }

private fun symbol(name: String, data: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = PathParser().parsePathString(data).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

private val Abacus = symbol("Abacus", "M3 3V21M21 3V21M3 6H21M3 12H21M3 18H21M8 4V8M15 10V14M10 16V20")
private val History = symbol("History", "M3 5V10H8M3.3 10A9 9 0 1 1 5 17.7M12 7V12L15.5 14")
private val Progress = symbol("Progress", "M4 20V14M10 20V10M16 20V13M22 20V5M2 9L9 3L15 7L21 2")
private val Trophy = symbol("Trophy", "M6 4H18V9C18 17 6 17 6 9ZM6 6H2C2 10 4 12 7 12M18 6H22C22 10 20 12 17 12M12 15V20M8 21H16")
private val Person = symbol("Person", "M8 7A4 4 0 1 1 16 7A4 4 0 1 1 8 7ZM4 21V19C4 12 20 12 20 19V21Z")
private val BackIcon = symbol("Back", "M20 12H4M12 4L4 12L12 20")
internal val ForwardIcon = symbol("Forward", "M9 5L16 12L9 19")
