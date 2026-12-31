package me.yxp.qfun.ui.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import me.yxp.qfun.R
import me.yxp.qfun.ui.designsystem.components.chrome.QFunLargeTitleHeader
import me.yxp.qfun.ui.designsystem.components.chrome.rememberCollapseProgress
import me.yxp.qfun.ui.designsystem.components.lists.ActionRow
import me.yxp.qfun.ui.designsystem.components.lists.QFunAppearanceSection
import me.yxp.qfun.ui.designsystem.components.lists.QFunSection
import me.yxp.qfun.ui.designsystem.components.lists.SwitchRow
import me.yxp.qfun.ui.designsystem.components.overlay.QFunConfirmDialog
import me.yxp.qfun.ui.designsystem.components.primitives.QFunBadgeGlyph
import me.yxp.qfun.ui.designsystem.components.primitives.QFunButtonStyle
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDrawableBadge
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSquircleBadge
import me.yxp.qfun.ui.designsystem.components.primitives.QFunStatusCard
import me.yxp.qfun.ui.designsystem.components.templates.QFunLargeTitleScaffold
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.UiStyleConfig
import me.yxp.qfun.ui.feature.appearance.UiTuningPage
import me.yxp.qfun.ui.navigation.QFunNavHost
import me.yxp.qfun.ui.navigation.rememberQFunNavigator

private sealed interface HomeRoute {
    data object Main : HomeRoute
    data object UiTuning : HomeRoute
}

@Composable
fun HomeScreen(
    versionName: String,
    versionCode: Int,
    isActivated: Boolean,
    frameworkInfo: String,
    isIconVisible: Boolean,
    showHideConfirm: Boolean,
    themeMode: Int,
    onThemeModeSelect: (Int) -> Unit,
    backgroundMode: Int,
    customBgPreview: ImageBitmap?,
    onBackgroundModeSelect: (Int) -> Unit,
    onPickCustomBackground: () -> Unit,
    styleConfig: UiStyleConfig,
    onStyleConfigChange: (UiStyleConfig) -> Unit,
    onToggleIconClick: () -> Unit,
    onDismissHideConfirm: () -> Unit,
    onConfirmHideIcon: () -> Unit,
    onTelegramClick: () -> Unit,
    onGithubClick: () -> Unit,
    onQQGroupClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val navigator = rememberQFunNavigator<HomeRoute>(HomeRoute.Main)
    val openUiTuning = remember(navigator) { { navigator.navigate(HomeRoute.UiTuning) } }
    val popRoute = remember(navigator) { { navigator.pop(); Unit } }

    QFunNavHost(
        navigator = navigator,
        modifier = modifier.fillMaxSize()
    ) { route ->
        when (route) {
            HomeRoute.UiTuning -> {
                UiTuningPage(
                    styleConfig = styleConfig,
                    onStyleConfigChange = onStyleConfigChange,
                    onBack = popRoute
                )
            }

            HomeRoute.Main -> {
                val listState = rememberLazyListState()
                val collapseProgress = rememberCollapseProgress(listState)
                val collapseProvider: () -> Float = remember(collapseProgress) {
                    { collapseProgress.value }
                }

                QFunLargeTitleScaffold(
                    title = "QFun",
                    collapseProgressProvider = collapseProvider,
                    overlays = {
                        QFunConfirmDialog(
                            visible = showHideConfirm,
                            title = "隐藏桌面图标",
                            message = "隐藏后需通过模块管理器进入本页面，应用将重启以刷新状态。",
                            confirmText = "隐藏",
                            dismissText = "取消",
                            confirmStyle = QFunButtonStyle.Danger,
                            onDismiss = onDismissHideConfirm,
                            onConfirm = onConfirmHideIcon
                        )
                    }
                ) { contentPadding ->
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = contentPadding,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        item(key = "home_title", contentType = "large_title") {
                            QFunLargeTitleHeader(
                                title = "QFun",
                                subtitle = "v$versionName ($versionCode)",
                                collapseProgressProvider = collapseProvider
                            )
                        }

                        item(key = "home_status", contentType = "hero_status") {
                            ActivationHeroCard(
                                isActivated = isActivated,
                                frameworkInfo = frameworkInfo
                            )
                        }

                        item(key = "home_appearance", contentType = "appearance_section") {
                            QFunAppearanceSection(
                                themeMode = themeMode,
                                autoThemeLabel = "跟随系统",
                                onThemeModeSelect = onThemeModeSelect,
                                backgroundMode = backgroundMode,
                                customBgPreview = customBgPreview,
                                onBackgroundModeSelect = onBackgroundModeSelect,
                                onPickCustomBackground = onPickCustomBackground,
                                sectionTitle = "偏好设置",
                                onOpenUiTuning = openUiTuning,
                                extraTopContent = {
                                    SwitchRow(
                                        title = "显示桌面图标",
                                        description = if (isIconVisible) "已显示在系统桌面" else "已隐藏，可通过模块管理器打开",
                                        checked = isIconVisible,
                                        leadingContent = { QFunSquircleBadge(QFunBadgeGlyph.LauncherIcon) },
                                        onCheckedChange = { onToggleIconClick() }
                                    )
                                    QFunDivider(startIndent = 60.dp)
                                }
                            )
                        }

                        item(key = "home_community", contentType = "grouped_section") {
                            QFunSection(title = "社区与仓库") {
                                ActionRow(
                                    title = "Telegram 频道",
                                    leadingContent = { QFunDrawableBadge(R.drawable.ic_logo_telegram) },
                                    onClick = onTelegramClick
                                )
                                QFunDivider(startIndent = 60.dp)
                                ActionRow(
                                    title = "GitHub 仓库",
                                    leadingContent = { QFunDrawableBadge(R.drawable.ic_logo_github) },
                                    onClick = onGithubClick
                                )
                                QFunDivider(startIndent = 60.dp)
                                ActionRow(
                                    title = "QQ 交流群",
                                    leadingContent = { QFunDrawableBadge(R.drawable.ic_logo_qq) },
                                    onClick = onQQGroupClick
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivationHeroCard(
    isActivated: Boolean,
    frameworkInfo: String
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val statusColor = if (isActivated) colors.success else colors.danger

    QFunStatusCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = if (colors.isDark) 0.18f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(
                        if (isActivated) R.drawable.ic_logo_check else R.drawable.ic_logo_unchecked
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = statusColor
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isActivated) "模块已激活" else "模块未激活",
                    style = typography.headline,
                    color = colors.textPrimary
                )
                val displayInfo = if (!isActivated && (frameworkInfo.isBlank() || frameworkInfo.equals("None", ignoreCase = true))) {
                    "请在模块管理器中启用"
                } else {
                    frameworkInfo
                }
                if (displayInfo.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = displayInfo,
                        style = typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}
