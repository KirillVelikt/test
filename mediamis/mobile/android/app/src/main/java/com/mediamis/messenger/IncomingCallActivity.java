package com.mediamis.messenger;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class IncomingCallActivity extends Activity {
    private String callId = "";
    private String caller = "MediaMIS";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        readIntent(getIntent());
        render();
    }

    private void readIntent(Intent intent) {
        if (intent == null) return;
        String id = intent.getStringExtra("call_id");
        if (id != null && id.matches("[a-f0-9]{32}")) callId = id;
        String name = intent.getStringExtra("caller");
        if (name != null && !name.trim().isEmpty()) caller = name.trim();
    }

    private void render() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(34, 40, 34, 40);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{Color.rgb(21, 46, 112), Color.rgb(42, 30, 99), Color.rgb(8, 15, 39)});
        root.setBackground(bg);

        TextView logo = new TextView(this);
        logo.setText("●  MEDIAMIS");
        logo.setTextColor(Color.rgb(174, 199, 255));
        logo.setTextSize(15);
        logo.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        logo.setGravity(Gravity.CENTER);

        TextView title = new TextView(this);
        title.setText("Входящий звонок");
        title.setTextColor(Color.WHITE);
        title.setTextSize(29);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 56, 0, 8);

        TextView name = new TextView(this);
        name.setText(caller);
        name.setTextColor(Color.rgb(224, 233, 255));
        name.setTextSize(20);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, 4, 0, 12);

        TextView hint = new TextView(this);
        hint.setText("Открой MediaMIS, чтобы ответить на звонок.");
        hint.setTextColor(Color.rgb(167, 183, 220));
        hint.setTextSize(14);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(18, 0, 18, 40);

        Button answer = new Button(this);
        answer.setText("ОТКРЫТЬ ЗВОНОК");
        answer.setTextColor(Color.WHITE);
        answer.setTextSize(14);
        answer.setAllCaps(false);
        answer.setBackground(round(Color.rgb(48, 119, 255), 48));

        Button close = new Button(this);
        close.setText("Закрыть");
        close.setTextColor(Color.WHITE);
        close.setAllCaps(false);
        close.setBackground(round(Color.argb(45, 255, 255, 255), 48));

        root.addView(logo, new LinearLayout.LayoutParams(-1, -2));
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));
        root.addView(name, new LinearLayout.LayoutParams(-1, -2));
        root.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams btn = new LinearLayout.LayoutParams(-1, 58);
        btn.setMargins(0, 6, 0, 6);
        root.addView(answer, btn);
        root.addView(close, btn);
        answer.setOnClickListener(v -> openWebCall());
        close.setOnClickListener(v -> finish());
        setContentView(root);
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private void openWebCall() {
        if (callId.isEmpty()) { finish(); return; }
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra("call_id", callId);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readIntent(intent);
        render();
    }
}
