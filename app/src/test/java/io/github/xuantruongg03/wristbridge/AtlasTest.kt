package io.github.xuantruongg03.wristbridge

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AtlasTest {
    private val now = 1797821234000L
    private val envelope = """{"v":1,"type":"wristkit.trail.put","id":"$now-2","session":$now,"part":1,"points":[[$now,10800000,106700000,8]]}"""
    private fun unpack(text: String) = WatchTrail.parse(text.toByteArray(), now)

    @Test fun xmsReceiptsAreScopedAndDoNotEchoPositions() {
        val trail = requireNotNull(unpack(envelope))
        assertEquals(Fix(now, Position(10.8,106.7), 8f, now, FixSource.WATCH), trail.points.single())
        for (ok in listOf(true, false)) {
            val ack = JSONObject(trail.receipt(ok).decodeToString())
            assertFalse(ack.has("points"))
            assertEquals(ok, ack.getBoolean("ok"))
            assertEquals(now, ack.getLong("session"))
            assertEquals(1, ack.getInt("part"))
            assertEquals("$now-2", ack.getString("id"))
            assertEquals("wristkit.trail.ack", ack.getString("type"))
        }
        assertEquals(trail.points, unpack(envelope)!!.points)
    }

    @Test fun rejectsInvalidCoordinatesBadAccuracyStaleProtocolOverflowAndFutureTime() {
        for (bad in listOf(envelope.replace("10800000", "91000000"), envelope.replace("106700000","1.25"),
            envelope.replace("8]]", "51]]"), envelope.replace("8]]", "0]]"), envelope.replace("put","ack"),
            envelope.replace("part\":1","part\":300"), envelope.replace(now.toString(),(now+301000).toString()),
            envelope + " ".repeat(1024), "null", envelope.replace("[[$now", "[[$now,1,1,3],[$now"))) {
            assertNull(unpack(bad))
        }
    }

    @Test fun albumsMatchSeparateAmbientArtwork() {
        val daily = BundledFace.DAILY.album()
        val panda = BundledFace.PANDA.album()
        assertEquals(13,daily.size)
        assertEquals(8,panda.size)
        assertEquals(21,(daily+panda).map { it.image }.distinct().size)
        assertTrue(daily.last().hint.contains("12 vạch giờ"))
        assertEquals("2.5",BundledFace.DAILY.revision)
        assertTrue(daily.last().hint.contains("trắng dịu"))
    }

    @Test fun watchAndPhoneAreDifferentSourcesAndBothArchipelagosAreInTheOverview() {
        val watch = unpack(envelope)!!.points.first()
        assertFalse(watch.copy(at=now+4000,source=FixSource.PHONE).follows(watch))
        assertEquals(listOf("Hoàng Sa","Trường Sa"), archipelagos.map { it.first })
        for ((_, islands) in archipelagos) for ((_, point) in islands) {
            val world = point.project()
            assertTrue(world.x in countryFrame.first().x..countryFrame.last().x)
            assertTrue(world.y in countryFrame.first().y..countryFrame.last().y)
        }
    }
}
