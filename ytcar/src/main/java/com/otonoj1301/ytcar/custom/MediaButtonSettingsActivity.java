package com.otonoj1301.ytcar.custom;

import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.LinkedHashMap;
import java.util.Map;

/** Configurable actions for hardware/media-session transport buttons. */
public final class MediaButtonSettingsActivity extends AppCompatActivity {
    public static final String PREFS = "ytcar_media_buttons";
    public static final String[] BUTTONS = {
            "play", "pause", "play_pause", "next", "previous", "fast_forward", "rewind"
    };
    public static final String[] ACTIONS = {
            "none", "play", "pause", "toggle", "next", "previous", "seek_forward", "seek_backward"
    };
    private final Map<String, Spinner> spinners = new LinkedHashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(12), dp(18), dp(18));
        page.setBackgroundColor(0xFF101116);

        TextView title = new TextView(this);
        title.setText("Media button settings");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(22);
        title.setPadding(0, 0, 0, dp(12));
        page.addView(title);

        TextView hint = new TextView(this);
        hint.setText("Ánh xạ nút media trên vô-lăng, tai nghe hoặc notification sang hành động phát.");
        hint.setTextColor(0xFFB8BECA);
        hint.setTextSize(13);
        hint.setPadding(0, 0, 0, dp(14));
        page.addView(hint);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, displayActions());
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        for (String button : BUTTONS) {
            TextView label = new TextView(this);
            label.setText(button.replace('_', ' ').toUpperCase(java.util.Locale.ROOT));
            label.setTextColor(0xFFFFFFFF);
            label.setTextSize(14);
            label.setPadding(0, dp(8), 0, dp(4));
            page.addView(label);

            Spinner spinner = new Spinner(this);
            spinner.setAdapter(adapter);
            String saved = getSharedPreferences(PREFS, MODE_PRIVATE)
                    .getString(button, defaultAction(button));
            spinner.setSelection(indexOf(saved));
            page.addView(spinner, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
            spinners.put(button, spinner);
        }

        TextView save = new TextView(this);
        save.setText("SAVE");
        save.setTextColor(0xFFFFFFFF);
        save.setTextSize(15);
        save.setGravity(Gravity.CENTER);
        save.setBackgroundColor(0xFFB3263E);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        params.topMargin = dp(16);
        page.addView(save, params);
        save.setOnClickListener(v -> save());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);
    }

    private String[] displayActions() {
        String[] labels = new String[ACTIONS.length];
        for (int i = 0; i < ACTIONS.length; i++) labels[i] = ACTIONS[i].replace('_', ' ');
        return labels;
    }

    private int indexOf(String action) {
        for (int i = 0; i < ACTIONS.length; i++) if (ACTIONS[i].equals(action)) return i;
        return 0;
    }

    public static String defaultAction(String button) {
        return switch (button) {
            case "play" -> "play";
            case "pause" -> "pause";
            case "play_pause" -> "toggle";
            case "next" -> "next";
            case "previous" -> "previous";
            case "fast_forward" -> "seek_forward";
            case "rewind" -> "seek_backward";
            default -> "none";
        };
    }

    private void save() {
        var editor = getSharedPreferences(PREFS, MODE_PRIVATE).edit();
        for (Map.Entry<String, Spinner> entry : spinners.entrySet()) {
            int pos = entry.getValue().getSelectedItemPosition();
            editor.putString(entry.getKey(), ACTIONS[Math.max(0, Math.min(pos, ACTIONS.length - 1))]);
        }
        editor.apply();
        Toast.makeText(this, "Media button settings saved", Toast.LENGTH_SHORT).show();
        finish();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
