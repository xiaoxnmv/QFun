package me.yxp.qfun.ui.feature.plugin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import me.yxp.qfun.R
import me.yxp.qfun.ui.designsystem.components.chrome.QFunEmptyState
import me.yxp.qfun.ui.designsystem.components.chrome.QFunLargeTitleHeader
import me.yxp.qfun.ui.designsystem.components.chrome.QFunLoadingState
import me.yxp.qfun.ui.designsystem.components.chrome.QFunPullRefreshBox
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCard
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCompactButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTone
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.utils.ui.HighlightUtils

@Composable
internal fun OnlinePluginTab(
    uiState: OnlinePluginListState,
    isRefreshing: Boolean,
    searchQuery: String,
    collapseProgressProvider: () -> Float,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onDownload: (String) -> Unit,
    onRefresh: () -> Unit
) {
    val colors = QFunTheme.colors

    QFunPullRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        indicatorTopOffset = contentPadding.calculateTopPadding()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "online_title", contentType = "large_title") {
                val countBadge = (uiState as? OnlinePluginListState.Success)
                    ?.items?.size?.takeIf { it > 0 }?.toString()
                QFunLargeTitleHeader(
                    title = "在线脚本",
                    badgeText = countBadge,
                    collapseProgressProvider = collapseProgressProvider
                )
            }

            when (uiState) {
                is OnlinePluginListState.Loading -> {
                    item(key = "online_loading", contentType = "loading_state") {
                        QFunLoadingState(
                            message = "正在获取在线脚本...",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        )
                    }
                }

                is OnlinePluginListState.Error -> {
                    item(key = "online_error", contentType = "error_state") {
                        QFunEmptyState(
                            message = "获取失败: ${uiState.message}",
                            actionLabel = "重试",
                            onAction = onRefresh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        )
                    }
                }

                is OnlinePluginListState.Success -> {
                    val plugins = uiState.items
                    if (plugins.isEmpty()) {
                        item(key = "online_empty", contentType = "empty_state") {
                            QFunEmptyState(
                                message = if (searchQuery.isEmpty()) "暂无在线脚本" else "未找到相关脚本",
                                actionLabel = if (searchQuery.isEmpty()) "刷新" else null,
                                onAction = if (searchQuery.isEmpty()) onRefresh else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                            )
                        }
                    } else {
                        items(
                            items = plugins,
                            key = { "online_${it.id}" },
                            contentType = { "online_plugin_card" }
                        ) { plugin ->
                            val hName = remember(plugin.name, searchQuery, colors.accent, colors.textPrimary) {
                                HighlightUtils.highlightText(plugin.name, searchQuery, colors.accent, colors.textPrimary)
                            }
                            val hAuthor = remember(plugin.author, searchQuery, colors.accent, colors.textSecondary) {
                                HighlightUtils.highlightText("作者: ${plugin.author}", searchQuery, colors.accent, colors.textSecondary)
                            }
                            val desc = plugin.description.ifEmpty { "暂无描述" }
                            val hDesc = remember(desc, searchQuery, colors.accent, colors.textSecondary) {
                                HighlightUtils.highlightText(desc, searchQuery, colors.accent, colors.textSecondary)
                            }

                            OnlinePluginCard(
                                plugin = plugin,
                                highlightedName = hName,
                                highlightedAuthor = hAuthor,
                                highlightedDesc = hDesc,
                                onDownload = { onDownload(plugin.id) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OnlinePluginCard(
    plugin: OnlinePluginUi,
    highlightedName: AnnotatedString,
    highlightedAuthor: AnnotatedString,
    highlightedDesc: AnnotatedString,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    initialExpanded: Boolean = false
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    var isExpanded by remember { mutableStateOf(initialExpanded) }
    val chevronAngle by animateFloatAsState(
        targetValue = if (isExpanded) 90f else 0f,
        animationSpec = QFunMotion.fastTween(),
        label = "onlinePluginChevron"
    )

    val (label, tone, clickable) = when (plugin.installState) {
        PluginInstallState.Install -> Triple("获取", QFunTone.Accent, true)
        PluginInstallState.Update -> Triple("更新", QFunTone.Success, true)
        PluginInstallState.Installed -> Triple("已安装", QFunTone.Neutral, false)
        PluginInstallState.Downloading -> Triple("下载中", QFunTone.Accent, false)
    }

    QFunCard(
        modifier = modifier.fillMaxWidth(),
        shape = QFunTheme.shapes.cardLarge,
        onClick = { isExpanded = !isExpanded }
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = highlightedName,
                        style = typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "v${plugin.version} · ${plugin.downloads} 次下载",
                            style = typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = colors.textTertiary,
                            modifier = Modifier
                                .size(11.dp)
                                .rotate(chevronAngle)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                QFunCompactButton(
                    text = label,
                    onClick = if (clickable) onDownload else null,
                    tone = tone,
                    enabled = clickable
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 440f)
                ) + fadeIn(QFunMotion.standardTween()),
                exit = shrinkVertically(QFunMotion.fastTween()) + fadeOut(QFunMotion.fastTween())
            ) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    QFunDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = highlightedAuthor,
                            style = typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = plugin.uploadTime,
                            style = typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = highlightedDesc,
                        style = typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}
