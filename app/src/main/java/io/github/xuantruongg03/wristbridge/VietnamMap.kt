package io.github.xuantruongg03.wristbridge

import android.content.res.Resources
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import org.json.JSONArray

// Natural Earth 1:50m, simplified for the regional overview. The island markers locate
// geographic features, not polygon boundaries. Never infer a track or a stay from a label.
internal class Coast(val vietnam: Boolean, val ring: List<World>)
internal fun readCoasts(resources: Resources): List<Coast> {
    val rows = JSONArray(resources.openRawResource(R.raw.vietnam).bufferedReader().use { it.readText() })
    return List(rows.length()) { i ->
        val a = rows.getJSONArray(i)
        Coast(a.getInt(0) == 1, List((a.length()-1)/2) { j ->
            Position(a.getInt(2*j+2)/1000.0, a.getInt(2*j+1)/1000.0).project()
        })
    }
}

internal val countryFrame = listOf(Position(25.4,99.0), Position(5.2,122.4)).map { it.project() }
internal val archipelagos = listOf(
    "Hoàng Sa" to listOf("Hoàng Sa" to Position(16.537,111.601), "Phú Lâm" to Position(16.833,112.333),
        "Tri Tôn" to Position(15.782,111.203), "Quang Ảnh" to Position(16.45,111.51)),
    "Trường Sa" to listOf("Trường Sa" to Position(8.644,111.920), "Song Tử Tây" to Position(11.43,114.33),
        "Ba Bình" to Position(10.378,114.365), "Nam Yết" to Position(10.18,114.368),
        "Sinh Tồn" to Position(9.884,114.327), "Trường Sa Đông" to Position(8.928,112.36),
        "An Bang" to Position(7.89,112.924), "Sơn Ca" to Position(10.38,114.48))
)

internal fun DrawScope.drawVietnam(coasts: List<Coast>, regional: Boolean, zoom: Double, offset: (World) -> Offset) {
    val ink = Color(0xff104f53)
    val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        strokeJoin = Paint.Join.ROUND
    }
    fun title(text: String, at: Offset, sizeDp: Int, colorInt: Int = 0xff153f50.toInt()) {
        label.textSize = sizeDp.dp.toPx()
        label.style = Paint.Style.STROKE
        label.strokeWidth = 3.dp.toPx()
        label.color = 0xefffffff.toInt()
        val canvas = drawContext.canvas.nativeCanvas
        canvas.drawText(text, at.x, at.y, label)
        label.style = Paint.Style.FILL
        label.color = colorInt
        canvas.drawText(text, at.x, at.y, label)
    }
    if (regional) {
        drawRect(Color(0xffd3ebf7))
        for (coast in coasts) {
            val path = Path()
            for ((index, p) in coast.ring.withIndex()) {
                val w = offset(p)
                if (index == 0) path.moveTo(w.x,w.y) else path.lineTo(w.x,w.y)
            }
            path.close()
            drawPath(path, if (coast.vietnam) Color(0xff73c9b1) else Color(0xfff1f0e4))
            drawPath(path, if (coast.vietnam) ink else Color(0xffbecbbf), style = Stroke(0.65.dp.toPx()))
        }
        title("VIỆT NAM", offset(Position(18.2,104.4).project()), 12)
        for ((name,city) in listOf("Hà Nội" to Position(21.03,105.85),"Đà Nẵng" to Position(16.06,108.2),
            "TP.HCM" to Position(10.78,106.7))) {
            val at = offset(city.project())
            drawCircle(ink,2.2.dp.toPx(),at)
            title(name,at-Offset(0f,5.dp.toPx()),10)
        }
    }
    if (!regional && zoom < 4.0) return
    for ((name, islands) in archipelagos) {
        for ((island, location) in islands) {
            val point = offset(location.project())
            drawCircle(Color.White,3.dp.toPx(),point)
            drawCircle(ink,2.dp.toPx(),point)
            if (zoom >= 9.0 && zoom < 14.0) title(island,point-Offset(0f,7.dp.toPx()),11)
        }
        if (regional || zoom < 9.0) {
            val pt = if (name == "Hoàng Sa") Position(16.8,112.7) else Position(11.6,114.2)
            title("QĐ. $name",offset(pt.project())-Offset(0f,6.dp.toPx()),11)
        }
    }
}
