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
import java.util.*;
public class MainActivity extends Activity {
 private static final int VOICE=12;
 private EditText input; private TextView chat; private TextToSpeech tts; private boolean ttsReady=false;
 public void onCreate(Bundle b){super.onCreate(b);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(22,28,22,18);root.setBackgroundColor(0xfff4f6fa);
  TextView title=new TextView(this);title.setText("সোনু");title.setTextSize(30);title.setGravity(Gravity.CENTER);title.setTextColor(0xff183153);root.addView(title);
  TextView sub=new TextView(this);sub.setText("আপনার ব্যক্তিগত AI সহকারী");sub.setGravity(Gravity.CENTER);root.addView(sub);
  chat=new TextView(this);chat.setTextSize(17);chat.setTextColor(0xff172033);chat.setText("সোনু: নমস্কার! আমি সোনু।\nTermux-এ llama-server চালু রেখে প্রশ্ন করুন।");chat.setPadding(12,18,12,18);
  ScrollView sc=new ScrollView(this);sc.addView(chat);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  input=new EditText(this);input.setHint("এখানে বাংলায় লিখুন...");root.addView(input);
  Button send=new Button(this);send.setText("পাঠান");root.addView(send);send.setOnClickListener(v->send());
  Button mic=new Button(this);mic.setText("🎙 কথা বলুন");root.addView(mic);mic.setOnClickListener(v->listen());
  setContentView(root);
  tts=new TextToSpeech(this,s->{if(s==TextToSpeech.SUCCESS){int x=tts.setLanguage(new Locale("bn","IN"));ttsReady=x!=TextToSpeech.LANG_MISSING_DATA&&x!=TextToSpeech.LANG_NOT_SUPPORTED;}});
 }
 private void listen(){if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},VOICE);return;}
  if(!android.speech.SpeechRecognizer.isRecognitionAvailable(this)){Toast.makeText(this,"Speech Recognition পাওয়া যাচ্ছে না",1).show();return;}
  Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"bn-IN");
  try{startActivityForResult(i,VOICE);}catch(Exception e){Toast.makeText(this,"ভয়েস চালু করা গেল না",1).show();}
 }
 protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==VOICE&&c==-1&&d!=null){ArrayList<String>a=d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(a!=null&&!a.isEmpty()){input.setText(a.get(0));send();}}}
 private void send(){String q=input.getText().toString().trim();if(q.isEmpty())return;input.setText("");chat.append("\n\nআপনি: "+q+"\nসোনু: উত্তর তৈরি করছে...");
  new Thread(()->{String a=ask(q);runOnUiThread(()->{String s=chat.getText().toString();int p=s.lastIndexOf("সোনু: উত্তর তৈরি করছে...");chat.setText(p>=0?s.substring(0,p)+"সোনু: "+a:s+"\nসোনু: "+a);if(ttsReady)tts.speak(a,TextToSpeech.QUEUE_FLUSH,null,"sonu");});}).start();
 }
 private String ask(String q){HttpURLConnection c=null;try{c=(HttpURLConnection)new URL("http://127.0.0.1:8080/v1/chat/completions").openConnection();c.setRequestMethod("POST");c.setConnectTimeout(10000);c.setReadTimeout(180000);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");
  JSONObject body=new JSONObject();body.put("temperature",0.5);body.put("max_tokens",160);JSONArray m=new JSONArray();JSONObject sys=new JSONObject();sys.put("role","system");sys.put("content","তোমার নাম সোনু। তুমি বন্ধুসুলভ বাংলা ব্যক্তিগত সহকারী। সহজ, স্বাভাবিক বাংলায় সংক্ষিপ্ত ও সঠিক উত্তর দেবে।");m.put(sys);JSONObject u=new JSONObject();u.put("role","user");u.put("content",q);m.put(u);body.put("messages",m);
  try(OutputStream o=c.getOutputStream()){o.write(body.toString().getBytes(StandardCharsets.UTF_8));}int code=c.getResponseCode();InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();BufferedReader br=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8));StringBuilder z=new StringBuilder();String line;while((line=br.readLine())!=null)z.append(line);br.close();if(code<200||code>=300)return "AI সার্ভারে সমস্যা। Termux-এর llama-server চালু আছে কি দেখুন।";
  return new JSONObject(z.toString()).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim();
 }catch(Exception e){return "সার্ভারের সঙ্গে যোগাযোগ হচ্ছে না। Termux-এ llama-server চালু রাখুন।";}finally{if(c!=null)c.disconnect();}}
 protected void onDestroy(){if(tts!=null){tts.stop();tts.shutdown();}super.onDestroy();}
}
