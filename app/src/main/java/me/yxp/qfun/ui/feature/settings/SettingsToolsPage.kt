package me.yxp.qfun.ui.feature.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.yxp.qfun.R
import me.yxp.qfun.ui.designsystem.components.chrome.QFunLargeTitleHeader
import me.yxp.qfun.ui.designsystem.components.chrome.rememberCollapseProgress
import me.yxp.qfun.ui.designsystem.components.lists.ActionRow
import me.yxp.qfun.ui.designsystem.components.lists.QFunAppearanceSection
import me.yxp.qfun.ui.designsystem.components.lists.QFunSection
import me.yxp.qfun.ui.designsystem.components.primitives.QFunBadgeGlyph
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCard
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDrawableBadge
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSquircleBadge
import me.yxp.qfun.ui.designsystem.components.templates.QFunLargeTitleScaffold
import me.yxp.qfun.ui.designsystem.theme.QFunTheme

/**
 * Secondary iOS tools & preferences screen with 3-column quick-action cards,
 * appearance gallery, and Inset Grouped about section.
 */
@Composable
fun SettingsToolsPage(
    themeMode: Int,
    versionInfo: String,
    onThemeModeSelect: (Int) -> Unit,
    backgroundMode: Int,
    customBgPreview: ImageBitmap?,
    onBackgroundModeSelect: (Int) -> Unit,
    onPickCustomBackground: () -> Unit,
    onOpenUiTuning: () -> Unit,
    onImportConfig: () -> Unit,
    onExportConfig: () -> Unit,
    onDexRefind: () -> Unit,
    onUpdateLogClick: () -> Unit,
    onGithubClick: () -> Unit,
    onTelegramClick: () -> Unit,
    onGroupClick: () -> Unit,
    onDonateClick: () -> Unit,
    onBack: () -> Unit,
    overlays: @Composable () -> Unit
) {
    val listState = rememberLazyListState()
    val collapseProgress = rememberCollapseProgress(listState)
    val collapseProvider: () -> Float = remember(collapseProgress) { { collapseProgress.value } }

    QFunLargeTitleScaffold(
        title = "工具与偏好",
        collapseProgressProvider = collapseProvider,
        showBackButton = true,
        onBackClick = onBack,
        overlays = { overlays() }
    ) { contentPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "tools_title", contentType = "large_title") {
                QFunLargeTitleHeader(
                    title = "工具与偏好",
                    collapseProgressProvider = collapseProvider
                )
            }

            item(key = "tools_quick_grid", contentType = "quick_grid") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToolQuickBentoTile(
                        title = "导出配置",
                        iconRes = R.drawable.ic_file_export,
                        onClick = onExportConfig,
                        modifier = Modifier.weight(1f)
                    )
                    ToolQuickBentoTile(
                        title = "导入配置",
                        iconRes = R.drawable.ic_file_import,
                        onClick = onImportConfig,
                        modifier = Modifier.weight(1f)
                    )
                    ToolQuickBentoTile(
                        title = "重建 Dex",
                        iconRes = R.drawable.ic_dex_refresh,
                        onClick = onDexRefind,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "tools_appearance", contentType = "appearance_section") {
                QFunAppearanceSection(
                    themeMode = themeMode,
                    autoThemeLabel = "跟随宿主",
                    onThemeModeSelect = onThemeModeSelect,
                    backgroundMode = backgroundMode,
                    customBgPreview = customBgPreview,
                    onBackgroundModeSelect = onBackgroundModeSelect,
                    onPickCustomBackground = onPickCustomBackground,
                    onOpenUiTuning = onOpenUiTuning
                )
            }

            item(key = "tools_about", contentType = "grouped_section") {
                QFunSection(
                    title = "关于",
                    footer = versionInfo
                ) {
                    ActionRow(
                        title = "更新日志",
                        leadingContent = { QFunSquircleBadge(QFunBadgeGlyph.Log) },
                        onClick = onUpdateLogClick
                    )
                    QFunDivider(startIndent = 60.dp)
                    ActionRow(
                        title = "GitHub 仓库",
                        leadingContent = { QFunDrawableBadge(R.drawable.ic_logo_github) },
                        onClick = onGithubClick
                    )
                    QFunDivider(startIndent = 60.dp)
                    ActionRow(
                        title = "Telegram 频道",
                        leadingContent = { QFunDrawableBadge(R.drawable.ic_logo_telegram) },
                        onClick = onTelegramClick
                    )
                    QFunDivider(startIndent = 60.dp)
                    ActionRow(
                        title = "QQ 交流群",
                        leadingContent = { QFunDrawableBadge(R.drawable.ic_logo_qq) },
                        onClick = onGroupClick
                    )
                    QFunDivider(startIndent = 60.dp)
                    ActionRow(
                        title = "支持作者",
                        leadingContent = { QFunSquircleBadge(QFunBadgeGlyph.Heart) },
                        onClick = onDonateClick
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolQuickBentoTile(
    title: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    QFunCard(
        modifier = modifier.height(86.dp),
        shape = QFunTheme.shapes.card,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            QFunDrawableBadge(iconRes = iconRes, size = 32.dp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = QFunTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = QFunTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
