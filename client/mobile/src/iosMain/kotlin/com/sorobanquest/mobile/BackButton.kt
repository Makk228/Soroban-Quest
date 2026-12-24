@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.sorobanquest.mobile

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.mohamedrejeb.calf.ui.utils.toUIColor
import platform.UIKit.NSDirectionalEdgeInsetsMake
import platform.UIKit.UIAction
import platform.UIKit.UIButton
import platform.UIKit.UIButtonConfiguration
import platform.UIKit.UIButtonConfigurationCornerStyleCapsule
import platform.UIKit.UIControlEventTouchUpInside
import platform.UIKit.UIDevice
import platform.UIKit.UIImage
import platform.UIKit.UIImageSymbolConfiguration
import platform.UIKit.UIImageSymbolWeightSemibold
import platform.UIKit.setAccessibilityLabel

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun BackButton(enabled: Boolean, onClick: () -> Unit) {
    val back by rememberUpdatedState(onClick)
    val tint = MaterialTheme.colorScheme.onSurface
    UIKitView(
        modifier = Modifier.size(44.dp),
        properties = UIKitInteropProperties(
            interactionMode = UIKitInteropInteractionMode.NonCooperative,
            isNativeAccessibilityEnabled = true,
            placedAsOverlay = true,
        ),
        factory = {
            val major = UIDevice.currentDevice.systemVersion.substringBefore('.').toIntOrNull() ?: 0
            val config = if (major >= 26) {
                UIButtonConfiguration.glassButtonConfiguration()
            } else {
                UIButtonConfiguration.plainButtonConfiguration()
            }
            config.cornerStyle = UIButtonConfigurationCornerStyleCapsule
            config.contentInsets = NSDirectionalEdgeInsetsMake(0.0, 0.0, 0.0, 0.0)
            config.baseForegroundColor = tint.toUIColor()
            config.image = UIImage.systemImageNamed(
                "chevron.backward",
                withConfiguration = UIImageSymbolConfiguration.configurationWithPointSize(19.0, weight = UIImageSymbolWeightSemibold),
            )
            UIButton.buttonWithConfiguration(config, primaryAction = null).apply {
                setAccessibilityLabel("Назад")
                addAction(UIAction.actionWithHandler { back() }, UIControlEventTouchUpInside)
            }
        },
        update = { it.enabled = enabled },
    )
}
