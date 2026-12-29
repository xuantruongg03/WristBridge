package io.github.xuantruongg03.wristbridge.nova;

import org.json.JSONObject;

/** One XMS connection. Phone screen state is deliberately never consulted. */
final class WatchPower {
  static final long HEARTBEAT = 6000;
  private static final long HIDDEN_TIMEOUT = 45000;
  private long lastViewStamp, hiddenUntil, lastGuidance;
  private String previous;
  boolean enabled = true;

  boolean hidden(long now) {
    return enabled && now < hiddenUntil;
  }

  // Renewed by WristKit while hidden. A lost "show" must never stall future maps.
  boolean visibility(JSONObject message, long now) {
    if (message.length() != 3
        || message.optInt("v") != 1
        || !(message.opt("mapVisible") instanceof Integer flag)
        || (flag != 0 && flag != 1)
        || !(message.opt("at") instanceof Number timestamp)
        || !(timestamp instanceof Long || timestamp instanceof Integer)
        || timestamp.longValue() <= lastViewStamp) return false;
    lastViewStamp = timestamp.longValue();
    hiddenUntil = flag == 0 ? now + HIDDEN_TIMEOUT : 0;
    return true;
  }

  boolean duplicate(WatchTurns.Prompt prompt, boolean confirm, boolean buzz, long now) {
    if (!enabled
        || confirm
        || prompt.id == null
        || prompt.pulses != 0
        || prompt.road != null && prompt.road.alarm) {
      previous = null;
      return false;
    }
    String key = prompt.encode(0, null, buzz);
    if (key.equals(previous) && now - lastGuidance < HEARTBEAT) return true;
    lastGuidance = now;
    previous = key;
    return false;
  }

  void reset() {
    lastViewStamp = hiddenUntil = lastGuidance = 0;
    previous = null;
  }
}
