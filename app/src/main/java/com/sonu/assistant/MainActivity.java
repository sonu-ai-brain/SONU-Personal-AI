package com.sonu.assistant;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private static final int VOICE = 12;
    private EditText input;
    private TextView chat;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private final JSONArray history = new JSONArray();

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(1);
        root.setPadding(22, 28, 22, 18);
        root.setBackgroundColor(0xfff4f6fa);

        TextView title = new TextView(this);
        title.setText("সোনু");
        title.setTextSize(30);
        title.setGravity(Gravity.CENTER);
        title.setTextColor(0xff183153);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("আপনার ব্যক্তিগত AI সহকারী");
        sub.setGravity(Gravity.CENTER);
        root.addView(sub);

        chat = new TextView(this);
        chat.setTextSize(17);
        chat.setTextColor(0xff172033);
        chat.setText("সোনু: নমস্কার! আমি সোনু। বাংলায় লিখুন অথবা মাইক্রোফোনে কথা বলুন।\nপ্রথমে Termux-এ Local AI সার্ভার চালু করুন।");
        chat.setPadding(12, 18, 12, 18);
        ScrollView sc = new ScrollView(this);
        sc.addView(chat);
        root.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));

        input = new EditText(this);
        input.setHint("এখানে বাংলায় লিখুন...");
        root.addView(input);

        Button send = new Button(this);
        send.setText("পাঠান");
        root.addView(send);
        send.setOnClickListener(v -> send());

        Button mic = new Button(this);
        mic.setText("🎙 কথা বলুন");
        root.addView(mic);
        mic.setOnClickListener(v -> listen());

        setContentView(root);

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = tts.setLanguage(new Locale("bn", "IN"));
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA
                        && result != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
    }

    private void listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, VOICE);
            return;
        }
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Speech Recognition পাওয়া যাচ্ছে না", Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-IN");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "সোনুকে আপনার কথা বলুন");
        try {
            startActivityForResult(intent, VOICE);
        } catch (Exception e) {
            Toast.makeText(this, "ভয়েস চালু করা গেল না", Toast.LENGTH_LONG).show();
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
        String question = input.getText().toString().trim();
        if (question.isEmpty()) return;
        input.setText("");

        try {
            JSONObject userMessage = new JSONObject();
            userMessage.put("role", "user");
            userMessage.put("content", question);
            history.put(userMessage);
            while (history.length() > 12) history.remove(0);
        } catch (JSONException e) {
            chat.append("\n\nসোনু: আপনার প্রশ্নটি প্রস্তুত করা যায়নি।");
            return;
        }

        chat.append("\n\nআপনি: " + question + "\nসোনু: উত্তর তৈরি করছি...");
        final JSONArray requestHistory;
        try {
            requestHistory = new JSONArray(history.toString());
        } catch (JSONException e) {
            chat.append("\nসোনু: কথোপকথন পড়তে সমস্যা হয়েছে।");
            return;
        }

        new Thread(() -> {
            String answer = ask(requestHistory);
            runOnUiThread(() -> {
                String current = chat.getText().toString();
                int marker = current.lastIndexOf("সোনু: উত্তর তৈরি করছি...");
                if (marker >= 0) {
                    chat.setText(current.substring(0, marker) + "সোনু: " + answer);
                } else {
                    chat.append("\nসোনু: " + answer);
                }

                if (!answer.startsWith("সার্ভারের সঙ্গে যোগাযোগ হচ্ছে না")
                        && !answer.startsWith("AI সার্ভারে সমস্যা")) {
                    try {
                        JSONObject assistantMessage = new JSONObject();
                        assistantMessage.put("role", "assistant");
                        assistantMessage.put("content", answer);
                        history.put(assistantMessage);
                        while (history.length() > 12) history.remove(0);
                    } catch (JSONException ignored) { }
                    if (ttsReady) {
                        tts.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "sonu");
                    }
                }
            });
        }).start();
    }

    private String ask(JSONArray conversation) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection)
                    new URL("http://127.0.0.1:8080/v1/chat/completions").openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(180000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");

            String today = new SimpleDateFormat("EEEE, dd MMMM yyyy",
                    new Locale("bn", "IN")).format(new Date());
            String systemPrompt =
                    "তোমার নাম সোনু। তুমি ব্যবহারকারীর বন্ধুসুলভ বাংলা ব্যক্তিগত সহকারী।\n" +
                    "আজকের তারিখ: " + today + "। তারিখ জানতে চাইলে এই তারিখ ব্যবহার করবে।\n" +
                    "সব উত্তর স্বাভাবিক, সহজ ও শুদ্ধ বাংলায় দেবে।\n" +
                    "প্রশ্নের সরাসরি উত্তর দেবে; অপ্রয়োজনীয় কথা বা বানানো তথ্য বলবে না।\n" +
                    "গণিতের হিসাব সতর্কভাবে করবে। কৌতুক চাইলে সম্পূর্ণ, অর্থপূর্ণ ছোট বাংলা কৌতুক বলবে।\n" +
                    "আগের কথোপকথনের প্রসঙ্গ মনে রেখে উত্তর দেবে। কিছু না জানলে পরিষ্কারভাবে বলবে যে জানো না।";

            JSONArray messages = new JSONArray();
            JSONObject system = new JSONObject();
            system.put("role", "system");
            system.put("content", systemPrompt);
            messages.put(system);
            for (int i = 0; i < conversation.length(); i++) {
                messages.put(conversation.getJSONObject(i));
            }

            JSONObject body = new JSONObject();
            body.put("temperature", 0.4);
            body.put("top_p", 0.85);
            body.put("max_tokens", 240);
            body.put("messages", messages);

            try (OutputStream output = connection.getOutputStream()) {
                output.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) return "AI সার্ভার থেকে কোনো উত্তর পাওয়া যায়নি।";

            StringBuilder response = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) response.append(line);
            }

            if (code < 200 || code >= 300) {
                return "AI সার্ভারে সমস্যা হয়েছে। Termux-এর সার্ভার চালু আছে কি না দেখুন।";
            }
            return new JSONObject(response.toString())
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content").trim();

        } catch (Exception e) {
            return "সার্ভারের সঙ্গে যোগাযোগ হচ্ছে না। Termux-এ llama-server চালু রাখুন।";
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
