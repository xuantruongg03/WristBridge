package io.github.xuantruongg03.wristbridge

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File
import java.nio.ByteBuffer
import java.time.LocalDate
import java.time.ZoneId
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal object JourneyCipher {
    fun seal(key: SecretKey, aad: ByteArray, clear: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, key)
            updateAAD(aad)
            check(iv.size == 12)
            iv + doFinal(clear)
        }

    fun open(key: SecretKey, aad: ByteArray, data: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, data, 0, 12))
            updateAAD(aad)
            doFinal(data, 12, data.size - 12)
        }

    private fun aad(at: Long) = ByteBuffer.allocate(8).putLong(at).array()

    fun encode(key: SecretKey, fix: Fix): ByteArray {
        require(fix.valid)
        val bytes = ByteBuffer.allocate(29).putLong(fix.session).putDouble(fix.point.lat)
            .putDouble(fix.point.lon).putFloat(fix.accuracy)
            .put(if (fix.source == FixSource.PHONE) 1.toByte() else 2.toByte()).array()
        return seal(key, aad(fix.at), bytes)
    }

    fun decode(key: SecretKey, at: Long, data: ByteArray): Fix {
        val bytes = ByteBuffer.wrap(open(key, aad(at), data))
        val session = bytes.long
        val pos = Position(bytes.double, bytes.double)
        val accuracy = bytes.float
        val source = when (bytes.get().toInt()) {
            1 -> FixSource.PHONE
            2 -> FixSource.WATCH
            else -> error("Unknown location source")
        }
        return Fix(at, pos, accuracy, session, source).also { check(it.valid) }
    }
}

// SQLite indexes only observation time. Wrap one independent data key so reading a day
// of fixes does not make thousands of separate trips to the hardware keystore.
internal class JourneyStore(context: Context, private val keys: WrappingKeys = AndroidWrappingKeys()) :
    SQLiteOpenHelper(context, File(context.noBackupFilesDir, "journeys.db").absolutePath, null, 2) {
    private val alias = "wb.journeys.v1"
    private var cachedKey: SecretKey? = null
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE vault(id INTEGER PRIMARY KEY, wrapped BLOB NOT NULL)")
        addWatchTable(db)
        db.execSQL("CREATE TABLE fixes(at INTEGER PRIMARY KEY, payload BLOB NOT NULL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        check(old == 1 && new == 2)
        addWatchTable(db)
    }

    private fun addWatchTable(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE watch_fixes(at INTEGER PRIMARY KEY, payload BLOB NOT NULL)")
    }

    private fun table(source: FixSource) = if (source == FixSource.WATCH) "watch_fixes" else "fixes"

    private fun key(db: SQLiteDatabase, create: Boolean): SecretKey {
        cachedKey?.let { return it }
        val wrapped = db.rawQuery("SELECT wrapped FROM vault WHERE id=1", null).use {
            if (it.moveToFirst()) it.getBlob(0) else null
        }
        val key = if (wrapped != null) {
            val raw = JourneyCipher.open(checkNotNull(keys.find(alias)), alias.toByteArray(), wrapped)
            try { SecretKeySpec(raw, "AES") } finally { raw.fill(0) }
        } else {
            check(create)
            val root = keys.find(alias) ?: keys.create(alias)
            val secret = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
            val raw = secret.encoded
            val envelope = try { JourneyCipher.seal(root, alias.toByteArray(), raw) } finally { raw.fill(0) }
            db.execSQL("INSERT INTO vault VALUES(1, ?)", arrayOf(envelope))
            secret
        }
        cachedKey = key
        return key
    }

    // The key is initialized before BEGIN so a rolled-back chunk cannot invalidate the cached key.
    @Synchronized fun saveWatch(points: List<Fix>) {
        require(points.size in 1..12 && points.all { it.valid && it.source == FixSource.WATCH })
        val db = writableDatabase
        val secret = key(db, true)
        db.beginTransaction()
        try {
            for (fix in points) {
                val existing = db.rawQuery("SELECT payload FROM watch_fixes WHERE at=?",
                    arrayOf(fix.at.toString())).use { if (it.moveToFirst()) it.getBlob(0) else null }
                if (existing == null) {
                    db.execSQL("INSERT INTO watch_fixes VALUES(?, ?)", arrayOf(fix.at, JourneyCipher.encode(secret, fix)))
                } else {
                    // A lost ACK can replay a whole chunk. Never overwrite conflicting observations.
                    check(JourneyCipher.decode(secret, fix.at, existing) == fix)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized fun save(fix: Fix) {
        if (fix.source == FixSource.WATCH) return saveWatch(listOf(fix))
        val db = writableDatabase
        val payload = JourneyCipher.encode(key(db, true), fix)
        db.execSQL("INSERT INTO fixes VALUES(?, ?)", arrayOf(fix.at, payload))
    }

    @Synchronized fun read(day: LocalDate, zone: ZoneId, source: FixSource = FixSource.PHONE): List<Fix> {
        val range = day.bounds(zone)
        val db = readableDatabase
        val fixes = mutableListOf<Fix>()
        db.rawQuery("SELECT at, payload FROM ${table(source)} WHERE at BETWEEN ? AND ? ORDER BY at",
            arrayOf(range.first.toString(), range.last.toString())).use {
            while (it.moveToNext()) fixes.add(JourneyCipher.decode(key(db, false), it.getLong(0), it.getBlob(1)))
        }
        return fixes
    }

    @Synchronized fun delete(day: LocalDate, zone: ZoneId, source: FixSource = FixSource.PHONE) {
        val range = day.bounds(zone)
        writableDatabase.delete(table(source), "at BETWEEN ? AND ?", arrayOf(range.first.toString(), range.last.toString()))
    }
}
