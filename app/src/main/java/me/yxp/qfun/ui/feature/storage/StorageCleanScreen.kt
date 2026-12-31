package me.yxp.qfun.ui.feature.storage

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import me.yxp.qfun.ui.designsystem.components.chrome.QFunEmptyState
import me.yxp.qfun.ui.designsystem.components.chrome.QFunLargeTitleHeader
import me.yxp.qfun.ui.designsystem.components.chrome.rememberCollapseProgress
import me.yxp.qfun.ui.designsystem.components.lists.CheckmarkIcon
import me.yxp.qfun.ui.designsystem.components.lists.QFunSectionHeader
import me.yxp.qfun.ui.designsystem.components.lists.iosGroupedItems
import me.yxp.qfun.ui.designsystem.components.overlay.QFunConfirmDialog
import me.yxp.qfun.ui.designsystem.components.primitives.QFunButtonStyle
import me.yxp.qfun.ui.designsystem.components.primitives.QFunChip
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCompactButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSpinner
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSquircleBadge
import me.yxp.qfun.ui.designsystem.components.primitives.QFunStatusCard
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTone
import me.yxp.qfun.ui.designsystem.components.templates.QFunLargeTitleScaffold
import me.yxp.qfun.ui.designsystem.glass.GlassTier
import me.yxp.qfun.ui.designsystem.glass.QFunGlassSurface
import me.yxp.qfun.ui.designsystem.theme.QFunHaptics
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.qfunRowGleam
import me.yxp.qfun.utils.ui.HighlightUtils

@Composable
fun StorageCleanScreen(
    viewModel: StorageCleanViewModel,
    onBackClick: () -> Unit
) {
    val listState = rememberLazyListState()
    val collapseProgress = rememberCollapseProgress(listState)
    val collapseProvider: () -> Float = remember(collapseProgress) { { collapseProgress.value } }
    val haptic = LocalHapticFeedback.current
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }

    val handleBack: () -> Unit = remember(viewModel, onBackClick) {
        {
            when {
                viewModel.confirmAction != null -> viewModel.dismissConfirm()
                viewModel.isMultiSelectMode -> viewModel.exitMultiSelectMode()
                isSearchExpanded || viewModel.searchQuery.isNotEmpty() -> {
                    isSearchExpanded = false
                    viewModel.searchQuery = ""
                }
                else -> onBackClick()
            }
        }
    }

    BackHandler(onBack = handleBack)

    val onToggleSelect = remember(viewModel, haptic) {
        { name: String ->
            QFunHaptics.tick(haptic)
            viewModel.toggleSelect(name)
        }
    }
    val onSingleClean = remember(viewModel) {
        { name: String -> viewModel.requestSingleClean(name) }
    }

    QFunLargeTitleScaffold(
        title = "存储空间",
        collapseProgressProvider = collapseProvider,
        showBackButton = true,
        onBackClick = handleBack,
        searchQuery = viewModel.searchQuery,
        onSearchQueryChange = { viewModel.searchQuery = it },
        isSearchExpanded = isSearchExpanded,
        onSearchExpandedChange = { isSearchExpanded = it },
        searchHint = "搜索缓存目录...",
        topBarActions = {
            QFunCompactButton(
                text = if (viewModel.isMultiSelectMode) "完成" else "多选",
                onClick = {
                    QFunHaptics.tick(haptic)
                    viewModel.toggleMultiSelectMode()
                },
                tone = if (viewModel.isMultiSelectMode) QFunTone.Accent else QFunTone.Neutral
            )
        },
        floatingBottomContent = if (viewModel.isMultiSelectMode) {
            {
                AnimatedVisibility(
                    visible = viewModel.isMultiSelectMode,
                    enter = slideInVertically(QFunMotion.emphasizedTween()) { it } + fadeIn(),
                    exit = slideOutVertically(QFunMotion.standardTween()) { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    BatchCleanBar(
                        selectedCount = viewModel.selectedNames.size,
                        selectedSizeText = viewModel.formatSize(viewModel.selectedBytes),
                        isCleaning = viewModel.isBatchCleaning,
                        onSelectAllNonEmpty = viewModel::selectAllNonEmpty,
                        onCleanSelected = viewModel::requestBatchClean
                    )
                }
            }
        } else {
            null
        },
        overlays = {
            when (val action = viewModel.confirmAction) {
                is StorageConfirmAction.Single -> {
                    QFunConfirmDialog(
                        visible = true,
                        title = "确认清理",
                        message = "确定清理「${action.name}」？清理后相关缓存数据将丢失。",
                        confirmText = "清理",
                        dismissText = "取消",
                        confirmStyle = QFunButtonStyle.Danger,
                        onDismiss = viewModel::dismissConfirm,
                        onConfirm = viewModel::executeConfirmedClean
                    )
                }

                is StorageConfirmAction.Batch -> {
                    QFunConfirmDialog(
                        visible = true,
                        title = "批量清理 ${action.names.size} 项",
                        message = "预计释放 ${viewModel.formatSize(action.estimatedBytes)}，清理后相关缓存数据将丢失。",
                        confirmText = "开始清理",
                        dismissText = "取消",
                        confirmStyle = QFunButtonStyle.Danger,
                        onDismiss = viewModel::dismissConfirm,
                        onConfirm = viewModel::executeConfirmedClean
                    )
                }

                null -> Unit
            }
        }
    ) { contentPadding ->
        val groups = viewModel.groupedEntries
        val busy = viewModel.cleaningItem != null || viewModel.isBatchCleaning

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding
        ) {
            item(key = "storage_title", contentType = "large_title") {
                QFunLargeTitleHeader(
                    title = "存储空间",
                    collapseProgressProvider = collapseProvider
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            item(key = "storage_summary_card", contentType = "overview_card") {
                IosStorageOverviewCard(
                    totalSizeText = viewModel.formatSize(viewModel.totalScannedBytes),
                    totalBytes = viewModel.totalScannedBytes,
                    summaries = viewModel.categorySummaries,
                    scannedCount = viewModel.scannedCount,
                    totalCount = viewModel.totalItemCount
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            item(key = "storage_controls", contentType = "filter_row") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QFunChip(
                        text = "按大小排序",
                        selected = viewModel.sortBySize
                    ) {
                        QFunHaptics.tick(haptic)
                        viewModel.sortBySize = !viewModel.sortBySize
                    }
                    QFunChip(
                        text = "隐藏空项",
                        selected = viewModel.hideEmpty
                    ) {
                        QFunHaptics.tick(haptic)
                        viewModel.hideEmpty = !viewModel.hideEmpty
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (groups.isEmpty()) {
                item(key = "storage_empty", contentType = "empty_state") {
                    QFunEmptyState(
                        message = if (viewModel.searchQuery.isNotEmpty()) {
                            "未找到匹配缓存目录"
                        } else {
                            "当前筛选条件下无缓存项"
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    )
                }
            } else {
                groups.forEachIndexed { groupIndex, (category, items) ->
                    item(key = "hdr_${category.name}", contentType = "section_header") {
                        if (groupIndex > 0) Spacer(modifier = Modifier.height(18.dp))
                        QFunSectionHeader(title = category.title)
                    }
                    iosGroupedItems(
                        items = items,
                        key = { _, entry -> "entry_${entry.name}" },
                        contentType = "storage_row",
                        dividerStartIndent = 60.dp
                    ) { _, entry, _ ->
                        val sizeBytes = viewModel.sizeMap[entry.name]
                        StorageEntryRow(
                            entry = entry,
                            sizeBytes = sizeBytes,
                            formattedSize = sizeBytes?.let(viewModel::formatSize),
                            searchQuery = viewModel.searchQuery,
                            isMultiSelect = viewModel.isMultiSelectMode,
                            isSelected = entry.name in viewModel.selectedNames,
                            isCleaning = viewModel.cleaningItem == entry.name,
                            busy = busy,
                            onToggleSelect = { onToggleSelect(entry.name) },
                            onCleanClick = { onSingleClean(entry.name) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IosStorageOverviewCard(
    totalSizeText: String,
    totalBytes: Long,
    summaries: List<StorageCategorySummary>,
    scannedCount: Int,
    totalCount: Int
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val isScanning = scannedCount < totalCount

    QFunStatusCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = totalSizeText,
                        style = typography.displayLarge,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isScanning) "已扫描 $scannedCount / $totalCount 项" else "共 $totalCount 个缓存目录",
                        style = typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                if (isScanning) {
                    QFunSpinner(size = 22.dp, strokeWidth = 2.4.dp, color = colors.textSecondary)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Authentic iOS proportional storage bar (no per-frame animation churn while scanning)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(QFunTheme.shapes.pill)
                    .background(colors.surfaceSubtle),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp)
            ) {
                if (totalBytes > 0L) {
                    summaries.forEach { summary ->
                        if (summary.bytes > 0L) {
                            val fraction = (summary.bytes.toFloat() / totalBytes.toFloat())
                                .coerceAtLeast(0.025f)
                            Box(
                                modifier = Modifier
                                    .weight(fraction)
                                    .fillMaxHeight()
                                    .background(summary.category.barColor)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                summaries.forEach { summary ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(summary.category.barColor)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = summary.category.title,
                            style = typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageEntryRow(
    entry: StorageCleanEntry,
    sizeBytes: Long?,
    formattedSize: String?,
    searchQuery: String,
    isMultiSelect: Boolean,
    isSelected: Boolean,
    isCleaning: Boolean,
    busy: Boolean,
    onToggleSelect: () -> Unit,
    onCleanClick: () -> Unit
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val highlightedName = remember(entry.name, searchQuery, colors.accent, colors.textPrimary) {
        HighlightUtils.highlightText(
            text = entry.name,
            query = searchQuery,
            highlightColor = colors.accent,
            baseColor = colors.textPrimary
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isMultiSelect) {
                    Modifier
                        .qfunRowGleam()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleSelect
                        )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QFunSquircleBadge(glyph = entry.category.glyph, size = 30.dp)
        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(text = highlightedName, style = typography.titleSmall)
            Spacer(modifier = Modifier.height(2.dp))
            if (formattedSize == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QFunSpinner(size = 11.dp, strokeWidth = 1.6.dp, color = colors.textTertiary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "计算中...",
                        style = typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            } else {
                Text(
                    text = formattedSize,
                    style = typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = if ((sizeBytes ?: 0L) > 50L * 1024 * 1024) colors.warning else colors.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        if (isMultiSelect) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) colors.accent else Color.Transparent)
                    .border(
                        width = 1.4.dp,
                        color = if (isSelected) colors.accent else colors.textTertiary.copy(alpha = 0.55f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    CheckmarkIcon(tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        } else {
            QFunCompactButton(
                text = if (isCleaning) "清理中" else "清理",
                onClick = onCleanClick,
                tone = if ((sizeBytes ?: 0L) > 0L) QFunTone.Success else QFunTone.Neutral,
                enabled = !busy
            )
        }
    }
}

@Composable
private fun BatchCleanBar(
    selectedCount: Int,
    selectedSizeText: String,
    isCleaning: Boolean,
    onSelectAllNonEmpty: () -> Unit,
    onCleanSelected: () -> Unit
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography

    QFunGlassSurface(
        tier = GlassTier.FloatingBar,
        shape = QFunTheme.shapes.cardLarge,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "已选 $selectedCount 项",
                    style = typography.titleSmall,
                    color = colors.textPrimary
                )
                Text(
                    text = selectedSizeText,
                    style = typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QFunCompactButton(
                    text = "选非空",
                    onClick = onSelectAllNonEmpty,
                    tone = QFunTone.Neutral,
                    enabled = !isCleaning
                )
                QFunCompactButton(
                    text = if (isCleaning) "清理中..." else "清理所选",
                    onClick = onCleanSelected,
                    tone = QFunTone.Danger,
                    enabled = selectedCount > 0 && !isCleaning
                )
            }
        }
    }
}
