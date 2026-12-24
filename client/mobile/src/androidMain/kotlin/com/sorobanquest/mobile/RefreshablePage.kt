package com.sorobanquest.mobile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun RefreshablePage(model: QuestController, modifier: Modifier, content: @Composable () -> Unit) {
    PullToRefreshBox(
        isRefreshing = model.refreshing,
        onRefresh = model::refresh,
        enabled = model.canRefresh,
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { content() }
    }
}
