package io.github.xuantruongg03.wristbridge.nova;

final class Options {
  final int mode;
  final boolean noToll, noDirt, noHighways, alleys;

  Options(int mode, int bits) {
    this.mode = Math.max(0, Math.min(3, mode));
    noToll = (bits & 1) != 0;
    noDirt = (bits & 2) != 0;
    noHighways = (bits & 4) != 0;
    alleys = (bits & 8) != 0;
  }

  boolean strict() {
    return noToll || noDirt || noHighways;
  }

  static Options read(android.content.Context c) {
    var pref = c.getSharedPreferences("planner", 0);
    return new Options(
        pref.getInt("objective", pref.getBoolean("preferDistance", true) ? 0 : 1),
        pref.getInt("avoid", 0));
  }
}
