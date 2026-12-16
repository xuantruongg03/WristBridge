package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

val Mint = Color(0xFF61EAD2)
val Ink = Color(0xFF10233F)

@Composable
fun WatchArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val unit = size.minDimension / 168f
        translate(center.x, center.y) {
            scale(unit, unit, Offset.Zero) {
                val silver = Color(0xFFCDD9E6)
                val steel = Color(0xFF475C71)
                fun bevel(radius: Float) = Brush.linearGradient(
                    listOf(steel, silver, Color.White, steel, Color(0xFF253549), silver, steel),
                    Offset(-radius, -radius), Offset(radius, radius)
                )
                for (r in listOf(72f, 90f, 108f, 126f)) {
                    drawCircle(Mint.copy(alpha = 0.12f), r, Offset.Zero, style = Stroke(0.8f))
                }
                drawCircle(Mint, 2.8f, Offset(-72f, -54f))
                drawCircle(Mint.copy(alpha = 0.3f), 6f, Offset(-72f, -54f))
                rotate(14f, Offset.Zero) {
                    drawRoundRect(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF19293E), Color(0xFF475F76), Color(0xFF263C54), Color(0xFF162639)),
                            -32f, 32f
                        ), Offset(-32f, -180f), Size(64f, 360f), CornerRadius(12f)
                    )
                    for (i in -3..3) {
                        drawLine(Color.White.copy(alpha = 0.06f), Offset(i * 8f, -160f), Offset(i * 8f, 160f), 1f)
                    }
                    drawRoundRect(bevel(36f), Offset(54f, -26f), Size(8f, 15f), CornerRadius(3f))
                    drawRoundRect(steel, Offset(54f, 14f), Size(5f, 14f), CornerRadius(2f))
                    drawCircle(Color(0x44000000), 62f, Offset(2f, 4f))
                    drawCircle(bevel(53f), 59f, Offset.Zero)
                    drawCircle(Color(0xFF050D18), 55f, Offset.Zero)
                    drawCircle(Brush.radialGradient(listOf(Ink, Color(0xFF030B16)), Offset(-20f, -28f), 76f), 50f, Offset.Zero)
                    repeat(60) { i ->
                        rotate(6f * i, Offset.Zero) {
                            val large = i % 5 == 0
                            drawLine(
                                if (large) silver else steel,
                                Offset(0f, -49f), Offset(0f, if (large) -43f else -46.5f),
                                if (large) 2f else 0.9f, StrokeCap.Round
                            )
                        }
                    }
                    drawArc(Mint, 28f, 128f, false, Offset(-36f, -36f), Size(72f, 72f), style = Stroke(3f, cap = StrokeCap.Round))
                    drawArc(Color(0xFF54A0FF), 54f, 92f, false, Offset(-30f, -30f), Size(60f, 60f), style = Stroke(3f, cap = StrokeCap.Round))
                    drawLine(Color.White, Offset.Zero, Offset(-24f, -13f), 5f, StrokeCap.Round)
                    drawLine(Color.White, Offset.Zero, Offset(31f, -21f), 3.4f, StrokeCap.Round)
                    drawLine(Mint, Offset(-4f, 8f), Offset(17f, -39f), 1.2f, StrokeCap.Round)
                    drawCircle(Mint, 4.4f, Offset.Zero)
                    drawCircle(Ink, 2f, Offset.Zero)
                }
            }
        }
    }
}
