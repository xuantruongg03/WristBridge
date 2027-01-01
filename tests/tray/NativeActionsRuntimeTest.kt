package io.github.xuantruongg03.wristbridge

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.IntentFilter
import android.content.BroadcastReceiver
import android.os.Process
import android.service.notification.StatusBarNotification
import android.service.notification.NotificationListenerService
import org.robolectric.Robolectric
import android.app.NotificationManager
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = BridgeApp::class)
class NativeActionsRuntimeTest {
    @Test fun sampleReplyAndCallButtonsRoundTrip() {
        val app = RuntimeEnvironment.getApplication() as BridgeApp
        val manager = app.getSystemService(NotificationManager::class.java)
        val relay = app.inbox
        relay.tryButtons(false)
        val note = manager.activeNotifications.single().notification
        val reply = note.actions.single()
        assertEquals(Notification.Action.SEMANTIC_ACTION_REPLY,reply.semanticAction)
        assertFalse(reply.actionIntent.isImmutable)
        val input = reply.remoteInputs.single()
        assertEquals(4,input.choices.size)
        assertEquals(1,Notification.WearableExtender(note).actions.size)
        val fill = Intent()
        RemoteInput.addResultsToIntent(reply.remoteInputs,fill,Bundle().apply { putCharSequence(input.resultKey,"mẫu") })
        reply.actionIntent.send(app,0,fill)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(relay.state.value.trayNote,relay.state.value.trayNote.contains("Đã nhận thao tác thử"))
        assertTrue(manager.activeNotifications.isEmpty())
        relay.tryButtons(true)
        val actions = manager.activeNotifications.single().notification.actions
        assertEquals(listOf("Từ chối","Nhận"),actions.map { it.title })
        assertTrue(actions.all { it.actionIntent.isImmutable })
        actions[1].actionIntent.send()
        shadowOf(Looper.getMainLooper()).idle()
        val status = relay.state.value.trayNote
        assertTrue(status,status.contains("Nhận"))
        actions[0].actionIntent.send()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(status,relay.state.value.trayNote)
        assertTrue(manager.activeNotifications.isEmpty())
    }
    @Test fun originalChatAndCallAreRoutedOnlyOnce() {
        val app = RuntimeEnvironment.getApplication() as BridgeApp
        val manager = app.getSystemService(NotificationManager::class.java)
        val relay = app.inbox
        val service = Robolectric.buildService(AlertListener::class.java).create().get()
        service.onListenerConnected()
        relay.configure(InboxPolicy(enabled=true,level=AlertLevel.TITLE,trayReplies=true,trayCalls=true))
        val events = mutableListOf<String>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val reply = RemoteInput.getResultsFromIntent(intent)?.getCharSequence("original")
                events.add(reply?.toString() ?: intent.action!!)
            }
        }
        val filter = IntentFilter().apply { addAction("chat.test");addAction("answer.test");addAction("reject.test") }
        app.registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED)
        fun action(label: String,route: String, pkg: String,reply:Boolean=false): Notification.Action {
            val flags = if (reply) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE
            val pending = PendingIntent.getBroadcast(app,0,Intent(route).setPackage(app.packageName),flags)
            shadowOf(pending).setCreatorPackage(pkg)
            shadowOf(pending).setCreatorUid(Process.myUid())
            return Notification.Action.Builder(null as android.graphics.drawable.Icon?,label,pending).apply {
                if (reply) addRemoteInput(RemoteInput.Builder("original").setAllowFreeFormInput(true).build())
            }.build()
        }
        fun post(pkg:String,id:Int,original:Notification): StatusBarNotification {
            val sbn = StatusBarNotification(pkg,pkg,id,null,Process.myUid(),0,0,original,
                Process.myUserHandle(),System.currentTimeMillis()+id)
            shadowOf(service as NotificationListenerService).addActiveNotification(sbn)
            service.onNotificationPosted(sbn)
            shadowOf(Looper.getMainLooper()).idle()
            return sbn
        }
        val chat = Notification.Builder(app,"chat").setContentTitle("An").setContentText("Chào")
            .setCategory(Notification.CATEGORY_MESSAGE).addAction(action("Trả lời","chat.test",ZALO,true)).build()
        fun send(reply:Notification.Action, text:String) {
            val fill = Intent()
            RemoteInput.addResultsToIntent(reply.remoteInputs,fill,Bundle().apply { putCharSequence(reply.remoteInputs.single().resultKey,text) })
            reply.actionIntent.send(app,0,fill)
            shadowOf(Looper.getMainLooper()).idle()
        }
        val old = post(ZALO,1,chat)
        val oldAction=manager.activeNotifications.single().notification.actions.single()
        service.onNotificationRemoved(old)
        send(oldAction,"stale")
        assertTrue(events.isEmpty())
        post(ZALO,2,chat)
        val reply=manager.activeNotifications.single().notification.actions.single()
        send(reply,"Đang trên đường")
        assertEquals(relay.state.value.toString(),listOf("Đang trên đường"),events)
        assertTrue(manager.activeNotifications.isEmpty())
        val call = Notification.Builder(app,"calls").setContentTitle("Bình").setContentText("Cuộc gọi đến")
            .setCategory(Notification.CATEGORY_CALL)
            .addAction(action("Nhận","answer.test",MESSENGER))
            .addAction(action("Từ chối","reject.test",MESSENGER)).build()
        post(MESSENGER,3,call)
        val buttons=manager.activeNotifications.single().notification.actions
        buttons[1].actionIntent.send()
        shadowOf(Looper.getMainLooper()).idle()
        buttons[0].actionIntent.send()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf("Đang trên đường","answer.test"),events)
        post(MESSENGER,4,call)
        manager.activeNotifications.single().notification.actions[0].actionIntent.send()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf("Đang trên đường","answer.test","reject.test"),events)
        service.onListenerDisconnected()
        app.unregisterReceiver(receiver)
    }
}
