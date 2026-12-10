package com.sonu.assistant;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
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

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(18, 22, 18, 14);
        root.setBackgroundColor(Color.rgb(243, 246, 251));

        TextView title = new TextView(this);
        title.setText("সোনু");
        title.setTextSize(30);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(Color.rgb(20, 48, 82));
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("আপনার বাংলা ব্যক্তিগত AI সহকারী");
        subtitle.setTextSize(14);
        subtitle.setTextColor(Color.rgb(92, 105, 125));
        subtitle.setGravity(Gravity.CENTER);
        root.addView(subtitle);

        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setPadding(4, 10, 4, 10);
        status = new TextView(this);
        status.setText("সার্ভারের অবস্থা পরীক্ষা হচ্ছে...");
        status.setTextSize(13);
        status.setTextColor(Color.rgb(75, 85, 99));
        statusRow.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        Button refresh = new Button(this);
        refresh.setText("সংযোগ পরীক্ষা");
        refresh.setTextSize(12);
        statusRow.addView(refresh);
        refresh.setOnClickListener(v -> checkServer());
        root.addView(statusRow);

        chat = new TextView(this);
        chat.setTextSize(16);
        chat.setTextColor(Color.rgb(25, 35, 52));
        chat.setPadding(14, 16, 14, 16);
        chat.setTextIsSelectable(true);
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(chat);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        input = new EditText(this);
        input.setSingleLine(false);
        input.setMinLines(1);
        input.setMaxLines(4);
        input.setTextSize(16);
        input.setHint("এখানে বাংলায় লিখুন...");
        input.setPadding(14, 10, 14, 10);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        root.addView(input);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER);
        sendButton = new Button(this);
        sendButton.setText("পাঠান");
        actions.addView(sendButton, new LinearLayout.LayoutParams(0, -2, 1));
        micButton = new Button(this);
        micButton.setText("🎙 কথা বলুন");
        actions.addView(micButton, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(actions);

        sendButton.setOnClickListener(v -> send());
        micButton.setOnClickListener(v -> listen());
        input.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEND) {
                send();
                return true;
            }
            return false;
        });

        if (history.length() == 0) {
            appendChat("সোনু", "নমস্কার! আমি সোনু। বাংলায় লিখুন অথবা মাইক্রোফোনে কথা বলুন।\nপ্রথমে Termux-এ Local AI সার্ভার চালু রাখুন।");
        } else {
            renderHistory();
        }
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
