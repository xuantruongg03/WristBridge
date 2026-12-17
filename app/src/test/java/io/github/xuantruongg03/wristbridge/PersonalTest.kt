package io.github.xuantruongg03.wristbridge

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import com.google.zxing.*
import com.google.zxing.qrcode.QRCodeWriter
import java.util.Base64

class PersonalTest {
    private val seed = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
    private val qr = "otpauth://totp/Test%3Auser?secret=$seed&issuer=Test&digits=8"
    private val pin = "0246813579"

    @Test fun rfc6238AndQr() {
        val matrix = QRCodeWriter().encode(qr,BarcodeFormat.QR_CODE,480,480)
        val source = RGBLuminanceSource(480,480,IntArray(480*480) { if (matrix[it%480,it/480]) 0 else -1 })
        val account = Account.parse(checkNotNull(qrText(source)))
        assertEquals("94287082",account.code(59))
        assertEquals("07081804",account.code(1111111109))
        assertEquals(1L,account.remaining(59))
        assertEquals(30L,account.remaining(60))
        assertEquals("65353130",account.code(20000000000))
        assertFalse(qrOk(qr))
        assertFalse(qrOk(" \uFEFFOtpauth-migration://offline?data=secret"))
        assertFalse(qrOk("WIFI:S:test"))
        assertFalse(qrOk("é".repeat(97)))
        for (bad in listOf(qr.replace("totp","hotp"), qr+"&secret=$seed", qr+"&period=0",
                qr.replace(seed,"BAD"),qr+"&algorithm=raw",qr.replace("8","4")))
            assertTrue(runCatching { Account.parse(bad) }.isFailure)
    }

    @Test fun backupAndPhonePin() {
        val data = CollectionData(listOf(QrItem("Mẫu","東京")),listOf(Account.parse(qr)),2,1,true)
        val packed = PersonalBackup.pack(data,"example test phrase")
        assertArrayEquals(data.encode(),PersonalBackup.unpack(packed,"example test phrase").encode())
        assertTrue(runCatching { PersonalBackup.unpack(packed,"incorrect test phrase") }.isFailure)
        packed[packed.lastIndex]++
        assertTrue(runCatching { PersonalBackup.unpack(packed,"example test phrase") }.isFailure)
        val box = PinBox.lock(data.encode(),pin,false)
        assertArrayEquals(data.encode(), PinBox.open(box,pin))
        assertTrue(runCatching { PinBox.open(box,"1234567890") }.isFailure)
    }

    @Test fun boundedWatchSnapshot() {
        val data = CollectionData(List(8) { QrItem("Mẫu","a".repeat(192)) },
            List(8) { Account.parse(qr).renamed("Test$it") },3,0,true)
        val sync = data.snapshot(pin)
        val body = JSONObject(String(Base64.getDecoder().decode(sync)))
        assertFalse(body.toString().contains(seed))
        assertFalse(body.toString().contains("Test"))
        val req = JSONObject().put("type","wristkit.personal.get").put("id","123-1").put("v",1)
        val collected = sync.chunked(720).indices.joinToString("") {
            req.put("part",it).put("rev",if (it == 0) "" else data.version)
            val out = PinBox.respond(req,data.version,sync)
            assertTrue(out.toString().toByteArray().size <= 1024)
            out.getString("data").replace('_','/').replace('-','+')
        }
        assertEquals(sync,collected)
        assertTrue(PinBox.respond(req.put("part",0),data.version,sync).getBoolean("same"))
        assertTrue(PinBox.respond(req.put("part",1),"another",sync).getBoolean("changed"))
    }
}
