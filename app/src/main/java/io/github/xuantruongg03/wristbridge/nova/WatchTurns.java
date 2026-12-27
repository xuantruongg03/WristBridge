package io.github.xuantruongg03.wristbridge.nova;

import java.util.UUID;
import org.json.JSONException;
import org.json.JSONObject;

/** One alert history per active route. GPS jitter can revisit a cue or cross a threshold twice. */
final class WatchTurns {
  private final String routeId = UUID.randomUUID().toString().substring(0, 12);
  private final int early, near;
  private final byte[] announced;

  WatchTurns(Route route, String profile) {
    early =
        switch (profile) {
          case "foot" -> 50;
          case "bike" -> 100;
          default -> 200;
        };
    near =
        switch (profile) {
          case "foot" -> 15;
          case "bike" -> 30;
          default -> 50;
        };
    announced = new byte[route.cues.size()];
  }

  Prompt update(Route.Guide guide, String guidance, String status, double accuracy, long age) {
    if (guide.off || guide.arrived || status != null || guide.progress < 0) return plain(guidance);
    if (age < 0 || age > 8000) return plain("Đang chờ tín hiệu GPS");
    int index = guide.next;
    Route.Cue cue = guide.route.cues.get(index);
    double left = Math.max(0, cue.offset - guide.progress);
    boolean turn = !"straight".equals(cue.direction) && !"finish".equals(cue.direction);
    int level = left <= near ? 2 : left <= early ? 1 : 0;
    int pulses = 0;
    if (turn && accuracy <= 25 && age <= 5000 && level > announced[index]) {
      announced[index] = (byte) level;
      pulses = level;
    }
    Prompt result =
        new Prompt(
            guidance,
            routeId + "-" + index,
            cue.direction,
            cue.instruction,
            left,
            guide.route.length - guide.progress,
            turn && level == 2,
            pulses,
            false);
    if (guide.route.minutes > 0 && guide.route.length > 0)
      result.minutes =
          Math.max(
              1, (int) Math.round(guide.route.minutes * result.remaining / guide.route.length));
    if (index + 1 < guide.route.cues.size()) {
      Route.Cue following = guide.route.cues.get(index + 1);
      if (following.offset - cue.offset <= 400
          && !following.direction.equals("straight")
          && !following.direction.equals("finish")) result.after = following.direction;
    }
    return result;
  }

  // Put the action first so short Zepp notification previews retain the turn.
  static String alertTitle(Route.Guide guide, String status) {
    if (status != null || guide.off || guide.arrived || guide.progress < 0) return "WristBridge";
    Route.Cue cue = guide.route.cues.get(guide.next);
    String arrow =
        switch (cue.direction) {
          case "left" -> "↰";
          case "right" -> "↱";
          case "slight-left" -> "↖";
          case "slight-right" -> "↗";
          case "roundabout" -> "↻";
          case "uturn" -> "↶";
          case "finish" -> "⚑";
          default -> "↑";
        };
    return arrow
        + " "
        + Route.distance(Math.max(0, cue.offset - guide.progress))
        + " · "
        + cue.instruction.split(" · ", 2)[0];
  }

  static String alertBody(Route.Guide guide, String status, String guidance) {
    if (status != null || guide.off || guide.arrived || guide.progress < 0) return guidance;
    String[] parts = guide.route.cues.get(guide.next).instruction.split(" · ", 2);
    return (parts.length > 1 ? parts[1] + " · " : "")
        + "Còn "
        + Route.distance(guide.route.length - guide.progress);
  }

  static Prompt plain(String text) {
    return new Prompt(text, null, null, null, 0, 0, false, 0, false);
  }

  static Prompt sample(int i) {
    String label = new String[] {"Rẽ trái", "Rẽ phải", "Vòng xuyến", "Quay đầu"}[i];
    String dir = new String[] {"left", "right", "roundabout", "uturn"}[i];
    return new Prompt(
        "Thử · 50 m · " + label,
        UUID.randomUUID().toString().substring(0, 12),
        dir,
        label,
        50,
        1200,
        true,
        2,
        true);
  }

  static Prompt demo(boolean left) {
    String label = left ? "Rẽ trái" : "Rẽ phải";
    int meters = left ? 150 : 40;
    return new Prompt(
        "Thử · " + meters + " m · " + label,
        UUID.randomUUID().toString().substring(0, 12),
        left ? "left" : "right",
        label,
        meters,
        1200,
        !left,
        left ? 1 : 2,
        true);
  }

  static final class Prompt {
    final String text, id, direction, label;
    final int pulses;
    RoadAtlas.State road;
    int minutes;
    String after;
    boolean simulation;
    final double meters, remaining;
    final boolean near, demo;

    private Prompt(
        String text,
        String id,
        String direction,
        String label,
        double meters,
        double remaining,
        boolean near,
        int pulses,
        boolean demo) {
      this.text = text;
      this.id = id;
      this.direction = direction;
      this.label = label;
      this.meters = meters;
      this.remaining = remaining;
      this.near = near;
      this.pulses = pulses;
      this.demo = demo;
    }

    // Keep the original text field for older RPKs. Road names can be long or contain quotes.
    String encode(long sequence, String receipt) {
      return encode(sequence, receipt, true);
    }

    String encode(long sequence, String receipt, boolean enabled) {
      try {
        JSONObject m =
            new JSONObject()
                .put("v", 1)
                .put("seq", sequence)
                .put("turn", text.substring(0, Math.min(text.length(), 86)));
        if (simulation) m.put("sim", true);
        if (receipt != null) m.put("turnId", receipt);
        if (id != null) {
          m.put("cue", id)
              .put("dir", direction)
              .put("label", label.substring(0, Math.min(label.length(), 46)))
              .put("meters", Math.round(meters))
              .put("remaining", Math.round(remaining))
              .put("near", near)
              .put("byDir", 1)
              .put("pulse", enabled && !simulation ? pulses : 0);
          if (minutes > 0) m.put("mins", minutes);
          if (after != null) m.put("after", after);
          if (road != null) road.write(m);
          if (demo) m.put("demo", true);
        }
        return m.toString();
      } catch (JSONException impossible) {
        throw new IllegalStateException(impossible);
      }
    }
  }
}
