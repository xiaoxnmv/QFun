package me.yxp.qfun.ui.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import com.kyant.shapes.UnevenRoundedRectangle

@Immutable
data class QFunShapes(
    val cornerStyle: UiCornerStyle = UiCornerStyle.Continuous,
    val scale: Float = 1.0f,
    val style: RoundedCornerStyle = cornerStyle.toKyantStyle(),
    val inputCornerDp: Dp = 14.dp,
    val cardCornerDp: Dp = 14.dp,
    val cardLargeCornerDp: Dp = 16.dp,
    val small: Shape = RoundedRectangle(8.dp, style),
    val chip: Shape = RoundedRectangle(10.dp, style),
    val input: Shape = RoundedRectangle(14.dp, style),
    val button: Shape = RoundedRectangle(12.dp, style),
    val innerCard: Shape = RoundedRectangle(12.dp, style),
    val menu: Shape = RoundedRectangle(14.dp, style),
    val card: Shape = RoundedRectangle(14.dp, style),
    val cardLarge: Shape = RoundedRectangle(16.dp, style),
    val sheet: Shape = UnevenRoundedRectangle(
        topStart = 24.dp,
        topEnd = 24.dp,
        bottomEnd = 0.dp,
        bottomStart = 0.dp,
        style = style
    ),
    val dialog: Shape = RoundedRectangle(18.dp, style),
    val pill: Shape = Capsule(style)
) {
    fun scaled(baseDp: Dp, minDp: Dp = 2.dp): RoundedRectangle =
        RoundedRectangle((baseDp.value * scale).dp.coerceAtLeast(minDp), style)

    fun uneven(
        topStart: Dp,
        topEnd: Dp,
        bottomEnd: Dp,
        bottomStart: Dp
    ): UnevenRoundedRectangle = UnevenRoundedRectangle(
        topStart = (topStart.value * scale).dp,
        topEnd = (topEnd.value * scale).dp,
        bottomEnd = (bottomEnd.value * scale).dp,
        bottomStart = (bottomStart.value * scale).dp,
        style = style
    )

    companion object {
        fun from(cornerStyle: UiCornerStyle, cornerScale: Float): QFunShapes {
            val s = cornerScale.coerceIn(0.60f, 1.25f)
            val kyantStyle = cornerStyle.toKyantStyle()
            val inputDp = (14f * s).dp
            val cardDp = (14f * s).dp
            val cardLargeDp = (16f * s).dp
            val sheetTopDp = (24f * s).dp
            return QFunShapes(
                cornerStyle = cornerStyle,
                scale = s,
                style = kyantStyle,
                inputCornerDp = inputDp,
                cardCornerDp = cardDp,
                cardLargeCornerDp = cardLargeDp,
                small = RoundedRectangle((8f * s).dp, kyantStyle),
                chip = RoundedRectangle((10f * s).dp, kyantStyle),
                input = RoundedRectangle(inputDp, kyantStyle),
                button = RoundedRectangle((12f * s).dp, kyantStyle),
                innerCard = RoundedRectangle((12f * s).dp, kyantStyle),
                menu = RoundedRectangle((14f * s).dp, kyantStyle),
                card = RoundedRectangle(cardDp, kyantStyle),
                cardLarge = RoundedRectangle(cardLargeDp, kyantStyle),
                sheet = UnevenRoundedRectangle(
                    topStart = sheetTopDp,
                    topEnd = sheetTopDp,
                    bottomEnd = 0.dp,
                    bottomStart = 0.dp,
                    style = kyantStyle
                ),
                dialog = RoundedRectangle((18f * s).dp, kyantStyle),
                pill = Capsule(kyantStyle)
            )
        }
    }
}
