package me.yxp.qfun.ui.feature.config.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.yxp.qfun.conf.DndNotifyConfig
import me.yxp.qfun.hook.social.DndNotifyBypass
import me.yxp.qfun.hook.social.DndNotifyRules
import me.yxp.qfun.hook.social.ImportantNotifySubSwitch
import me.yxp.qfun.hook.social.NativeGroupImportantNotify
import me.yxp.qfun.utils.log.LogUtils
import me.yxp.qfun.ui.designsystem.components.lists.ActionRow
import me.yxp.qfun.ui.designsystem.components.lists.InputRow
import me.yxp.qfun.ui.designsystem.components.lists.QFunSection
import me.yxp.qfun.ui.designsystem.components.lists.SwitchRow
import me.yxp.qfun.ui.designsystem.components.overlay.QFunGlassSheetHost
import me.yxp.qfun.ui.designsystem.components.overlay.QFunMultiSelectorBody
import me.yxp.qfun.ui.designsystem.components.overlay.QFunSheetSurface
import me.yxp.qfun.ui.designsystem.components.overlay.SelectionOption
import me.yxp.qfun.ui.designsystem.components.primitives.QFunButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunButtonStyle
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCompactButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSlider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTone
import me.yxp.qfun.ui.designsystem.components.templates.ConfigPageScaffold
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.utils.qq.FriendTool
import me.yxp.qfun.utils.qq.TroopTool
import kotlin.math.roundToInt

private enum class SelectorSheetTarget {
    NATIVE_IMPORTANT_GROUPS,
    WHITELIST_GROUPS,
    WHITELIST_FRIENDS,
    WHITELIST_GROUP_MEMBERS
}

@Composable
fun DndNotifyConfigPage(
    currentConfig: DndNotifyConfig,
    onSave: (DndNotifyConfig) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val colors = QFunTheme.colors
    val context = LocalContext.current
    val diagnostics = remember(currentConfig) { DndNotifyBypass.readDiagnostics(context) }
    val diagnosticsFooter = remember(diagnostics) {
        buildString {
            append(if (diagnostics.hookEnabled) "模块开关：已开启" else "模块开关：未开启（请先在功能列表打开右侧开关）")
            append(" · ")
            append(if (diagnostics.notificationPermissionGranted) "系统通知权限：已授权" else "系统通知权限：未授权")
            append('\n')
            append(if (diagnostics.qqDndEnabled) "QQ 勿扰：开启" else "QQ 勿扰：关闭")
            append(" · ")
            append(if (diagnostics.systemDndEnabled) "系统勿扰：开启" else "系统勿扰：关闭")
            if (diagnostics.systemDndEnabled && !diagnostics.systemDndPolicyGranted) {
                append("（未授予免打扰权限，横幅可能被系统静音）")
            }
            append(" · ")
            append(if (diagnostics.nativeGroupApiSupported) "群原生接口：可用" else "群原生接口：未就绪")
        }
    }

    // Priority 1: QQ native group "重要消息仍然通知" batch controls
    var nativeTargetGroups by remember(currentConfig) { mutableStateOf(currentConfig.nativeImportantTargetGroups) }
    var nativeAtMe by remember(currentConfig) { mutableStateOf(currentConfig.nativeImportantAtMe) }
    var nativeReplyMe by remember(currentConfig) { mutableStateOf(currentConfig.nativeImportantReplyMe) }
    var nativeGroupNotice by remember(currentConfig) { mutableStateOf(currentConfig.nativeImportantGroupNotice) }
    var isBatchRunning by remember { mutableStateOf(false) }
    var batchStatusText by remember { mutableStateOf<String?>(null) }

    // Priority 2: DND / mute bypass independent whitelist rules
    var enableFriendWhitelist by remember(currentConfig) { mutableStateOf(currentConfig.enableFriendWhitelist) }
    var friendWhitelistUins by remember(currentConfig) { mutableStateOf(currentConfig.friendWhitelistUins) }
    var enableGroupWhitelist by remember(currentConfig) { mutableStateOf(currentConfig.enableGroupWhitelist) }
    var groupWhitelistUins by remember(currentConfig) { mutableStateOf(currentConfig.groupWhitelistUins) }
    var enableGroupMemberWhitelist by remember(currentConfig) { mutableStateOf(currentConfig.enableGroupMemberWhitelist) }
    var groupMemberText by remember(currentConfig) {
        mutableStateOf(currentConfig.groupMemberWhitelistUins.sorted().joinToString(", "))
    }
    var enableAtMe by remember(currentConfig) { mutableStateOf(currentConfig.enableAtMe) }
    var enableReplyMe by remember(currentConfig) { mutableStateOf(currentConfig.enableReplyMe) }
    var enableGroupAnnouncement by remember(currentConfig) { mutableStateOf(currentConfig.enableGroupAnnouncement) }

    // Alert delivery options
    var enableSound by remember(currentConfig) { mutableStateOf(currentConfig.enableSound) }
    var enableVibrate by remember(currentConfig) { mutableStateOf(currentConfig.enableVibrate) }
    var silentInSameChat by remember(currentConfig) { mutableStateOf(currentConfig.silentInSameChat) }
    var cooldownSeconds by remember(currentConfig) {
        mutableStateOf(
            currentConfig.cooldownSeconds.coerceIn(
                DndNotifyConfig.MIN_COOLDOWN_SECONDS,
                DndNotifyConfig.MAX_COOLDOWN_SECONDS
            )
        )
    }

    var activeSheet by remember { mutableStateOf<SelectorSheetTarget?>(null) }

    fun buildConfig(): DndNotifyConfig = DndNotifyConfig(
        enableFriendWhitelist = enableFriendWhitelist,
        friendWhitelistUins = friendWhitelistUins,
        enableGroupWhitelist = enableGroupWhitelist,
        groupWhitelistUins = groupWhitelistUins,
        enableGroupMemberWhitelist = enableGroupMemberWhitelist,
        groupMemberWhitelistUins = DndNotifyRules.normalizeUinSet(groupMemberText),
        enableAtMe = enableAtMe,
        enableReplyMe = enableReplyMe,
        enableGroupAnnouncement = enableGroupAnnouncement,
        enableSound = enableSound,
        enableVibrate = enableVibrate,
        cooldownSeconds = cooldownSeconds,
        silentInSameChat = silentInSameChat,
        nativeImportantTargetGroups = nativeTargetGroups,
        nativeImportantAtMe = nativeAtMe,
        nativeImportantReplyMe = nativeReplyMe,
        nativeImportantGroupNotice = nativeGroupNotice
    )

    fun runBatchApply(desired: Map<ImportantNotifySubSwitch, Boolean>, actionLabel: String) {
        if (nativeTargetGroups.isEmpty()) {
            batchStatusText = "请先选择至少一个目标群聊"
            return
        }
        if (isBatchRunning) return
        isBatchRunning = true
        batchStatusText = "正在$actionLabel（0/${nativeTargetGroups.size}）…"
        scope.launch {
            val summary = withContext(Dispatchers.IO) {
                NativeGroupImportantNotify.batchApply(nativeTargetGroups, desired) { done, total, _ ->
                    if (done < total) {
                        scope.launch(Dispatchers.Main) {
                            if (isBatchRunning) {
                                batchStatusText = "正在$actionLabel（$done/$total）…"
                            }
                        }
                    }
                }
            }
            batchStatusText = if (summary.failures.isEmpty()) {
                "$actionLabel 完成：成功 ${summary.succeeded}/${summary.total} 个群"
            } else {
                val sample = summary.failures.take(3).joinToString("；") { "${it.first}: ${it.second}" }
                val suffix = if (summary.failures.size > 3) " 等 ${summary.failures.size} 个失败" else ""
                "成功 ${summary.succeeded}/${summary.total}，失败：$sample$suffix"
            }
            isBatchRunning = false
        }
    }

    fun readFirstGroupState() {
        val firstGroup = nativeTargetGroups.firstOrNull()
        if (firstGroup == null) {
            batchStatusText = "请先选择至少一个目标群聊"
            return
        }
        if (isBatchRunning) return
        isBatchRunning = true
        batchStatusText = "正在读取群 $firstGroup 的原生设置…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                NativeGroupImportantNotify.readGroupSwitches(firstGroup, forceFetch = true)
            }
            result.onSuccess { state ->
                state.isEnabled(ImportantNotifySubSwitch.AT_ME)?.let { nativeAtMe = it }
                state.isEnabled(ImportantNotifySubSwitch.REPLY_ME)?.let { nativeReplyMe = it }
                state.isEnabled(ImportantNotifySubSwitch.GROUP_NOTICE)?.let { nativeGroupNotice = it }
                batchStatusText = "已读取群 $firstGroup：@我=${flagText(state.isEnabled(ImportantNotifySubSwitch.AT_ME))}，回复我=${flagText(state.isEnabled(ImportantNotifySubSwitch.REPLY_ME))}，群公告=${flagText(state.isEnabled(ImportantNotifySubSwitch.GROUP_NOTICE))}"
            }.onFailure { err ->
                batchStatusText = "读取失败：${err.message ?: "未知错误"}"
            }
            isBatchRunning = false
        }
    }

    val memberCount = DndNotifyRules.normalizeUinSet(groupMemberText).size

    ConfigPageScaffold(
        title = "勿扰与重要通知",
        saveText = "保存",
        onBack = onBack,
        onSave = { onSave(buildConfig()) },
        overlays = {
            QFunGlassSheetHost(
                state = activeSheet,
                onDismiss = { activeSheet = null }
            ) { target ->
                when (target) {
                    SelectorSheetTarget.NATIVE_IMPORTANT_GROUPS -> {
                        MultiContactSelectorSheet(
                            title = "选择目标群聊",
                            isGroup = true,
                            currentSelection = nativeTargetGroups,
                            onDismiss = { activeSheet = null },
                            onConfirm = {
                                nativeTargetGroups = it
                                activeSheet = null
                            }
                        )
                    }

                    SelectorSheetTarget.WHITELIST_GROUPS -> {
                        MultiContactSelectorSheet(
                            title = "选择白名单群聊",
                            isGroup = true,
                            currentSelection = groupWhitelistUins,
                            onDismiss = { activeSheet = null },
                            onConfirm = {
                                groupWhitelistUins = it
                                activeSheet = null
                            }
                        )
                    }

                    SelectorSheetTarget.WHITELIST_FRIENDS -> {
                        MultiContactSelectorSheet(
                            title = "选择白名单好友",
                            isGroup = false,
                            currentSelection = friendWhitelistUins,
                            onDismiss = { activeSheet = null },
                            onConfirm = {
                                friendWhitelistUins = it
                                activeSheet = null
                            }
                        )
                    }

                    SelectorSheetTarget.WHITELIST_GROUP_MEMBERS -> {
                        MultiContactSelectorSheet(
                            title = "选择群内指定成员",
                            isGroup = false,
                            currentSelection = DndNotifyRules.normalizeUinSet(groupMemberText),
                            onDismiss = { activeSheet = null },
                            onConfirm = {
                                groupMemberText = it.sorted().joinToString(", ")
                                activeSheet = null
                            }
                        )
                    }
                }
            }
        }
    ) {
        // Priority 1: QQ native "重要消息仍然通知" batch control
        QFunSection(
            title = "群自带「重要消息仍然通知」批量控制",
            footer = batchStatusText ?: diagnosticsFooter
        ) {
            ActionRow(
                title = "目标群聊",
                valueText = if (nativeTargetGroups.isEmpty()) "未选择" else "已选 ${nativeTargetGroups.size} 个",
                onClick = { activeSheet = SelectorSheetTarget.NATIVE_IMPORTANT_GROUPS },
                enabled = !isBatchRunning
            )
            QFunDivider(startIndent = 16.dp)
            SwitchRow(
                title = "有人 @ 我",
                checked = nativeAtMe,
                onCheckedChange = { nativeAtMe = it },
                enabled = !isBatchRunning
            )
            QFunDivider(startIndent = 16.dp)
            SwitchRow(
                title = "有人回复我",
                checked = nativeReplyMe,
                onCheckedChange = { nativeReplyMe = it },
                enabled = !isBatchRunning
            )
            QFunDivider(startIndent = 16.dp)
            SwitchRow(
                title = "群公告",
                checked = nativeGroupNotice,
                onCheckedChange = { nativeGroupNotice = it },
                enabled = !isBatchRunning
            )
            QFunDivider(startIndent = 16.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QFunButton(
                        text = if (isBatchRunning) "处理中…" else "应用当前开关",
                        onClick = {
                            runBatchApply(
                                mapOf(
                                    ImportantNotifySubSwitch.AT_ME to nativeAtMe,
                                    ImportantNotifySubSwitch.REPLY_ME to nativeReplyMe,
                                    ImportantNotifySubSwitch.GROUP_NOTICE to nativeGroupNotice
                                ),
                                "应用设置"
                            )
                        },
                        style = QFunButtonStyle.Primary,
                        enabled = !isBatchRunning && nativeTargetGroups.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    )
                    QFunCompactButton(
                        text = "读取首群",
                        onClick = { readFirstGroupState() },
                        tone = QFunTone.Neutral,
                        enabled = !isBatchRunning && nativeTargetGroups.isNotEmpty()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QFunButton(
                        text = "一键全部开启",
                        onClick = {
                            nativeAtMe = true
                            nativeReplyMe = true
                            nativeGroupNotice = true
                            runBatchApply(
                                mapOf(
                                    ImportantNotifySubSwitch.AT_ME to true,
                                    ImportantNotifySubSwitch.REPLY_ME to true,
                                    ImportantNotifySubSwitch.GROUP_NOTICE to true
                                ),
                                "一键开启"
                            )
                        },
                        style = QFunButtonStyle.Secondary,
                        enabled = !isBatchRunning && nativeTargetGroups.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    )
                    QFunButton(
                        text = "一键全部关闭",
                        onClick = {
                            nativeAtMe = false
                            nativeReplyMe = false
                            nativeGroupNotice = false
                            runBatchApply(
                                mapOf(
                                    ImportantNotifySubSwitch.AT_ME to false,
                                    ImportantNotifySubSwitch.REPLY_ME to false,
                                    ImportantNotifySubSwitch.GROUP_NOTICE to false
                                ),
                                "一键关闭"
                            )
                        },
                        style = QFunButtonStyle.Secondary,
                        enabled = !isBatchRunning && nativeTargetGroups.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Priority 2: DND / Mute bypass whitelist rules
        QFunSection(
            title = "勿扰 / 免打扰白名单放行",
            footer = "各开关完全独立。仅在 QQ 处于勿扰模式或对应好友/群已免打扰时补发高优先级通知，并自动避免与 QQ 原生提醒重复。"
        ) {
            SwitchRow(
                title = "指定好友消息",
                description = "好友免打扰或全局勿扰下仍提醒",
                checked = enableFriendWhitelist,
                onCheckedChange = { enableFriendWhitelist = it }
            )
            QFunDivider(startIndent = 16.dp)
            ActionRow(
                title = "白名单好友",
                valueText = if (friendWhitelistUins.isEmpty()) "未选择" else "已选 ${friendWhitelistUins.size} 人",
                onClick = { activeSheet = SelectorSheetTarget.WHITELIST_FRIENDS }
            )
            QFunDivider(startIndent = 16.dp)
            SwitchRow(
                title = "指定群聊消息",
                description = "群免打扰/群助手/全局勿扰下仍提醒所有消息",
                checked = enableGroupWhitelist,
                onCheckedChange = { enableGroupWhitelist = it }
            )
            QFunDivider(startIndent = 16.dp)
            ActionRow(
                title = "白名单群聊",
                valueText = if (groupWhitelistUins.isEmpty()) "未选择" else "已选 ${groupWhitelistUins.size} 个",
                onClick = { activeSheet = SelectorSheetTarget.WHITELIST_GROUPS }
            )
            QFunDivider(startIndent = 16.dp)
            SwitchRow(
                title = "群内指定人发言",
                description = "任意免打扰群中指定 QQ 号发言时提醒",
                checked = enableGroupMemberWhitelist,
                onCheckedChange = { enableGroupMemberWhitelist = it }
            )
            QFunDivider(startIndent = 16.dp)
            ActionRow(
                title = "从好友列表勾选指定人",
                valueText = if (memberCount == 0) "未指定" else "已填 $memberCount 人",
                onClick = { activeSheet = SelectorSheetTarget.WHITELIST_GROUP_MEMBERS }
            )
            QFunDivider(startIndent = 16.dp)
            InputRow(
                title = "指定发言人 QQ 号",
                value = groupMemberText,
                onValueChange = { groupMemberText = it },
                placeholder = "多个 QQ 号用逗号、空格或换行分隔",
                singleLine = false
            )
            QFunDivider(startIndent = 16.dp)
            SwitchRow(
                title = "有人 @ 我",
                description = "免打扰群中有人 @ 我时放行（不含 @全体成员）",
                checked = enableAtMe,
                onCheckedChange = { enableAtMe = it }
            )
            QFunDivider(startIndent = 16.dp)
            SwitchRow(
                title = "有人回复我",
                description = "免打扰群中有人引用回复我的消息时放行",
                checked = enableReplyMe,
                onCheckedChange = { enableReplyMe = it }
            )
            QFunDivider(startIndent = 16.dp)
            SwitchRow(
                title = "群公告",
                description = "免打扰群发布或更新群公告时放行",
                checked = enableGroupAnnouncement,
                onCheckedChange = { enableGroupAnnouncement = it }
            )
        }

        // Delivery settings
        QFunSection(
            title = "通知提醒方式",
            footer = "不同铃声/震动组合使用独立 NotificationChannel，切换后立即生效。"
        ) {
            SwitchRow(
                title = "提示铃声",
                checked = enableSound,
                onCheckedChange = { enableSound = it }
            )
            QFunDivider(startIndent = 16.dp)
            SwitchRow(
                title = "震动提醒",
                checked = enableVibrate,
                onCheckedChange = { enableVibrate = it }
            )
            QFunDivider(startIndent = 16.dp)
            SwitchRow(
                title = "同窗口亮屏静默",
                description = "当前亮屏且停留在同一聊天窗口时不弹通知",
                checked = silentInSameChat,
                onCheckedChange = { silentInSameChat = it }
            )
            QFunDivider(startIndent = 16.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "防刷屏冷却时间",
                        style = QFunTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (cooldownSeconds == 0) "不冷却" else "$cooldownSeconds 秒",
                        style = QFunTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.accentContent
                    )
                }
                QFunSlider(
                    value = cooldownSeconds.toFloat(),
                    onValueChange = { raw ->
                        cooldownSeconds = raw.roundToInt().coerceIn(
                            DndNotifyConfig.MIN_COOLDOWN_SECONDS,
                            DndNotifyConfig.MAX_COOLDOWN_SECONDS
                        )
                    },
                    valueRange = DndNotifyConfig.MIN_COOLDOWN_SECONDS.toFloat()..DndNotifyConfig.MAX_COOLDOWN_SECONDS.toFloat(),
                    stepSize = 1f,
                    defaultMarkerValue = DndNotifyConfig.DEFAULT_COOLDOWN_SECONDS.toFloat()
                )
            }
        }
    }
}

@Composable
private fun MultiContactSelectorSheet(
    title: String,
    isGroup: Boolean,
    currentSelection: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit
) {
    var items by remember { mutableStateOf<List<SelectionOption>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var selected by remember(currentSelection) { mutableStateOf(currentSelection) }

    LaunchedEffect(isGroup) {
        loadError = null
        val result = withContext(Dispatchers.IO) {
            runCatching {
                if (isGroup) {
                    TroopTool.getGroupList().map {
                        SelectionOption(id = it.group, title = it.groupName, subtitle = it.group)
                    }
                } else {
                    FriendTool.getAllFriend().map {
                        SelectionOption(
                            id = it.uin,
                            title = it.remark.ifEmpty { it.name },
                            subtitle = it.uin
                        )
                    }
                }.sortedByDescending { it.id in currentSelection }
            }.onFailure { err ->
                LogUtils.e("DndNotifyConfigPage", err)
            }
        }
        items = result.getOrDefault(emptyList())
        loadError = result.exceptionOrNull()?.message
        isLoading = false
    }

    QFunSheetSurface(
        title = title,
        scrollable = false,
        bottomBar = {
            QFunButton(
                text = "取消",
                onClick = onDismiss,
                style = QFunButtonStyle.Secondary,
                modifier = Modifier.weight(1f)
            )
            QFunButton(
                text = "确定",
                onClick = { onConfirm(selected) },
                style = QFunButtonStyle.Primary,
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        val errorText = loadError
        if (errorText != null) {
            Text(
                text = "加载列表失败：$errorText",
                style = QFunTheme.typography.bodySmall,
                color = QFunTheme.colors.textSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        QFunMultiSelectorBody(
            items = items,
            isLoading = isLoading,
            selectedIds = selected,
            onSelectionChange = { selected = it },
            searchHint = if (isGroup) "搜索群名称或群号" else "搜索好友备注、昵称或 QQ 号",
            horizontalPadding = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
        )
    }
}

private fun flagText(state: Boolean?): String = when (state) {
    true -> "开"
    false -> "关"
    null -> "未下发"
}
