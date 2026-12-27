package io.github.xuantruongg03.wristbridge.nova;

import android.app.Notification;
import android.os.Process;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import java.util.Objects;

/** Main-looper only. A user-initiated foreground session holds no notification history. */
public final class MapsRelay {
  static NavigationService owner;
  private static String key, alerted;
  private static long last;

  private MapsRelay() {}

  static void clear() {
    key = alerted = null;
    last = 0;
    owner = null;
  }

  public static void disconnect() {
    if (owner != null) owner.end();
  }

  public static void removed(StatusBarNotification post) {
    if (owner != null && key != null && key.equals(post.getKey())) {
      key = alerted = null;
      owner.link.turn("Đang chờ Google Maps");
    }
  }

  public static void posted(StatusBarNotification post) {
    if (owner == null
        || !MapsNotice.PACKAGE.equals(post.getPackageName())
        || !Process.myUserHandle().equals(post.getUser())) return;
    Notification n = post.getNotification();
    if (n.visibility == Notification.VISIBILITY_SECRET
        || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0
        || !(Notification.CATEGORY_NAVIGATION.equals(n.category) || post.isOngoing())) return;
    try {
      CharSequence body = n.extras.getCharSequence(Notification.EXTRA_TEXT);
      if (body == null) body = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
      MapsNotice card =
          MapsNotice.parse(
              Objects.toString(n.extras.getCharSequence(Notification.EXTRA_TITLE), ""),
              Objects.toString(body, ""),
              Objects.toString(n.extras.getCharSequence(Notification.EXTRA_SUB_TEXT), ""));
      if (card == null
          || (!Notification.CATEGORY_NAVIGATION.equals(n.category)
              && card.direction.isEmpty()
              && card.eta.isEmpty())) return;
      key = post.getKey();
      long now = SystemClock.elapsedRealtime();
      String action = card.direction + " " + card.body;
      boolean alert = card.near && (!action.equals(alerted) || now - last > 60000);
      if (alert) {
        alerted = action;
        last = now;
      }
      if (!card.near) alerted = null;
      owner.link.maps(card, alert);
    } catch (RuntimeException ignored) {
      /* Dropped malformed extras. */
    }
  }
}
