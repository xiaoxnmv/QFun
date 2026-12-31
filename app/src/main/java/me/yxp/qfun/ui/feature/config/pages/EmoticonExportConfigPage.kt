package me.yxp.qfun.ui.feature.config.pages

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.yxp.qfun.conf.EmoticonExportConfig
import me.yxp.qfun.hook.file.EmoticonExport
import me.yxp.qfun.ui.designsystem.components.chrome.QFunLargeTitleHeader
import me.yxp.qfun.ui.designsystem.components.chrome.rememberCollapseProgress
import me.yxp.qfun.ui.designsystem.components.lists.ActionRow
import me.yxp.qfun.ui.designsystem.components.lists.CheckmarkIcon
import me.yxp.qfun.ui.designsystem.components.lists.QFunSection
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCard
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCompactButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCountPill
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSpinner
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTone
import me.yxp.qfun.ui.designsystem.components.templates.QFunLargeTitleScaffold
import me.yxp.qfun.ui.designsystem.theme.QFunHaptics
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.qfunSpatialPress

private const val EMOTICON_COLUMNS = 4

@Composable
fun EmoticonExportConfigPage(
    currentConfig: EmoticonExportConfig,
    onSave: (EmoticonExportConfig) -> Unit,
    onBack: () -> Unit
) {
    var selected by remember(currentConfig) { mutableStateOf(currentConfig.selected) }
    var emoticons by remember { mutableStateOf<List<Any>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var summary by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }

    val gridState = rememberLazyGridState()
    val collapseProgress = rememberCollapseProgress(gridState)
    val collapseProvider: () -> Float = remember(collapseProgress) { { collapseProgress.value } }

    LaunchedEffect(reloadKey) {
        loading = true
        val result = withContext(Dispatchers.IO) { EmoticonExport.loadEmoticons() }
        emoticons = result.items
        error = result.error
        summary = withContext(Dispatchers.IO) { EmoticonExport.summary(result.items) }
        loading = false
    }

    fun toggle(id: String) {
        val next = selected.toMutableSet()
        if (!next.remove(id)) next.add(id)
        selected = next
    }

    val colors = QFunTheme.colors

    QFunLargeTitleScaffold(
        title = "导出收藏表情",
        collapseProgressProvider = collapseProvider,
        showBackButton = true,
        onBackClick = onBack,
        topBarActions = {
            QFunCompactButton(
                text = "保存",
                onClick = { onSave(EmoticonExportConfig(selected)) },
                tone = QFunTone.Accent
            )
        }
    ) { contentPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(EMOTICON_COLUMNS),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(
                span = { GridItemSpan(maxLineSpan) },
                key = "emoticon_large_title",
                contentType = "large_title"
            ) {
                QFunLargeTitleHeader(
                    title = "导出收藏表情",
                    badgeText = if (loading) null else "${emoticons.size}",
                    collapseProgressProvider = collapseProvider
                )
            }

            item(
                span = { GridItemSpan(maxLineSpan) },
                key = "emoticon_actions",
                contentType = "actions_section"
            ) {
                QFunSection(
                    title = "导出",
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    ActionRow(
                        title = if (loading) "正在读取收藏表情…" else "一键下载全部（${emoticons.size} 个）",
                        description = "导出到 ${EmoticonExport.exportDir}",
                        enabled = !loading && emoticons.isNotEmpty(),
                        onClick = { EmoticonExport.export(emoticons) }
                    )
                    if (selected.isNotEmpty()) {
                        QFunDivider(startIndent = 16.dp)
                        ActionRow(
                            title = "下载选中的 ${selected.size} 个",
                            description = "只导出下方勾选的表情",
                            enabled = !loading && emoticons.isNotEmpty(),
                            onClick = {
                                EmoticonExport.export(emoticons.filter { EmoticonExport.idOf(it) in selected })
                            }
                        )
                    }
                    QFunDivider(startIndent = 16.dp)
                    ActionRow(
                        title = if (loading) "读取中…" else "刷新列表（${emoticons.size} 个）",
                        description = if (summary.isBlank()) "收藏夹变动后重新读取" else summary,
                        enabled = !loading,
                        onClick = { reloadKey++ }
                    )
                }
            }

            item(
                span = { GridItemSpan(maxLineSpan) },
                key = "emoticon_grid_header",
                contentType = "grid_header"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "收藏表情（点图选择）",
                        style = QFunTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        color = colors.textSecondary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selected.isNotEmpty()) {
                            QFunCompactButton(
                                text = "清空",
                                onClick = { selected = emptySet() },
                                tone = QFunTone.Neutral
                            )
                        }
                        QFunCountPill(
                            text = "${selected.size}",
                            active = selected.isNotEmpty()
                        )
                    }
                }
            }

            when {
                loading -> item(
                    span = { GridItemSpan(maxLineSpan) },
                    key = "emoticon_loading",
                    contentType = "loading_state"
                ) {
                    QFunCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QFunSpinner(size = 20.dp, strokeWidth = 2.4.dp)
                            Text(
                                text = "读取中…",
                                style = QFunTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                error != null -> item(
                    span = { GridItemSpan(maxLineSpan) },
                    key = "emoticon_error",
                    contentType = "status_message"
                ) {
                    StatusCardMessage("读取失败：$error")
                }

                emoticons.isEmpty() -> item(
                    span = { GridItemSpan(maxLineSpan) },
                    key = "emoticon_empty",
                    contentType = "status_message"
                ) {
                    StatusCardMessage("收藏夹里没有自定义表情")
                }

                else -> itemsIndexed(
                    items = emoticons,
                    key = { index, item -> "${EmoticonExport.idOf(item)}_$index" },
                    contentType = { _, _ -> "emoticon_cell" }
                ) { _, item ->
                    val id = EmoticonExport.idOf(item)
                    EmoticonCell(
                        item = item,
                        isSelected = id in selected,
                        onClick = { toggle(id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusCardMessage(text: String) {
    QFunCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = QFunTheme.typography.bodySmall,
            color = QFunTheme.colors.textSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        )
    }
}

@Composable
private fun EmoticonCell(
    item: Any,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val colors = QFunTheme.colors
    val shape = QFunTheme.shapes.scaled(12.dp)

    val bitmap by produceState<ImageBitmap?>(initialValue = null, item) {
        value = EmoticonExport.thumbnail(context, item)
    }

    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> colors.accent
            colors.isDark -> Color.White.copy(alpha = 0.14f)
            else -> Color.Black.copy(alpha = 0.08f)
        },
        animationSpec = QFunMotion.fastTween(),
        label = "emoticonCellBorder"
    )
    val bgColor = when {
        isSelected -> colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.12f)
        colors.isDark -> Color(0xFF1C1C1E)
        else -> Color.White
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .qfunSpatialPress(enabled = true, pressedScale = 0.94f, shape = shape)
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (isSelected) 1.8.dp else 0.6.dp,
                color = borderColor,
                shape = shape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    QFunHaptics.tick(haptic)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
                contentScale = ContentScale.Fit
            )
        } else {
            Text(
                text = "…",
                fontSize = 12.sp,
                color = colors.textSecondary
            )
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center
            ) {
                CheckmarkIcon(tint = Color.White, modifier = Modifier.size(11.dp))
            }
        }
    }
}
