package com.sonu.assistant;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Plain screen (no resources) that displays the last crash report. */
public class CrashActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final String trace = String.valueOf(getIntent().getStringExtra("trace"));
        int pad = (int) (16 * getResources().getDisplayMetrics().density);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(pad, pad * 2, pad, pad);

        TextView title = new TextView(this);
        title.setText("সোনু বন্ধ হয়ে গেছে।\nনিচের বোতাম চেপে লেখাটি কপি করুন এবং আমাকে পাঠান।");
        title.setTextSize(17);
        layout.addView(title);

        Button copy = new Button(this);
        copy.setText("কপি করুন");
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("sonu-crash", trace));
            Toast.makeText(this, "কপি হয়েছে", Toast.LENGTH_SHORT).show();
        });
        layout.addView(copy);

        TextView body = new TextView(this);
        body.setText(trace);
        body.setTextSize(11);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        layout.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(layout);
    }
}
