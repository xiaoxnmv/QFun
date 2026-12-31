package me.yxp.qfun.ui.feature.plugin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import me.yxp.qfun.R
import me.yxp.qfun.ui.designsystem.components.chrome.QFunEmptyState
import me.yxp.qfun.ui.designsystem.components.chrome.QFunLargeTitleHeader
import me.yxp.qfun.ui.designsystem.components.chrome.QFunPullRefreshBox
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCard
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCompactButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSegmentedControl
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSwitch
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTone
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.utils.ui.HighlightUtils

private val LOCAL_FILTER_LABELS = LocalPluginFilter.entries.map { it.label }

@Composable
internal fun LocalPluginTab(
    plugins: List<LocalPluginUi>,
    isRefreshing: Boolean,
    searchQuery: String,
    selectedFilter: LocalPluginFilter,
    onFilterChange: (LocalPluginFilter) -> Unit,
    collapseProgressProvider: () -> Float,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onRunToggle: (String, Boolean) -> Unit,
    onAutoLoadToggle: (String, Boolean) -> Unit,
    onUpdate: (String) -> Unit,
    onDelete: (String) -> Unit,
    onReload: (String) -> Unit,
    onUpload: (String) -> Unit,
    onRefresh: () -> Unit
) {
    val colors = QFunTheme.colors
    val runningCount = remember(plugins) { plugins.count { it.isRunning } }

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
            item(key = "local_title", contentType = "large_title") {
                QFunLargeTitleHeader(
                    title = "本地脚本",
                    badgeText = if (plugins.isNotEmpty()) "$runningCount/${plugins.size}" else null,
                    collapseProgressProvider = collapseProgressProvider
                )
            }

            item(key = "local_filter", contentType = "filter_bar") {
                QFunSegmentedControl(
                    options = LOCAL_FILTER_LABELS,
                    selectedIndex = selectedFilter.ordinal,
                    onSelected = { idx -> onFilterChange(LocalPluginFilter.entries[idx]) }
                )
            }

            if (plugins.isEmpty()) {
                item(key = "local_empty", contentType = "empty_state") {
                    QFunEmptyState(
                        message = when {
                            searchQuery.isNotEmpty() -> "未找到匹配的本地脚本"
                            selectedFilter == LocalPluginFilter.Running -> "暂无运行中的脚本"
                            selectedFilter == LocalPluginFilter.Updatable -> "暂无可更新脚本"
                            else -> "暂无本地脚本"
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                    )
                }
            } else {
                items(
                    items = plugins,
                    key = { it.id },
                    contentType = { "local_plugin_card" }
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

                    LocalPluginCard(
                        plugin = plugin,
                        highlightedName = hName,
                        highlightedAuthor = hAuthor,
                        highlightedDesc = hDesc,
                        onRunToggle = { onRunToggle(plugin.id, it) },
                        onAutoLoadToggle = { onAutoLoadToggle(plugin.id, it) },
                        onUpdate = { onUpdate(plugin.id) },
                        onDelete = { onDelete(plugin.id) },
                        onReload = { onReload(plugin.id) },
                        onUpload = { onUpload(plugin.id) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

@Composable
fun LocalPluginCard(
    plugin: LocalPluginUi,
    highlightedName: AnnotatedString,
    highlightedAuthor: AnnotatedString,
    highlightedDesc: AnnotatedString,
    onRunToggle: (Boolean) -> Unit,
    onAutoLoadToggle: (Boolean) -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit,
    onReload: () -> Unit,
    onUpload: () -> Unit,
    modifier: Modifier = Modifier,
    initialExpanded: Boolean = false
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    var isExpanded by remember { mutableStateOf(initialExpanded) }
    val chevronAngle by animateFloatAsState(
        targetValue = if (isExpanded) 90f else 0f,
        animationSpec = QFunMotion.fastTween(),
        label = "localPluginChevron"
    )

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
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (plugin.isRunning) colors.success else colors.textTertiary.copy(alpha = 0.65f)
                                )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (plugin.isRunning) "运行中" else "未运行",
                            style = typography.bodySmall,
                            color = if (plugin.isRunning) {
                                if (colors.isDark) Color(0xFF4CE074) else Color(0xFF1F8F3D)
                            } else {
                                colors.textSecondary
                            }
                        )
                        Text(
                            text = " · v${plugin.version}",
                            style = typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary
                        )
                        if (plugin.hasUpdate) {
                            Text(
                                text = " · 可更新",
                                style = typography.labelSmall,
                                color = colors.accentContent
                            )
                        }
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
                QFunSwitch(
                    checked = plugin.isRunning,
                    onCheckedChange = onRunToggle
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

                    Text(text = highlightedAuthor, style = typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = highlightedDesc,
                        style = typography.bodyMedium,
                        color = colors.textSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "启动时自动加载",
                            style = typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        QFunSwitch(
                            checked = plugin.isAutoLoad,
                            onCheckedChange = onAutoLoadToggle
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        if (plugin.hasUpdate) {
                            QFunCompactButton("更新", onUpdate, tone = QFunTone.Success)
                        }
                        QFunCompactButton("删除", onDelete, tone = QFunTone.Danger)
                        QFunCompactButton("重载", onReload, tone = QFunTone.Accent)
                        QFunCompactButton("上传", onUpload, tone = QFunTone.Success)
                    }
                }
            }
        }
    }
}
