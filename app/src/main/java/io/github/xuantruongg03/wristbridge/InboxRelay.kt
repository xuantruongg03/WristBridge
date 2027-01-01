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
import android.os.UserHandle
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

internal data class RelayStatus(val policy: InboxPolicy, val count: Int = 0, val note: String = "",
                               val trayNote: String = "")

internal class InboxRelay(private val app: BridgeApp) {
    private val prefs = app.getSharedPreferences("inbox_v1", Context.MODE_PRIVATE)
    private val queue = InboxQueue()
    private val tickets = TrayTickets()
    private var trial: InboxEntry? = null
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
        AlertLevel.entries.firstOrNull { it.name == prefs.getString("level",null) } ?: AlertLevel.APP,
        prefs.getBoolean("trayReplies", false), prefs.getBoolean("trayCalls", false)
    ).normalized()))
    val state = mutable.asStateFlow()
    private val policy get() = mutable.value.policy
    private fun now() = SystemClock.elapsedRealtime()
    private fun note(value: String) { mutable.value = mutable.value.copy(note = value) }

    fun configure(next: InboxPolicy) {
        val cfg = next.normalized()
        prefs.edit {
            putBoolean("enabled", cfg.enabled)
            putBoolean("zalo", cfg.zalo)
            putBoolean("messenger", cfg.messenger)
            putBoolean("calls", cfg.calls)
            putString("level", cfg.level.name)
            putBoolean("trayReplies", cfg.trayReplies)
            putBoolean("trayCalls", cfg.trayCalls)
        }
        clear()
        mutable.value = RelayStatus(cfg)
        if (listener != null && cfg.enabled) started = System.currentTimeMillis()
    }

    fun changedWatch() {
        if (policy.trayReplies || policy.trayCalls) {
            configure(policy.copy(trayReplies = false, trayCalls = false))
        } else {
            endTrial()
            trayNote("")
        }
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
        tickets.clear()
        endTrial()
        trayNote("")
        queue.clear().forEach(::withdraw)
        // A previous process may have stopped without onListenerDisconnected.
        runCatching {
            manager.activeNotifications.filter { it.tag?.startsWith(PREFIX)==true }
                .forEach { manager.cancel(it.tag,it.id) }
        }
        changed?.invoke()
    }

    private fun withdraw(e: InboxEntry) {
        tickets.revoke(e.tag)
        manager.cancel(PREFIX + e.tag, NOTICE)
    }
    fun removed(sbn: StatusBarNotification) {
        if (sbn.user != Process.myUserHandle()) return
        if (sbn.packageName == app.packageName) {
            if (sbn.id == NOTICE && sbn.tag?.startsWith(PREFIX) == true) {
                tickets.revoke(sbn.tag.removePrefix(PREFIX))
            }
            return
        }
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
        val buttons = TrayRules.offered(policy, next)
        val sent = publish(next, quiet, buttons, event.actions)
        mutable.value = mutable.value.let { it.copy(count = it.count + 1, note = when {
            !sent -> "Chưa đăng được thông báo. Kiểm tra quyền gửi và kênh trên Android."
            buttons.isNotEmpty() -> "Nút trên Android · " + buttons.joinToString(" / ") { it.label }
            (if (card.ring) policy.trayCalls else policy.trayReplies) ->
                "Đã đăng bản chỉ xem. Thông báo gốc thiếu nút tương thích hoặc đang ẩn người nhận."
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
        val creator = intent.creatorUid
        if (creator < 0 || creator != uid || intent.creatorPackage != pkg ||
            UserHandle.getUserHandleForUid(creator) != Process.myUserHandle()) return false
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
        val actions = n.actions.orEmpty().filter {
            // If Android cannot identify one action, still forward the read-only alert.
            uid >= 0 && runCatching { eligible(pkg,uid,it) }.getOrDefault(false)
        }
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
        val number = if (ring && secret) TrayRules.numberHint(title, body) else null
        val cleanTitle = number ?: InboxRules.clean(title,68)
        val show = (!secret || number != null) && policy.level != AlertLevel.APP && cleanTitle.isNotBlank()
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
    private fun publish(e: InboxEntry, quiet: Boolean = false,
                        buttons: List<TrayOp> = emptyList(),
                        source: Map<String,Notification.Action> = emptyMap()): Boolean = runCatching {
        val card = e.card
        val channel = if (card.ring) RING else CHAT
        manager.createNotificationChannel(NotificationChannel(channel,
            if (card.ring) "Đồng hồ · Cuộc gọi đến" else "Đồng hồ · Tin nhắn", NotificationManager.IMPORTANCE_HIGH))
        if (!manager.areNotificationsEnabled() || manager.getNotificationChannel(channel)?.importance == 0) return false
        val heading = if (card.app==card.title) card.app else card.app+" · "+card.title
        val b = Notification.Builder(app,channel).setSmallIcon(R.drawable.inbox_alert)
            .setContentTitle(heading).setContentText(card.body)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setCategory(when {
                !card.ring -> Notification.CATEGORY_MESSAGE
                buttons.isNotEmpty() -> Notification.CATEGORY_CALL
                else -> Notification.CATEGORY_EVENT
            })
            .setTimeoutAfter((e.until-now()).coerceAtLeast(1))
            .setAutoCancel(true)
        if (buttons.isNotEmpty()) {
            // Standard actions for Android listeners, plus the corresponding wear actions.
            // No full-screen intent, phone role, or simulated Bluetooth call.
            val wearable = Notification.WearableExtender()
            for (op in buttons) {
                val demo = trial === e
                val original = source[op.key]
                if (!demo && original == null) continue
                val auth = Build.VERSION.SDK_INT >= 31 && original?.isAuthenticationRequired == true
                val id = tickets.issue(e.tag, op, e.until, demo)
                val button = TrayReceiver.build(app, id, op, auth)
                b.addAction(button)
                wearable.addAction(button)
            }
            b.extend(wearable)
        }
        if (quiet) b.setGroup(PREFIX+e.tag).setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
        manager.notify(PREFIX+e.tag,NOTICE,b.build())
        true
    }.getOrElse {
        tickets.revoke(e.tag)
        false
    }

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
            val reply = InboxRules.reply(op)
            return status(dispatch(service, e, if (reply == null) op else "reply", reply))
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

    private fun trayNote(text: String) {
        mutable.value = mutable.value.copy(trayNote = text)
    }

    private val trialTimeout = Runnable {
        if (trial != null) {
            endTrial()
            trayNote("Đã hết 60 giây. Nếu đồng hồ chỉ hiện chữ, kiểm tra nút trên điện thoại rồi thử lại.")
        }
    }

    private fun endTrial() {
        ui.removeCallbacks(trialTimeout)
        trial?.let(::withdraw)
        trial = null
    }

    fun tryButtons(call: Boolean) {
        endTrial()
        val title = if (call) "Thử nút cuộc gọi" else "Thử trả lời"
        val text = if (call) "Chọn Nhận hoặc Từ chối. Không có cuộc gọi thật."
            else "Trả lời tin mẫu này. Không gửi cho ai."
        val card = InboxCard("WristBridge",title,text,call,false,false,false)
        val sample = InboxEntry("trial",app.packageName,0,now()+60_000L,card)
        trial = sample
        val buttons = if (call) listOf(TrayOp.DECLINE,TrayOp.ANSWER) else listOf(TrayOp.REPLY)
        if (publish(sample,buttons=buttons)) {
            ui.postDelayed(trialTimeout,60_000L)
            trayNote("Trong 60 giây, mở thông báo thử trên đồng hồ và " +
                (if (call) "chọn Nhận hoặc Từ chối." else "gửi một câu trả lời mẫu.") +
                " Kết quả sẽ hiện ở đây.")
        } else {
            endTrial()
            trayNote("Không đăng được thông báo thử. Kiểm tra quyền gửi và kênh thông báo tương ứng.")
        }
    }

    // Main looper, same as the notification listener. The action comes from the in-memory
    // ticket, never from the text, package, or extras supplied by a companion.
    fun onTrayAction(id: String, read: () -> String?) {
        val ticket = tickets.take(id,now()) ?: return
        val reply = if (ticket.op == TrayOp.REPLY) read() else null
        if (ticket.demo) {
            if (ticket.tag != trial?.tag) return
            endTrial()
            trayNote(if (ticket.op == TrayOp.REPLY && reply == null)
                "Đã nhận thao tác thử nhưng câu trả lời trống hoặc không hợp lệ."
            else "Đã nhận thao tác thử “" + ticket.op.label + "”. Không gửi tin hoặc xử lý cuộc gọi thật.")
            return
        }
        val service = listener ?: return
        val entry = queue.newest().singleOrNull { it.tag == ticket.tag } ?: return
        if (ticket.op !in TrayRules.offered(policy,entry) || now() >= entry.until) return
        if (ticket.op == TrayOp.REPLY && reply == null) {
            withdraw(entry)
            note("Nội dung trả lời trống hoặc quá dài. Hãy trả lời trong ứng dụng gốc.")
            return
        }
        note(dispatch(service,entry,ticket.op.key,reply))
    }

    // Both the optional WristKit session and Android actions re-read the original notification.
    // A new message in the same conversation invalidates the old button.
    private fun dispatch(service: AlertListener, e: InboxEntry, key: String, reply: String?): String {
        if (service !== listener || !policy.enabled || queue.lookup(e.sourceKey) !== e || now() >= e.until) {
            return "Thông báo đã hết hạn."
        }
        if ((key == "reply") != (reply != null)) return "Thao tác không hợp lệ."
        return runCatching {
            val post = service.getActiveNotifications(arrayOf(e.sourceKey))?.singleOrNull()
                ?: return "Thông báo đã đóng."
            if (post.postTime != e.posted || post.key != e.sourceKey || post.packageName != e.pkg) {
                return "Thông báo đã thay đổi."
            }
            val current = parse(post)
            if (current?.card != e.card) return "Thông báo đã thay đổi."
            val a = current.actions[key] ?: return "Thao tác không còn hiệu lực."
            if (Build.VERSION.SDK_INT >= 31 && a.isAuthenticationRequired) {
                if (app.getSystemService(KeyguardManager::class.java).isDeviceLocked) {
                    return "Cần mở khóa điện thoại."
                }
            }
            val fill = if (reply == null) null else {
                val input = a.remoteInputs.single()
                Intent().also { intent ->
                    RemoteInput.addResultsToIntent(arrayOf(input),intent,
                        Bundle().apply { putCharSequence(input.resultKey,reply) })
                    if (Build.VERSION.SDK_INT >= 28) {
                        val source = if (reply in InboxRules.replies) RemoteInput.SOURCE_CHOICE
                            else RemoteInput.SOURCE_FREE_FORM_INPUT
                        RemoteInput.setResultsSource(intent,source)
                    }
                }
            }
            // One attempt across both surfaces, including an uncertain PendingIntent result.
            if (now() >= e.until) return "Thông báo đã hết hạn."
            queue.remove(e.sourceKey)?.let(::withdraw)
            if (fill != null) a.actionIntent.send(app,0,fill) else a.actionIntent.send()
            "Đã chuyển yêu cầu cho ứng dụng gốc. Kiểm tra trên điện thoại."
        }.getOrDefault("Không thực hiện được. Kiểm tra thông báo gốc trên điện thoại.")
    }

    companion object {
        private const val PREFIX = "wb-inbox:"
        private const val NOTICE = 7126
        private const val CHAT = "s5_messages_v1"
        private const val RING = "s5_ringing_v1"
    }
}
