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

import java.util.HashMap;
import java.util.Map;

/** User-editable gesture-to-action map for taps and one/two/three-finger swipes. */
public final class GestureSettingsActivity extends AppCompatActivity {
    private final Map<String, Spinner> spinners = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(12), dp(18), dp(18));
        page.setBackgroundColor(0xFF101116);

        TextView heading = new TextView(this);
        heading.setText("Gesture settings");
        heading.setTextColor(0xFFFFFFFF);
        heading.setTextSize(22);
        heading.setPadding(0, 0, 0, dp(12));
        page.addView(heading);

        TextView hint = new TextView(this);
        hint.setText("Chọn hành động cho từng thao tác. Cử chỉ không gán hành động sẽ không làm gì và thao tác trang web vẫn hoạt động bình thường.");
        hint.setTextColor(0xFFB8BECA);
        hint.setTextSize(13);
        hint.setPadding(0, 0, 0, dp(14));
        page.addView(hint);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, displayActions());
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

        for (String gesture : GestureController.GESTURES) {
            TextView label = new TextView(this);
            label.setText(GestureController.displayName(gesture));
            label.setTextColor(0xFFFFFFFF);
            label.setTextSize(14);
            label.setPadding(0, dp(8), 0, dp(4));
            page.addView(label);

            Spinner spinner = new Spinner(this);
            spinner.setAdapter(adapter);
            String saved = GestureController.getAction(
                    getSharedPreferences(GestureController.PREFS, MODE_PRIVATE), gesture);
            spinner.setSelection(indexOfAction(saved));
            page.addView(spinner, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
            spinners.put(gesture, spinner);
        }

        TextView save = new TextView(this);
        save.setText("SAVE");
        save.setTextColor(0xFFFFFFFF);
        save.setTextSize(15);
        save.setGravity(Gravity.CENTER);
        save.setBackgroundColor(0xFFB3263E);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        buttonParams.topMargin = dp(16);
        page.addView(save, buttonParams);
        save.setOnClickListener(v -> saveMappings());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);
    }

    private String[] displayActions() {
        String[] labels = new String[GestureController.ACTIONS.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = GestureController.actionDisplayName(GestureController.ACTIONS[i]);
        }
        return labels;
    }

    private int indexOfAction(String action) {
        for (int i = 0; i < GestureController.ACTIONS.length; i++) {
            if (GestureController.ACTIONS[i].equals(action)) return i;
        }
        return 0;
    }

    private void saveMappings() {
        var editor = getSharedPreferences(GestureController.PREFS, MODE_PRIVATE).edit();
        for (Map.Entry<String, Spinner> entry : spinners.entrySet()) {
            int selected = entry.getValue().getSelectedItemPosition();
            String action = GestureController.ACTIONS[Math.max(0,
                    Math.min(selected, GestureController.ACTIONS.length - 1))];
            editor.putString(entry.getKey(), action);
        }
        editor.apply();
        Toast.makeText(this, "Gesture settings saved", Toast.LENGTH_SHORT).show();
        finish();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
