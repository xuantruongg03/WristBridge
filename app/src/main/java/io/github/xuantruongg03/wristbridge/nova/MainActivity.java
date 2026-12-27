package io.github.xuantruongg03.wristbridge.nova;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import io.github.xuantruongg03.wristbridge.R;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class MainActivity extends Activity {
  private static final int MINT = 0xff75f2ce, INK = 0xff09161f, PANEL = 0xff112934;
  private static final int WHITE = 0xfff2f9fb, SUBTLE = 0xffadc4cc;
  private static final int FILL = -1, WRAP = -2;
  private EditText coordinate, placeName;
  private ScrollView scroll;
  private LinearLayout list;
  private TextView heading;
  private Button cancel;
  private SharedPreferences storage;
  private JSONArray places;
  private String editing;

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    storage = getSharedPreferences("places", MODE_PRIVATE);
    try {
      places = new JSONArray(storage.getString("saved", "[]"));
    } catch (JSONException malformed) {
      toast(R.string.storage_error);
      finish();
      return;
    }
    getWindow()
        .setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    scroll = new ScrollView(this);
    scroll.setId(R.id.scroll);
    scroll.setFillViewport(true);
    scroll.setFitsSystemWindows(true);
    LinearLayout page = column();
    page.setPadding(dp(20), dp(24), dp(20), dp(30));
    scroll.addView(page, FILL, WRAP);

    LinearLayout brand = row();
    ImageView mark = new ImageView(this);
    mark.setImageResource(R.drawable.nova);
    brand.addView(mark, dp(38), dp(38));
    TextView word = text(getString(R.string.app_name), 21, MINT, true);
    word.setPadding(dp(10), 0, 0, 0);
    brand.addView(word);
    page.addView(brand);

    add(page, text(getString(R.string.title), 32, WHITE, true), 30);
    add(page, text(getString(R.string.intro), 16, SUBTLE, false), 6);
    LinearLayout form = column();
    form.setBackground(shape(PANEL, 22));
    form.setPadding(dp(16), dp(16), dp(16), dp(16));
    add(page, form, 20);
    coordinate = field(R.id.coordinate, R.string.coords, 4096);
    placeName = field(R.id.place_name, R.string.label, 70);
    add(form, coordinate, 0);
    add(form, placeName, 10);
    LinearLayout actions = row();
    actions.addView(
        button(
            R.string.navigate,
            true,
            v -> {
              String point = readPoint();
              if (point != null) navigate(point);
            }),
        new LinearLayout.LayoutParams(0, WRAP, 1.5f));
    LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, WRAP, 1);
    saveParams.leftMargin = dp(10);
    actions.addView(button(R.string.save, false, v -> save()), saveParams);
    add(form, actions, 16);
    cancel = button(R.string.cancel, false, v -> resetForm());
    cancel.setVisibility(View.GONE);
    add(form, cancel, 8);

    heading = text("", 20, WHITE, true);
    add(page, heading, 28);
    list = column();
    add(page, list, 4);
    setContentView(scroll);
    if (state != null) {
      editing = state.getString("editing");
      if (editing != null) cancel.setVisibility(View.VISIBLE);
    } else if (Intent.ACTION_SEND.equals(getIntent().getAction())) {
      CharSequence data = getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT);
      if (data != null
          && data.length() <= 4096
          && (data.toString().contains("https://") || Coordinates.parse(data.toString()) != null)) {
        startActivity(
            new Intent(this, MapActivity.class)
                .putExtra("shared", data.toString())
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
        return;
      }
      coordinate.setError(getString(R.string.invalid));
    }
    if (state == null && getIntent().hasExtra("prefill")) {
      coordinate.setText(Coordinates.parse(getIntent().getStringExtra("prefill")));
    }
    render();
  }

  @Override
  protected void onSaveInstanceState(Bundle state) {
    state.putString("editing", editing);
    super.onSaveInstanceState(state);
  }

  private String readPoint() {
    String value = Coordinates.parse(coordinate.getText().toString());
    if (value == null) {
      coordinate.requestFocus();
      coordinate.setError(getString(R.string.invalid));
    }
    return value;
  }

  private void save() {
    String point = readPoint();
    if (point == null) return;
    String name = placeName.getText().toString().trim();
    JSONArray next = new JSONArray();
    try {
      next.put(new JSONObject().put("point", point).put("name", name));
      for (int i = 0; i < places.length(); i++) {
        JSONObject p = places.getJSONObject(i);
        String key = p.getString("point");
        if (point.equals(key) && !point.equals(editing)) {
          coordinate.setError(getString(R.string.duplicate));
          coordinate.requestFocus();
          return;
        }
        if (!key.equals(editing)) next.put(p);
      }
    } catch (JSONException e) {
      toast(R.string.storage_error);
      return;
    }
    if (next.length() > 100) {
      toast(R.string.limit);
      return;
    }
    places = next;
    resetForm();
    getSystemService(InputMethodManager.class)
        .hideSoftInputFromWindow(coordinate.getWindowToken(), 0);
    persist();
    toast(R.string.updated);
  }

  private void resetForm() {
    editing = null;
    cancel.setVisibility(View.GONE);
    coordinate.setText("");
    placeName.setText("");
  }

  private void persist() {
    storage.edit().putString("saved", places.toString()).apply();
    render();
  }

  private void render() {
    heading.setText(getString(R.string.saved, places.length()));
    list.removeAllViews();
    if (places.length() == 0) add(list, text(getString(R.string.empty), 15, SUBTLE, false), 10);
    for (int i = 0; i < places.length(); i++) {
      final int index = i;
      JSONObject place = places.optJSONObject(i);
      if (place == null) continue;
      String point = Coordinates.parse(place.optString("point"));
      if (point == null) continue;
      String name = place.optString("name");
      LinearLayout item = row();
      item.setBackground(ripple(PANEL));
      item.setPadding(dp(16), dp(14), dp(16), dp(14));
      LinearLayout info = column();
      if (!name.isEmpty()) info.addView(text(name, 17, WHITE, true));
      info.addView(text(point.replace(",", ", "), 15, SUBTLE, false));
      item.addView(info, new LinearLayout.LayoutParams(0, WRAP, 1));
      item.addView(text("•••", 18, MINT, true));
      item.setOnClickListener(v -> options(index, point, name));
      add(list, item, 10);
    }
  }

  private void options(int index, String point, String name) {
    String title = name.isEmpty() ? point : name;
    String[] items = {
      getString(R.string.navigate),
      getString(R.string.edit),
      getString(R.string.share),
      getString(R.string.delete)
    };
    new AlertDialog.Builder(this)
        .setTitle(title)
        .setItems(
            items,
            (dialog, choice) -> {
              switch (choice) {
                case 0 -> navigate(point);
                case 1 -> {
                  editing = point;
                  cancel.setVisibility(View.VISIBLE);
                  coordinate.setText(point);
                  placeName.setText(name);
                  placeName.requestFocus();
                  scroll.smoothScrollTo(0, 0);
                }
                case 2 -> {
                  Intent share =
                      new Intent(Intent.ACTION_SEND)
                          .setType("text/plain")
                          .putExtra(Intent.EXTRA_TEXT, (name.isEmpty() ? "" : name + "\n") + point);
                  startActivity(Intent.createChooser(share, getString(R.string.share)));
                }
                case 3 ->
                    new AlertDialog.Builder(this)
                        .setMessage(getString(R.string.confirm, title))
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(
                            R.string.delete,
                            (d, which) -> {
                              if (point.equals(editing)) resetForm();
                              places.remove(index);
                              persist();
                            })
                        .show();
              }
            })
        .show();
  }

  private void navigate(String point) {
    new AlertDialog.Builder(this)
        .setTitle(point)
        .setItems(
            new String[] {"WristBridge", "Google Maps"},
            (dialog, index) -> {
              if (index == 1) {
                external(point);
                return;
              }
              startActivity(
                  new Intent(this, MapActivity.class)
                      .putExtra("destination", point)
                      .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
              finish();
            })
        .show();
  }

  private void external(String point) {
    if (open("google.navigation:q=" + point)) return;
    if (!open("https://www.google.com/maps/dir/?api=1&destination=" + Uri.encode(point)))
      toast(R.string.no_maps);
  }

  private boolean open(String uri) {
    try {
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(uri)));
      return true;
    } catch (ActivityNotFoundException | SecurityException unavailable) {
      return false;
    }
  }

  private void toast(int id) {
    Toast.makeText(this, id, Toast.LENGTH_SHORT).show();
  }

  private int dp(int units) {
    return Math.round(units * getResources().getDisplayMetrics().density);
  }

  private LinearLayout column() {
    LinearLayout v = new LinearLayout(this);
    v.setOrientation(LinearLayout.VERTICAL);
    return v;
  }

  private LinearLayout row() {
    LinearLayout v = new LinearLayout(this);
    v.setGravity(Gravity.CENTER_VERTICAL);
    return v;
  }

  private void add(LinearLayout parent, View v, int gap) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(FILL, WRAP);
    p.topMargin = dp(gap);
    parent.addView(v, p);
  }

  private GradientDrawable shape(int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(dp(radius));
    return d;
  }

  private RippleDrawable ripple(int color) {
    return new RippleDrawable(ColorStateList.valueOf(0x38ffffff), shape(color, 14), null);
  }

  private TextView text(String value, int size, int color, boolean bold) {
    TextView t = new TextView(this);
    t.setText(value);
    t.setTextSize(size);
    t.setTextColor(color);
    if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
    return t;
  }

  private EditText field(int id, int hint, int limit) {
    EditText field = new EditText(this);
    field.setId(id);
    field.setHint(hint);
    field.setTextSize(16);
    field.setTextColor(WHITE);
    field.setHintTextColor(SUBTLE);
    field.setSingleLine();
    field.setFilters(new InputFilter[] {new InputFilter.LengthFilter(limit)});
    field.setBackground(shape(INK, 12));
    field.setPadding(dp(14), dp(16), dp(14), dp(16));
    return field;
  }

  private Button button(int label, boolean primary, View.OnClickListener listener) {
    Button b = new Button(this);
    b.setText(label);
    b.setAllCaps(false);
    b.setTextSize(16);
    b.setTypeface(Typeface.DEFAULT_BOLD);
    b.setBackground(ripple(primary ? MINT : 0xff234551));
    b.setTextColor(primary ? INK : WHITE);
    b.setMinHeight(dp(52));
    b.setOnClickListener(listener);
    return b;
  }
}
