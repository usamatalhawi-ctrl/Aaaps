package com.example.documentrenewal;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;

import com.googlecode.tesseract.android.TessBaseAPI;

import org.apache.pdfbox.android.PDFBoxResourceLoader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PdfDateExtractor {
    private static final Pattern DATE_PATTERN = Pattern.compile(
            "(?<![0-9])([0-9]{1,4})[./-]([0-9]{1,2})[./-]([0-9]{2,4})(?![0-9])");

    private PdfDateExtractor() {
    }

    static Suggestions extract(Context context, File file) throws IOException {
        PDFBoxResourceLoader.init(context.getApplicationContext());
        Suggestions embeddedTextDates;
        try (PDDocument document = PDDocument.load(file)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            embeddedTextDates = fromText(stripper.getText(document));
        }
        if (embeddedTextDates.issueMillis != null && embeddedTextDates.expiryMillis != null) {
            return embeddedTextDates;
        }
        Suggestions ocrDates = fromText(readWithOcr(context, file));
        return new Suggestions(
                embeddedTextDates.issueMillis != null
                        ? embeddedTextDates.issueMillis : ocrDates.issueMillis,
                embeddedTextDates.expiryMillis != null
                        ? embeddedTextDates.expiryMillis : ocrDates.expiryMillis);
    }

    private static String readWithOcr(Context context, File file) throws IOException {
        File dataDirectory = new File(context.getFilesDir(), "tesseract");
        File tessdataDirectory = new File(dataDirectory, "tessdata");
        if (!tessdataDirectory.exists() && !tessdataDirectory.mkdirs()) {
            throw new IOException("تعذر تجهيز بيانات قراءة المستندات");
        }
        File model = new File(tessdataDirectory, "ara.traineddata");
        if (!model.isFile() || model.length() < 100_000) {
            try (InputStream input = context.getAssets().open("tessdata/ara.traineddata");
                 FileOutputStream output = new FileOutputStream(model)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                }
            }
        }

        TessBaseAPI tess = new TessBaseAPI();
        if (!tess.init(dataDirectory.getAbsolutePath(), "ara")) {
            tess.recycle();
            throw new IOException("تعذر تشغيل قارئ النص العربي");
        }
        StringBuilder text = new StringBuilder();
        try (ParcelFileDescriptor descriptor =
                     ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer renderer = new PdfRenderer(descriptor)) {
            int pageCount = Math.min(renderer.getPageCount(), 6);
            for (int i = 0; i < pageCount; i++) {
                try (PdfRenderer.Page page = renderer.openPage(i)) {
                    float scale = Math.min(2.0f,
                            1800.0f / Math.max(page.getWidth(), page.getHeight()));
                    int width = Math.max(1, (int) (page.getWidth() * scale));
                    int height = Math.max(1, (int) (page.getHeight() * scale));
                    Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                    Matrix matrix = new Matrix();
                    matrix.setScale(scale, scale);
                    page.render(bitmap, new Rect(0, 0, width, height), matrix,
                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    tess.setImage(bitmap);
                    String pageText = tess.getUTF8Text();
                    if (pageText != null) {
                        text.append(pageText).append('\n');
                    }
                    bitmap.recycle();
                }
            }
        } finally {
            tess.recycle();
        }
        return text.toString();
    }

    static Suggestions fromText(String source) {
        String text = normalizeDigits(source);
        String normalized = normalizeArabic(text);
        Matcher matcher = DATE_PATTERN.matcher(text);
        ArrayList<Candidate> candidates = new ArrayList<>();
        while (matcher.find()) {
            Long date = parseDate(matcher.group(1), matcher.group(2), matcher.group(3));
            if (date != null) {
                candidates.add(new Candidate(matcher.start(), matcher.end(), date));
            }
        }
        if (candidates.isEmpty()) {
            return new Suggestions(null, null);
        }

        Long issueDate = null;
        Long expiryDate = null;
        ArrayList<Long> unlabelled = new ArrayList<>();
        for (Candidate candidate : candidates) {
            int start = Math.max(0, candidate.start - 75);
            int end = Math.min(normalized.length(), candidate.end + 45);
            String context = normalized.substring(start, end);
            boolean issue = containsAny(context,
                    "تاريخ الاصدار", "تاريخ اصدار", "اصدار", "issued on",
                    "date of issue", "issue date");
            boolean expiry = containsAny(context,
                    "تاريخ الانتهاء", "تاريخ انتهاء", "صالحة حتى", "صالح حتى",
                    "صالحة لغاية", "valid until", "valid to", "expiration",
                    "expiry", "expires");
            if (issue && !expiry && issueDate == null) {
                issueDate = candidate.millis;
            } else if (expiry && !issue && expiryDate == null) {
                expiryDate = candidate.millis;
            } else {
                unlabelled.add(candidate.millis);
            }
        }

        if (!unlabelled.isEmpty()) {
            if (issueDate == null && (unlabelled.size() > 1 || expiryDate == null)) {
                issueDate = unlabelled.get(0);
            }
            if (expiryDate == null && unlabelled.size() > 1) {
                expiryDate = unlabelled.get(unlabelled.size() - 1);
            }
        }
        if (issueDate != null && expiryDate != null
                && dayNumber(expiryDate) <= dayNumber(issueDate)) {
            if (unlabelled.size() > 1) {
                issueDate = unlabelled.get(0);
                expiryDate = unlabelled.get(unlabelled.size() - 1);
            } else {
                issueDate = null;
                expiryDate = null;
            }
        }
        return new Suggestions(issueDate, expiryDate);
    }

    private static Long parseDate(String first, String second, String third) {
        int a = Integer.parseInt(first);
        int b = Integer.parseInt(second);
        int c = Integer.parseInt(third);
        int year;
        int month;
        int day;
        if (first.length() == 4 || a > 31) {
            year = a;
            month = b;
            day = c;
        } else {
            day = a;
            month = b;
            year = c;
        }
        if (year < 100) {
            year += year < 50 ? 2000 : 1900;
        }
        if (year < 1900 || year > 2200 || month < 1 || month > 12 || day < 1 || day > 31) {
            return null;
        }
        Calendar calendar = Calendar.getInstance(TimeZone.getDefault(), Locale.ROOT);
        calendar.clear();
        calendar.setLenient(false);
        calendar.set(year, month - 1, day, 23, 59, 59);
        calendar.set(Calendar.MILLISECOND, 999);
        try {
            return calendar.getTimeInMillis();
        } catch (IllegalArgumentException invalidDate) {
            return null;
        }
    }

    private static String normalizeDigits(String input) {
        StringBuilder normalized = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char character = input.charAt(i);
            int digit = Character.digit(character, 10);
            normalized.append(digit >= 0 ? (char) ('0' + digit) : character);
        }
        return normalized.toString();
    }

    private static String normalizeArabic(String input) {
        return input.toLowerCase(Locale.ROOT)
                .replace('أ', 'ا')
                .replace('إ', 'ا')
                .replace('آ', 'ا')
                .replace('ى', 'ي');
    }

    private static boolean containsAny(String text, String... fragments) {
        for (String fragment : fragments) {
            if (text.contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    private static long dayNumber(long millis) {
        Calendar local = Calendar.getInstance();
        local.setTimeInMillis(millis);
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
        return Math.floorDiv(utc.getTimeInMillis(), 86_400_000L);
    }

    static final class Suggestions {
        final Long issueMillis;
        final Long expiryMillis;

        Suggestions(Long issueMillis, Long expiryMillis) {
            this.issueMillis = issueMillis;
            this.expiryMillis = expiryMillis;
        }

        boolean hasDates() {
            return issueMillis != null || expiryMillis != null;
        }
    }

    private static final class Candidate {
        final int start;
        final int end;
        final long millis;

        Candidate(int start, int end, long millis) {
            this.start = start;
            this.end = end;
            this.millis = millis;
        }
    }
}
