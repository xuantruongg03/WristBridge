package io.github.xuantruongg03.wristbridge

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build

/** Explicit, non-exported receiver. No phone numbers, chat identifiers or commands in extras. */
class TrayReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (!action.startsWith(PREFIX)) return
        val id = action.removePrefix(PREFIX)
        if (id.length != 36) return
        val relay = (context.applicationContext as BridgeApp).inbox
        relay.onTrayAction(id) {
            runCatching {
                TrayRules.reply(RemoteInput.getResultsFromIntent(intent)?.getCharSequence(TEXT))
            }.getOrNull()
        }
    }

    companion object {
        private const val PREFIX = "io.github.xuantruongg03.wristbridge.TRAY."
        private const val TEXT = "wristbridge_reply"

        internal fun build(context: Context, id: String, op: TrayOp, requireUnlock: Boolean): Notification.Action {
            val reply = op == TrayOp.REPLY
            val intent = Intent(context, TrayReceiver::class.java).setAction(PREFIX + id)
            // Only RemoteInput needs a mutable ClipData field. Target and action are fixed.
            val mutability = when {
                !reply -> PendingIntent.FLAG_IMMUTABLE
                Build.VERSION.SDK_INT >= 31 -> PendingIntent.FLAG_MUTABLE
                else -> 0
            }
            val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_ONE_SHOT or mutability)
            val icon = when (op) {
                TrayOp.REPLY -> R.drawable.tray_reply
                TrayOp.ANSWER -> R.drawable.tray_answer
                TrayOp.DECLINE -> R.drawable.tray_decline
            }
            val result = Notification.Action.Builder(Icon.createWithResource(context, icon), op.label, pending)
                .setAllowGeneratedReplies(false)
            if (reply) {
                val input = RemoteInput.Builder(TEXT).setLabel("Trả lời")
                    .setChoices(InboxRules.replies.toTypedArray()).setAllowFreeFormInput(true).build()
                result.addRemoteInput(input)
                if (Build.VERSION.SDK_INT >= 28) result.setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY)
            }
            if (Build.VERSION.SDK_INT >= 31) result.setAuthenticationRequired(requireUnlock)
            return result.build()
        }
    }
}
