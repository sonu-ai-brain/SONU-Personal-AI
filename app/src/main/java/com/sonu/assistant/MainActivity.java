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
import android.view.View;
import android.animation.ObjectAnimator;
import android.animation.Animator;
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
    private Button sendButton;
    private TextView micButton;
    private ImageView avatarView;
    private WaveformView waveLeft, waveRight;
    private ObjectAnimator avatarMotion;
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
        getWindow().setStatusBarColor(Color.rgb(4,8,42));
        getWindow().setNavigationBarColor(Color.rgb(4,8,42));
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(4,12,55),Color.rgb(13,12,75),Color.rgb(3,8,38)}));

        // Premium SONU header
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12),dp(5),dp(12),dp(8));
        header.setBackground(panel(Color.rgb(7,16,72),Color.rgb(50,125,255),20));
        TextView menu=text("☰",27,Color.WHITE,true); menu.setGravity(Gravity.CENTER);
        header.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(52)));
        LinearLayout brand=new LinearLayout(this); brand.setOrientation(LinearLayout.VERTICAL); brand.setGravity(Gravity.CENTER);
        TextView logo=text("👑 SONU",34,Color.rgb(255,220,115),true); logo.setGravity(Gravity.CENTER);
        TextView tagline=text("Your Personal AI Assistant",13,Color.WHITE,false); tagline.setGravity(Gravity.CENTER);
        brand.addView(logo); brand.addView(tagline);
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView bell=text("♟",22,Color.WHITE,true); bell.setGravity(Gravity.CENTER);
        header.addView(bell,new LinearLayout.LayoutParams(dp(42),dp(48)));
        TextView gear=text("⚙",25,Color.WHITE,true); gear.setGravity(Gravity.CENTER);
        header.addView(gear,new LinearLayout.LayoutParams(dp(42),dp(48)));
        menu.setOnClickListener(v->showHistoryDialog());
        bell.setOnClickListener(v->Toast.makeText(this,"নতুন কোনো বিজ্ঞপ্তি নেই",Toast.LENGTH_SHORT).show());
        gear.setOnClickListener(v->showSettingsDialog());
        root.addView(header,new LinearLayout.LayoutParams(-1,-2));

        status=text("Local AI প্রস্তুত",12,Color.rgb(170,205,255),false);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(8),dp(4),dp(8),dp(2));
        root.addView(status,new LinearLayout.LayoutParams(-1,-2));

        ScrollView page=new ScrollView(this); page.setFillViewport(false);
        page.setClipToPadding(false);
        LinearLayout content=new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12),dp(8),dp(12),dp(12));

        // Full-width portrait hero with floating welcome bubble (reference layout)
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(panel(Color.rgb(8,20,78),Color.rgb(35,145,255),26));
        hero.setClipToOutline(true);
        ImageView avatar = new ImageView(this);
        avatarView = avatar;
        avatar.setImageResource(R.drawable.sonu_avatar);
        avatar.setScaleType(ImageView.ScaleType.MATRIX);
        avatar.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->frameAvatar(avatar,r-l,b-t));
        avatar.setAdjustViewBounds(false);
        hero.addView(avatar,new FrameLayout.LayoutParams(-1,dp(300)));
        avatarMotion = ObjectAnimator.ofFloat(avatar, View.TRANSLATION_Y, 0f, -dp(3), 0f);
        avatarMotion.setDuration(2600);
        avatarMotion.setRepeatCount(ObjectAnimator.INFINITE);
        avatarMotion.start();
        LinearLayout speech = new LinearLayout(this);
        speech.setOrientation(LinearLayout.VERTICAL);
        speech.setGravity(Gravity.CENTER);
        speech.setPadding(dp(10),dp(12),dp(8),dp(12));
        speech.setBackground(panel(Color.rgb(239,242,255),Color.rgb(40,160,255),24));
        TextView greeting = text("নমস্কার! আমি সোনু!\nআমি আপনার ব্যক্তিগত সহকারী।\nকী জানতে চান? 😊",16,Color.rgb(8,15,65),true);
        greeting.setLineSpacing(dp(4),1f);
        speech.addView(greeting);
        FrameLayout.LayoutParams speechParams = new FrameLayout.LayoutParams(dp(168),-2,Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        speechParams.setMargins(0,0,dp(9),0);
        hero.addView(speech,speechParams);
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1,dp(300));
        content.addView(hero,heroParams);

        // Voice area
        LinearLayout voice=new LinearLayout(this); voice.setOrientation(LinearLayout.VERTICAL);
        voice.setGravity(Gravity.CENTER); voice.setPadding(0,dp(10),0,dp(10));
        TextView mic=text("🎙",48,Color.WHITE,true); micButton=mic; mic.setGravity(Gravity.CENTER);
        GradientDrawable micBg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(0,150,255),Color.rgb(32,30,190)});
        micBg.setShape(GradientDrawable.OVAL); micBg.setStroke(dp(4),Color.rgb(80,220,255));
        mic.setBackground(micBg); mic.setElevation(dp(8));
        LinearLayout micRow=new LinearLayout(this); micRow.setGravity(Gravity.CENTER_VERTICAL);
        waveLeft=new WaveformView(this,false); waveRight=new WaveformView(this,true);
        micRow.addView(waveLeft,new LinearLayout.LayoutParams(0,dp(64),1));
        micRow.addView(mic,new LinearLayout.LayoutParams(dp(108),dp(108)));
        micRow.addView(waveRight,new LinearLayout.LayoutParams(0,dp(64),1));
        voice.addView(micRow,new LinearLayout.LayoutParams(-1,-2));
        TextView say=text("🎙  কথা বলুন...",19,Color.WHITE,true); say.setGravity(Gravity.CENTER);
        say.setPadding(dp(25),dp(8),dp(25),dp(8)); say.setBackground(panel(Color.rgb(7,32,130),Color.rgb(0,190,255),28));
        LinearLayout.LayoutParams sayp=new LinearLayout.LayoutParams(-2,-2); sayp.setMargins(0,dp(6),0,0); voice.addView(say,sayp);
        mic.setOnClickListener(v->listen()); say.setOnClickListener(v->listen());
        LinearLayout.LayoutParams voiceParams=new LinearLayout.LayoutParams(-1,-2); voiceParams.setMargins(0,-dp(56),0,0);
        content.addView(voice,voiceParams);

        // Message composer
        LinearLayout composer=new LinearLayout(this); composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setPadding(dp(7),dp(5),dp(7),dp(5));
        composer.setBackground(panel(Color.rgb(226,232,255),Color.rgb(40,155,255),28));
        TextView bubble=text("●",22,Color.rgb(0,75,210),true); bubble.setGravity(Gravity.CENTER);
        composer.addView(bubble,new LinearLayout.LayoutParams(dp(42),dp(48)));
        input=new EditText(this); input.setSingleLine(false); input.setMinLines(1); input.setMaxLines(2);
        input.setTextSize(16); input.setTextColor(Color.rgb(10,20,75)); input.setHintTextColor(Color.rgb(70,80,135));
        input.setHint("এখানে লিখুন..."); input.setPadding(dp(8),dp(8),dp(6),dp(8));
        input.setBackgroundColor(Color.TRANSPARENT); input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        composer.addView(input,new LinearLayout.LayoutParams(0,-2,1));
        sendButton=new Button(this); sendButton.setText("➤ পাঠান"); sendButton.setTextSize(15); sendButton.setTextColor(Color.WHITE); sendButton.setAllCaps(false);
        sendButton.setBackground(panel(Color.rgb(0,105,235),Color.rgb(70,200,255),25));
        composer.addView(sendButton,new LinearLayout.LayoutParams(dp(105),dp(48)));
        content.addView(composer);

        // Four colorful shortcut tiles
        LinearLayout row1=new LinearLayout(this); row1.setPadding(0,dp(10),0,dp(3));
        Button chatAction=new Button(this); chatAction.setText("💬  চ্যাট করুন\n(লিখে বা বলে)"); style(chatAction,Color.rgb(0,95,220));
        Button voiceAction=new Button(this); voiceAction.setText("〰  ভয়েস চ্যাট\n(কথা বলুন)"); style(voiceAction,Color.rgb(112,0,220));
        row1.addView(chatAction,new LinearLayout.LayoutParams(0,dp(72),1));
        LinearLayout.LayoutParams q2=new LinearLayout.LayoutParams(0,dp(72),1); q2.setMargins(dp(7),0,0,0); row1.addView(voiceAction,q2);
        content.addView(row1);
        LinearLayout row2=new LinearLayout(this); row2.setPadding(0,dp(3),0,dp(10));
        Button today=new Button(this); today.setText("▦  আজকের তথ্য\n(তারিখ, দিন ইত্যাদি)"); style(today,Color.rgb(0,155,65));
        Button learn=new Button(this); learn.setText("💡  জ্ঞান ভান্ডার\n(প্রশ্নের উত্তর)"); style(learn,Color.rgb(225,112,0));
        row2.addView(today,new LinearLayout.LayoutParams(0,dp(72),1));
        LinearLayout.LayoutParams q4=new LinearLayout.LayoutParams(0,dp(72),1); q4.setMargins(dp(7),0,0,0); row2.addView(learn,q4);
        content.addView(row2);

        // Keep the chat views initialized: appendChat() and renderHistory() require both.
        LinearLayout chatPanel = new LinearLayout(this);
        chatPanel.setOrientation(LinearLayout.VERTICAL);
        chatPanel.setPadding(dp(12),dp(8),dp(12),dp(8));
        chatPanel.setBackground(panel(Color.rgb(15,27,75),Color.rgb(50,120,220),18));
        TextView chatHeading = text("কথোপকথন",17,Color.WHITE,true);
        chatPanel.addView(chatHeading);
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        chat = text("",16,Color.rgb(235,240,255),false);
        chat.setPadding(dp(3),dp(6),dp(3),dp(6));
        scroll.addView(chat);
        chatPanel.addView(scroll,new LinearLayout.LayoutParams(-1,dp(112)));
        LinearLayout.LayoutParams chatPanelParams = new LinearLayout.LayoutParams(-1,-2);
        chatPanelParams.setMargins(0,dp(8),0,dp(8));
        content.addView(chatPanel,chatPanelParams);

        chatAction.setOnClickListener(v->input.requestFocus()); voiceAction.setOnClickListener(v->listen());
        today.setOnClickListener(v->{input.setText("আজকের তারিখ ও দিন কী?");send();});
        learn.setOnClickListener(v->input.requestFocus());

        page.addView(content); root.addView(page,new LinearLayout.LayoutParams(-1,0,1));

        // Fixed bottom navigation, separate from scrolling content
        LinearLayout nav=new LinearLayout(this); nav.setGravity(Gravity.CENTER);
        nav.setPadding(dp(4),dp(4),dp(4),dp(5));
        nav.setBackground(panel(Color.rgb(5,15,68),Color.rgb(50,100,255),24));
        String[][] tabs={{"⌂","হোম"},{"◷","ইতিহাস"},{"★","প্রিমিয়াম"},{"◎","ভাষা"},{"ⓘ","তথ্য"}};
        for(String[] tab:tabs){
            LinearLayout cell=new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER);
            TextView icon=text(tab[0],24,tab[0].equals("★")?Color.rgb(255,190,35):Color.WHITE,true); icon.setGravity(Gravity.CENTER);
            TextView label=text(tab[1],12,Color.rgb(225,233,255),true); label.setGravity(Gravity.CENTER);
            cell.addView(icon); cell.addView(label);
            if(tab[1].equals("হোম")) cell.setBackground(panel(Color.rgb(22,62,190),Color.rgb(90,175,255),18));
            final String tabName=tab[1];
            cell.setOnClickListener(v->onTab(tabName,page));
            nav.addView(cell,new LinearLayout.LayoutParams(0,dp(58),1));
        }
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,-2); np.setMargins(dp(8),dp(3),dp(8),dp(5));
        root.addView(nav,np);

        sendButton.setOnClickListener(v->send());
        input.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEND){send();return true;}return false;});
        setContentView(root);
        if(history.length()==0) appendChat("সোনু","নমস্কার! আমি সোনু। বাংলায় লিখুন অথবা মাইক্রোফোনে কথা বলুন।\nপ্রথমে Termux-এ Local AI সার্ভার চালু রাখুন।");
        else renderHistory();
    }

    private String serverUrl() {
        String u = prefs.getString("server_url", "http://127.0.0.1:8080").trim();
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://" + u;
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    private void setWave(float amplitude) {
        if (waveLeft != null) waveLeft.setAmplitude(amplitude);
        if (waveRight != null) waveRight.setAmplitude(amplitude);
    }

    private void frameAvatar(ImageView view, int vw, int vh) {
        android.graphics.drawable.Drawable d = view.getDrawable();
        if (d == null || vw <= 0 || vh <= 0) return;
        float dw = d.getIntrinsicWidth(), dh = d.getIntrinsicHeight();
        if (dw <= 0 || dh <= 0) return;
        float s = 1.3f * vw / dw;
        float tx = 0.33f * vw - 0.47f * dw * s;
        float ty = 0.34f * vh - 0.33f * dh * s;
        tx = Math.max(vw - dw * s, Math.min(0f, tx));
        ty = Math.max(vh - dh * s, Math.min(0f, ty));
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(s, s);
        m.postTranslate(tx, ty);
        view.setImageMatrix(m);
    }

    private void onTab(String name, ScrollView page) {
        if (name.equals("হোম")) {
            page.smoothScrollTo(0, 0);
        } else if (name.equals("ইতিহাস")) {
            showHistoryDialog();
        } else if (name.equals("তথ্য")) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("সোনু ১.৮")
                    .setMessage("বাংলা ব্যক্তিগত AI সহকারী।\nসার্ভার: " + serverUrl())
                    .setPositiveButton("ঠিক আছে", null)
                    .show();
        } else if (name.equals("ভাষা")) {
            Toast.makeText(this, "এখন বাংলা সমর্থিত। আরও ভাষা শীঘ্রই আসছে।", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "শীঘ্রই আসছে", Toast.LENGTH_SHORT).show();
        }
    }

    private void showHistoryDialog() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < history.length(); i++) {
            JSONObject item = history.optJSONObject(i);
            if (item == null) continue;
            sb.append("user".equals(item.optString("role")) ? "আপনি: " : "সোনু: ")
                    .append(item.optString("content")).append("\n\n");
        }
        if (sb.length() == 0) sb.append("এখনও কোনো কথোপকথন নেই।");
        new android.app.AlertDialog.Builder(this)
                .setTitle("কথোপকথনের ইতিহাস")
                .setMessage(sb.toString())
                .setPositiveButton("বন্ধ করুন", null)
                .setNeutralButton("ইতিহাস মুছুন", (d, w) -> {
                    while (history.length() > 0) history.remove(0);
                    saveHistory();
                    chat.setText("");
                })
                .show();
    }

    private void showSettingsDialog() {
        final EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setText(serverUrl());
        field.setPadding(dp(20), dp(12), dp(20), dp(12));
        new android.app.AlertDialog.Builder(this)
                .setTitle("AI সার্ভারের ঠিকানা")
                .setMessage("যেমন: http://127.0.0.1:8080")
                .setView(field)
                .setPositiveButton("সংরক্ষণ", (d, w) -> {
                    prefs.edit().putString("server_url", field.getText().toString().trim()).apply();
                    checkServer();
                })
                .setNegativeButton("বাতিল", null)
                .show();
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
                        new URL(serverUrl() + "/health").openConnection();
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
            setWave(1f);
            startActivityForResult(intent, VOICE);
        } catch (Exception e) {
            setWave(0.35f);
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
        if (requestCode == VOICE) setWave(0.35f);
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
        setWave(1f);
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
        setWave(0.35f);
        sendButton.setEnabled(true);
        micButton.setEnabled(true);

        if (!answer.startsWith("সার্ভার সংযোগ") &&
                !answer.startsWith("AI সার্ভার ত্রুটি")) {
            addMessage("assistant", answer);
            if (ttsReady) {
                if (avatarView != null) {
                    avatarView.animate().rotation(1.2f).setDuration(220).withEndAction(() ->
                            avatarView.animate().rotation(-1.2f).setDuration(440).withEndAction(() ->
                                    avatarView.animate().rotation(0f).setDuration(220).start()).start()).start();
                }
                tts.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "sonu");
            }
        }
    }

    private String ask(JSONArray conversation) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection)
                    new URL(serverUrl() + "/v1/chat/completions").openConnection();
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
            body.put("max_tokens", 320);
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
        if (avatarMotion != null) avatarMotion.cancel();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
