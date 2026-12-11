package com.example.documentrenewal;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

final class DocumentBackup {
    private static final String DATA_FILE = "backup.json";
    private static final int MAX_BACKUP_BYTES = 100 * 1024 * 1024;
    private static final int MAX_JSON_BYTES = 10 * 1024 * 1024;

    private DocumentBackup() {
    }

    static void write(Context context, OutputStream output,
                      ArrayList<RenewalDocument> documents) throws IOException, JSONException {
        ZipOutputStream zip = new ZipOutputStream(output);
        JSONObject root = new JSONObject();
        root.put("formatVersion", 1);
        JSONArray items = new JSONArray();
        for (RenewalDocument document : documents) {
            items.put(document.toJson());
        }
        root.put("items", items);
        writeEntry(zip, DATA_FILE, root.toString().getBytes(StandardCharsets.UTF_8));

        File directory = documentsDirectory(context);
        byte[] buffer = new byte[8192];
        for (RenewalDocument document : documents) {
            if (document.pdfFileName.isEmpty()) {
                continue;
            }
            File pdf = safePdfFile(directory, document.pdfFileName);
            if (!pdf.isFile()) {
                throw new IOException("ملف PDF غير موجود: " + document.name);
            }
            zip.putNextEntry(new ZipEntry("pdf/" + document.pdfFileName));
            try (InputStream input = new FileInputStream(pdf)) {
                int count;
                while ((count = input.read(buffer)) != -1) {
                    zip.write(buffer, 0, count);
                }
            }
            zip.closeEntry();
        }
        zip.finish();
        zip.flush();
    }

    static ArrayList<RenewalDocument> read(Context context, InputStream input)
            throws IOException, JSONException {
        ZipInputStream zip = new ZipInputStream(input);
        byte[] jsonBytes = null;
        Map<String, byte[]> pdfs = new HashMap<>();
        int totalBytes = 0;
        ZipEntry entry;
        while ((entry = zip.getNextEntry()) != null) {
            if (entry.isDirectory()) {
                zip.closeEntry();
                continue;
            }
            String name = entry.getName();
            int limit;
            if (DATA_FILE.equals(name)) {
                limit = MAX_JSON_BYTES;
            } else if (name.startsWith("pdf/") && isSafePdfName(name.substring(4))) {
                limit = MAX_BACKUP_BYTES;
            } else {
                zip.closeEntry();
                continue;
            }
            byte[] content = readLimited(zip, limit);
            totalBytes += content.length;
            if (totalBytes > MAX_BACKUP_BYTES) {
                throw new IOException("حجم النسخة الاحتياطية أكبر من المسموح");
            }
            if (DATA_FILE.equals(name)) {
                jsonBytes = content;
            } else {
                pdfs.put(name.substring(4), content);
            }
            zip.closeEntry();
        }
        zip.close();
        if (jsonBytes == null) {
            throw new IOException("ملف النسخة الاحتياطية غير صالح");
        }

        JSONObject root = new JSONObject(new String(jsonBytes, StandardCharsets.UTF_8));
        JSONArray items = root.getJSONArray("items");
        ArrayList<RenewalDocument> restored = new ArrayList<>();
        Set<Long> ids = new HashSet<>();
        for (int i = 0; i < items.length(); i++) {
            RenewalDocument document = RenewalDocument.fromJson(items.getJSONObject(i));
            if (document.name.trim().isEmpty() || document.expiryMillis <= 0
                    || document.issueMillis <= 0 || !ids.add(document.id)) {
                throw new IOException("بيانات مستند غير صالحة في النسخة الاحتياطية");
            }
            if (!document.pdfFileName.isEmpty()
                    && !pdfs.containsKey(document.pdfFileName)) {
                throw new IOException("ملف PDF مفقود للمستند: " + document.name);
            }
            restored.add(document);
        }

        File directory = documentsDirectory(context);
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("تعذر إنشاء مجلد المستندات");
        }
        for (RenewalDocument document : restored) {
            if (document.pdfFileName.isEmpty()) {
                continue;
            }
            String restoredName = document.id + "_restored.pdf";
            File target = safePdfFile(directory, restoredName);
            try (OutputStream output = new java.io.FileOutputStream(target)) {
                output.write(pdfs.get(document.pdfFileName));
            }
            document.pdfFileName = restoredName;
        }
        return restored;
    }

    static File documentsDirectory(Context context) {
        return new File(context.getFilesDir(), "documents");
    }

    static File safePdfFile(File directory, String fileName) throws IOException {
        if (!isSafePdfName(fileName)) {
            throw new IOException("اسم ملف PDF غير صالح");
        }
        File file = new File(directory, fileName);
        if (!file.getCanonicalFile().getParentFile().equals(directory.getCanonicalFile())) {
            throw new IOException("مسار ملف PDF غير صالح");
        }
        return file;
    }

    private static boolean isSafePdfName(String name) {
        return name.matches("[A-Za-z0-9_-]+\\.pdf");
    }

    private static byte[] readLimited(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            total += count;
            if (total > limit) {
                throw new IOException("أحد ملفات النسخة الاحتياطية أكبر من المسموح");
            }
            output.write(buffer, 0, count);
        }
        return output.toByteArray();
    }

    private static void writeEntry(ZipOutputStream zip, String name, byte[] bytes)
            throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(bytes);
        zip.closeEntry();
    }
}
