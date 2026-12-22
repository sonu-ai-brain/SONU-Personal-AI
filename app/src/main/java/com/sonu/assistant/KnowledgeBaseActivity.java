package com.sonu.assistant;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;

public class KnowledgeBaseActivity extends Activity {
    private static final int REQUEST_PICK_FILE = 7001;
    private LinearLayout documentList;
    private ProgressBar progressBar;
    private TextView statusText;
    private String backendUrl;
    private String accessKey;
    private Handler handler;
    private List<Document> documents = new ArrayList<>();

    static class Document {
        String id, title, fileType, sourceNote, createdAt;
        int charCount, chunkCount;
        Document(JSONObject json) throws JSONException {
            id = json.getString("id");
            title = json.getString("title");
            fileType = json.optString("file_type", "txt");
            charCount = json.optInt("char_count", 0);
            chunkCount = json.optInt("chunk_count", 0);
            sourceNote = json.optString("source_note", "");
            createdAt = json.optString("created_at", "");
        }
    }

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        PDFBoxResourceLoader.init(getApplicationContext());
        handler = new Handler(Looper.getMainLooper());

        SharedPreferences prefs = getSharedPreferences("sonu", MODE_PRIVATE);
        backendUrl = prefs.getString("backend_url", "").replaceAll("/+$", "");
        accessKey = prefs.getString("access_key", "");

        buildUI();
        loadDocuments();
    }

    private int dp(int d) {
        return (int)(d * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable panel(int bg, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setStroke(dp(2), stroke);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private void buildUI() {
        getWindow().setStatusBarColor(Color.rgb(4,8,42));
        getWindow().setNavigationBarColor(Color.rgb(4,8,42));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(4,12,55), Color.rgb(13,12,75), Color.rgb(3,8,38)}));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(8), dp(12), dp(8));
        header.setBackground(panel(Color.rgb(7,16,72), Color.rgb(50,125,255), 20));

        TextView back = new TextView(this);
        back.setText("←");
        back.setTextSize(28);
        back.setTextColor(Color.WHITE);
        back.setGravity(Gravity.CENTER);
        back.setPadding(dp(10), 0, dp(10), 0);
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(50), dp(50)));

        TextView title = new TextView(this);
        title.setText("📚 Knowledge Base");
        title.setTextSize(22);
        title.setTextColor(Color.rgb(255,220,115));
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, -2, 1);
        titleParams.setMargins(dp(10), 0, 0, 0);
        header.addView(title, titleParams);

        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // Status bar
        LinearLayout statusBar = new LinearLayout(this);
        statusBar.setOrientation(LinearLayout.VERTICAL);
        statusBar.setPadding(dp(15), dp(10), dp(15), dp(10));
        statusBar.setBackground(panel(Color.rgb(10,20,80), Color.rgb(60,140,255), 15));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.setMargins(dp(10), dp(10), dp(10), 0);

        statusText = new TextView(this);
        statusText.setText("ডকুমেন্ট লোড হচ্ছে...");
        statusText.setTextSize(14);
        statusText.setTextColor(Color.rgb(200,220,255));
        statusBar.addView(statusText);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setIndeterminate(true);
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(-1, dp(4));
        pbParams.setMargins(0, dp(5), 0, 0);
        statusBar.addView(progressBar, pbParams);
        progressBar.setVisibility(View.GONE);

        root.addView(statusBar, statusParams);

        // Document list (ScrollView)
        ScrollView scroll = new ScrollView(this);
        documentList = new LinearLayout(this);
        documentList.setOrientation(LinearLayout.VERTICAL);
        documentList.setPadding(dp(10), dp(10), dp(10), dp(10));
        scroll.addView(documentList);

        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, 0, 1);
        root.addView(scroll, scrollParams);

        // Add button
        Button addButton = new Button(this);
        addButton.setText("+ ফাইল যোগ করুন");
        addButton.setTextColor(Color.WHITE);
        addButton.setTextSize(16);
        addButton.setTypeface(null, android.graphics.Typeface.BOLD);
        addButton.setAllCaps(false);
        addButton.setBackground(panel(Color.rgb(0,150,100), Color.rgb(0,255,180), 25));
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(-1, dp(55));
        btnParams.setMargins(dp(10), dp(10), dp(10), dp(10));
        addButton.setOnClickListener(v -> pickFile());
        root.addView(addButton, btnParams);

        setContentView(root);
    }

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        String[] mimeTypes = {"text/plain", "text/html", "text/markdown", "application/pdf"};
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        startActivityForResult(intent, REQUEST_PICK_FILE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_FILE && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) processFile(uri);
        }
    }

    private void processFile(Uri uri) {
        setStatus("ফাইল প্রসেস হচ্ছে...", true);
        new Thread(() -> {
            try {
                String fileName = getFileName(uri);
                String fileType = getFileType(fileName);
                String content = extractText(uri, fileType);

                if (content.trim().isEmpty()) {
                    showError("ফাইলে কোনো টেক্সট পাওয়া যায়নি।");
                    return;
                }

                uploadDocument(fileName, fileType, content);
            } catch (Exception e) {
                showError("ফাইল পড়তে সমস্যা: " + e.getMessage());
            }
        }).start();
    }

    private String getFileName(Uri uri) {
        String name = "Unnamed";
        try (android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = cursor.getString(idx);
            }
        }
        return name;
    }

    private String getFileType(String fileName) {
        String lower = fileName.toLowerCase();
        if (lower.endsWith(".pdf")) return "pdf";
        if (lower.endsWith(".html") || lower.endsWith(".htm")) return "html";
        if (lower.endsWith(".md") || lower.endsWith(".markdown")) return "markdown";
        return "txt";
    }

    private String extractText(Uri uri, String fileType) throws Exception {
        if ("pdf".equals(fileType)) return extractPdf(uri);
        return extractPlainText(uri);
    }

    private String extractPlainText(Uri uri) throws IOException {
        InputStream is = getContentResolver().openInputStream(uri);
        BufferedReader reader = new BufferedReader(new InputStreamReader(is, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line).append("\n");
        }
        reader.close();
        return sb.toString();
    }

    private String extractPdf(Uri uri) throws IOException {
        InputStream is = getContentResolver().openInputStream(uri);
        PDDocument doc = PDDocument.load(is);
        PDFTextStripper stripper = new PDFTextStripper();
        String text = stripper.getText(doc);
        doc.close();
        return text;
    }

    private void uploadDocument(String title, String fileType, String content) {
        setStatus("আপলোড হচ্ছে...", true);
        new Thread(() -> {
            try {
                URL url = new URL(backendUrl + "/api/documents");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("x-access-key", accessKey);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);

                JSONObject json = new JSONObject();
                json.put("title", title);
                json.put("file_type", fileType);
                json.put("content", content);
                json.put("source_note", "Android app upload");

                OutputStream os = conn.getOutputStream();
                os.write(json.toString().getBytes("UTF-8"));
                os.close();

                int code = conn.getResponseCode();
                if (code == 200) {
                    handler.post(() -> {
                        setStatus("সফলভাবে যোগ হয়েছে!", false);
                        loadDocuments();
                    });
                } else {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
                    StringBuilder err = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) err.append(line);
                    showError("আপলোড ব্যর্থ (HTTP " + code + "): " + err.toString());
                }
                conn.disconnect();
            } catch (Exception e) {
                showError("আপলোড ত্রুটি: " + e.getMessage());
            }
        }).start();
    }

    private void loadDocuments() {
        setStatus("ডকুমেন্ট লোড হচ্ছে...", true);
        new Thread(() -> {
            try {
                URL url = new URL(backendUrl + "/api/documents");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("x-access-key", accessKey);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(15000);

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                reader.close();
                conn.disconnect();

                JSONArray arr = new JSONArray(response.toString());
                documents.clear();
                for (int i = 0; i < arr.length(); i++) {
                    documents.add(new Document(arr.getJSONObject(i)));
                }

                handler.post(() -> {
                    setStatus(documents.size() + "টি ডকুমেন্ট", false);
                    renderDocuments();
                });
            } catch (Exception e) {
                showError("লোড ত্রুটি: " + e.getMessage());
            }
        }).start();
    }

    private void renderDocuments() {
        documentList.removeAllViews();

        if (documents.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("কোনো ডকুমেন্ট নেই। উপরে + বাটন থেকে যোগ করুন।");
            empty.setTextSize(15);
            empty.setTextColor(Color.rgb(150,170,200));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(40), dp(20), dp(40));
            documentList.addView(empty);
            return;
        }

        for (Document doc : documents) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
            card.setBackground(panel(Color.rgb(10,25,85), Color.rgb(70,140,255), 12));
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
            cardParams.setMargins(0, 0, 0, dp(8));

            TextView titleView = new TextView(this);
            titleView.setText(doc.title);
            titleView.setTextSize(16);
            titleView.setTextColor(Color.rgb(255,230,140));
            titleView.setTypeface(null, android.graphics.Typeface.BOLD);
            card.addView(titleView);

            TextView info = new TextView(this);
            info.setText(String.format("ধরন: %s • অক্ষর: %,d • Chunks: %d",
                doc.fileType.toUpperCase(), doc.charCount, doc.chunkCount));
            info.setTextSize(13);
            info.setTextColor(Color.rgb(180,200,230));
            LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(-1, -2);
            infoParams.setMargins(0, dp(3), 0, 0);
            card.addView(info, infoParams);

            if (!doc.sourceNote.isEmpty()) {
                TextView note = new TextView(this);
                note.setText("নোট: " + doc.sourceNote);
                note.setTextSize(12);
                note.setTextColor(Color.rgb(160,180,210));
                LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(-1, -2);
                noteParams.setMargins(0, dp(3), 0, 0);
                card.addView(note, noteParams);
            }

            Button deleteBtn = new Button(this);
            deleteBtn.setText("মুছে ফেলুন");
            deleteBtn.setTextColor(Color.WHITE);
            deleteBtn.setTextSize(13);
            deleteBtn.setAllCaps(false);
            deleteBtn.setBackground(panel(Color.rgb(150,20,20), Color.rgb(255,50,50), 15));
            deleteBtn.setPadding(dp(15), dp(5), dp(15), dp(5));
            LinearLayout.LayoutParams delParams = new LinearLayout.LayoutParams(-2, -2);
            delParams.setMargins(0, dp(8), 0, 0);
            deleteBtn.setOnClickListener(v -> confirmDelete(doc));
            card.addView(deleteBtn, delParams);

            documentList.addView(card, cardParams);
        }
    }

    private void confirmDelete(Document doc) {
        new android.app.AlertDialog.Builder(this)
            .setTitle("মুছে ফেলবেন?")
            .setMessage(doc.title + " ডকুমেন্টটি মুছে ফেলবেন?")
            .setPositiveButton("হ্যাঁ", (d, w) -> deleteDocument(doc.id))
            .setNegativeButton("না", null)
            .show();
    }

    private void deleteDocument(String id) {
        setStatus("মুছছি...", true);
        new Thread(() -> {
            try {
                URL url = new URL(backendUrl + "/api/documents/" + id);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("DELETE");
                conn.setRequestProperty("x-access-key", accessKey);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);

                int code = conn.getResponseCode();
                conn.disconnect();

                if (code == 200) {
                    handler.post(() -> {
                        setStatus("মুছে ফেলা হয়েছে", false);
                        loadDocuments();
                    });
                } else {
                    showError("মুছতে সমস্যা (HTTP " + code + ")");
                }
            } catch (Exception e) {
                showError("মুছতে ত্রুটি: " + e.getMessage());
            }
        }).start();
    }

    private void setStatus(String msg, boolean loading) {
        handler.post(() -> {
            statusText.setText(msg);
            progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        });
    }

    private void showError(String msg) {
        handler.post(() -> {
            setStatus(msg, false);
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        });
    }
}
