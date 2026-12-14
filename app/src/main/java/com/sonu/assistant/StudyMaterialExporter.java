package com.sonu.assistant;

import android.content.Context;
import android.net.Uri;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.TextPaint;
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
        while (folder.findFile(outputName + "." + ext) != null) outputName = name + " (" + copy++ + ")";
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
        String name = String.valueOf(title == null ? "SONU Document" : title)
                .replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_").trim();
        if (name.isEmpty()) name = "SONU Document";
        return name.substring(0, Math.min(90, name.length()));
    }

    private static String cleanInline(String value) {
        return value.replaceAll("\\*\\*(.+?)\\*\\*", "$1")
                .replaceAll("__(.+?)__", "$1").replaceAll("`", "");
    }

    private static String[] classify(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty() || s.matches("[-*_]{3,}")) return new String[]{"blank", ""};
        if (s.startsWith("### ")) return new String[]{"h2", cleanInline(s.substring(4))};
        if (s.startsWith("## ")) return new String[]{"h1", cleanInline(s.substring(3))};
        if (s.startsWith("# ")) return new String[]{"h1", cleanInline(s.substring(2))};
        if (s.startsWith(">")) return new String[]{"quote", cleanInline(s.replaceFirst("^>\\s?", ""))};
        if (s.matches("^[-*+]\\s+.*")) return new String[]{"bullet", cleanInline(s.replaceFirst("^[-*+]\\s+", ""))};
        if (s.matches("^\\d+[.)]\\s+.*")) return new String[]{"number", cleanInline(s)};
        return new String[]{"normal", cleanInline(s)};
    }

    private static void writePdf(OutputStream out, String title, String content) throws Exception {
        PdfDocument pdf = new PdfDocument();
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(android.graphics.Color.BLACK);
        PdfDocument.Page page = null;
        int y = 54, pageNo = 1;
        try {
            String all = title + "\n\n" + String.valueOf(content).replace("\r", "");
            for (String raw : all.split("\n", -1)) {
                String[] item = classify(raw);
                String kind = item[0], text = item[1];
                if ("blank".equals(kind)) { y += 10; continue; }
                float size = "h1".equals(kind) ? 19f : "h2".equals(kind) ? 15f : "quote".equals(kind) ? 11f : 12f;
                boolean bold = "h1".equals(kind) || "h2".equals(kind) || raw.equals(title);
                paint.setTextSize(size);
                paint.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
                int left = "bullet".equals(kind) || "number".equals(kind) ? 62 : "quote".equals(kind) ? 58 : 42;
                String display = "bullet".equals(kind) ? "•  " + text : text;
                if ("quote".equals(kind)) display = "“" + text + "”";
                int available = 595 - left - 42;
                int start = 0;
                do {
                    if (page == null || y > 790) {
                        if (page != null) pdf.finishPage(page);
                        page = pdf.startPage(new PdfDocument.PageInfo.Builder(595, 842, pageNo++).create());
                        y = 54;
                    }
                    int count = paint.breakText(display, start, display.length(), true, available, null);
                    if (count <= 0) count = Math.min(1, display.length() - start);
                    int end = start + count;
                    if (end < display.length()) {
                        int space = display.lastIndexOf(' ', end);
                        if (space > start) end = space;
                    }
                    page.getCanvas().drawText(display.substring(start, end).trim(), left, y, paint);
                    y += "h1".equals(kind) ? 29 : "h2".equals(kind) ? 24 : 20;
                    start = end;
                    while (start < display.length() && display.charAt(start) == ' ') start++;
                    if (start < display.length() && ("bullet".equals(kind) || "number".equals(kind))) left = 78;
                } while (start < display.length());
                y += "h1".equals(kind) || "h2".equals(kind) ? 5 : 2;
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
            paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            canvas.drawText(title, 50, 70, paint);
            paint.setTextSize(22);
            paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            int y = 125;
            StringBuilder line = new StringBuilder();
            for (String word : cleanInline(String.valueOf(content)).replace("\r", "").split("\\s+")) {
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
            add(zip, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/><Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/></Types>");
            add(zip, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/></Relationships>");
            add(zip, "word/_rels/document.xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rIdStyles\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>");
            StringBuilder body = new StringBuilder();
            body.append(docxParagraph(title, "Title", true));
            for (String raw : String.valueOf(content).replace("\r", "").split("\n", -1)) {
                String[] item = classify(raw);
                String kind = item[0], value = item[1];
                if ("blank".equals(kind)) { body.append("<w:p><w:pPr><w:spacing w:after=\"100\"/></w:pPr></w:p>"); continue; }
                String style = "h1".equals(kind) ? "Heading1" : "h2".equals(kind) ? "Heading2" : "quote".equals(kind) ? "Quote" : "Normal";
                if ("bullet".equals(kind)) value = "•  " + value;
                body.append(docxParagraph(value, style, false));
            }
            body.append("<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\" w:header=\"567\" w:footer=\"567\" w:gutter=\"0\"/></w:sectPr>");
            add(zip, "word/document.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>" + body + "</w:body></w:document>");
            add(zip, "word/styles.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii=\"Noto Sans\" w:hAnsi=\"Noto Sans\" w:eastAsia=\"Noto Sans Bengali\" w:cs=\"Noto Sans Bengali\"/><w:sz w:val=\"22\"/><w:lang w:val=\"bn-IN\"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after=\"140\" w:line=\"300\" w:lineRule=\"auto\"/></w:pPr></w:pPrDefault></w:docDefaults><w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/></w:style><w:style w:type=\"paragraph\" w:styleId=\"Title\"><w:name w:val=\"Title\"/><w:pPr><w:jc w:val=\"center\"/><w:spacing w:after=\"360\"/></w:pPr><w:rPr><w:b/><w:sz w:val=\"36\"/></w:rPr></w:style><w:style w:type=\"paragraph\" w:styleId=\"Heading1\"><w:name w:val=\"heading 1\"/><w:keepNext/><w:pPr><w:spacing w:before=\"260\" w:after=\"120\"/><w:outlineLvl w:val=\"0\"/></w:pPr><w:rPr><w:b/><w:sz w:val=\"30\"/><w:color w:val=\"1F4E79\"/></w:rPr></w:style><w:style w:type=\"paragraph\" w:styleId=\"Heading2\"><w:name w:val=\"heading 2\"/><w:keepNext/><w:pPr><w:spacing w:before=\"180\" w:after=\"80\"/><w:outlineLvl w:val=\"1\"/></w:pPr><w:rPr><w:b/><w:sz w:val=\"26\"/></w:rPr></w:style><w:style w:type=\"paragraph\" w:styleId=\"Quote\"><w:name w:val=\"Quote\"/><w:pPr><w:ind w:left=\"360\"/><w:spacing w:after=\"160\"/></w:pPr><w:rPr><w:i/><w:color w:val=\"666666\"/></w:rPr></w:style></w:styles>");
        }
    }

    private static String docxParagraph(String value, String style, boolean bold) {
        StringBuilder runs = new StringBuilder();
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\*\\*(.+?)\\*\\*").matcher(value == null ? "" : value);
        int at = 0;
        while (matcher.find()) {
            if (matcher.start() > at) runs.append(run(value.substring(at, matcher.start()), bold));
            runs.append(run(matcher.group(1), true));
            at = matcher.end();
        }
        if (at < value.length()) runs.append(run(value.substring(at), bold));
        if (runs.length() == 0) runs.append(run("", bold));
        return "<w:p><w:pPr><w:pStyle w:val=\"" + style + "\"/></w:pPr>" + runs + "</w:p>";
    }

    private static String run(String value, boolean bold) {
        String escaped = String.valueOf(value).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
        return "<w:r>" + (bold ? "<w:rPr><w:b/></w:rPr>" : "") + "<w:t xml:space=\"preserve\">" + escaped + "</w:t></w:r>";
    }

    private static void add(ZipOutputStream zip, String name, String value) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(value.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}