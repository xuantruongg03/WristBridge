package io.github.xuantruongg03.wristbridge

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

internal data class RelayStatus(val policy: InboxPolicy, val count: Int = 0, val note: String = "")

internal class InboxRelay(private val app: BridgeApp) {
    private val prefs = app.getSharedPreferences("inbox_v1", Context.MODE_PRIVATE)
    private val queue = InboxQueue()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val ui = Handler(Looper.getMainLooper())
    private var changed: (() -> Unit)? = null
    private var controls = false
    private var disconnected: (() -> Unit)? = null
    private var started = Long.MAX_VALUE
    private var listener: AlertListener? = null
    private val mutable = MutableStateFlow(RelayStatus(InboxPolicy(
        prefs.getBoolean("enabled",false), prefs.getBoolean("zalo",true),
        prefs.getBoolean("messenger",true), prefs.getBoolean("calls",true),
        AlertLevel.entries.firstOrNull { it.name == prefs.getString("level",null) } ?: AlertLevel.APP
    )))
    val state = mutable.asStateFlow()
    private val policy get() = mutable.value.policy
    private fun now() = SystemClock.elapsedRealtime()
    private fun note(value: String) { mutable.value = mutable.value.copy(note = value) }

    fun configure(next: InboxPolicy) {
        val cfg = next.copy(enabled = next.enabled && next.hasSource)
        prefs.edit {
            putBoolean("enabled", cfg.enabled)
            putBoolean("zalo", cfg.zalo)
            putBoolean("messenger", cfg.messenger)
            putBoolean("calls", cfg.calls)
            putString("level", cfg.level.name)
        }
        clear()
        mutable.value = RelayStatus(cfg)
        if (listener != null && cfg.enabled) started = System.currentTimeMillis()
    }

    fun online(service: AlertListener) {
        listener = service
        clear()
        if (policy.enabled) started = System.currentTimeMillis()
    }
    fun offline(service: AlertListener) {
        if (listener !== service) return
        listener = null
        disconnected?.invoke()
        clear()
    }
    fun attach(notify: (() -> Unit)?, onDisconnect: (() -> Unit)?) {
        disconnected = onDisconnect
        queue.revoke()
        controls = false
        changed = notify
    }
    fun enableActions(allow: Boolean): Boolean {
        queue.revoke()
        controls = allow && changed != null && listener != null &&
            policy.enabled && policy.level != AlertLevel.APP
        return controls
    }
    private fun clear() {
        started = Long.MAX_VALUE
        enableActions(false)
        ui.removeCallbacksAndMessages(null)
        queue.clear().forEach(::withdraw)
        // A previous process may have stopped without onListenerDisconnected.
        runCatching {
            manager.activeNotifications.filter { it.tag?.startsWith(PREFIX)==true }
                .forEach { manager.cancel(it.tag,it.id) }
        }
        changed?.invoke()
    }

    private fun withdraw(e: InboxEntry) { manager.cancel(PREFIX + e.tag, NOTICE) }
    fun removed(sbn: StatusBarNotification) {
        if (sbn.user != Process.myUserHandle() || sbn.packageName == app.packageName) return
        val old = queue.lookup(sbn.key) ?: return
        if (old.posted > sbn.postTime) return
        remove(sbn.key)
    }
    private fun remove(key: String) {
        queue.remove(key)?.let { withdraw(it); changed?.invoke() }
    }

    fun posted(sbn: StatusBarNotification) {
        if (!policy.enabled || listener == null || sbn.user != Process.myUserHandle() ||
            sbn.packageName == app.packageName || sbn.postTime < started) return
        val old = queue.lookup(sbn.key)
        if (old != null && sbn.postTime < old.posted) return
        val event = runCatching { parse(sbn) }.getOrNull()
        if (event == null) { remove(sbn.key); return }
        val at = now()
        val card = event.card
        if (old != null && old.posted == sbn.postTime && old.card == card) return
        val life = if (card.ring) 45_000L else 300_000L
        val next = InboxEntry(sbn.key,sbn.packageName,sbn.postTime,at+life,card)
        val quiet = old?.card == card && (card.ring || at < old.until - life + 1200)
        queue.put(next).forEach(::withdraw)
        schedule()
        val sent = publish(next, quiet)
        mutable.value = mutable.value.let { it.copy(count = it.count + 1, note = when {
            !sent -> "Chưa đăng được thông báo. Kiểm tra quyền gửi và kênh trên Android."
            else -> "Điện thoại đã đăng thông báo. Kiểm tra trên đồng hồ."
        }) }
        changed?.invoke()
    }

    private fun schedule() {
        ui.removeCallbacks(expire)
        queue.newest().minOfOrNull { it.until }?.let { ui.postDelayed(expire, (it-now()).coerceAtLeast(1)) }
    }
    private val expire = Runnable {
        if (queue.expire(now()).onEach(::withdraw).isNotEmpty()) changed?.invoke()
        schedule()
    }

    private data class Event(val card: InboxCard, val actions: Map<String,Notification.Action>)
    private fun eligible(pkg: String, uid: Int, action: Notification.Action): Boolean {
        val intent = action.actionIntent ?: return false
        if (intent.creatorPackage != pkg || intent.creatorUid != uid ||
            intent.creatorUserHandle != Process.myUserHandle()) return false
        // Never start an arbitrary UI or bypass a required unlock.
        return Build.VERSION.SDK_INT < 31 || !intent.isActivity
    }

    @Suppress("DEPRECATION")
    private fun parse(sbn: StatusBarNotification): Event? {
        val pkg = sbn.packageName
        if (pkg == app.packageName || sbn.user != Process.myUserHandle()) return null
        val chat = pkg == ZALO || pkg == MESSENGER
        val n = sbn.notification
        val callStyle = n.extras.getInt(NotificationCompat.EXTRA_CALL_TYPE)
        val category = n.category == Notification.CATEGORY_CALL
        if (!chat && !category && callStyle != 1) return null
        val source = policy.source(pkg, if (chat) null else
            app.getSystemService(TelecomManager::class.java).defaultDialerPackage) ?: return null
        if (n.visibility == Notification.VISIBILITY_SECRET || n.flags and Notification.FLAG_GROUP_SUMMARY != 0 ||
            n.category in listOf(Notification.CATEGORY_SERVICE,Notification.CATEGORY_PROGRESS,
                Notification.CATEGORY_TRANSPORT,Notification.CATEGORY_SYSTEM,Notification.CATEGORY_MISSED_CALL)) return null
        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val latest = (extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.lastOrNull() as? Bundle)
            ?.getCharSequence("text")?.toString()
        val body = latest ?: (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        if (title.length > 1024 || body.length > 4096) return null
        val uid = if (Build.VERSION.SDK_INT >= 29) sbn.uid else
            runCatching { app.packageManager.getPackageUid(pkg, 0) }.getOrDefault(-1)
        val actions = n.actions.orEmpty().filter { uid >= 0 && eligible(pkg,uid,it) }
        fun callAction(key: RingKey) = actions.singleOrNull {
            it.remoteInputs.isNullOrEmpty() && InboxRules.ringKey(it.title?.toString().orEmpty()) == key
        }
        val answer = callAction(RingKey.ANSWER)
        val decline = callAction(RingKey.DECLINE)
        val ring = InboxRules.incoming(callStyle,category,sbn.isOngoing,n.fullScreenIntent!=null,
            answer!=null,decline!=null,"$title $body")
        if (ring && !policy.calls) return null
        if (!ring && (!chat || category || callStyle!=0 || sbn.isOngoing || !sbn.isClearable ||
            n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0 || (title.isBlank() && body.isBlank()))) return null
        val secret = DirectAlerts.privateText.containsMatchIn("$title $body")
        if (!ring && secret) return null
        val cleanTitle = InboxRules.clean(title,68)
        val show = !secret && policy.level != AlertLevel.APP && cleanTitle.isNotBlank()
        val allowed = linkedMapOf<String,Notification.Action>()
        if (show && ring) {
            if (answer!=null) allowed["answer"]=answer
            if (decline!=null) allowed["decline"]=decline
        } else if (show) {
            actions.singleOrNull { action ->
                action.remoteInputs?.singleOrNull()?.allowFreeFormInput == true &&
                (Build.VERSION.SDK_INT < 31 || !action.actionIntent.isImmutable) &&
                ((Build.VERSION.SDK_INT >= 28 && action.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY)
                    || InboxRules.clean(action.title.toString(),64).lowercase() in listOf("reply","trả lời","trả lời nhanh","quick reply"))
            }?.let { allowed["reply"]=it }
        }
        val label = if (show) cleanTitle else source
        val preview = when {
            ring -> "Cuộc gọi đến"
            policy.level == AlertLevel.BODY -> InboxRules.clean(body,130).ifBlank { "Có tin nhắn mới" }
            else -> "Có tin nhắn mới"
        }
        return Event(InboxCard(source,label,preview,ring,"reply" in allowed,
            "answer" in allowed,"decline" in allowed),allowed)
    }

    @SuppressLint("MissingPermission")
    private fun publish(e: InboxEntry, quiet: Boolean = false): Boolean = runCatching {
        val card = e.card
        val channel = if (card.ring) RING else CHAT
        manager.createNotificationChannel(NotificationChannel(channel,
            if (card.ring) "Đồng hồ · Cuộc gọi đến" else "Đồng hồ · Tin nhắn", NotificationManager.IMPORTANCE_HIGH))
        if (!manager.areNotificationsEnabled() || manager.getNotificationChannel(channel)?.importance == 0) return false
        val heading = if (card.app==card.title) card.app else card.app+" · "+card.title
        val b = Notification.Builder(app,channel).setSmallIcon(R.drawable.inbox_alert)
            .setContentTitle(heading).setContentText(card.body)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setCategory(if (card.ring) Notification.CATEGORY_EVENT else Notification.CATEGORY_MESSAGE)
            .setTimeoutAfter((e.until-now()).coerceAtLeast(1))
            .setAutoCancel(true)
        if (quiet) b.setGroup(PREFIX+e.tag).setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
        manager.notify(PREFIX+e.tag,NOTICE,b.build())
        true
    }.getOrDefault(false)

    fun test() {
        val test = InboxCard("WristBridge","Thông báo thử","Đã nhận tin thử từ WristBridge.",false,false,false,false)
        val sample = InboxEntry("sample",app.packageName,0,now()+20000,test,"test")
        val preview = policy.enabled && listener != null && changed != null
        if (preview) {
            queue.put(sample).forEach(::withdraw)
            schedule()
            changed?.invoke()
        }
        val ok = publish(sample)
        note(when {
            ok && preview -> "Đã đăng tin thử. Mở Hộp thư trên đồng hồ trong 20 giây để kiểm tra."
            ok -> "Đã đăng tin thử. Kiểm tra đồng hồ và quyền thông báo trong ứng dụng ghép đôi."
            preview -> "Có tin thử trong Hộp thư trong 20 giây. Kênh thông báo Android đang tắt."
            else -> "Chưa đăng được. Kiểm tra thông báo của WristBridge trên Android."
        })
    }

    // Called only after the user selects an XMS node and grants device management.
    fun respond(peer: String, req: JSONObject): ByteArray? {
        val id=req.optString("id")
        if (!id.matches(Regex("[0-9]{1,16}-[0-9]{1,10}"))) return null
        val out=JSONObject().put("v",1).put("id",id).put("type","wristkit.inbox.result")
        fun encode()=out.toString().toByteArray()
        fun status(text: String)=out.put("note",text).toString().toByteArray()
        val service=listener
        if (!policy.enabled || service==null || changed==null) return status("Bật chuyển tin và Hộp thư trên điện thoại.")
        queue.expire(now()).forEach(::withdraw)
        val op=req.optString("op")
        if (op.isNotEmpty()) {
            if (!controls) return status("Chưa bật điều khiển trên điện thoại.")
            val e=queue.take(peer,req.optString("key"),op,now()) ?: return status("Đã hết hạn. Hãy làm mới.")
            val result = runCatching {
                val post=service.getActiveNotifications(arrayOf(e.sourceKey))?.singleOrNull()
                    ?: return status("Thông báo đã đóng.")
                if (post.postTime != e.posted || post.key != e.sourceKey || post.packageName != e.pkg) {
                    return status("Thông báo đã thay đổi.")
                }
                val current=parse(post)
                if (e.card!=current?.card) return status("Thông báo đã thay đổi.")
                val reply=InboxRules.reply(op)
                val a=current.actions[if (reply==null) op else "reply"] ?: return status("Thao tác không còn hiệu lực.")
                if (Build.VERSION.SDK_INT >= 31 && a.isAuthenticationRequired) {
                    if (app.getSystemService(KeyguardManager::class.java).isDeviceLocked) {
                        return status("Cần mở khóa điện thoại.")
                    }
                }
                if (reply!=null) {
                    val input=a.remoteInputs.single()
                    val fill=Intent()
                    RemoteInput.addResultsToIntent(arrayOf(input),fill,Bundle().apply { putCharSequence(input.resultKey,reply) })
                    if (Build.VERSION.SDK_INT>=28) RemoteInput.setResultsSource(fill,RemoteInput.SOURCE_CHOICE)
                    a.actionIntent.send(app,0,fill)
                } else a.actionIntent.send()
                removeAfterUse(e)
                "Đã chuyển yêu cầu. Kiểm tra điện thoại."
            }.getOrDefault("Không thực hiện được. Kiểm tra điện thoại.")
            return status(result)
        }
        queue.revoke()
        val entries=queue.newest()
        if (entries.isEmpty()) return status("Chờ tin mới từ ứng dụng đã chọn.")
        val index=req.optInt("index",0).coerceIn(0,entries.lastIndex)
        val e=entries[index]
        val c=e.card
        out.put("key",queue.grant(peer,e,now())).put("app",c.app)
            .put("title",c.title).put("body",c.body).put("ring",c.ring)
            .put("total",entries.size).put("index",index)
            .put("reply",controls && c.reply).put("answer",controls && c.answer)
            .put("decline",controls && c.decline)
        return encode().takeIf { it.size<=1024 }
    }

    private fun removeAfterUse(entry: InboxEntry) {
        queue.remove(entry.sourceKey)?.let(::withdraw)
    }

    companion object {
        private const val PREFIX = "wb-inbox:"
        private const val NOTICE = 7126
        private const val CHAT = "s5_messages_v1"
        private const val RING = "s5_ringing_v1"
    }
}
