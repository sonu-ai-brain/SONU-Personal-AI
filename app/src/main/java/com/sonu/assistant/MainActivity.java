package com.sonu.assistant;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private static final int VOICE = 12;
    private static final int MAX_HISTORY = 8;
    private EditText input;
    private TextView chat, status;
    private Button sendButton, micButton;
    private ScrollView scroll;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean busy = false;
    private final JSONArray history = new JSONArray();
    private SharedPreferences prefs;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("sonu_chat", MODE_PRIVATE);
        loadHistory();
        buildScreen();

        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                int language = tts.setLanguage(new Locale("bn", "IN"));
                if (language == TextToSpeech.LANG_MISSING_DATA ||
                        language == TextToSpeech.LANG_NOT_SUPPORTED) {
                    language = tts.setLanguage(new Locale("bn"));
                }
                ttsReady = language != TextToSpeech.LANG_MISSING_DATA &&
                        language != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
        checkServer();
    }

    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable panel(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size);
        t.setTextColor(color); if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    private void style(Button b, int color) {
        b.setTextColor(Color.WHITE); b.setTextSize(13); b.setAllCaps(false);
        b.setBackground(panel(color, Color.rgb(80,155,255), 18));
    }

    private void buildScreen() {
        getWindow().setStatusBarColor(Color.rgb(5,10,35));
        getWindow().setNavigationBarColor(Color.rgb(5,10,35));
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14),dp(8),dp(14),dp(14));
        root.setClipToPadding(false);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(7,13,48),Color.rgb(20,12,68),Color.rgb(4,9,32)}));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView menu = text("☰",25,Color.WHITE,true);
        header.addView(menu,new LinearLayout.LayoutParams(dp(38),dp(48)));
        LinearLayout brand = new LinearLayout(this); brand.setOrientation(LinearLayout.VERTICAL);
        brand.setGravity(Gravity.CENTER);
        TextView title = text("👑 SONU",27,Color.rgb(255,205,70),true); title.setGravity(Gravity.CENTER);
        TextView sub = text("Your Personal AI Assistant",11,Color.rgb(210,220,255),false); sub.setGravity(Gravity.CENTER);
        brand.addView(title); brand.addView(sub);
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView gear = text("⚙",24,Color.WHITE,true); gear.setGravity(Gravity.CENTER);
        header.addView(gear,new LinearLayout.LayoutParams(dp(38),dp(48)));
        root.addView(header);

        ScrollView page = new ScrollView(this);
        LinearLayout content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0,dp(4),0,dp(10));

        LinearLayout hero = new LinearLayout(this); hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(8),dp(8),dp(8),dp(8));
        hero.setBackground(panel(Color.rgb(18,28,78),Color.rgb(46,119,255),24));
        ImageView avatar = new ImageView(this);
        avatar.setImageResource(R.drawable.sonu_avatar);
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatar.setBackground(panel(Color.rgb(35,65,135),Color.rgb(92,190,255),20));
        avatar.setClipToOutline(true);
        hero.addView(avatar,new LinearLayout.LayoutParams(dp(142),dp(184)));
        LinearLayout intro = new LinearLayout(this); intro.setOrientation(LinearLayout.VERTICAL);
        intro.setPadding(dp(12),dp(4),dp(3),dp(4));
        intro.addView(text("নমস্কার! আমি সোনু 💜",18,Color.WHITE,true));
        TextView desc = text("আমি আপনার ব্যক্তিগত AI সহকারী।\n\nআপনার কথা শুনতে ও সাহায্য করতে প্রস্তুত।",14,Color.rgb(220,229,255),false);
        desc.setLineSpacing(dp(3),1f); intro.addView(desc);
        intro.addView(text("● প্রস্তুত",13,Color.rgb(94,255,185),true));
        hero.addView(intro,new LinearLayout.LayoutParams(0,-2,1));
        content.addView(hero);

        LinearLayout state = new LinearLayout(this); state.setGravity(Gravity.CENTER_VERTICAL);
        state.setPadding(dp(8),dp(8),0,dp(8));
        status = text("সার্ভারের অবস্থা পরীক্ষা হচ্ছে...",12,Color.rgb(185,205,255),false);
        state.addView(status,new LinearLayout.LayoutParams(0,-2,1));
        Button refresh = new Button(this); refresh.setText("সংযোগ পরীক্ষা"); style(refresh,Color.rgb(35,74,160));
        state.addView(refresh); refresh.setOnClickListener(v -> checkServer()); content.addView(state);

        TextView qtitle = text("আপনি কী করতে চান?",16,Color.WHITE,true);
        qtitle.setPadding(dp(5),dp(8),0,dp(8)); content.addView(qtitle);
        LinearLayout quick = new LinearLayout(this);
        Button chatAction = new Button(this); chatAction.setText("💬  চ্যাট করুন"); style(chatAction,Color.rgb(12,104,210));
        Button voiceAction = new Button(this); voiceAction.setText("🎙  কথা বলুন"); style(voiceAction,Color.rgb(110,35,190));
        quick.addView(chatAction,new LinearLayout.LayoutParams(0,dp(52),1));
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(0,dp(52),1); vp.setMargins(dp(8),0,0,0);
        quick.addView(voiceAction,vp); chatAction.setOnClickListener(v -> input.requestFocus());
        voiceAction.setOnClickListener(v -> listen()); content.addView(quick);

        TextView ct = text("কথোপকথন",16,Color.WHITE,true); ct.setPadding(dp(5),dp(14),0,dp(8)); content.addView(ct);
        chat = text("",15,Color.rgb(240,244,255),false); chat.setPadding(dp(14),dp(14),dp(14),dp(14));
        chat.setTextIsSelectable(true); chat.setBackground(panel(Color.rgb(17,25,62),Color.rgb(55,85,160),20));
        scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.addView(chat);
        content.addView(scroll,new LinearLayout.LayoutParams(-1,dp(190)));

        LinearLayout nav = new LinearLayout(this); nav.setGravity(Gravity.CENTER); nav.setPadding(0,dp(10),0,dp(2));
        String[] tabs = {"⌂\\nহোম","◷\\nইতিহাস","★\\nপ্রিমিয়াম","文\\nভাষা","ⓘ\\nতথ্য"};
        for(String tab:tabs){ TextView item=text(tab,11,Color.rgb(195,208,255),true); item.setGravity(Gravity.CENTER);
            nav.addView(item,new LinearLayout.LayoutParams(0,dp(44),1)); }
        content.addView(nav); page.addView(content); root.addView(page,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout composer = new LinearLayout(this); composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setPadding(dp(4),dp(5),dp(4),dp(5)); composer.setBackground(panel(Color.rgb(20,29,72),Color.rgb(55,115,220),22));
        composer.setElevation(dp(8));
        input = new EditText(this); input.setSingleLine(false); input.setMinLines(1); input.setMaxLines(3);
        input.setTextSize(15); input.setTextColor(Color.WHITE); input.setHintTextColor(Color.rgb(160,175,215));
        input.setHint("এখানে বাংলায় লিখুন..."); input.setPadding(dp(12),dp(8),dp(8),dp(8));
        input.setBackgroundColor(Color.TRANSPARENT); input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        composer.addView(input,new LinearLayout.LayoutParams(0,-2,1));
        sendButton = new Button(this); sendButton.setText("➤"); style(sendButton,Color.rgb(0,125,235));
        composer.addView(sendButton,new LinearLayout.LayoutParams(dp(50),dp(48)));
        micButton = new Button(this); micButton.setText("🎙"); style(micButton,Color.rgb(125,35,205));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(50),dp(48)); mp.setMargins(dp(5),0,0,0);
        composer.addView(micButton,mp); root.addView(composer);

        sendButton.setOnClickListener(v -> send()); micButton.setOnClickListener(v -> listen());
        input.setOnEditorActionListener((v,action,event)->{ if(action==EditorInfo.IME_ACTION_SEND){send();return true;} return false; });
        if(history.length()==0) appendChat("সোনু","নমস্কার! আমি সোনু। বাংলায় লিখুন অথবা মাইক্রোফোনে কথা বলুন।\nপ্রথমে Termux-এ Local AI সার্ভার চালু রাখুন।");
        else renderHistory();
        setContentView(root);
    }

    private void loadHistory() {
        String saved = prefs.getString("history", "[]");
        try {
            JSONArray old = new JSONArray(saved);
            for (int i = Math.max(0, old.length() - MAX_HISTORY); i < old.length(); i++) {
                history.put(old.getJSONObject(i));
            }
        } catch (Exception ignored) { }
    }

    private void saveHistory() {
        prefs.edit().putString("history", history.toString()).apply();
    }

    private void renderHistory() {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < history.length(); i++) {
            JSONObject item = history.optJSONObject(i);
            if (item == null) continue;
            String role = item.optString("role", "");
            String content = item.optString("content", "");
            text.append(role.equals("user") ? "আপনি: " : "সোনু: ");
            text.append(content).append("\n\n");
        }
        chat.setText(text.toString());
    }

    private void appendChat(String who, String message) {
        chat.append(who + ": " + message + "\n\n");
        scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
    }

    private void addMessage(String role, String content) {
        try {
            JSONObject item = new JSONObject();
            item.put("role", role);
            item.put("content", content);
            history.put(item);
            while (history.length() > MAX_HISTORY) history.remove(0);
            saveHistory();
        } catch (JSONException ignored) { }
    }

    private void checkServer() {
        status.setText("সার্ভারের সঙ্গে সংযোগ পরীক্ষা হচ্ছে...");
        new Thread(() -> {
            HttpURLConnection connection = null;
            String result;
            try {
                connection = (HttpURLConnection)
                        new URL("http://127.0.0.1:8080/health").openConnection();
                connection.setConnectTimeout(3000);
                connection.setReadTimeout(3000);
                int code = connection.getResponseCode();
                result = (code >= 200 && code < 300)
                        ? "সার্ভার সংযুক্ত • Local AI প্রস্তুত"
                        : "সার্ভার উত্তর দিয়েছে, HTTP " + code;
            } catch (Exception e) {
                result = "সার্ভার সংযুক্ত নয় • Termux-এ llama-server চালু করুন";
            } finally {
                if (connection != null) connection.disconnect();
            }
            final String message = result;
            runOnUiThread(() -> status.setText(message));
        }).start();
    }

    private void listen() {
        if (busy) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, VOICE);
            return;
        }
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "এই ফোনে Speech Recognition পাওয়া যাচ্ছে না", Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-IN");
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-IN");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "সোনুকে আপনার কথা বলুন");
        try {
            startActivityForResult(intent, VOICE);
        } catch (Exception e) {
            Toast.makeText(this, "ভয়েস পরিষেবা চালু করা গেল না", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == VOICE && grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            listen();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == VOICE && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results =
                    data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) {
                input.setText(results.get(0));
                send();
            }
        }
    }

    private void send() {
        if (busy) return;
        String question = input.getText().toString().trim();
        if (question.isEmpty()) return;
        input.setText("");
        addMessage("user", question);
        appendChat("আপনি", question);
        appendChat("সোনু", "উত্তর তৈরি করছি...");
        busy = true;
        sendButton.setEnabled(false);
        micButton.setEnabled(false);

        final JSONArray requestHistory;
        try {
            requestHistory = new JSONArray(history.toString());
        } catch (JSONException e) {
            finishReply("কথোপকথন প্রস্তুত করতে সমস্যা হয়েছে।");
            return;
        }

        new Thread(() -> {
            String answer = ask(requestHistory);
            runOnUiThread(() -> finishReply(answer));
        }).start();
    }

    private void finishReply(String answer) {
        String current = chat.getText().toString();
        int marker = current.lastIndexOf("সোনু: উত্তর তৈরি করছি...");
        if (marker >= 0) {
            chat.setText(current.substring(0, marker) + "সোনু: " + answer + "\n\n");
        } else {
            appendChat("সোনু", answer);
        }
        scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
        busy = false;
        sendButton.setEnabled(true);
        micButton.setEnabled(true);

        if (!answer.startsWith("সার্ভার সংযোগ") &&
                !answer.startsWith("AI সার্ভার ত্রুটি")) {
            addMessage("assistant", answer);
            if (ttsReady) tts.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "sonu");
        }
    }

    private String ask(JSONArray conversation) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection)
                    new URL("http://127.0.0.1:8080/v1/chat/completions").openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(180000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");

            String today = new SimpleDateFormat("EEEE, dd MMMM yyyy",
                    new Locale("bn", "IN")).format(new Date());
            String systemPrompt =
                    "তোমার নাম সোনু। তুমি ব্যবহারকারীর বন্ধুসুলভ বাংলা ব্যক্তিগত সহকারী।\n" +
                    "আজকের তারিখ: " + today + "। তারিখ জানতে চাইলে এই তারিখ ব্যবহার করবে।\n" +
                    "সহজ, স্বাভাবিক ও শুদ্ধ বাংলায় সংক্ষিপ্ত কিন্তু সম্পূর্ণ উত্তর দেবে।\n" +
                    "প্রশ্নের সরাসরি উত্তর দেবে; অপ্রয়োজনীয় কথা বা বানানো তথ্য বলবে না।\n" +
                    "গণিতের হিসাব সতর্কভাবে করবে। কৌতুক চাইলে সম্পূর্ণ, অর্থপূর্ণ ছোট বাংলা কৌতুক বলবে।\n" +
                    "আগের কথোপকথনের প্রসঙ্গ মনে রাখবে। কিছু না জানলে পরিষ্কারভাবে বলবে যে জানো না।";

            JSONArray messages = new JSONArray();
            JSONObject system = new JSONObject();
            system.put("role", "system");
            system.put("content", systemPrompt);
            messages.put(system);
            for (int i = 0; i < conversation.length(); i++) {
                messages.put(conversation.getJSONObject(i));
            }

            JSONObject body = new JSONObject();
            body.put("temperature", 0.35);
            body.put("top_p", 0.85);
            body.put("max_tokens", 180);
            body.put("messages", messages);

            try (OutputStream output = connection.getOutputStream()) {
                output.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            StringBuilder response = new StringBuilder();
            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) response.append(line);
                }
            }

            if (code < 200 || code >= 300) {
                String detail = response.toString();
                try {
                    detail = new JSONObject(detail).getJSONObject("error").optString("message", detail);
                } catch (Exception ignored) { }
                return "AI সার্ভার ত্রুটি (HTTP " + code + "): " + detail;
            }
            return new JSONObject(response.toString())
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content").trim();

        } catch (SocketTimeoutException e) {
            return "উত্তর তৈরি হতে বেশি সময় লাগছে। একটু পরে আবার চেষ্টা করুন।";
        } catch (Exception e) {
            return "সার্ভার সংযোগ হচ্ছে না। Termux-এ llama-server চালু আছে কি না দেখুন।";
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
