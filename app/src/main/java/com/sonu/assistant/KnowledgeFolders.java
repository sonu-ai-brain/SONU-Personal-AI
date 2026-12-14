package com.sonu.assistant;

import android.content.Context;
import android.net.Uri;
import android.provider.DocumentsContract;

import androidx.documentfile.provider.DocumentFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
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
        int failed;
        final List<String> errors = new ArrayList<>();
        String summary() {
            return "মোট ফাইল: " + found + "\nনতুন সংরক্ষণ: " + uploaded +
                    "\nআগে থেকেই ছিল: " + duplicates + "\nব্যর্থ: " + failed;
        }
    }

    interface Progress {
        void onProgress(int done, int total, String fileName);
    }

    private KnowledgeFolders() { }

    static FolderPair ensureFolders(Context context, Uri treeUri) throws Exception {
        DocumentFile root = DocumentFile.fromTreeUri(context, treeUri);
        if (root == null || !root.canRead() || !root.canWrite()) {
            throw new Exception("নির্বাচিত ফোল্ডারে পড়া ও লেখার অনুমতি নেই। Documents ফোল্ডার নির্বাচন করুন।");
        }
        DocumentFile input = findOrCreateDirectory(root, INPUT_NAME);
        DocumentFile output = findOrCreateDirectory(root, OUTPUT_NAME);
        if (input == null || output == null) {
            throw new Exception("SONU Input / SONU Output ফোল্ডার তৈরি করা যায়নি। অন্য Documents ফোল্ডার নির্বাচন করুন।");
        }
        return new FolderPair(input, output);
    }

    private static DocumentFile findOrCreateDirectory(DocumentFile parent, String name) {
        DocumentFile existing = parent.findFile(name);
        if (existing != null) return existing.isDirectory() ? existing : null;
        return parent.createDirectory(name);
    }

    static UploadReport uploadInput(Context context, Uri treeUri, String backendUrl,
                                    String accessKey, Progress progress) throws Exception {
        FolderPair folders = ensureFolders(context, treeUri);
        List<DocumentFile> files = new ArrayList<>();
        collectSupportedFiles(folders.input, files);
        UploadReport report = new UploadReport();
        report.found = files.size();
        int done = 0;
        for (DocumentFile file : files) {
            done++;
            if (progress != null) progress.onProgress(done, files.size(), file.getName());
            try {
                int code = uploadOne(context, file, backendUrl, accessKey);
                if (code == 201) report.uploaded++;
                else if (code == 200) report.duplicates++;
                else {
                    report.failed++;
                    report.errors.add(file.getName() + ": HTTP " + code);
                }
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

    private static void collectSupportedFiles(DocumentFile folder, List<DocumentFile> out) {
        DocumentFile[] children = folder.listFiles();
        for (DocumentFile child : children) {
            if (child.isDirectory()) collectSupportedFiles(child, out);
            else if (child.isFile() && isSupported(child.getName())) out.add(child);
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
            connection.setReadTimeout(120000);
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
