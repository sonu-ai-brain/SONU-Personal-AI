package com.sonu.assistant;

import android.content.Context;
import android.net.Uri;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import androidx.documentfile.provider.DocumentFile;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

final class StudyMaterialExporter {
    private StudyMaterialExporter() {}

    static String export(Context context, Uri treeUri, String title, String content, String format) throws Exception {
        DocumentFile root = DocumentFile.fromTreeUri(context, treeUri);
        if (root == null || !root.canWrite()) throw new Exception("SONU Output ফোল্ডারে লেখার অনুমতি নেই।");
        DocumentFile folder = root.findFile(KnowledgeFolders.OUTPUT_NAME);
        if (folder == null) folder = root.createDirectory(KnowledgeFolders.OUTPUT_NAME);
        if (folder == null || !folder.isDirectory()) throw new Exception("SONU Output ফোল্ডার পাওয়া যায়নি।");
        String name = safeName(title);
        String ext = format.toLowerCase(Locale.ROOT);
        String mime = ("txt".equals(ext) || "tex".equals(ext)) ? "text/plain" :
                "pdf".equals(ext) ? "application/pdf" :
                "docx".equals(ext) ? "application/vnd.openxmlformats-officedocument.wordprocessingml.document" :
                "png".equals(ext) ? "image/png" : "image/jpeg";
        String outputName = name;
        int copy = 2;
        while (folder.findFile(outputName + "." + ext) != null) {
            outputName = name + " (" + copy++ + ")";
        }
        DocumentFile file = folder.createFile(mime, outputName + "." + ext);
        if (file == null) throw new Exception("ফাইল তৈরি করা যায়নি।");
        try (OutputStream out = context.getContentResolver().openOutputStream(file.getUri(), "w")) {
            if (out == null) throw new Exception("Output stream খোলা যায়নি।");
            switch (ext) {
                case "txt": case "tex": out.write(content.getBytes(StandardCharsets.UTF_8)); break;
                case "docx": writeDocx(out, name, content); break;
                case "pdf": writePdf(out, name, content); break;
                case "png": case "jpg": case "jpeg": writeImage(out, name, content, "png".equals(ext)); break;
                default: throw new Exception("সমর্থিত ফরম্যাট: PDF, DOCX, TXT, TEX, JPG, PNG।");
            }
            out.flush();
        } catch (Exception error) {
            file.delete();
            throw error;
        }
        if (!file.exists() || file.length() <= 0) {
            file.delete();
            throw new Exception("ফাইল সংরক্ষণ যাচাই করা যায়নি।");
        }
        return file.getName() + " (" + file.length() + " bytes)";
    }

    private static String safeName(String title) {
        String name = String.valueOf(title == null ? "SONU Study Material" : title)
                .replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_").trim();
        if (name.isEmpty()) name = "SONU Study Material";
        return name.substring(0, Math.min(90, name.length()));
    }

    private static void writePdf(OutputStream out, String title, String content) throws Exception {
        PdfDocument pdf = new PdfDocument();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(android.graphics.Color.BLACK);
        paint.setTextSize(12);
        paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        PdfDocument.Page page = null;
        int y = 48, pageNo = 1;
        try {
            String all = title + "\n\n" + String.valueOf(content).replace("\r", "");
            for (String paragraph : all.split("\n", -1)) {
                String rest = paragraph.isEmpty() ? " " : paragraph;
                while (!rest.isEmpty()) {
                    if (page == null || y > 790) {
                        if (page != null) pdf.finishPage(page);
                        page = pdf.startPage(new PdfDocument.PageInfo.Builder(595, 842, pageNo++).create());
                        y = 48;
                    }
                    int cut = Math.min(85, rest.length());
                    if (cut < rest.length()) {
                        int space = rest.lastIndexOf(' ', cut);
                        if (space > 10) cut = space;
                    }
                    page.getCanvas().drawText(rest.substring(0, cut), 42, y, paint);
                    y += 19;
                    rest = rest.substring(cut).trim();
                }
                y += 7;
            }
            if (page != null) pdf.finishPage(page);
            pdf.writeTo(out);
        } finally { pdf.close(); }
    }

    private static void writeImage(OutputStream out, String title, String content, boolean png) throws Exception {
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(1200, 1600, android.graphics.Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(android.graphics.Color.WHITE);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(android.graphics.Color.BLACK);
            paint.setTextSize(30);
            canvas.drawText(title, 50, 70, paint);
            paint.setTextSize(22);
            int y = 125;
            StringBuilder line = new StringBuilder();
            for (String word : String.valueOf(content).replace("\r", "").split("\\s+")) {
                String next = line.length() == 0 ? word : line + " " + word;
                if (paint.measureText(next) > 1100 && line.length() > 0) {
                    if (y > 1530) break;
                    canvas.drawText(line.toString(), 50, y, paint);
                    y += 34;
                    line.setLength(0);
                }
                if (line.length() > 0) line.append(' ');
                line.append(word);
            }
            if (line.length() > 0 && y <= 1530) canvas.drawText(line.toString(), 50, y, paint);
            bitmap.compress(png ? android.graphics.Bitmap.CompressFormat.PNG : android.graphics.Bitmap.CompressFormat.JPEG, 92, out);
        } finally { bitmap.recycle(); }
    }

    private static void writeDocx(OutputStream out, String title, String content) throws Exception {
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            add(zip, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>");
            add(zip, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/></Relationships>");
            StringBuilder body = new StringBuilder(paragraph(title, true));
            for (String line : String.valueOf(content).replace("\r", "").split("\n", -1)) body.append(paragraph(line, false));
            add(zip, "word/document.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>" + body + "<w:sectPr/></w:body></w:document>");
        }
    }

    private static String paragraph(String value, boolean bold) {
        String escaped = String.valueOf(value).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
        return "<w:p><w:r>" + (bold ? "<w:rPr><w:b/></w:rPr>" : "") + "<w:t xml:space=\"preserve\">" + escaped + "</w:t></w:r></w:p>";
    }
    private static void add(ZipOutputStream zip, String name, String value) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(value.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
