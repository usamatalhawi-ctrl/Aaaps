package com.example.documentrenewal;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;

import java.io.IOException;
import java.io.OutputStream;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

final class PdfReport {
    private static final int PAGE_WIDTH = 595;
    private static final int PAGE_HEIGHT = 842;
    private static final float RIGHT = 555;
    private static final float LINE_HEIGHT = 30;

    private PdfReport() {
    }

    static void write(OutputStream output, ArrayList<RenewalDocument> documents, long todayMillis)
            throws IOException {
        PdfDocument pdf = new PdfDocument();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(15);
        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setColor(0xff252b3d);
        paint.setTextLocale(new Locale("ar"));

        ArrayList<String> lines = makeLines(documents, todayMillis);
        int pageNumber = 1;
        PdfDocument.Page page = pdf.startPage(
                new PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create());
        Canvas canvas = page.getCanvas();
        paint.setTextSize(20);
        paint.setFakeBoldText(true);
        canvas.drawText("تقرير تجديد المستندات", RIGHT, 48, paint);
        paint.setTextSize(11);
        paint.setFakeBoldText(false);
        canvas.drawText("تاريخ إنشاء التقرير: " + formatDate(System.currentTimeMillis()),
                RIGHT, 70, paint);

        float y = 110;
        paint.setTextSize(15);
        for (String line : lines) {
            if (y > PAGE_HEIGHT - 45) {
                pdf.finishPage(page);
                pageNumber++;
                page = pdf.startPage(
                        new PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create());
                canvas = page.getCanvas();
                y = 50;
            }
            canvas.drawText(line, RIGHT, y, paint);
            y += LINE_HEIGHT;
        }
        pdf.finishPage(page);
        try {
            pdf.writeTo(output);
        } finally {
            pdf.close();
        }
    }

    private static ArrayList<String> makeLines(ArrayList<RenewalDocument> documents,
                                                long todayMillis) {
        ArrayList<String> lines = new ArrayList<>();
        if (documents.isEmpty()) {
            lines.add("لا توجد سجلات.");
            return lines;
        }
        for (RenewalDocument document : documents) {
            long days = dayNumber(document.expiryMillis) - dayNumber(todayMillis);
            lines.add("المستند: " + document.name);
            lines.add("تاريخ الإصدار: " + formatDate(document.issueMillis));
            lines.add("تاريخ الانتهاء: " + formatDate(document.expiryMillis));
            lines.add(days < 0 ? "الحالة: منتهي منذ " + Math.abs(days) + " يوم"
                    : "المتبقي للتجديد: " + days + " يوم");
            lines.add("تاريخ تسجيله: " + formatDate(document.createdAtMillis));
            if (!document.pdfFileName.isEmpty()) {
                lines.add("مرفق PDF: نعم");
            }
            for (RenewalRecord record : document.history) {
                lines.add("تعديل بتاريخ " + formatDate(record.changedAtMillis)
                        + " — الإصدار: " + formatDate(record.previousIssueMillis)
                        + " ← " + formatDate(record.newIssueMillis));
                lines.add("الانتهاء: " + formatDate(record.previousExpiryMillis)
                        + " ← " + formatDate(record.newExpiryMillis));
            }
            lines.add("");
        }
        return lines;
    }

    private static long dayNumber(long millis) {
        java.util.Calendar local = java.util.Calendar.getInstance();
        local.setTimeInMillis(millis);
        java.util.Calendar utc = java.util.Calendar.getInstance(
                java.util.TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(local.get(java.util.Calendar.YEAR), local.get(java.util.Calendar.MONTH),
                local.get(java.util.Calendar.DAY_OF_MONTH));
        return Math.floorDiv(utc.getTimeInMillis(), 86_400_000L);
    }

    private static String formatDate(long millis) {
        return DateFormat.getDateInstance(DateFormat.MEDIUM, new Locale("ar"))
                .format(new Date(millis));
    }
}
