package com.sonu.assistant;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Stores only extracted knowledge chunks and source labels; never downloads original documents. */
public final class LocalKnowledgeStore extends SQLiteOpenHelper {
    private static final String DB_NAME = "sonu_knowledge.db";
    private static final int DB_VERSION = 1;
    private static final int PAGE_SIZE = 200;

    public interface Progress {
        void onProgress(int received, boolean complete, String message);
    }

    public LocalKnowledgeStore(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE knowledge_chunks (" +
                "id TEXT PRIMARY KEY NOT NULL, source_id TEXT NOT NULL, source_title TEXT NOT NULL," +
                "file_name TEXT, chunk_index INTEGER NOT NULL, content TEXT NOT NULL," +
                "page_number INTEGER, section_title TEXT, updated_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX knowledge_source_idx ON knowledge_chunks(source_id, chunk_index)");
        db.execSQL("CREATE TABLE sync_state (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Keep existing knowledge when schema versions advance.
    }

    public static int count(Context context) {
        try (LocalKnowledgeStore helper = new LocalKnowledgeStore(context);
             Cursor c = helper.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM knowledge_chunks", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } catch (Exception ignored) { return 0; }
    }

    public static List<String> search(Context context, String query, int maxResults) {
        List<String> result = new ArrayList<>();
        String rawQuery = String.valueOf(query == null ? "" : query).trim();

        // If the user names a document, constrain retrieval to that document first.
        // This prevents similarly worded chunks from unrelated books from contaminating
        // a multi-part answer about one specific file.
        Matcher fileMatcher = Pattern.compile(
                "(?i)([\\p{L}\\p{N}_-]+\\.(?:pdf|docx?|txt|md|html?|jpe?g|png))"
        ).matcher(rawQuery);
        String requestedFile = fileMatcher.find()
                ? fileMatcher.group(1).toLowerCase(Locale.ROOT) : null;

        Set<String> terms = new LinkedHashSet<>();
        for (String token : rawQuery.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}_]+")) {
            if (token.length() >= 2) terms.add(token);
        }
        if (requestedFile == null && terms.isEmpty()) return result;

        StringBuilder where = new StringBuilder();
        StringBuilder score = new StringBuilder();
        List<String> args = new ArrayList<>();
        List<String> scoreArgs = new ArrayList<>();

        if (requestedFile != null) {
            // Exact-file intent is strict: never silently substitute another document.
            where.append("(lower(file_name) = ? OR lower(source_title) = ?)");
            args.add(requestedFile);
            args.add(requestedFile);
        } else {
            for (String term : terms) {
                String pattern = "%" + term + "%";
                if (where.length() > 0) where.append(" OR ");
                where.append("(lower(content) LIKE ? OR lower(file_name) LIKE ? OR lower(source_title) LIKE ?)");
                args.add(pattern);
                args.add(pattern);
                args.add(pattern);

                if (score.length() > 0) score.append(" + ");
                score.append("(CASE WHEN lower(file_name) LIKE ? THEN 12 ELSE 0 END)")
                        .append(" + (CASE WHEN lower(source_title) LIKE ? THEN 8 ELSE 0 END)")
                        .append(" + (CASE WHEN lower(content) LIKE ? THEN 1 ELSE 0 END)");
                scoreArgs.add(pattern);
                scoreArgs.add(pattern);
                scoreArgs.add(pattern);
            }
            args.addAll(scoreArgs);
        }
        args.add(String.valueOf(Math.max(1, Math.min(500, maxResults))));

        String ordering = requestedFile != null
                ? "chunk_index ASC"
                : "(" + score + ") DESC, updated_at DESC, chunk_index ASC";
        try (LocalKnowledgeStore helper = new LocalKnowledgeStore(context);
             Cursor c = helper.getReadableDatabase().rawQuery(
                     "SELECT source_title, file_name, page_number, section_title, content FROM knowledge_chunks WHERE (" +
                             where + ") ORDER BY " + ordering + " LIMIT ?",
                     args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                StringBuilder item = new StringBuilder();
                item.append("বই: ").append(c.getString(0));
                if (c.getString(1) != null && !c.getString(1).isEmpty()) item.append(" (").append(c.getString(1)).append(")");
                if (!c.isNull(2)) item.append(", পৃষ্ঠা: ").append(c.getInt(2));
                if (c.getString(3) != null && !c.getString(3).isEmpty()) item.append(", অধ্যায়: ").append(c.getString(3));
                item.append("\n").append(c.getString(4));
                result.add(item.toString());
            }
        } catch (Exception error) {
            android.util.Log.w("LocalKnowledgeStore", "Local knowledge search failed", error);
        }
        return result;
    }

    public static synchronized void sync(Context context, String baseUrl, String accessKey, Progress progress) throws Exception {
        String base = String.valueOf(baseUrl == null ? "" : baseUrl).replaceAll("/+$", "");
        if (base.isEmpty()) throw new IllegalArgumentException("Cloud Backend URL সেট করা নেই।");
        try (LocalKnowledgeStore helper = new LocalKnowledgeStore(context)) {
            SQLiteDatabase db = helper.getWritableDatabase();
            db.execSQL("CREATE TABLE IF NOT EXISTS knowledge_chunks_stage (" +
                    "id TEXT PRIMARY KEY NOT NULL, source_id TEXT NOT NULL, source_title TEXT NOT NULL," +
                    "file_name TEXT, chunk_index INTEGER NOT NULL, content TEXT NOT NULL," +
                    "page_number INTEGER, section_title TEXT, updated_at INTEGER NOT NULL)");
            db.delete("knowledge_chunks_stage", null, null);

            int offset = 0;
            int total = 0;
            while (true) {
                String endpoint = base + "/api/knowledge/sync?offset=" + offset + "&limit=" + PAGE_SIZE;
                HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
                try {
                    connection.setRequestMethod("GET");
                    connection.setConnectTimeout(15000);
                    connection.setReadTimeout(45000);
                    connection.setRequestProperty("Accept", "application/json");
                    if (accessKey != null && !accessKey.isEmpty()) connection.setRequestProperty("x-access-key", accessKey);
                    int code = connection.getResponseCode();
                    InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
                    StringBuilder raw = new StringBuilder();
                    if (stream != null) try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) raw.append(line);
                    }
                    if (code < 200 || code >= 300) throw new IllegalStateException("Cloud Sync HTTP " + code);
                    JSONObject payload = new JSONObject(raw.toString());
                    if (!payload.optBoolean("ok", false)) throw new IllegalStateException("Cloud Sync response যাচাই করা যায়নি।");
                    JSONArray chunks = payload.optJSONArray("chunks");
                    if (chunks == null) throw new IllegalStateException("Cloud Sync-এ জ্ঞানের তালিকা নেই।");

                    if (chunks.length() > PAGE_SIZE) {
                        throw new IllegalStateException("Cloud Sync অসম্পূর্ণ: সার্ভার নির্ধারিত সীমার চেয়ে বেশি রেকর্ড পাঠিয়েছে।");
                    }
                    boolean more = payload.optBoolean("hasMore", false);
                    if (!payload.has("hasMore") || !payload.has("nextOffset")) {
                        throw new IllegalStateException("Cloud Sync অসম্পূর্ণ: পৃষ্ঠার অগ্রগতির তথ্য নেই।");
                    }
                    int expectedNextOffset = offset + chunks.length();
                    int nextOffset = payload.optInt("nextOffset", -1);
                    if (nextOffset != expectedNextOffset) {
                        throw new IllegalStateException("Cloud Sync অসম্পূর্ণ: পৃষ্ঠার রেকর্ড সংখ্যা ও পরবর্তী অবস্থান মিলছে না।");
                    }
                    if (more && chunks.length() == 0) {
                        throw new IllegalStateException("Cloud Sync অসম্পূর্ণ: পরবর্তী পৃষ্ঠা আছে, কিন্তু কোনো জ্ঞান-খণ্ড ফেরত আসেনি।");
                    }

                    db.beginTransaction();
                    try {
                        for (int i = 0; i < chunks.length(); i++) {
                            JSONObject row = chunks.getJSONObject(i);
                            String id = row.optString("id", "").trim();
                            String sourceId = row.optString("source_id", "").trim();
                            String sourceTitle = row.optString("source_title", "").trim();
                            String content = row.optString("content", "");
                            if (id.isEmpty() || sourceId.isEmpty() || sourceTitle.isEmpty() || content.trim().isEmpty()) {
                                throw new IllegalStateException("Cloud Sync অসম্পূর্ণ: " + (i + 1) + " নম্বর রেকর্ডে আবশ্যক তথ্য নেই।");
                            }
                            if (!row.has("chunk_index") || row.isNull("chunk_index") || row.optInt("chunk_index", -1) < 0) {
                                throw new IllegalStateException("Cloud Sync অসম্পূর্ণ: রেকর্ডের ক্রম যাচাই করা যায়নি।");
                            }
                            ContentValues values = new ContentValues();
                            values.put("id", id);
                            values.put("source_id", sourceId);
                            values.put("source_title", sourceTitle);
                            values.put("file_name", row.optString("file_name", ""));
                            values.put("chunk_index", row.optInt("chunk_index"));
                            values.put("content", content);
                            if (row.isNull("page_number")) values.putNull("page_number");
                            else values.put("page_number", row.optInt("page_number"));
                            values.put("section_title", row.optString("section_title", ""));
                            values.put("updated_at", System.currentTimeMillis());
                            long inserted = db.insertWithOnConflict("knowledge_chunks_stage", null, values, SQLiteDatabase.CONFLICT_REPLACE);
                            if (inserted == -1) {
                                throw new IllegalStateException("Cloud Sync অসম্পূর্ণ: একটি জ্ঞান-খণ্ড সংরক্ষণ করা যায়নি।");
                            }
                        }
                        db.setTransactionSuccessful();
                    } finally { db.endTransaction(); }

                    total += chunks.length();
                    offset = nextOffset;
                    if (progress != null) progress.onProgress(total, !more, more ? "জ্ঞান সিঙ্ক হচ্ছে..." : "জ্ঞান যাচাই সম্পন্ন; Local Database আপডেট হচ্ছে...");
                    if (!more) break;
                } finally { connection.disconnect(); }
            }

            // Detect duplicate IDs or any staged-row loss before publishing the snapshot.
            try (Cursor staged = db.rawQuery("SELECT COUNT(*) FROM knowledge_chunks_stage", null)) {
                if (!staged.moveToFirst() || staged.getInt(0) != total) {
                    throw new IllegalStateException("Cloud Sync অসম্পূর্ণ: প্রাপ্ত ও সংরক্ষিত জ্ঞান-খণ্ডের সংখ্যা মেলেনি।");
                }
            }
            // An unexpectedly empty response must never silently erase a previously
            // populated offline library. An intentional clear can be handled explicitly.
            if (total == 0) {
                try (Cursor existing = db.rawQuery("SELECT COUNT(*) FROM knowledge_chunks", null)) {
                    if (existing.moveToFirst() && existing.getInt(0) > 0) {
                        throw new IllegalStateException("Cloud Sync-এ কোনো জ্ঞান-খণ্ড পাওয়া যায়নি। আগের Local Knowledge মুছে ফেলা হয়নি।");
                    }
                }
            }

            // Publish the complete snapshot atomically. If any network/page request failed above,
            // the previous Local Knowledge remains untouched. Deleted Cloud chunks disappear here.
            db.beginTransaction();
            try {
                db.delete("knowledge_chunks", null, null);
                db.execSQL("INSERT INTO knowledge_chunks (id,source_id,source_title,file_name,chunk_index,content,page_number,section_title,updated_at) " +
                        "SELECT id,source_id,source_title,file_name,chunk_index,content,page_number,section_title,updated_at FROM knowledge_chunks_stage");
                db.delete("knowledge_chunks_stage", null, null);
                ContentValues state = new ContentValues();
                state.put("key", "last_sync");
                state.put("value", String.valueOf(System.currentTimeMillis()));
                db.insertWithOnConflict("sync_state", null, state, SQLiteDatabase.CONFLICT_REPLACE);
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            if (progress != null) progress.onProgress(total, true, "Cloud ও Local Knowledge Sync সম্পন্ন");
        }
    }
}
