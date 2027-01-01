package io.github.xuantruongg03.wristbridge

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.*

internal data class Position(val lat: Double, val lon: Double) {
    val valid get() = lat in -90.0..90.0 && lon in -180.0..180.0
    fun metersTo(other: Position): Double {
        val a = Math.toRadians(lat)
        val b = Math.toRadians(other.lat)
        val h = sin((b - a) / 2).pow(2) + cos(a) * cos(b) * sin(Math.toRadians(other.lon - lon) / 2).pow(2)
        return 12_742_000 * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }
}

internal enum class FixSource(val label: String) { PHONE("GPS điện thoại"), WATCH("GPS đồng hồ") }

internal data class Fix(
    val at: Long, val point: Position, val accuracy: Float, val session: Long,
    val source: FixSource = FixSource.PHONE
) {
    val valid get() = point.valid && accuracy > 0f && accuracy <= 50f && at > 0
    fun follows(last: Fix): Boolean {
        if (source != last.source || session != last.session || at <= last.at || at - last.at > 300_000) return false
        return point.metersTo(last.point) <= (at - last.at) * 0.09 + accuracy + last.accuracy
    }
}

internal data class Stay(val center: Position, val from: Long, val until: Long, val source: FixSource)
internal data class Track(val source: FixSource, val points: List<Position>)
internal data class Journey(
    val tracks: List<Track> = emptyList(), val stays: List<Stay> = emptyList(),
    val meters: Double = 0.0, val observedMs: Long = 0, val last: Fix? = null, val samples: Int = 0
)

internal fun LocalDate.bounds(zone: ZoneId): LongRange =
    atStartOfDay(zone).toInstant().toEpochMilli() until plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

// Only consecutive observations count. Never infer movement or time across a gap or a restart.
internal fun summarize(fixes: List<Fix>): Journey {
    val samples = mutableListOf<Fix>()
    for (f in fixes) if (f.valid && f.at > (samples.lastOrNull()?.at ?: 0)) samples.add(f)
    val tracks = mutableListOf<Track>()
    val stays = mutableListOf<Stay>()
    var meters = 0.0
    var observed = 0L
    var start = 0
    while (start < samples.size) {
        var end = start + 1
        while (end < samples.size && samples[end].follows(samples[end - 1])) end++
        observed += samples[end - 1].at - samples[start].at
        val path = mutableListOf<Position>()
        var i = start
        while (i < end) {
            val first = samples[i]
            var j = i + 1
            // A fixed anchor prevents a slow walk from dragging a stop along with it.
            while (j < end && samples[j].point.metersTo(first.point) <= 60.0) j++
            if (samples[j - 1].at - first.at >= 300_000) {
                val group = samples.subList(i, j)
                val lon = first.point.lon + group.sumOf { deltaLon(it.point.lon - first.point.lon) } / group.size
                val center = Position(group.sumOf { it.point.lat } / group.size, deltaLon(lon))
                stays.add(Stay(center, first.at, samples[j - 1].at, first.source))
                path.add(center)
                i = j
            } else {
                path.add(first.point)
                i++
            }
        }
        meters += path.zipWithNext { a, b -> a.metersTo(b) }.sum()
        tracks.add(Track(samples[start].source, path))
        start = end
    }
    return Journey(tracks, stays, meters, observed, samples.lastOrNull(), samples.size)
}

private fun deltaLon(angle: Double) = angle - 360 * floor((angle + 180) / 360)

// Web Mercator in normalized world coordinates. Use the nearest copy across the antimeridian.
internal data class World(val x: Double, val y: Double) {
    fun dx(origin: World) = (x - origin.x).let { it - round(it) }
    fun move(u: Double, v: Double) = World(x + u - floor(x + u), (y + v).coerceIn(0.0, 1.0))
}
internal fun Position.project(): World {
    val radians = Math.toRadians(lat.coerceIn(-85.05112878, 85.05112878))
    return World((lon + 180) / 360, ((1 - asinh(tan(radians)) / PI) / 2).coerceIn(0.0, 1.0))
}

internal data class Camera(val center: World, val zoom: Double) {
    fun span(tilePx: Double) = tilePx * 2.0.pow(zoom)
    companion object {
        fun fit(points: List<World>, widthInTiles: Double, heightInTiles: Double): Camera {
            val first = points.firstOrNull() ?: return Camera(Position(16.3, 106.4).project(), 4.0)
            val left = points.minOf { it.dx(first) }
            val right = points.maxOf { it.dx(first) }
            val top = points.minOf { it.y }
            val bottom = points.maxOf { it.y }
            val zoom = log2(min(widthInTiles / (right - left), heightInTiles / (bottom - top)))
            return Camera(first.move((left + right) / 2, (top + bottom) / 2 - first.y), zoom.coerceIn(2.0, 16.0))
        }
    }
}
