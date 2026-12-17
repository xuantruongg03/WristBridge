package io.github.xuantruongg03.wristbridge

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import javax.crypto.KeyGenerator
import javax.crypto.AEADBadTagException

class JourneyTest {
    private fun fix(minute: Int, x: Double = 0.0, session: Long = 1) =
        Fix(1_700_000_000_000L + minute * 60_000L, Position(0.0, x), 6f, session)

    @Test fun noDataAndOneObservationHaveNoDistanceOrDwell() {
        assertEquals(Journey(), summarize(emptyList()))
        val one = summarize(listOf(fix(0)))
        assertEquals(fix(0), one.last)
        assertEquals(0L, one.observedMs)
        assertEquals(0.0, one.meters, 0.0)
        assertTrue(one.stays.isEmpty())
    }

    @Test fun dropInvalidStaleOrVeryInaccurateObservations() {
        val samples = listOf(fix(0), fix(1, Double.NaN), fix(2, 182.0),
            fix(3).copy(accuracy = 51f), fix(3).copy(accuracy = 0f),
            fix(4).copy(point = Position(-91.0, 0.0)), fix(4).copy(accuracy = Float.NaN),
            fix(0, 0.1), fix(-1), fix(4, 0.002).copy(accuracy = 50f))
        val t = summarize(samples)
        assertEquals(2, t.tracks.single().points.size)
        assertEquals(222.39, t.meters, 0.1)
        assertEquals(240_000L, t.observedMs)
    }

    @Test fun collapseGpsNoiseInsteadOfAccumulatingKilometersAtHome() {
        val day = summarize((0 until 1440).map { fix(it, if (it%2 == 0) 0.00008 else -0.00008) })
        assertEquals(0.0, day.meters, 0.0)
        val stop = day.stays.single()
        assertEquals(1439 * 60_000L, stop.until - stop.from)
        assertEquals(0.0, stop.center.lon, 1e-7)
    }

    @Test fun twoStopsSeparatedByAWalk() {
        val t = summarize((0..5).map { fix(it) } + fix(6, 0.001) + (7..14).map { fix(it, 0.002) })
        assertEquals(2, t.stays.size)
        assertEquals(222.39, t.meters, 0.1)
        assertEquals(14 * 60_000L, t.observedMs)
        assertEquals(5 * 60_000L, t.stays.first().until - t.stays.first().from)
        assertEquals(7 * 60_000L, t.stays.last().until - t.stays.last().from)
    }

    @Test fun breaksOnSignalLossNewSessionDeviceChangeAndImpossibleSpeed() {
        val t = summarize(listOf(fix(0), fix(4), fix(10), fix(12), fix(13, session = 2),
            fix(14, session = 2).copy(source = FixSource.WATCH), fix(15), fix(16, 20.0)))
        assertEquals(6, t.tracks.size)
        assertEquals(FixSource.WATCH, t.tracks[3].source)
        assertEquals(0.0, t.meters, 0.0)
        assertEquals(6 * 60_000L, t.observedMs)
        assertTrue(t.stays.isEmpty())
    }

    @Test fun dayUsesLocalMidnightsAndHandlesClockChanges() {
        val zone = ZoneId.of("America/New_York")
        val day = LocalDate.of(2026,3,8)
        val r = day.bounds(zone)
        assertEquals(23 * 3600_000L, r.last - r.first + 1)
        assertEquals(r.last + 1, day.plusDays(1).bounds(zone).first)
        val vn = day.bounds(ZoneId.of("Asia/Ho_Chi_Minh"))
        assertEquals(24 * 3600_000L, vn.last - vn.first + 1)
        assertEquals(java.time.Instant.parse("2026-03-07T17:00:00Z").toEpochMilli(), vn.first)
    }

    @Test fun projectionPreservesLatitudeDirectionClampsPolesAndWrapsLongitude() {
        assertEquals(World(0.5,0.5), Position(0.0,0.0).project())
        assertTrue(Position(21.0,105.0).project().y < 0.5)
        assertEquals(0.0, Position(90.0,0.0).project().y, 1e-7)
        assertEquals(1.0, Position(-90.0,0.0).project().y, 1e-7)
        val a = Position(0.0,179.9999)
        val b = Position(0.0,-179.9999)
        assertEquals(22.24, a.metersTo(b), 0.02)
        val c = Camera.fit(listOf(a.project(), b.project()), 1.0, 1.0)
        assertTrue(c.zoom >= 15)
        assertEquals(0.0, c.center.dx(World(0.0,0.5)), 1e-7)
        assertEquals(16.0, Camera.fit(listOf(a.project()),1.0,1.0).zoom, 0.0)
    }

    @Test fun encryptedCoordinatesAreBoundToTheirTimestampAndRejectChanges() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val observation = fix(1,105.8)
        val bytes = JourneyCipher.encode(key, observation)
        assertFalse(bytes.contentEquals(JourneyCipher.encode(key, observation)))
        assertEquals(observation, JourneyCipher.decode(key, observation.at, bytes))
        assertThrows(AEADBadTagException::class.java) { JourneyCipher.decode(key, observation.at + 1, bytes) }
        bytes[15] = (bytes[15].toInt() xor 1).toByte()
        assertThrows(AEADBadTagException::class.java) { JourneyCipher.decode(key, observation.at, bytes) }
    }
}
