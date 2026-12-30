package io.github.xuantruongg03.wristbridge.protocol

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WatchSessionTest {
    @get:Rule val dir = TemporaryFolder()

    private fun testKey() = ByteArray(16) { it.toByte() }
    private val manifest = """{"package":"org.example.wrist","name":"Wrist Test","versionCode":9,"versionName":"1.2"}"""
    private fun zip(json: String = manifest, entry: String = "main.js", bytes: Int = 40000): ByteArray {
        val buf = ByteArrayOutputStream()
        ZipOutputStream(buf).use {
            it.putNextEntry(ZipEntry("manifest.json"))
            it.write(json.toByteArray())
            it.closeEntry()
            it.putNextEntry(ZipEntry(entry))
            it.write(ByteArray(bytes).apply { java.util.Random(7).nextBytes(this) })
            it.closeEntry()
        }
        return buf.toByteArray()
    }

    private fun runPeer(peer: SimulatedWatch = SimulatedWatch(), block: (WatchSession) -> Unit) {
        peer.use {
            val v = VersionProbe.exchange(it.input, it) {}
            assertEquals(3, v)
            WatchSession.start(it.input, it, v).use { session ->
                val key = testKey()
                try {
                    session.authenticate(key)
                } finally {
                    assertArrayEquals(ByteArray(16), key)
                }
                block(session)
            }
        }
    }

    @Test(timeout = 10000) fun noticeUsesEncryptedSessionAndOnlyWaitsForLinkAck() {
        val peer = SimulatedWatch()
        val msg = WatchNotice(38, "org.example", "Tin nhắn", "Chào", "Hẹn gặp", 1797821234000)
        runPeer(peer) { link ->
            assertThrows(IllegalStateException::class.java) { link.postNotice(msg) }
            link.listApps()
            assertTrue(link.postNotice(msg))
            assertEquals(1, link.listApps().size)
        }
        val data = peer.notices.single()
        assertEquals("org.example", data.text(1))
        assertEquals("Tin nhắn", data.text(2))
        assertEquals("Chào", data.text(3))
        assertEquals("Hẹn gặp", data.text(5))
        assertEquals(15, data.text(6).length)
        assertEquals(38, data.int(7))
        assertEquals(0, data.int(11))
        assertEquals("wb-38", data.text(12))
        assertEquals(0, data.int(13))
    }

    @Test fun independentHmacAndCcmVector() {
        fun hex(value: String) = value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val phone = ByteArray(16) { (it + 16).toByte() }
        val watch = ByteArray(16) { (it + 32).toByte() }
        val signature = hex("17aa8eecac21d9d71cba6ea653d126d77abc2f4d0357f1cce01d433d40e42235")
        SessionKeys.derive(testKey(), phone, watch, signature).use {
            val confirm = Fields(it.confirmation(phone, watch)).nested(3).nested(32)
            assertArrayEquals(hex("7e6e4d786282c1af4441b2ed315da93c8ae2c820a72df584d62315d73913a9dc"), confirm.bytes(1))
            assertArrayEquals(hex("806da21774fd2fa931683c49eb4ac1b650bf6f4e206d"), confirm.bytes(2))
        }
        assertArrayEquals(hex("08141000"), command(20, 0))
    }

    @Test(timeout = 12000) fun fullInstallAcrossSequenceWrapWithNackAndResume() {
        val data = zip()
        val peer = SimulatedWatch().apply { nackOnce = true; offset = 101 }
        RpkPackage.stage(data.inputStream(), dir.root).use { app ->
            assertEquals("1.2", app.versionName)
            assertEquals("Wrist Test", app.name)
            runPeer(peer) { session ->
                assertEquals("Clock", session.listApps().single().label)
                val stages = mutableListOf<InstallStep>()
                val counts = mutableListOf<Int>()
                session.install(app, { stages.add(it) }, { p -> if (counts.lastOrNull() != p.acknowledged) counts.add(p.acknowledged) })
                assertEquals(InstallStep.entries.toList(), stages)
                assertTrue(peer.partCount > 256)
                assertEquals(peer.partCount, counts.last())
                assertEquals(counts.distinct().sorted(), counts)
                assertEquals(2, session.listApps().size)
            }
        }
        assertEquals(1, peer.installCount)
        val raw = peer.payload.toByteArray()
        assertArrayEquals(byteArrayOf(0, 64), raw.copyOf(2))
        assertArrayEquals(MessageDigest.getInstance("MD5").digest(data), raw.copyOfRange(2, 18))
        val buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(data.size - 101, buf.getInt(18))
        assertArrayEquals(data.copyOfRange(101, data.size), raw.copyOfRange(22, raw.size - 4))
        assertEquals(CRC32().apply { update(raw, 0, raw.size - 4) }.value.toInt(), buf.getInt(raw.size - 4))
        assertTrue(dir.root.listFiles()!!.isEmpty())
    }

    @Test fun deviceProofAndConfirmationMustBothPass() {
        for (peer in listOf(SimulatedWatch().apply { badProof = true }, SimulatedWatch().apply { allow = false })) {
            assertThrows(WatchFailure::class.java) { runPeer(peer) { fail() } }
            assertFalse(peer.verified)
            assertTrue(peer.commands.all { it.first == 1 })
            assertEquals(if (peer.badProof) 1 else 2, peer.commands.size)
        }
    }

    private fun s5() = SimulatedWatch().apply { packetSize = 32768; sliceBytes = 32768 }

    @Test(timeout = 6000) fun fiveS5PartsSurvive512ByteWritesWithCumulativeAcks() {
        val bytes = zip(bytes = 140000)
        val peer = s5()
        val events = mutableListOf<TransferProgress>()
        RpkPackage.stage(bytes.inputStream(), dir.root).use { app ->
            runPeer(peer) { session ->
                session.listApps()
                session.install(app, {}, events::add)
            }
        }
        assertEquals(512, peer.largestWrite)
        assertEquals((1..5).toList(), peer.attempts)
        assertEquals(listOf(0, 3, 5), events.map { it.acknowledged }.distinct())
        assertTrue(events.all { it.written - it.acknowledged in 0..3 && it.total == 5 })
        val raw = peer.payload.toByteArray()
        assertArrayEquals(bytes, raw.copyOfRange(22, raw.size - 4))
        assertEquals(CRC32().apply { update(raw, 0, raw.size - 4) }.value,
            ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).getInt(raw.size - 4).toLong() and 0xffffffffL)
    }

    @Test(timeout = 6000) fun zeroOfFiveAcknowledgedCanMeanThreePartsWritten() {
        val peer = s5().apply { dropBeforeAck = true }
        val events = mutableListOf<TransferProgress>()
        RpkPackage.stage(zip(bytes = 140000).inputStream(), dir.root).use { app ->
            val error = assertThrows(SppIoFailure::class.java) {
                runPeer(peer) { it.listApps(); it.install(app, {}, events::add) }
            }
            assertFalse(error.writing)
            assertEquals(3, events.last().written)
            assertEquals(0, events.last().acknowledged)
            assertEquals(5, events.last().total)
            assertEquals(listOf(1, 2, 3), peer.attempts)
        }
    }

    @Test(timeout = 6000) fun failedPartialWriteDoesNotCountAsWritten() {
        val peer = s5().apply { failWriteAt = 1024 }
        val events = mutableListOf<TransferProgress>()
        RpkPackage.stage(zip().inputStream(), dir.root).use { app ->
            val failure = assertThrows(SppIoFailure::class.java) {
                runPeer(peer) { it.listApps(); it.install(app, {}, events::add) }
            }
            assertTrue(failure.writing)
            assertEquals(1024, failure.writtenBytes)
            assertEquals(32776, failure.frameSize)
            assertEquals(0, events.last().written)
            assertEquals(0, events.last().acknowledged)
            assertEquals(0, peer.partCount)
        }
    }

    @Test fun firmwareCanProvideOrderedSystemAppsInstead() {
        runPeer(SimulatedWatch().apply { systemApps = true }) {
            assertEquals(WatchApp("org.test.clock", "Clock", 0), it.listApps().single())
        }
    }

    @Test(timeout = 4000) fun idleReadEofIsDistinctFromBadFramesAndSessionEnd() {
        fun checkFailure(bytes: ByteArray): IOException {
            val config = L1Probe.Config(32768, 3, null)
            SppTransport(bytes.inputStream(), ByteArrayOutputStream(), config).use { link ->
                return assertThrows(IOException::class.java) { while (true) link.idle() }
            }
        }
        val eof = checkFailure(byteArrayOf()) as SppIoFailure
        assertFalse(eof.writing)
        assertTrue(eof.error is java.io.EOFException)
        assertTrue(checkFailure(byteArrayOf(1, 2)) is L1Probe.InvalidFrame)
        assertTrue(checkFailure(L1Probe.frame(2, 0, byteArrayOf(1))) is L1Probe.SessionEnded)
    }

    @Test(timeout = 4000) fun idleDataIsAcknowledgedEvenWithoutAUserAction() {
        val config = L1Probe.Config(32768, 3, null)
        val raw = L1Probe.frame(3, 0, byteArrayOf(2, 1, 0))
        val response = ByteArrayOutputStream()
        SppTransport(raw.inputStream(), response, config).use { link ->
            while (response.size() == 0) link.idle()
            assertArrayEquals(L1Probe.frame(1, 0), response.toByteArray())
        }
        val broken = object : java.io.OutputStream() {
            override fun write(b: Int): Unit = throw IOException("broken pipe")
        }
        SppTransport(raw.inputStream(), broken, config).use { link ->
            val error = assertThrows(SppIoFailure::class.java) { while (true) link.idle() }
            assertTrue(error.writing)
        }
    }

    @Test fun refusedOrMismatchedTransferNeverWritesFile() {
        RpkPackage.stage(zip().inputStream(), dir.root).use { app ->
            for (peer in listOf(SimulatedWatch().apply { reject = 3 },
                    SimulatedWatch().apply { massIdMismatch = true },
                    SimulatedWatch().apply { offset = app.size + 1 })) {
                assertThrows(WatchFailure::class.java) {
                    runPeer(peer) { it.listApps(); it.install(app, {}, {}) }
                }
                assertEquals(0, peer.partCount)
            }
        }
    }

    @Test(timeout = 12000) fun finalAckIsNotInstallationAndPackageMustMatch() {
        RpkPackage.stage(zip().inputStream(), dir.root).use { app ->
            for (peer in listOf(SimulatedWatch().apply { lostResult = true },
                    SimulatedWatch().apply { resultCode = 2 },
                    SimulatedWatch().apply { resultPackage = "org.example.other" })) {
                assertThrows(IOException::class.java) {
                    runPeer(peer) { it.listApps(); it.install(app, {}, {}) }
                }
                assertTrue(peer.partCount > 0)
            }
        }
    }

    @Test(timeout = 6000) fun receivedVerdictSurvivesBrokenAckWithoutOverridingFailureOrPackageChecks() {
        RpkPackage.stage(zip().inputStream(), dir.root).use { app ->
            for (early in listOf(true, false)) {
                val peer = s5().apply { failVerdictAck = true; earlyResult = early }
                runPeer(peer) { it.listApps(); it.install(app, {}, {}) }
                assertEquals(1, peer.installCount)
            }
            for (peer in listOf(s5().apply { failVerdictAck = true; resultCode = 2 },
                    s5().apply { failVerdictAck = true; resultPackage = "org.example.other" })) {
                assertThrows(WatchFailure::class.java) {
                    runPeer(peer) { it.listApps(); it.install(app, {}, {}) }
                }
                assertEquals(1, peer.installCount)
            }
        }
    }

    @Test(timeout = 12000) fun earlyResultAndBareSuccessNeedAConfirmedPackage() {
        RpkPackage.stage(zip().inputStream(), dir.root).use { app ->
            val peer = SimulatedWatch().apply { earlyResult = true; bareResult = true }
            runPeer(peer) {
                it.listApps()
                it.install(app, {}, {})
            }
            assertEquals(2, peer.commands.count { it == 20 to 0 })
            val stale = SimulatedWatch().apply { bareResult = true; listedVersion = 8 }
            assertThrows(WatchFailure::class.java) {
                runPeer(stale) { it.listApps(); it.install(app, {}, {}) }
            }
        }
    }

    @Test fun invalidAndTamperedPackagesAreRejected() {
        for (bad in listOf(byteArrayOf(1,2), zip("{}"), zip(manifest, "../bad"),
            zip(manifest.replace(":9", ":0")), zip(manifest.replace(":9", ":9,\"versionCode\":8")))) {
            assertThrows(WatchFailure::class.java) { RpkPackage.stage(bad.inputStream(), dir.root) }
        }
        assertEquals(0, dir.root.listFiles()!!.size)
        RpkPackage.stage(zip().inputStream(), dir.root).use { app ->
            val peer = SimulatedWatch()
            app.file.appendBytes(byteArrayOf(0))
            assertThrows(WatchFailure::class.java) {
                runPeer(peer) { it.listApps(); it.install(app, {}, {}) }
            }
            assertEquals(0, peer.installCount)
        }
    }

    @Test fun missingOrDuplicateStatusNeverMeansSuccess() {
        assertThrows(WatchFailure::class.java) { Fields(byteArrayOf()).int(1) }
        assertThrows(WatchFailure::class.java) { Fields(byteArrayOf(8, 0, 8, 0)).int(1) }
    }

    private fun faceTransfer(peer: SimulatedWatch, dial: Mochi = Mochi.ORIGINAL) {
        val bytes = ByteArray(1200) { it.toByte() }
        val file = dir.newFile().apply { writeBytes(bytes) }
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val md5 = MessageDigest.getInstance("MD5").digest(bytes)
        val face = RpkPackage(file, dial.id, "Mochi", 65536, dial.revision, bytes.size, hash, md5, dial)
        peer.face = true
        runPeer(peer) { session ->
            session.listApps()
            session.install(face, {}, {})
        }
        val sent = peer.payload.toByteArray()
        assertEquals(16, sent[1].toInt())
        assertArrayEquals(bytes,sent.copyOfRange(22,sent.size-4))
        assertEquals(listOf(4 to 0, 4 to 4, 22 to 0),peer.commands.takeLast(3))
    }

    @Test(timeout = 12000) fun faceRequiresSeparateListPrepareMassAndMatchingReport() {
        faceTransfer(SimulatedWatch().apply { resultCode = 2; earlyResult = true })
        faceTransfer(SimulatedWatch().apply { resultCode = 3; faceOldStatus = true })
        for (peer in listOf(SimulatedWatch().apply { resultCode = 2; faceWrongId = true },
                SimulatedWatch().apply { resultCode = 0 }, SimulatedWatch().apply { resultCode = 1 })) {
            assertThrows(WatchFailure::class.java) { faceTransfer(peer) }
        }
    }

    @Test(timeout = 12000) fun noWatchFaceBytesOnDuplicateOrRefusal() {
        for (peer in listOf(SimulatedWatch().apply { faceAlreadyInstalled = true },
                SimulatedWatch().apply { reject = 3 },SimulatedWatch().apply { reject = 6; faceOldStatus = true })) {
            assertThrows(WatchFailure::class.java) { faceTransfer(peer) }
            assertEquals(0,peer.payload.size())
            assertFalse(peer.commands.any { it == 4 to 2 || it == 22 to 0 })
        }
    }

    @Test fun faceGateRejectsRenamedApplicationOrForgedHeader() {
        for (data in listOf(zip(),byteArrayOf(0x5a,0xa5.toByte(),0x34,0x12)+ByteArray(8192))) {
            assertThrows(WatchFailure::class.java) { RpkPackage.stageMochi(data.inputStream(),dir.root) }
        }
        assertEquals(0,dir.root.listFiles()!!.size)
    }
    @Test fun faceMetadataRejectsUnconfirmedOrConflictingResponses() {
        fun fields(write: Encoder.() -> Unit) = Fields(encode(write))
        for (reply in listOf(fields {}, fields { number(5,0); nested(9) { text(1,Mochi.ORIGINAL.id); number(2,0) } },
            fields { nested(9) { text(1,"other"); number(2,0) } },
            fields { nested(9) { text(1,Mochi.ORIGINAL.id); number(2,0); number(3,1) } })) {
            assertThrows(WatchFailure::class.java) { Mochi.ORIGINAL.prepare(reply) }
        }
        assertThrows(WatchFailure::class.java) { Mochi.ORIGINAL.inList(fields { nested(1) {} }) }
        assertThrows(WatchFailure::class.java) { Mochi.ORIGINAL.confirm(fields { text(1,Mochi.ORIGINAL.id) }) }
        assertFalse(Mochi.ORIGINAL.inList(fields { nested(1) { nested(1) { text(1,"other") } } }))
    }

    @Test(timeout = 12000) fun newFaceCanCoexistAndRequiresItsOwnVerdict() {
        fun watch() = SimulatedWatch().apply {
            previousFace = "562081726"
            expectedFace = "562081727"
            resultCode = 2
        }
        faceTransfer(watch(), Mochi.LIVELY)
        val duplicate = watch().apply { faceAlreadyInstalled = true }
        assertThrows(WatchFailure::class.java) { faceTransfer(duplicate, Mochi.LIVELY) }
        assertEquals(0, duplicate.payload.size())
        assertThrows(WatchFailure::class.java) {
            faceTransfer(watch().apply { faceWrongId = true }, Mochi.LIVELY)
        }
        val peer = watch()
        runPeer(peer) { session ->
            session.listApps()
            fun request(dial: Mochi) = RpkPackage(dir.newFile(), dial.id, "Mochi", 65536,
                dial.revision, 0, "", ByteArray(16), dial)
            assertFalse(session.hasMochi(request(Mochi.LIVELY)))
            assertTrue(session.hasMochi(request(Mochi.CUB)))
        }
    }

    private fun checkSeparateFace(dial: Mochi, previousId: String, newId: String) {
        fun watch() = SimulatedWatch().apply {
            previousFace = previousId
            expectedFace = newId
            resultCode = 2
        }
        faceTransfer(watch(), dial)
        val duplicate = watch().apply { faceAlreadyInstalled = true }
        assertThrows(WatchFailure::class.java) { faceTransfer(duplicate, dial) }
        assertEquals(0, duplicate.payload.size())
        assertThrows(WatchFailure::class.java) {
            faceTransfer(watch().apply { faceWrongId = true }, dial)
        }
    }

    @Test(timeout = 12000) fun gesturesCanCoexistWithLivelyAndNeverOverwrite() {
        checkSeparateFace(Mochi.GESTURES, "562081727", "562081728")
    }

    @Test(timeout = 12000) fun newCubCanCoexistWithGesturesAndNeverOverwrite() {
        checkSeparateFace(Mochi.CUB_COAT, "562081728", "562081729")
    }

    @Test(timeout = 12000) fun tapDialCanCoexistWithCoatAndNeverOverwrite() {
        checkSeparateFace(Mochi.TAPS, "562081729", "562081730")
    }

    @Test(timeout = 12000) fun groveDialCanCoexistWithTapsAndNeverOverwrite() {
        checkSeparateFace(Mochi.GROVE, "562081730", "562081731")
    }

    @Test(timeout = 12000) fun canopyDialCanCoexistWithGroveAndNeverOverwrite() {
        checkSeparateFace(Mochi.CANOPY, "562081731", "562081732")
    }

    @Test(timeout = 12000) fun portraitDialCanCoexistWithCanopyAndNeverOverwrite() {
        checkSeparateFace(Mochi.PORTRAIT, "562081732", "562081733")
    }

    @Test(timeout = 12000) fun chaseDialCanCoexistWithPortraitAndNeverOverwrite() {
        checkSeparateFace(Mochi.CHASE, "562081733", "562081734")
    }

    @Test(timeout = 12000) fun boundDialCanCoexistWithChaseAndNeverOverwrite() {
        checkSeparateFace(Mochi.BOUND, "562081734", "562081735")
    }

    @Test(timeout = 12000) fun dailyDialCanCoexistWithBoundAndNeverOverwrite() {
        checkSeparateFace(Mochi.DAILY, "562081735", "562081736")
    }

    @Test(timeout = 12000) fun smoothDialCanCoexistWithDailyAndNeverOverwrite() {
        checkSeparateFace(Mochi.SMOOTH, "562081736", "562081737")
    }

    @Test fun invalidFaceExplainsWhatWasReadBeforeOpeningASession() {
        for ((data, label) in listOf(
            byteArrayOf() to "trống", zip() to "ZIP", "<!DOCTYPE html>".toByteArray() to "trang web",
            ByteArray(719) to "719 byte · SHA-256"
        )) {
            val failure = assertThrows(WatchFailure::class.java) {
                RpkPackage.stageMochi(data.inputStream(), dir.root)
            }
            assertTrue(failure.reason, failure.reason.contains(label))
            assertEquals(0, dir.root.listFiles()!!.size)
        }
    }

    @Test fun pinsEachMochiRevisionAndRejectsNearMatches() {
        val old = "4294e6fc1d5676e7624583729c0a9e80a0892fff70238f6b0853128336bfa830"
        val cub = "20ce4c75907a829460e7d9940d0b04576c96df0714e297ab654bda7dd2023ca3"
        assertEquals("1.0", Mochi.verified(old).revision)
        assertEquals("1.1", Mochi.verified(cub).revision)
        val lively = "767b49473930561d078285bc325b4590979712868135cd908bb9349991db1b27"
        assertEquals("1.2", Mochi.verified(lively).revision)
        assertEquals("562081727", Mochi.verified(lively).id)
        val gestures = "3d8782dfef69a6857ba8e933ac85033516b5e840e2459050bb4e9b292de1ff1a"
        assertEquals("1.3", Mochi.verified(gestures).revision)
        assertEquals("562081728", Mochi.verified(gestures).id)
        val coat = "b42ed1f9a6b546d54e8d185caf1c80b42baf716d6ec260eae9ef25be7f2159e7"
        assertEquals("1.4", Mochi.verified(coat).revision)
        assertEquals("562081729", Mochi.verified(coat).id)
        val firstCoat = "2182c9af7a9ed173442f705edf60e3149d6bfa71512f0cbd47f8eddeb6744a35"
        val taps = "4eb6323441fd950b5067a9e8eb5701a4b06ba15169263772d69d52f61899954a"
        assertEquals("562081729", Mochi.verified(firstCoat).id)
        assertEquals("1.4", Mochi.verified(firstCoat).revision)
        assertEquals("562081730", Mochi.verified(taps).id)
        assertEquals("1.5", Mochi.verified(taps).revision)
        val grove = "1ebe873ed97643fb83cdfd6ba1f59246cfcca0d167673e4c5c75965acc74ffa4"
        assertEquals("562081731", Mochi.verified(grove).id)
        assertEquals("1.6", Mochi.verified(grove).revision)
        val canopy = "efccb40dbb70b131f6b78b436658a6760cb93e952d85119af6a5a29f4496ed9c"
        assertEquals("562081732", Mochi.verified(canopy).id)
        assertEquals("1.7", Mochi.verified(canopy).revision)
        val portrait = "c5f72bc47d44f5c172812b56bc493c0a158726fe85125159abb78e36b844b5d2"
        assertEquals("562081733", Mochi.verified(portrait).id)
        assertEquals("1.8", Mochi.verified(portrait).revision)
        val chase = "2757ead43f6d989a84028f17c3b788397e934547f612716649b82ed8760e94de"
        assertEquals("562081734", Mochi.verified(chase).id)
        assertEquals("1.9", Mochi.verified(chase).revision)
        val bound = "04bc2b9453bb3b14f3301153ad97f8b49e849dbfe57d02e3f45edf0041396896"
        assertEquals("562081735", Mochi.verified(bound).id)
        assertEquals("1.10", Mochi.verified(bound).revision)
        val daily = "0a8afc9c431e9d544abc8b45423de803a90601acc3b7db1f8de714c824bce76e"
        assertEquals("562081736", Mochi.verified(daily).id)
        assertEquals("2.0", Mochi.verified(daily).revision)
        val smooth = "be4d7b760b8ce226ddd518842ba6f51e05003bef77a40ebffd119afefaaf6ec9"
        assertEquals("562081737", Mochi.verified(smooth).id)
        assertEquals("2.1", Mochi.verified(smooth).revision)
        val lids = "3adb7d1ac1b14f84d4dede4d696492f49e64e5663fbad5dfebea8c170f28cf91"
        assertEquals("562081740", Mochi.verified(lids).id)
        assertEquals("2.4", Mochi.verified(lids).revision)
        val breath = "5b7d31c1fe3c07491bfcab04b668f82cf71350808968758c84a23ac03952ccff"
        assertEquals("562081741", Mochi.verified(breath).id)
        assertEquals("2.5", Mochi.verified(breath).revision)
        for (hash in listOf(old, cub, lively, gestures, coat, firstCoat, taps, grove, canopy, portrait, chase, bound, daily, smooth, lids, breath)) {
            assertEquals(64, hash.length)
            val different = (if (hash[0] == '0') "1" else "0") + hash.drop(1)
            assertThrows(WatchFailure::class.java) { Mochi.verified(different) }
            assertThrows(WatchFailure::class.java) { Mochi.verified(hash.dropLast(1)) }
        }
    }
}
