package me.yxp.qfun.ui.feature.config

import androidx.compose.runtime.Composable
import me.yxp.qfun.hook.base.BaseClickableHookItem
import me.yxp.qfun.hook.base.ConfigPresentation
import me.yxp.qfun.hook.chat.RepeatMsg
import me.yxp.qfun.hook.chat.ShowMsgTime
import me.yxp.qfun.hook.device.CustomDevice
import me.yxp.qfun.hook.file.EmoticonExport
import me.yxp.qfun.hook.msg.ModifyPicSummary
import me.yxp.qfun.hook.other.CrashDialog
import me.yxp.qfun.hook.purify.AdBlock
import me.yxp.qfun.hook.purify.DisableIceBreakWelcome
import me.yxp.qfun.hook.purify.EmoticonPanelCustom
import me.yxp.qfun.hook.purify.MessageMenuCustom
import me.yxp.qfun.hook.purify.SettingMeDrawerCustom
import me.yxp.qfun.hook.purify.ShortcutBarCustom
import me.yxp.qfun.hook.social.AutoKeepSpark
import me.yxp.qfun.hook.social.DndNotifyBypass
import me.yxp.qfun.hook.troop.AntiAtAll
import me.yxp.qfun.hook.troop.AutoGroupClockIn
import me.yxp.qfun.hook.troop.RememberLastRead
import me.yxp.qfun.hook.troop.TroopTitleAppearance
import me.yxp.qfun.ui.feature.config.overlays.CrashDialogConfigSheet
import me.yxp.qfun.ui.feature.config.overlays.CustomDeviceConfigDialog
import me.yxp.qfun.ui.feature.config.overlays.IceBreakWelcomeConfigSheet
import me.yxp.qfun.ui.feature.config.overlays.ModifyPicSummaryConfigDialog
import me.yxp.qfun.ui.feature.config.overlays.RememberLastReadConfigSheet
import me.yxp.qfun.ui.feature.config.overlays.SettingMeDrawerConfigSheet
import me.yxp.qfun.ui.feature.config.overlays.ShortcutBarConfigSheet
import me.yxp.qfun.ui.feature.config.pages.AdBlockConfigPage
import me.yxp.qfun.ui.feature.config.pages.AutoKeepSparkConfigPage
import me.yxp.qfun.ui.feature.config.pages.DndNotifyConfigPage
import me.yxp.qfun.ui.feature.config.pages.EmoticonExportConfigPage
import me.yxp.qfun.ui.feature.config.pages.EmoticonPanelConfigPage
import me.yxp.qfun.ui.feature.config.pages.MessageMenuConfigPage
import me.yxp.qfun.ui.feature.config.pages.RepeatMsgConfigPage
import me.yxp.qfun.ui.feature.config.pages.ShowMsgTimeConfigPage
import me.yxp.qfun.ui.feature.config.pages.TroopSelectorConfigPage
import me.yxp.qfun.ui.feature.config.pages.TroopTitleStyleConfigPage

/**
 * Host actions available to feature configuration screens (e.g. launching SAF image picker).
 */
data class ConfigHostActions(
    val onPickRepeatIcon: () -> Unit = {},
    val onResetRepeatIcon: () -> Unit = {},
    val repeatIconVersion: Int = 0
)

/**
 * Declarative registry binding each [BaseClickableHookItem.name] to its Compose UI.
 * Keeps Hook implementations completely free of UI dependencies while supporting
 * stratified presentation (FullPage / BottomSheet / Dialog).
 */
object ConfigCatalog {

    private data class Entry(
        val hook: BaseClickableHookItem<*>,
        val render: @Composable (actions: ConfigHostActions, onClose: () -> Unit) -> Unit
    )

    private val entries: Map<String, Entry> by lazy {
        listOf(
            // Full-page complex configurations
            Entry(AutoKeepSpark) { _, onClose ->
                AutoKeepSparkConfigPage(
                    currentConfig = AutoKeepSpark.config,
                    onSave = {
                        AutoKeepSpark.updateConfig(it)
                        onClose()
                    },
                    onBack = onClose
                )
            },
            Entry(DndNotifyBypass) { _, onClose ->
                DndNotifyConfigPage(
                    currentConfig = DndNotifyBypass.config,
                    onSave = {
                        DndNotifyBypass.updateConfig(it)
                        onClose()
                    },
                    onBack = onClose
                )
            },
            Entry(RepeatMsg) { actions, onClose ->
                RepeatMsgConfigPage(
                    currentConfig = RepeatMsg.config,
                    bitmap = RepeatMsg.bitmap,
                    bitmapVersion = actions.repeatIconVersion,
                    onPickIcon = actions.onPickRepeatIcon,
                    onResetIcon = actions.onResetRepeatIcon,
                    onSave = {
                        RepeatMsg.updateConfig(it)
                        onClose()
                    },
                    onBack = onClose
                )
            },
            Entry(ShowMsgTime) { _, onClose ->
                ShowMsgTimeConfigPage(
                    currentConfig = ShowMsgTime.config,
                    onSave = {
                        ShowMsgTime.updateConfig(it)
                        onClose()
                    },
                    onBack = onClose
                )
            },
            Entry(TroopTitleAppearance) { _, onClose ->
                TroopTitleStyleConfigPage(
                    currentConfig = TroopTitleAppearance.config,
                    onSave = {
                        TroopTitleAppearance.updateConfig(it)
                        onClose()
                    },
                    onBack = onClose
                )
            },
            Entry(MessageMenuCustom) { _, onClose ->
                MessageMenuConfigPage(
                    currentConfig = MessageMenuCustom.config,
                    onSave = {
                        MessageMenuCustom.updateConfig(it)
                        onClose()
                    },
                    onBack = onClose
                )
            },
            Entry(EmoticonPanelCustom) { _, onClose ->
                EmoticonPanelConfigPage(
                    currentConfig = EmoticonPanelCustom.config,
                    onSave = {
                        EmoticonPanelCustom.updateConfig(it)
                        onClose()
                    },
                    onBack = onClose
                )
            },
            Entry(AdBlock) { _, onClose ->
                AdBlockConfigPage(
                    currentConfig = AdBlock.config,
                    onSave = {
                        AdBlock.updateConfig(it)
                        onClose()
                    },
                    onBack = onClose
                )
            },
            Entry(EmoticonExport) { _, onClose ->
                EmoticonExportConfigPage(
                    currentConfig = EmoticonExport.config,
                    onSave = {
                        EmoticonExport.updateConfig(it)
                        onClose()
                    },
                    onBack = onClose
                )
            },
            Entry(AntiAtAll) { _, onClose ->
                TroopSelectorConfigPage(
                    title = "白名单群聊",
                    currentConfig = AntiAtAll.config,
                    onSave = {
                        AntiAtAll.updateConfig(it)
                        onClose()
                    },
                    onBack = onClose
                )
            },
            Entry(AutoGroupClockIn) { _, onClose ->
                TroopSelectorConfigPage(
                    title = "打卡群聊",
                    currentConfig = AutoGroupClockIn.config,
                    onSave = {
                        AutoGroupClockIn.updateConfig(it)
                        onClose()
                    },
                    onBack = onClose
                )
            },

            // Bottom-sheet configurations
            Entry(CrashDialog) { _, onClose ->
                CrashDialogConfigSheet(
                    currentConfig = CrashDialog.config,
                    onSave = CrashDialog::updateConfig,
                    onDismiss = onClose
                )
            },
            Entry(DisableIceBreakWelcome) { _, onClose ->
                IceBreakWelcomeConfigSheet(
                    currentConfig = DisableIceBreakWelcome.config,
                    onSave = DisableIceBreakWelcome::updateConfig,
                    onDismiss = onClose
                )
            },
            Entry(ShortcutBarCustom) { _, onClose ->
                ShortcutBarConfigSheet(
                    currentConfig = ShortcutBarCustom.config,
                    onSave = ShortcutBarCustom::updateConfig,
                    onDismiss = onClose
                )
            },
            Entry(SettingMeDrawerCustom) { _, onClose ->
                SettingMeDrawerConfigSheet(
                    currentConfig = SettingMeDrawerCustom.config,
                    onSave = SettingMeDrawerCustom::updateConfig,
                    onDismiss = onClose
                )
            },
            Entry(RememberLastRead) { _, onClose ->
                RememberLastReadConfigSheet(
                    currentConfig = RememberLastRead.config,
                    onSave = RememberLastRead::updateConfig,
                    onDismiss = onClose
                )
            },

            // Minimal centered glass dialogs
            Entry(CustomDevice) { _, onClose ->
                CustomDeviceConfigDialog(
                    currentConfig = CustomDevice.config,
                    onSave = CustomDevice::updateConfig,
                    onDismiss = onClose
                )
            },
            Entry(ModifyPicSummary) { _, onClose ->
                ModifyPicSummaryConfigDialog(
                    currentConfig = ModifyPicSummary.config,
                    onSave = ModifyPicSummary::updateConfig,
                    onDismiss = onClose
                )
            }
        ).associateBy { it.hook.name }
    }

    fun presentationOf(configKey: String): ConfigPresentation? =
        entries[configKey]?.hook?.configPresentation

    fun exists(configKey: String): Boolean = configKey in entries

    @Composable
    fun Render(
        configKey: String,
        actions: ConfigHostActions,
        onClose: () -> Unit
    ) {
        entries[configKey]?.render?.invoke(actions, onClose)
    }
}
