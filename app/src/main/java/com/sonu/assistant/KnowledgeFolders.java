package com.sonu.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import androidx.documentfile.provider.DocumentFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class KnowledgeFolders {
    static final String INPUT_NAME = "SONU Input";
    static final String OUTPUT_NAME = "SONU Output";
    static final long MAX_FILE_BYTES = 25L * 1024L * 1024L;

    static final class FolderPair {
        final DocumentFile input;
        final DocumentFile output;
        FolderPair(DocumentFile input, DocumentFile output) {
            this.input = input;
            this.output = output;
        }
    }

    static final class UploadReport {
        int found;
        int uploaded;
        int duplicates;
        int skipped;   // already imported earlier: not read or uploaded again
        int ignored;   // hidden / trashed files (for example ".trashed-...")
        int failed;
        final List<String> errors = new ArrayList<>();
        String summary() {
            return "মোট ফাইল: " + found + "\nনতুন সংরক্ষণ: " + uploaded +
                    "\nআগে থেকেই ছিল (আবার পড়া হয়নি): " + (duplicates + skipped) +
                    (ignored > 0 ? "\nবাদ (ট্র্যাশ/লুকানো ফাইল): " + ignored : "") +
                    "\nব্যর্থ: " + failed;
        }
    }

    interface Progress {
        void onProgress(int done, int total, String fileName);
    }

    private KnowledgeFolders() { }

    static DocumentFile validateSelectedFolder(Context context, Uri treeUri,
                                                String expectedName, boolean requireWrite) throws Exception {
        DocumentFile folder = DocumentFile.fromTreeUri(context, treeUri);
        if (folder == null || !folder.isDirectory() || !folder.canRead()) {
            throw new Exception("নির্বাচিত ফোল্ডার পড়া যাচ্ছে না। সঠিক SONU ফোল্ডার নির্বাচন করুন।");
        }
        String actualName = folder.getName();
        if (actualName == null || !expectedName.equalsIgnoreCase(actualName.trim())) {
            throw new Exception("অনুগ্রহ করে ঠিক '" + expectedName + "' ফোল্ডারটিই নির্বাচন করুন। SONU কোনো ফোল্ডার তৈরি করবে না।");
        }
        if (requireWrite && !folder.canWrite()) {
            throw new Exception("SONU Output ফোল্ডারে লেখার অনুমতি নেই। আবার Output ফোল্ডার নির্বাচন করুন।");
        }
        return folder;
    }

    static UploadReport uploadInput(Context context, Uri treeUri, String backendUrl,
                                    String accessKey, Progress progress) throws Exception {
        DocumentFile inputFolder = validateSelectedFolder(context, treeUri, INPUT_NAME, false);
        List<DocumentFile> files = new ArrayList<>();
        UploadReport report = new UploadReport();
        collectSupportedFiles(inputFolder, files, report);
        report.found = files.size();
        final String base = backendUrl.replaceAll("/+$", "");
        SharedPreferences seen = context.getSharedPreferences("sonu_kb_import", Context.MODE_PRIVATE);

        // 1) Files imported before (same name, size and date) are skipped without being read at all.
        List<DocumentFile> pending = new ArrayList<>();
        for (DocumentFile file : files) {
            if (seen.getBoolean(recordKey(base, file), false)) report.skipped++;
            else pending.add(file);
        }

        // 2) For the rest, a SHA-256 fingerprint is checked against the server, so a book that is already saved
        //    (even from an older app version) is not uploaded or read by the server again.
        List<String> hashes = new ArrayList<>();
        List<String> hashOf = new ArrayList<>();
        for (DocumentFile file : pending) {
            String hash = null;
            try { hash = sha256(context, file); } catch (Exception ignoredError) { }
            hashOf.add(hash);
            if (hash != null) hashes.add(hash);
        }
        Set<String> known = fetchKnown(base, accessKey, hashes);

        // 3) Only genuinely new files are uploaded.
        int done = 0;
        for (int i = 0; i < pending.size(); i++) {
            DocumentFile file = pending.get(i);
            String hash = hashOf.get(i);
            done++;
            if (progress != null) progress.onProgress(done, pending.size(), file.getName());
            if (hash != null && known.contains(hash)) {
                seen.edit().putBoolean(recordKey(base, file), true).apply();
                report.skipped++;
                continue;
            }
            try {
                int code = uploadOne(context, file, backendUrl, accessKey);
                if (code == 201) report.uploaded++;
                else if (code == 200) report.duplicates++;
                else {
                    report.failed++;
                    report.errors.add(file.getName() + ": HTTP " + code);
                    continue;
                }
                seen.edit().putBoolean(recordKey(base, file), true).apply();
            } catch (Exception error) {
                report.failed++;
                if (report.errors.size() < 20) {
                    report.errors.add(file.getName() + ": " +
                            (error.getMessage() == null ? "পড়া বা আপলোড ব্যর্থ" : error.getMessage()));
                }
            }
        }
        return report;
    }

    private static String recordKey(String base, DocumentFile file) {
        return base + "|" + file.getName() + "|" + file.length() + "|" + file.lastModified();
    }

    private static String sha256(Context context, DocumentFile file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = context.getContentResolver().openInputStream(file.getUri())) {
            if (input == null) throw new Exception("ফাইল খোলা যায়নি");
            byte[] buffer = new byte[65536];
            int read;
            while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) hex.append(String.format(Locale.ROOT, "%02x", b));
        return hex.toString();
    }

    /** Asks the server which fingerprints are already saved. Any failure just means "unknown": the upload still dedups. */
    private static Set<String> fetchKnown(String base, String accessKey, List<String> hashes) {
        Set<String> known = new HashSet<>();
        for (int from = 0; from < hashes.size(); from += 100) {
            List<String> batch = hashes.subList(from, Math.min(hashes.size(), from + 100));
            HttpURLConnection connection = null;
            try {
                JSONObject body = new JSONObject();
                body.put("checksums", new JSONArray(batch));
                connection = (HttpURLConnection) new URL(base + "/api/knowledge/known").openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setDoOutput(true);
                connection.setRequestProperty("x-access-key", accessKey);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
                if (connection.getResponseCode() != 200) continue;
                try (InputStream stream = connection.getInputStream(); ByteArrayOutputStream text = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[4096];
                    int read;
                    while ((read = stream.read(buffer)) != -1) text.write(buffer, 0, read);
                    JSONArray list = new JSONObject(text.toString(StandardCharsets.UTF_8.name())).optJSONArray("known");
                    if (list != null) for (int i = 0; i < list.length(); i++) known.add(list.optString(i));
                }
            } catch (Exception ignored) {
                // offline or older server: fall back to uploading, which the server de-duplicates
            } finally {
                if (connection != null) connection.disconnect();
            }
        }
        return known;
    }

    private static void collectSupportedFiles(DocumentFile folder, List<DocumentFile> out, UploadReport report) {
        DocumentFile[] children = folder.listFiles();
        for (DocumentFile child : children) {
            String name = child.getName();
            // Android keeps deleted files as ".trashed-<time>-<name>"; hidden dot-files are never real books.
            if (name != null && (name.startsWith(".") || name.toLowerCase(Locale.ROOT).contains(".trashed-"))) {
                if (child.isFile()) report.ignored++;
                continue;
            }
            if (child.isDirectory()) collectSupportedFiles(child, out, report);
            else if (child.isFile() && isSupported(name)) out.add(child);
        }
    }

    private static boolean isSupported(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".pdf") || lower.endsWith(".docx") ||
                lower.endsWith(".txt") || lower.endsWith(".md") ||
                lower.endsWith(".html") || lower.endsWith(".htm") ||
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".png");
    }

    private static int uploadOne(Context context, DocumentFile file,
                                 String backendUrl, String accessKey) throws Exception {
        if (file.length() > MAX_FILE_BYTES) throw new Exception("২৫ MB সীমার বেশি");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream input = context.getContentResolver().openInputStream(file.getUri())) {
            if (input == null) throw new Exception("ফাইল খোলা যায়নি");
            byte[] buffer = new byte[32768];
            int read;
            while ((read = input.read(buffer)) != -1) {
                if ((long) bytes.size() + read > MAX_FILE_BYTES) throw new Exception("২৫ MB সীমার বেশি");
                bytes.write(buffer, 0, read);
            }
        }
        String name = file.getName() == null ? "document" : file.getName();
        String encodedName = URLEncoder.encode(name, StandardCharsets.UTF_8.name()).replace("+", "%20");
        String mime = file.getType();
        if (mime == null || mime.isEmpty()) mime = "application/octet-stream";
        String endpoint = backendUrl.replaceAll("/+$", "") + "/api/knowledge/files";
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(300000);
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(bytes.size());
            connection.setRequestProperty("x-access-key", accessKey);
            connection.setRequestProperty("x-file-name", encodedName);
            connection.setRequestProperty("x-file-mime", mime);
            connection.setRequestProperty("Content-Type", "application/octet-stream");
            try (OutputStream output = connection.getOutputStream()) {
                bytes.writeTo(output);
            }
            int code = connection.getResponseCode();
            if (code != 200 && code != 201) {
                InputStream errorStream = connection.getErrorStream();
                String detail = "";
                if (errorStream != null) {
                    try (InputStream stream = errorStream; ByteArrayOutputStream errorBytes = new ByteArrayOutputStream()) {
                        byte[] buffer = new byte[2048];
                        int read;
                        while ((read = stream.read(buffer)) != -1 && errorBytes.size() < 8192) errorBytes.write(buffer, 0, read);
                        detail = errorBytes.toString(StandardCharsets.UTF_8.name());
                    }
                }
                throw new Exception("HTTP " + code + (detail.isEmpty() ? "" : " — " + detail));
            }
            return code;
        } finally {
            connection.disconnect();
        }
    }
}
