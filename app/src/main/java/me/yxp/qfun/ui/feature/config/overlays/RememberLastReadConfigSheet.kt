package me.yxp.qfun.ui.feature.config.overlays

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.yxp.qfun.conf.RememberLastReadConfig
import me.yxp.qfun.ui.designsystem.components.lists.QFunSection
import me.yxp.qfun.ui.designsystem.components.lists.SelectionRow
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.templates.ConfigSheetScaffold

@Composable
fun RememberLastReadConfigSheet(
    currentConfig: RememberLastReadConfig,
    onSave: (RememberLastReadConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var manualJump by remember(currentConfig) { mutableStateOf(currentConfig.manualJump) }

    ConfigSheetScaffold(
        title = "记住上次查看位置",
        onDismiss = onDismiss,
        onSave = { onSave(RememberLastReadConfig(manualJump)) }
    ) {
        QFunSection(
            title = "跳转方式",
            modifier = Modifier.selectableGroup()
        ) {
            SelectionRow(
                title = "自动跳转",
                subtitle = "进入群聊后自动跳到上次查看的位置",
                isSelected = !manualJump,
                onClick = { manualJump = false }
            )
            QFunDivider(startIndent = 16.dp)
            SelectionRow(
                title = "点击跳转",
                subtitle = "进入群聊后出现「回到上次位置」按钮，点击才跳转",
                isSelected = manualJump,
                onClick = { manualJump = true }
            )
        }
    }
}
