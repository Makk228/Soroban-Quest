@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.sorobanquest.mobile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.ComposeUIView
import com.mohamedrejeb.calf.ui.utils.toUIColor
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.UIKit.UIAction
import platform.UIKit.UIControlEventValueChanged
import platform.UIKit.UIRefreshControl
import platform.UIKit.UIScrollView
import platform.UIKit.UIScrollViewContentInsetAdjustmentBehavior
import platform.UIKit.UIScrollViewKeyboardDismissMode
import platform.UIKit.UIView
import kotlin.math.roundToInt

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun RefreshablePage(model: QuestController, modifier: Modifier, content: @Composable () -> Unit) {
    val currentContent by rememberUpdatedState(content)
    val colors = MaterialTheme.colorScheme
    UIKitView(
        modifier = modifier,
        properties = UIKitInteropProperties(
            interactionMode = UIKitInteropInteractionMode.NonCooperative,
            isNativeAccessibilityEnabled = true,
        ),
        factory = {
            PageScrollView {
                MaterialTheme(colorScheme = colors) {
                    CompositionLocalProvider(LocalContentColor provides colors.onBackground) {
                        currentContent()
                    }
                }
            }.apply {
                backgroundColor = colors.background.toUIColor()
                alwaysBounceVertical = true
                contentInsetAdjustmentBehavior =
                    UIScrollViewContentInsetAdjustmentBehavior.UIScrollViewContentInsetAdjustmentNever
                keyboardDismissMode = UIScrollViewKeyboardDismissMode.UIScrollViewKeyboardDismissModeOnDrag
                refreshControl = UIRefreshControl().apply {
                    addAction(UIAction.actionWithHandler { model.refresh() }, UIControlEventValueChanged)
                }
            }
        },
        update = { scroll ->
            scroll.showTab(model.tab)
            scroll.refreshControl?.apply {
                enabled = model.canRefresh || model.refreshing
                if (model.refreshing && !refreshing) beginRefreshing()
                if (!model.refreshing && refreshing) endRefreshing()
            }
        },
        onRelease = PageScrollView::dispose,
    )
}

/**
 * The scroll view owns the gesture, bounce and refresh threshold. Keep the Metal surface
 * bounded even for a 50-answer review, which can exceed the GPU's maximum texture height.
 */
@OptIn(ExperimentalComposeUiApi::class)
private class PageScrollView(
    content: @Composable () -> Unit,
) : UIScrollView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) {
    private var pageHeight = 0.0
    private var visibleTab: Tab? = null
    private var start by mutableDoubleStateOf(0.0)
    private var page: UIView? = ComposeUIView(configure = { opaque = false }) {
        val scale = LocalDensity.current.density
        Box(
            // This hosted Compose view has its own focus manager.
            Modifier.fillMaxSize().dismissKeyboardOnBackgroundTap()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .offset { IntOffset(0, -(start * scale).roundToInt()) }
                .onSizeChanged {
                    pageHeight = it.height.toDouble() / scale
                    setNeedsLayout()
                },
        ) { content() }
    }.also { addSubview(it) }

    fun showTab(tab: Tab) {
        if (visibleTab == tab) return
        visibleTab = tab
        start = 0.0
        setContentOffset(CGPointMake(0.0, 0.0), animated = false)
    }

    fun dispose() {
        refreshControl?.endRefreshing()
        refreshControl = null
        // The hosted composition captures this scroll view to report its measured height.
        page?.removeFromSuperview()
        page = null
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        val width = bounds.useContents { size.width }
        val height = bounds.useContents { size.height }
        if (height <= 0.0 || width <= 0.0) return
        if (contentSize.useContents { this.width != width || this.height != pageHeight }) {
            setContentSize(CGSizeMake(width, pageHeight))
        }

        // A fixed two-screen surface avoids reallocating Metal textures on every tab change.
        val extent = height * 2
        val top = contentOffset.useContents { y }
        if (top < start || top + height > start + extent || start + extent > pageHeight) {
            start = (top - height / 2).coerceIn(0.0, maxOf(0.0, pageHeight - extent))
        }
        page?.setFrame(CGRectMake(0.0, start, width, extent))
    }
}
