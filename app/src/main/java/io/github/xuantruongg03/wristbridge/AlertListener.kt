package io.github.xuantruongg03.wristbridge

import android.app.Notification
import io.github.xuantruongg03.wristbridge.nova.MapsRelay
import android.os.Process
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class AlertListener : NotificationListenerService() {
    companion object {
        private var current: AlertListener? = null
        @JvmStatic fun replayMaps() {
            runCatching {
                current?.activeNotifications?.filter { it.isOngoing && it.packageName == "com.google.android.apps.maps" }
                    ?.maxByOrNull { it.postTime }?.let { MapsRelay.posted(it) }
            }
        }
    }
    private val app get() = application as BridgeApp

    override fun onListenerConnected() {
        super.onListenerConnected()
        current = this
        app.alerts.listener(true)
        app.inbox.online(this)
    }

    override fun onListenerDisconnected() {
        if (current === this) {
            current = null
            MapsRelay.disconnect()
            app.alerts.listener(false)
        }
        app.inbox.offline(this)
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (current === this) {
            current = null
            MapsRelay.disconnect()
            app.alerts.listener(false)
        }
        app.inbox.offline(this)
        super.onDestroy()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        MapsRelay.removed(sbn)
        app.inbox.removed(sbn)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        MapsRelay.posted(sbn)
        app.inbox.posted(sbn)
        val state = app.screen.value
        val device = state.selected ?: return
        if (!state.ready || !device.suggested || !app.alerts.enabled(device.id)) return
        if (sbn.user != Process.myUserHandle() || sbn.packageName == packageName ||
            sbn.packageName !in app.alerts.status.value.apps || sbn.isOngoing || !sbn.isClearable) return
        val n = sbn.notification
        if (n.visibility == Notification.VISIBILITY_SECRET ||
            n.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_FOREGROUND_SERVICE) != 0 ||
            n.category in listOf(Notification.CATEGORY_CALL, Notification.CATEGORY_TRANSPORT,
                Notification.CATEGORY_SERVICE, Notification.CATEGORY_SYSTEM, Notification.CATEGORY_PROGRESS)) return
        // Read only the current post for the selected app. Ignore malformed extras and other profiles.
        runCatching {
            val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val body = (n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: n.extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
            app.alerts.offer(device.id, sbn.key, sbn.packageName, title, body, sbn.postTime)
        }
    }
}
