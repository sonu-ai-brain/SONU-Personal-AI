package com.sonu.assistant;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import org.json.*;
import java.util.*;

public class ExamActivity extends Activity {
    private static final int REQUEST_PICK_FILE = 8001;
    private LinearLayout root;
    private ScrollView scroll;
    private LinearLayout container;
    private Handler handler = new Handler(Looper.getMainLooper());
    private String backendUrl, accessKey;

    // exam state
    private int totalQuestions = 10;
    private int examMinutes = 15;
    private String subject = "", chapter = "";
    private List<Question> questions = new ArrayList<>();
    private int[] userAnswers; // -1 = unanswered
    private CountDownTimer timer;
    private TextView timerText;
    private boolean submitted = false;

    static class Question {
        int serial;
        String question;
        String[] options = new String[4];
        int correctIndex;
        String explanation;
        Question(JSONObject j) throws JSONException {
            serial = j.optInt("serial", 0);
            question = j.optString("question", "");
            JSONArray opts = j.optJSONArray("options");
            if (opts != null) for (int i=0;i<4;i++) options[i]=opts.optString(i,"");
            correctIndex = j.optInt("correct", 0);
            explanation = j.optString("explanation", "");
        }
    }

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences prefs = getSharedPreferences("sonu_chat", MODE_PRIVATE);
        backendUrl = prefs.getString("cloud_url","").replaceAll("/+$","");
        accessKey = prefs.getString("cloud_access_key","");
        buildUI();
    }

    private int dp(int d){ return (int)(d*getResources().getDisplayMetrics().density); }
    private GradientDrawable panel(int bg,int stroke,int r){ GradientDrawable d=new GradientDrawable(); d.setColor(bg); d.setStroke(dp(2),stroke); d.setCornerRadius(dp(r)); return d; }

    private void buildUI() {
        getWindow().setStatusBarColor(Color.rgb(4,8,42));
        getWindow().setNavigationBarColor(Color.rgb(4,8,42));
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{Color.rgb(4,12,55),Color.rgb(13,12,75),Color.rgb(3,8,38)}));
        // header
        LinearLayout header=new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL); header.setPadding(dp(12),dp(8),dp(12),dp(8));
        header.setBackground(panel(Color.rgb(7,16,72),Color.rgb(50,125,255),20));
        TextView back=new TextView(this); back.setText("←"); back.setTextSize(28); back.setTextColor(Color.WHITE); back.setGravity(Gravity.CENTER); back.setPadding(dp(10),0,dp(10),0);
        back.setOnClickListener(v->finish());
        header.addView(back,new LinearLayout.LayoutParams(dp(50),dp(50)));
        TextView title=new TextView(this); title.setText("📝 MCQ পরীক্ষা"); title.setTextSize(22); title.setTextColor(Color.rgb(255,220,115)); title.setTypeface(null,android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-2,1); tp.setMargins(dp(10),0,0,0); header.addView(title,tp);
        root.addView(header,new LinearLayout.LayoutParams(-1,-2));

        container=new LinearLayout(this); container.setOrientation(LinearLayout.VERTICAL); container.setPadding(dp(12),dp(12),dp(12),dp(12));
        scroll=new ScrollView(this); scroll.addView(container);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);

        showSetupScreen();
    }

    private void showSetupScreen() {
        container.removeAllViews();
        TextView h=new TextView(this); h.setText("পরীক্ষার সেটআপ"); h.setTextSize(20); h.setTextColor(Color.rgb(255,220,115)); h.setTypeface(null,android.graphics.Typeface.BOLD);
        container.addView(h);
        // subject
        EditText sub=new EditText(this); sub.setHint("বিষয় (যেমন: বাংলা সাহিত্য)"); sub.setTextColor(Color.WHITE); sub.setHintTextColor(Color.rgb(150,170,200)); sub.setPadding(dp(10),dp(8),dp(10),dp(8)); sub.setBackground(panel(Color.rgb(10,25,85),Color.rgb(70,140,255),12));
        container.addView(sub,new LinearLayout.LayoutParams(-1,-2));
        // chapter
        EditText ch=new EditText(this); ch.setHint("অধ্যায় (যেমন: কবিতা)"); ch.setTextColor(Color.WHITE); ch.setHintTextColor(Color.rgb(150,170,200)); ch.setPadding(dp(10),dp(8),dp(10),dp(8)); ch.setBackground(panel(Color.rgb(10,25,85),Color.rgb(70,140,255),12));
        LinearLayout.LayoutParams chp=new LinearLayout.LayoutParams(-1,-2); chp.setMargins(0,dp(8),0,0); container.addView(ch,chp);
        // count
        EditText cnt=new EditText(this); cnt.setHint("প্রশ্ন সংখ্যা (যেমন: 10)"); cnt.setTextColor(Color.WHITE); cnt.setHintTextColor(Color.rgb(150,170,200)); cnt.setPadding(dp(10),dp(8),dp(10),dp(8)); cnt.setBackground(panel(Color.rgb(10,25,85),Color.rgb(70,140,255),12)); cnt.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams cntp=new LinearLayout.LayoutParams(-1,-2); cntp.setMargins(0,dp(8),0,0); container.addView(cnt,cntp);
        // minutes
        EditText mins=new EditText(this); mins.setHint("সময় (মিনিট, যেমন: 15)"); mins.setTextColor(Color.WHITE); mins.setHintTextColor(Color.rgb(150,170,200)); mins.setPadding(dp(10),dp(8),dp(10),dp(8)); mins.setBackground(panel(Color.rgb(10,25,85),Color.rgb(70,140,255),12)); mins.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams minsp=new LinearLayout.LayoutParams(-1,-2); minsp.setMargins(0,dp(8),0,0); container.addView(mins,minsp);

        Button gen=new Button(this); gen.setText("প্রশ্ন তৈরি করুন (AI)"); gen.setTextColor(Color.WHITE); gen.setAllCaps(false); gen.setBackground(panel(Color.rgb(0,150,100),Color.rgb(0,255,180),25));
        LinearLayout.LayoutParams genp=new LinearLayout.LayoutParams(-1,dp(50)); genp.setMargins(0,dp(12),0,0); container.addView(gen,genp);
        gen.setOnClickListener(v->{
            subject=sub.getText().toString().trim();
            chapter=ch.getText().toString().trim();
            try{ totalQuestions=Integer.parseInt(cnt.getText().toString().trim()); }catch(Exception e){ totalQuestions=10; }
            try{ examMinutes=Integer.parseInt(mins.getText().toString().trim()); }catch(Exception e){ examMinutes=15; }
            if(subject.isEmpty()){ Toast.makeText(this,"বিষয় লিখুন",Toast.LENGTH_SHORT).show(); return; }
            generateQuestions();
        });
    }

    private void generateQuestions() {
        container.removeAllViews();
        TextView loading=new TextView(this); loading.setText("AI প্রশ্ন তৈরি করছে..."); loading.setTextColor(Color.WHITE); loading.setTextSize(16);
        container.addView(loading);
        new Thread(()->{
            try {
                // Use backend chat to generate MCQ JSON
                URL url=new URL(backendUrl+"/api/chat");
                HttpURLConnection conn=(HttpURLConnection)url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("x-access-key",accessKey);
                conn.setRequestProperty("Content-Type","application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(30000); conn.setReadTimeout(120000);
                String prompt = "তুমি একজন প্রশ্ন প্রণেতা। নিচের বিষয় ও অধ্যায় অনুযায়ী "+totalQuestions+"টি MCQ প্রশ্ন তৈরি করো। প্রতিটি প্রশ্নে 4টি অপশন (A,B,C,D) থাকবে এবং ঠিক একটি সঠিক উত্তর। শুধু এই বিষয়ের প্রশ্ন তৈরি করবে, অন্য বিষয়ের প্রশ্ন মেশাবে না। প্রতিটি প্রশ্নের সাথে সংক্ষিপ্ত ব্যাখ্যা দাও কেন সঠিক উত্তর সঠিক। আউটপুট শুধু JSON হবে এই ফরম্যাটে: {\"questions\":[{\"serial\":1,\"question\":\"...\",\"options\":[\"A\",\"B\",\"C\",\"D\"],\"correct\":0,\"explanation\":\"...\"}]}. বিষয়: "+subject+". অধ্যায়: "+(chapter.isEmpty()?"সাধারণ":chapter)+". প্রশ্ন সংখ্যা: "+totalQuestions+".";
                JSONObject body=new JSONObject();
                JSONArray msgs=new JSONArray();
                JSONObject m=new JSONObject(); m.put("role","user"); m.put("content",prompt);
                msgs.put(m);
                body.put("messages",msgs);
                OutputStream os=conn.getOutputStream();
                os.write(body.toString().getBytes("UTF-8")); os.close();
                // read SSE stream, collect text
                BufferedReader br=new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder full=new StringBuilder();
                String line;
                while((line=br.readLine())!=null){
                    if(line.startsWith("data: ")){
                        String data=line.substring(6).trim();
                        if(data.equals("[DONE]")) break;
                        try{
                            JSONObject ev=new JSONObject(data);
                            if(ev.has("text")) full.append(ev.optString("text"));
                            if(ev.has("delta")) full.append(ev.optString("delta"));
                            if(ev.has("content")) full.append(ev.optString("content"));
                        }catch(Exception ignored){}
                    }
                }
                br.close(); conn.disconnect();
                String raw=full.toString();
                // extract json
                int s=raw.indexOf("{"); int e=raw.lastIndexOf("}");
                if(s<0||e<0) throw new Exception("JSON পাওয়া যায়নি");
                String jsonStr=raw.substring(s,e+1);
                JSONObject parsed=new JSONObject(jsonStr);
                JSONArray qs=parsed.getJSONArray("questions");
                questions.clear();
                for(int i=0;i<qs.length();i++) questions.add(new Question(qs.getJSONObject(i)));
                userAnswers=new int[questions.size()];
                Arrays.fill(userAnswers,-1);
                handler.post(()->startExam());
            } catch(Exception ex) {
                handler.post(()->{
                    container.removeAllViews();
                    TextView err=new TextView(this); err.setText("প্রশ্ন তৈরি করতে সমস্যা: "+ex.getMessage()); err.setTextColor(Color.RED);
                    container.addView(err);
                    Button back=new Button(this); back.setText("ফিরে যান"); back.setOnClickListener(v->showSetupScreen()); container.addView(back);
                });
            }
        }).start();
    }

    private void startExam() {
        container.removeAllViews();
        timerText=new TextView(this); timerText.setText("⏱ "+examMinutes+":00"); timerText.setTextSize(18); timerText.setTextColor(Color.rgb(255,220,115)); timerText.setTypeface(null,android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(-1,-2); tlp.setMargins(0,0,0,dp(8)); container.addView(timerText,tlp);
        // questions
        for(int i=0;i<questions.size();i++){
            Question q=questions.get(i);
            LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(12),dp(10),dp(12),dp(10)); card.setBackground(panel(Color.rgb(10,25,85),Color.rgb(70,140,255),12));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.setMargins(0,0,0,dp(10)); container.addView(card,cp);
            TextView qtv=new TextView(this); qtv.setText((i+1)+". "+q.question); qtv.setTextSize(16); qtv.setTextColor(Color.rgb(255,230,140)); qtv.setTypeface(null,android.graphics.Typeface.BOLD);
            card.addView(qtv);
            RadioGroup rg=new RadioGroup(this);
            for(int o=0;o<4;o++){
                RadioButton rb=new RadioButton(this);
                rb.setText((char)('A'+o)+". "+q.options[o]);
                rb.setTextColor(Color.WHITE); rb.setTextSize(14);
                int idx=o;
                rb.setOnClickListener(v->{ userAnswers[i]=idx; });
                rg.addView(rb);
            }
            card.addView(rg);
        }
        Button submit=new Button(this); submit.setText("সাবমিট করুন"); submit.setTextColor(Color.WHITE); submit.setAllCaps(false); submit.setBackground(panel(Color.rgb(0,150,100),Color.rgb(0,255,180),25));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,dp(50)); sp.setMargins(0,dp(10),0,0); container.addView(submit,sp);
        submit.setOnClickListener(v->submitExam());

        timer=new CountDownTimer(examMinutes*60*1000L,1000){
            public void onTick(long ms){
                int m=(int)(ms/60000); int s=(int)((ms%60000)/1000);
                timerText.setText(String.format("⏱ %02d:%02d",m,s));
            }
            public void onFinish(){ submitExam(); }
        }.start();
    }

    private void submitExam() {
        if(submitted) return;
        submitted=true;
        if(timer!=null) timer.cancel();
        int correct=0;
        for(int i=0;i<questions.size();i++){
            if(userAnswers[i]==questions.get(i).correctIndex) correct++;
        }
        container.removeAllViews();
        TextView res=new TextView(this); res.setText("ফলাফল: "+correct+" / "+questions.size()); res.setTextSize(24); res.setTextColor(Color.rgb(255,220,115)); res.setTypeface(null,android.graphics.Typeface.BOLD);
        container.addView(res);
        for(int i=0;i<questions.size();i++){
            Question q=questions.get(i);
            boolean ok = userAnswers[i]==q.correctIndex;
            LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(10),dp(8),dp(10),dp(8));
            card.setBackground(panel(ok?Color.rgb(0,80,40):Color.rgb(80,20,20), ok?Color.rgb(0,255,120):Color.rgb(255,80,80),12));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.setMargins(0,dp(6),0,0); container.addView(card,cp);
            TextView qt=new TextView(this); qt.setText((i+1)+". "+q.question); qt.setTextSize(15); qt.setTextColor(Color.WHITE); qt.setTypeface(null,android.graphics.Typeface.BOLD);
            card.addView(qt);
            String ua = userAnswers[i]>=0 ? (char)('A'+userAnswers[i])+"": "উত্তর দেননি";
            String ca = (char)('A'+q.correctIndex)+"";
            TextView ans=new TextView(this); ans.setText("আপনার উত্তর: "+ua+"  |  সঠিক: "+ca); ans.setTextSize(13); ans.setTextColor(ok?Color.rgb(150,255,180):Color.rgb(255,150,150));
            card.addView(ans);
            if(!ok){
                TextView exp=new TextView(this); exp.setText("ব্যাখ্যা: "+q.explanation); exp.setTextSize(13); exp.setTextColor(Color.rgb(220,220,220));
                card.addView(exp);
            }
        }
        Button back=new Button(this); back.setText("নতুন পরীক্ষা"); back.setTextColor(Color.WHITE); back.setAllCaps(false); back.setBackground(panel(Color.rgb(0,105,175),Color.rgb(70,200,255),20));
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(48)); bp.setMargins(0,dp(10),0,0); container.addView(back,bp);
        back.setOnClickListener(v->{ questions.clear(); userAnswers=null; submitted=false; showSetupScreen(); });
    }

    @Override protected void onDestroy(){ super.onDestroy(); if(timer!=null) timer.cancel(); }
}
PY