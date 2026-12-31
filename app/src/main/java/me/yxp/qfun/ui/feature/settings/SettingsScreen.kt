package me.yxp.qfun.ui.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yxp.qfun.R
import me.yxp.qfun.hook.chat.RepeatMsg
import me.yxp.qfun.ui.designsystem.components.chrome.QFunEmptyState
import me.yxp.qfun.ui.designsystem.components.chrome.QFunGlassCircleAction
import me.yxp.qfun.ui.designsystem.components.chrome.QFunLargeTitleHeader
import me.yxp.qfun.ui.designsystem.components.chrome.rememberCollapseProgress
import me.yxp.qfun.ui.designsystem.components.lists.ChevronRightIcon
import me.yxp.qfun.ui.designsystem.components.lists.GroupedFeatureRow
import me.yxp.qfun.ui.designsystem.components.lists.QFunSectionHeader
import me.yxp.qfun.ui.designsystem.components.lists.iosGroupedItems
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCompactButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCountPill
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSquircleBadge
import me.yxp.qfun.ui.designsystem.components.primitives.QFunStatusCard
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTone
import me.yxp.qfun.ui.designsystem.components.primitives.badgeGlyphForCategory
import me.yxp.qfun.ui.designsystem.components.templates.QFunLargeTitleScaffold
import me.yxp.qfun.ui.designsystem.theme.QFunColors
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.UiStyleConfig
import me.yxp.qfun.ui.designsystem.theme.qfunRowGleam
import me.yxp.qfun.ui.feature.appearance.UiTuningPage
import me.yxp.qfun.ui.feature.config.ConfigCatalog
import me.yxp.qfun.ui.feature.config.ConfigHostActions
import me.yxp.qfun.ui.navigation.QFunNavHost
import me.yxp.qfun.ui.navigation.rememberQFunNavigator
import me.yxp.qfun.utils.ui.HighlightUtils

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    themeMode: Int,
    onThemeModeSelect: (Int) -> Unit,
    backgroundMode: Int,
    customBgPreview: ImageBitmap?,
    onBackgroundModeSelect: (Int) -> Unit,
    onPickCustomBackground: () -> Unit,
    styleConfig: UiStyleConfig,
    onStyleConfigChange: (UiStyleConfig) -> Unit,
    onImportConfig: () -> Unit,
    onExportConfig: () -> Unit,
    onDexRefind: () -> Unit,
    onPickRepeatIcon: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onGithubClick: () -> Unit,
    onTelegramClick: () -> Unit,
    onGroupClick: () -> Unit,
    onConfirmRestart: () -> Unit,
    onFinish: () -> Unit
) {
    val navigator = rememberQFunNavigator<SettingsRoute>(SettingsRoute.Categories)
    val categoryListState = rememberLazyListState()
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    val repeatIconVersion = viewModel.repeatIconVersion
    val configActions = remember(onPickRepeatIcon, repeatIconVersion, viewModel) {
        ConfigHostActions(
            onPickRepeatIcon = onPickRepeatIcon,
            onResetRepeatIcon = {
                RepeatMsg.resetIcon()
                viewModel.notifyRepeatIconChanged()
            },
            repeatIconVersion = repeatIconVersion
        )
    }

    val handleBack: () -> Unit = remember(navigator, viewModel, onFinish) {
        {
            when {
                viewModel.activeOverlay != null -> viewModel.dismissOverlay()
                (isSearchExpanded || viewModel.searchQuery.isNotEmpty()) && navigator.current == SettingsRoute.Categories -> {
                    isSearchExpanded = false
                    viewModel.searchQuery = ""
                }
                navigator.canPop -> {
                    navigator.pop()
                    viewModel.refreshCategories()
                }
                viewModel.isRestartRequired -> viewModel.showRestartPrompt()
                else -> onFinish()
            }
        }
    }

    BackHandler(onBack = handleBack)

    val renderOverlays: @Composable () -> Unit = {
        SettingsOverlayHost(
            overlay = viewModel.activeOverlay,
            updateLogState = viewModel.updateLogState,
            configActions = configActions,
            onDismiss = viewModel::dismissOverlay,
            onIgnoreUpdate = viewModel::ignoreUpdate,
            onOpenUrl = onOpenUrl,
            onFinishWithoutRestart = onFinish,
            onConfirmRestart = onConfirmRestart
        )
    }

    val openConfigCallback: (String) -> Unit = remember(viewModel, navigator) {
        { id ->
            viewModel.openFunctionConfig(id) { key ->
                navigator.navigate(SettingsRoute.ConfigPage(key))
            }
        }
    }

    QFunNavHost(
        navigator = navigator,
        handleBackPress = false,
        modifier = Modifier.fillMaxSize()
    ) { route ->
        when (route) {
            is SettingsRoute.ConfigPage -> {
                ConfigCatalog.Render(
                    configKey = route.configKey,
                    actions = configActions,
                    onClose = {
                        navigator.pop()
                        viewModel.refreshCategories()
                    }
                )
            }

            SettingsRoute.UiTuning -> {
                UiTuningPage(
                    styleConfig = styleConfig,
                    onStyleConfigChange = onStyleConfigChange,
                    onBack = handleBack,
                    overlays = renderOverlays
                )
            }

            SettingsRoute.Tools -> {
                SettingsToolsPage(
                    themeMode = themeMode,
                    versionInfo = viewModel.versionInfo,
                    onThemeModeSelect = onThemeModeSelect,
                    backgroundMode = backgroundMode,
                    customBgPreview = customBgPreview,
                    onBackgroundModeSelect = onBackgroundModeSelect,
                    onPickCustomBackground = onPickCustomBackground,
                    onOpenUiTuning = { navigator.navigate(SettingsRoute.UiTuning) },
                    onImportConfig = onImportConfig,
                    onExportConfig = onExportConfig,
                    onDexRefind = onDexRefind,
                    onUpdateLogClick = viewModel::showUpdateLog,
                    onGithubClick = onGithubClick,
                    onTelegramClick = onTelegramClick,
                    onGroupClick = onGroupClick,
                    onDonateClick = viewModel::showDonate,
                    onBack = handleBack,
                    overlays = renderOverlays
                )
            }

            SettingsRoute.Categories -> {
                SettingsOverviewAndCategoriesScreen(
                    categories = viewModel.categories,
                    searchQuery = viewModel.searchQuery,
                    onSearchQueryChange = { viewModel.searchQuery = it },
                    isSearchExpanded = isSearchExpanded,
                    onSearchExpandedChange = { isSearchExpanded = it },
                    searchResults = viewModel.searchResults,
                    isRestartRequired = viewModel.isRestartRequired,
                    listState = categoryListState,
                    onBack = handleBack,
                    onOpenTools = { navigator.navigate(SettingsRoute.Tools) },
                    onCategoryClick = { navigator.navigate(SettingsRoute.CategoryDetail(it.name)) },
                    onToggle = viewModel::toggleFunction,
                    onConfigClick = openConfigCallback,
                    onConfirmRestart = onConfirmRestart,
                    overlays = renderOverlays
                )
            }

            is SettingsRoute.CategoryDetail -> {
                val category = viewModel.categories.find { it.name == route.categoryName }
                SettingsCategoryDetailPage(
                    title = route.categoryName,
                    items = category?.items.orEmpty(),
                    onBack = handleBack,
                    onToggle = viewModel::toggleFunction,
                    onConfigClick = openConfigCallback,
                    overlays = renderOverlays
                )
            }
        }
    }
}

/**
 * Authentic iOS Settings overview screen:
 * - 34sp Bold Large Title collapsing smoothly into 44dp centered NavBar without recomposition.
 * - Seamless Inset Grouped category card with vibrant filled squircle badges and lazy recycling.
 */
@Composable
fun SettingsOverviewAndCategoriesScreen(
    categories: List<CategoryUi>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isSearchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    searchResults: List<Pair<FunctionItemUi, String>>,
    isRestartRequired: Boolean,
    listState: LazyListState = rememberLazyListState(),
    onBack: () -> Unit,
    onOpenTools: () -> Unit,
    onCategoryClick: (CategoryUi) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onConfigClick: (String) -> Unit,
    onConfirmRestart: () -> Unit,
    overlays: @Composable () -> Unit = {}
) {
    val collapseProgress = rememberCollapseProgress(listState)
    val collapseProvider: () -> Float = remember(collapseProgress) { { collapseProgress.value } }
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val isSearching = searchQuery.isNotBlank()

    val totalOn = remember(categories) { categories.sumOf { cat -> cat.items.count { it.isEnabled } } }
    val totalAll = remember(categories) { categories.sumOf { it.items.size } }

    QFunLargeTitleScaffold(
        title = "QFun",
        collapseProgressProvider = collapseProvider,
        showBackButton = true,
        onBackClick = onBack,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        isSearchExpanded = isSearchExpanded,
        onSearchExpandedChange = onSearchExpandedChange,
        searchHint = "搜索功能名称或描述",
        topBarActions = {
            QFunGlassCircleAction(onClick = onOpenTools) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings_gear),
                    contentDescription = "工具与偏好",
                    tint = colors.accentContent,
                    modifier = Modifier.size(20.dp)
                )
            }
        },
        overlays = { overlays() }
    ) { contentPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding
        ) {
            item(key = "large_title", contentType = "large_title") {
                QFunLargeTitleHeader(
                    title = "QFun",
                    badgeText = if (totalAll > 0) "$totalOn/$totalAll" else null,
                    collapseProgressProvider = collapseProvider
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (isRestartRequired) {
                item(key = "restart_banner", contentType = "restart_banner") {
                    AnimatedVisibility(
                        visible = true,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            QFunStatusCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "有配置需重启宿主生效",
                                        style = typography.labelLarge,
                                        color = colors.textPrimary
                                    )
                                    QFunCompactButton(
                                        text = "立即重启",
                                        onClick = onConfirmRestart,
                                        tone = QFunTone.Accent
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                        }
                    }
                }
            }

            if (isSearching) {
                settingsSearchResultsItems(
                    query = searchQuery,
                    results = searchResults,
                    colors = colors,
                    onToggle = onToggle,
                    onConfigClick = onConfigClick
                )
            } else {
                item(key = "cat_header", contentType = "section_header") {
                    QFunSectionHeader(title = "功能分类")
                }
                iosGroupedItems(
                    items = categories,
                    key = { _, it -> "cat_${it.name}" },
                    contentType = "category_row",
                    dividerStartIndent = 60.dp
                ) { _, category, _ ->
                    CategoryListRow(
                        category = category,
                        onClick = { onCategoryClick(category) }
                    )
                }
            }
        }
    }
}

private fun LazyListScope.settingsSearchResultsItems(
    query: String,
    results: List<Pair<FunctionItemUi, String>>,
    colors: QFunColors,
    onToggle: (String, Boolean) -> Unit,
    onConfigClick: (String) -> Unit
) {
    if (results.isEmpty()) {
        item(key = "search_empty", contentType = "empty_state") {
            QFunEmptyState(
                iconRes = R.drawable.ic_search,
                message = "未找到相关功能",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            )
        }
    } else {
        item(key = "search_results_header", contentType = "section_header") {
            QFunSectionHeader(
                title = "搜索结果",
                trailingHeader = { QFunCountPill("${results.size}", active = true) }
            )
        }
        iosGroupedItems(
            items = results,
            key = { _, (item, cat) -> "sr_${cat}_${item.id}" },
            contentType = "search_feature_row",
            dividerStartIndent = 16.dp
        ) { _, (item, categoryName), _ ->
            val hTitle = remember(item.name, query, colors.accent, colors.textPrimary) {
                HighlightUtils.highlightText(
                    text = item.name,
                    query = query,
                    highlightColor = colors.accent,
                    baseColor = colors.textPrimary
                )
            }
            val hDesc = remember(categoryName, item.description, query, colors.accent, colors.textSecondary) {
                HighlightUtils.highlightText(
                    text = "$categoryName · ${item.description}",
                    query = query,
                    highlightColor = colors.accent,
                    baseColor = colors.textSecondary
                )
            }
            GroupedFeatureRow(
                title = hTitle,
                subtitle = hDesc,
                isChecked = item.isEnabled,
                onCheckedChange = { onToggle(item.id, it) },
                isAvailable = item.isAvailable,
                isNeedRestart = item.isNeedRestart,
                isConfigurable = item.isConfigurable,
                onConfigClick = if (item.isConfigurable) {
                    { onConfigClick(item.id) }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
private fun CategoryListRow(
    category: CategoryUi,
    onClick: () -> Unit
) {
    val colors = QFunTheme.colors
    val enabledCount = remember(category.items) { category.items.count { it.isEnabled } }
    val totalCount = category.items.size
    val countColor = if (enabledCount > 0) colors.accentContent else colors.textTertiary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .qfunRowGleam()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QFunSquircleBadge(
            glyph = badgeGlyphForCategory(category.name),
            size = 30.dp
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = category.name,
            style = QFunTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$enabledCount/$totalCount",
            style = QFunTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = countColor
        )
        Spacer(modifier = Modifier.width(6.dp))
        ChevronRightIcon()
    }
}
