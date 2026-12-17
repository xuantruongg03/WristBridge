package io.github.xuantruongg03.wristbridge

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.util.Base64
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONArray
import org.json.JSONObject

private fun id() = UUID.randomUUID().toString().replace("-", "").take(16)
private fun nameOk(name: String) = name.isNotBlank() && name.length <= 18 &&
    name.none { it.isISOControl() || it.isSurrogate() }
internal fun qrOk(text: String): Boolean {
    val clean = text.trimStart { it.isWhitespace() || it == '\uFEFF' }
    return text.isNotBlank() && text.toByteArray().size <= 192 &&
        text.none { it == '\u0000' } && !clean.startsWith("otpauth", true) &&
        !clean.startsWith("wifi:", true) && !clean.startsWith("fido:", true)
}

internal class Account(val name: String, private val secret: String, val algorithm: String,
                       val digits: Int, val period: Int, val key: String = id()) {
    init {
        require(nameOk(name) && algorithm in listOf("SHA1", "SHA256", "SHA512"))
        require(digits in listOf(6, 8) && period in 15..120)
        decode().fill(0)
    }
    private fun decode(): ByteArray {
        require(secret.length in 16..205 && secret.length % 8 in listOf(0, 2, 4, 5, 7))
        val out = ByteArray(secret.length * 5 / 8)
        var n = 0
        var bits = 0
        var i = 0
        for (ch in secret) {
            val digit = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".indexOf(ch)
            require(digit >= 0)
            n = (n shl 5) or digit
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out[i++] = (n ushr bits).toByte()
                n = n and ((1 shl bits) - 1)
            }
        }
        require(n == 0)
        return out
    }
    fun watch() = JSONArray().put(name).put(Base64.getEncoder().encodeToString(decode()))
        .put(algorithm.lowercase()).put(digits).put(period)
    fun renamed(label: String) = Account(label, secret, algorithm, digits, period, key)
    fun local() = JSONArray().put(name).put(secret).put(algorithm).put(digits).put(period).put(key)
    fun remaining(seconds: Long) = period - seconds % period
    fun code(seconds: Long): String {
        val mac = Mac.getInstance("Hmac$algorithm")
        val raw = decode()
        try { mac.init(SecretKeySpec(raw, mac.algorithm)) } finally { raw.fill(0) }
        val digest = mac.doFinal(ByteBuffer.allocate(8).putLong(seconds / period).array())
        val offset = digest.last().toInt() and 15
        val value = ByteBuffer.wrap(digest, offset, 4).int and Int.MAX_VALUE
        digest.fill(0)
        return value.toString().takeLast(digits).padStart(digits, '0')
    }
    companion object {
        fun parse(text: String): Account {
            require(text.length <= 2048)
            val uri = URI(text)
            require(uri.scheme.equals("otpauth", true) && uri.rawAuthority.equals("totp", true) && uri.rawFragment == null)
            val fields = mutableMapOf<String,String>()
            for (entry in uri.rawQuery.split('&')) {
                val field = URLDecoder.decode(entry.substringBefore('='), "UTF-8").lowercase()
                require('=' in entry && field !in fields)
                fields[field] = URLDecoder.decode(entry.substringAfter('='), "UTF-8")
            }
            require("counter" !in fields)
            val label = (fields["issuer"] ?: uri.path.removePrefix("/").substringBefore(':'))
                .filterNot { it.isISOControl() || it.isSurrogate() }.trim().take(18).ifBlank { "2FA" }
            val secret = fields.getValue("secret").uppercase()
            require(secret.matches(Regex("[A-Z2-7]+={0,6}")))
            return Account(label, secret.trimEnd('='), (fields["algorithm"] ?: "SHA1").uppercase(),
                (fields["digits"] ?: "6").toInt(), (fields["period"] ?: "30").toInt())
        }
    }
}

internal class QrItem(val name: String, val text: String) {
    init { require(nameOk(name) && qrOk(text)) }
}
private fun <T> JSONArray.mapRows(f: (JSONArray) -> T) = (0 until length()).map { f(getJSONArray(it)) }

internal data class CollectionData(
    val cards: List<QrItem> = emptyList(), val accounts: List<Account> = emptyList(),
    val tone: Int = 0, val pet: Int = 0, val seconds: Boolean = false,
    val version: String = id()
) {
    init {
        require(tone in 0..3 && pet in 0..2 && cards.size <= 8 && accounts.size <= 8)
        require(accounts.map { it.key }.distinct().size == accounts.size)
        require(accounts.all { it.key.matches(Regex("[a-f0-9]{16}")) })
        require(accounts.distinctBy { it.name }.size == accounts.size)
    }
    private fun face() = JSONArray().put(tone).put(pet).put(seconds)
    fun snapshot(pin: String): String {
        val vault = if (accounts.isEmpty()) "" else {
            val clear = JSONArray().apply { accounts.forEach { put(it.watch()) } }.toString().toByteArray()
            try { PinBox.lock(clear, pin, watch = true) } finally { clear.fill(0) }
        }
        val bundle = JSONObject().put("rev",version).put("face",face()).put("vault",vault)
            .put("cards",JSONArray().apply { cards.forEach { put(JSONArray().put(it.name).put(it.text)) } })
        return Base64.getEncoder().encodeToString(bundle.toString().toByteArray()).also { require(it.length <= 12288) }
    }
    fun encode(): ByteArray = JSONObject().put("format", 1).put("version", version).put("face", face())
        .put("cards", JSONArray().apply { cards.forEach { put(JSONArray().put(it.name).put(it.text)) } })
        .put("accounts", JSONArray().apply { accounts.forEach { put(it.local()) } }).toString().toByteArray()

    companion object {
        fun decode(bytes: ByteArray): CollectionData {
            val root = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true))
            require(root.getInt("format") == 1)
            val face = root.getJSONArray("face")
            return CollectionData(root.getJSONArray("cards").mapRows { QrItem(it.getString(0),it.getString(1)) },
                root.getJSONArray("accounts").mapRows {
                    Account(it.getString(0),it.getString(1),it.getString(2),it.getInt(3),it.getInt(4),it.getString(5))
                },face.getInt(0),face.getInt(1),face.getBoolean(2),
                root.getString("version").also { require(it.matches(Regex("[a-f0-9]{16}"))) })
        }
    }
}

internal object PersonalBackup {
    private val magic = "WB-CARDS-1".toByteArray()
    private fun derive(pass: String, salt: ByteArray): SecretKeySpec {
        require(pass.length in 12..128)
        val spec = PBEKeySpec(pass.toCharArray(), salt, 600000, 256)
        val bytes = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
            finally { spec.clearPassword() }
        return try { SecretKeySpec(bytes,"AES") } finally { bytes.fill(0) }
    }
    fun pack(data: CollectionData, pass: String): ByteArray {
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val raw = data.encode()
        return try { magic + salt + JourneyCipher.seal(derive(pass,salt), magic, raw) } finally { raw.fill(0) }
    }
    fun unpack(bytes: ByteArray, pass: String): CollectionData {
        require(bytes.size in 54..65536 && bytes.copyOf(magic.size).contentEquals(magic))
        val start = magic.size + 16
        val raw = JourneyCipher.open(derive(pass,bytes.copyOfRange(magic.size,start)), magic, bytes.copyOfRange(start,bytes.size))
        return try { CollectionData.decode(raw) } finally { raw.fill(0) }
    }
}

internal object PersonalStore {
    private const val alias = "wristbridge.personal.v1"
    private val keys = AndroidWrappingKeys()
    private fun file(context: Context) = AtomicFile(File(context.noBackupFilesDir,alias))
    private fun read(context: Context): JSONObject? {
        val data = try { file(context).readFully() } catch (_: java.io.FileNotFoundException) { return null }
        val raw = JourneyCipher.open(checkNotNull(keys.find(alias)),alias.toByteArray(),data)
        return try { JSONObject(String(raw,Charsets.UTF_8)) } finally { raw.fill(0) }
    }
    @Synchronized fun exists(context: Context) = read(context) != null
    @Synchronized fun unlock(context: Context, pin: String): CollectionData {
        val raw = PinBox.open(checkNotNull(read(context)).getString("phone"),pin)
        return try { CollectionData.decode(raw) } finally { raw.fill(0) }
    }
    @Synchronized fun reply(context: Context, request: JSONObject): JSONObject? {
        val saved = read(context) ?: return null
        return PinBox.respond(request,saved.getString("rev"),saved.getString("sync"))
    }
    @Synchronized fun save(context: Context, data: CollectionData, pin: String, expected: String?): CollectionData {
        check(read(context)?.getString("rev") == expected)
        val updated = data.copy(version = id())
        val key = keys.find(alias) ?: keys.create(alias)
        val raw = updated.encode()
        val phone = try { PinBox.lock(raw,pin,false) } finally { raw.fill(0) }
        val record = JSONObject().put("phone",phone).put("sync",updated.snapshot(pin)).put("rev",updated.version)
        val encrypted = JourneyCipher.seal(key,alias.toByteArray(),record.toString().toByteArray())
        val dest = file(context)
        val stream = dest.startWrite()
        try { stream.write(encrypted); dest.finishWrite(stream) }
        catch (e: Exception) { dest.failWrite(stream); throw e }
        return updated
    }
}

internal object PinBox {
    private fun derive(pin: String, salt: ByteArray, watch: Boolean): SecretKeySpec {
        require(pin.matches(Regex("[0-9]{10}")))
        // Vela performs the watch derivation in small batches. The phone uses a separate salt and Keystore.
        val spec = PBEKeySpec(pin.toCharArray(),salt,if (watch) 4096 else 210000,256)
        val bytes = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
            finally { spec.clearPassword() }
        return try { SecretKeySpec(bytes,"AES") } finally { bytes.fill(0) }
    }
    fun lock(raw: ByteArray, pin: String, watch: Boolean): String {
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val aad = (if (watch) "WK1" else "WB1").toByteArray()
        return Base64.getEncoder().encodeToString(salt + JourneyCipher.seal(derive(pin,salt,watch),aad,raw))
    }
    fun open(box: String, pin: String): ByteArray {
        val bytes = Base64.getDecoder().decode(box)
        return JourneyCipher.open(derive(pin,bytes.copyOf(16),false),"WB1".toByteArray(),bytes.copyOfRange(16,bytes.size))
    }
    fun respond(request: JSONObject, rev: String, sync: String): JSONObject {
        require(request.get("v") == 1 && request.getString("type") == "wristkit.personal.get")
        val rid = request.getString("id")
        require(rid.matches(Regex("[0-9]{1,16}-[0-9]{1,10}")))
        val part = request.getInt("part")
        val count = (sync.length + 719) / 720
        require(part in 0 until count)
        val response = JSONObject().put("v",1).put("type","wristkit.personal.data").put("id",rid)
            .put("rev",rev).put("part",part).put("count",count)
        if (request.optString("rev") == rev && part == 0) return response.put("same",true)
        if (part != 0 && request.optString("rev") != rev) return response.put("changed",true)
        // Android JSONObject may escape slashes. Use the URL alphabet on the wire.
        return response.put("data",sync.substring(part*720,minOf((part+1)*720,sync.length)).replace('/','_').replace('+','-'))
    }
}
