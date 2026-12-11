package com.example.documentrenewal;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
    private static final String PREFS = "documents";
    private static final String KEY_ITEMS = "items";
    private static final int REQUEST_NOTIFICATIONS = 24;
    private static final int REQUEST_PDF = 31;
    private static final int REQUEST_BACKUP = 32;
    private static final int REQUEST_RESTORE = 33;
    private static final int REQUEST_REPORT = 34;
    private static final int COLOR_PRIMARY = Color.rgb(82, 71, 190);
    private static final int COLOR_TEXT = Color.rgb(37, 43, 61);
    private static final int COLOR_MUTED = Color.rgb(112, 119, 137);
    private static final int COLOR_BACKGROUND = Color.rgb(246, 247, 251);
    private static final String TAG = "DocumentRenewal";

    private final ArrayList<RenewalDocument> documents = new ArrayList<>();
    private boolean showingHistory;
    private LinearLayout pageContent;
    private DocumentDialogState activeDialogState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(COLOR_BACKGROUND);
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        loadDocuments();
        createNotificationChannel();
        render();
        new Handler(Looper.getMainLooper()).postDelayed(this::showExpiryAlert, 600);
    }

    private void render() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BACKGROUND);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(18), dp(20), dp(14));
        header.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout titleBlock = new LinearLayout(this);
        titleBlock.setOrientation(LinearLayout.VERTICAL);
        titleBlock.addView(text("تجديد مستنداتي", 23, COLOR_TEXT, true));
        titleBlock.addView(text("تابع مواعيد انتهاء مستنداتك", 14, COLOR_MUTED, false));
        header.addView(titleBlock, new LinearLayout.LayoutParams(0, -2, 1));

        Button add = button("+ إضافة", COLOR_PRIMARY, Color.WHITE);
        add.setOnClickListener(v -> showDocumentDialog(null));
        header.addView(add);
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        pageContent = new LinearLayout(this);
        pageContent.setOrientation(LinearLayout.VERTICAL);
        pageContent.setPadding(dp(18), dp(8), dp(18), dp(24));
        scroll.addView(pageContent);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout navigation = new LinearLayout(this);
        navigation.setOrientation(LinearLayout.HORIZONTAL);
        navigation.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        navigation.setBackgroundColor(Color.WHITE);
        navigation.setPadding(dp(12), dp(8), dp(12), dp(8));
        navigation.addView(navButton("مستنداتي", !showingHistory, () -> {
            showingHistory = false;
            render();
        }), new LinearLayout.LayoutParams(0, dp(52), 1));
        navigation.addView(navButton("السجل", showingHistory, () -> {
            showingHistory = true;
            render();
        }), new LinearLayout.LayoutParams(0, dp(52), 1));
        root.addView(navigation);

        setContentView(root);
        if (showingHistory) {
            renderHistory();
        } else {
            renderDocuments();
        }
    }

    private void renderDocuments() {
        pageContent.addView(text("المستندات القادمة", 18, COLOR_TEXT, true), bottomMargin(8));
        addToolsRow();
        long today = dayNumber(System.currentTimeMillis());
        ArrayList<RenewalDocument> upcoming = new ArrayList<>();
        for (RenewalDocument document : documents) {
            if (dayNumber(document.expiryMillis) >= today) {
                upcoming.add(document);
            }
        }
        Collections.sort(upcoming, Comparator.comparingLong(d -> d.expiryMillis));
        if (upcoming.isEmpty()) {
            pageContent.addView(emptyState(
                    "ما عندك مستندات قادمة",
                    "أضف مستندًا وحدد تاريخي الإصدار والانتهاء."));
            return;
        }
        for (RenewalDocument document : upcoming) {
            pageContent.addView(documentCard(document), bottomMargin(12));
        }
    }

    private void renderHistory() {
        pageContent.addView(text("السجل", 18, COLOR_TEXT, true), bottomMargin(8));
        addToolsRow();
        boolean hasEntries = false;
        long today = dayNumber(System.currentTimeMillis());
        for (RenewalDocument document : documents) {
            if (dayNumber(document.expiryMillis) < today) {
                hasEntries = true;
                pageContent.addView(documentCard(document), bottomMargin(12));
            }
            for (RenewalRecord record : document.history) {
                hasEntries = true;
                pageContent.addView(renewalCard(document, record), bottomMargin(12));
            }
        }
        if (!hasEntries) {
            pageContent.addView(emptyState(
                    "السجل فارغ حاليًا",
                    "ستظهر هنا المستندات المنتهية وعمليات تعديل التواريخ."));
        }
    }

    private void addToolsRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Button backup = button("نسخ", Color.rgb(239, 239, 249), COLOR_PRIMARY);
        backup.setOnClickListener(v -> requestBackup());
        Button restore = button("استعادة", Color.rgb(239, 239, 249), COLOR_PRIMARY);
        restore.setOnClickListener(v -> requestRestore());
        Button report = button("تقرير PDF", Color.rgb(239, 239, 249), COLOR_PRIMARY);
        report.setOnClickListener(v -> requestReport());
        row.addView(backup, new LinearLayout.LayoutParams(0, dp(44), 1));
        LinearLayout.LayoutParams middle = new LinearLayout.LayoutParams(0, dp(44), 1);
        middle.setMargins(dp(6), 0, dp(6), 0);
        row.addView(restore, middle);
        row.addView(report, new LinearLayout.LayoutParams(0, dp(44), 1));
        pageContent.addView(row, bottomMargin(14));
    }

    private View documentCard(RenewalDocument document) {
        LinearLayout card = card();
        long days = dayNumber(document.expiryMillis) - dayNumber(System.currentTimeMillis());
        card.addView(text(document.name, 17, COLOR_TEXT, true));
        card.addView(text("تاريخ الإصدار: " + formatDate(document.issueMillis),
                14, COLOR_MUTED, false), topMargin(6));
        card.addView(text("تاريخ الانتهاء: " + formatDate(document.expiryMillis),
                14, COLOR_MUTED, false), topMargin(3));
        String status = days < 0
                ? "منتهي منذ " + Math.abs(days) + " يوم"
                : days == 0 ? "ينتهي اليوم" : "متبقي " + days + " يوم للتجديد";
        int statusColor = days < 0 || days < 30
                ? Color.rgb(181, 74, 54) : COLOR_PRIMARY;
        card.addView(text(status, 14, statusColor, true), topMargin(8));

        Button pdf = button(document.pdfFileName.isEmpty() ? "رفع ملف PDF" : "فتح ملف PDF",
                Color.rgb(239, 239, 249), COLOR_PRIMARY);
        pdf.setOnClickListener(v -> {
            if (document.pdfFileName.isEmpty()) {
                showDocumentDialog(document);
            } else {
                openPdf(document);
            }
        });
        card.addView(pdf, topMargin(10));

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        Button edit = button("تعديل التواريخ", COLOR_PRIMARY, Color.WHITE);
        edit.setOnClickListener(v -> showDocumentDialog(document));
        actions.addView(edit);
        Button delete = button("حذف", Color.rgb(245, 235, 238), Color.rgb(164, 54, 74));
        delete.setOnClickListener(v -> confirmDelete(document));
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(-2, dp(42));
        deleteParams.setMargins(dp(8), 0, 0, 0);
        actions.addView(delete, deleteParams);
        card.addView(actions, topMargin(10));
        return card;
    }

    private View renewalCard(RenewalDocument document, RenewalRecord record) {
        LinearLayout card = card();
        card.addView(text(document.name, 16, COLOR_TEXT, true));
        card.addView(text("تم التعديل: " + formatDate(record.changedAtMillis),
                13, COLOR_MUTED, false), topMargin(5));
        if (record.previousIssueMillis > 0 && record.newIssueMillis > 0) {
            card.addView(text("الإصدار: " + formatDate(record.previousIssueMillis)
                            + " ← " + formatDate(record.newIssueMillis),
                    13, COLOR_MUTED, false), topMargin(3));
        }
        card.addView(text("الانتهاء: " + formatDate(record.previousExpiryMillis)
                        + " ← " + formatDate(record.newExpiryMillis),
                13, COLOR_PRIMARY, true), topMargin(3));
        return card;
    }

    private void showDocumentDialog(RenewalDocument existing) {
        long id = existing == null ? System.currentTimeMillis() : existing.id;
        long issueMillis = existing == null ? dateAtEndOfDay(System.currentTimeMillis())
                : existing.issueMillis;
        long expiryMillis = existing == null ? 0 : existing.expiryMillis;
        DocumentDialogState state = new DocumentDialogState(
                id, existing, issueMillis, expiryMillis,
                existing == null ? "" : existing.pdfFileName);
        activeDialogState = state;

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(8), dp(22), 0);
        EditText nameInput = new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setHint("اسم المستند (مثل: رخصة القيادة)");
        if (existing != null) {
            nameInput.setText(existing.name);
        }
        form.addView(nameInput);

        state.pdfButton = button(pdfButtonText(state.pdfFileName),
                Color.rgb(239, 239, 249), COLOR_PRIMARY);
        state.pdfButton.setOnClickListener(v -> choosePdf(state));
        form.addView(state.pdfButton, topMargin(8));

        state.openPdfButton = button("فتح المستند",
                Color.rgb(239, 239, 249), COLOR_MUTED);
        state.openPdfButton.setEnabled(!state.pdfFileName.isEmpty());
        state.openPdfButton.setOnClickListener(v -> openDialogPdf(state));
        form.addView(state.openPdfButton, topMargin(6));

        LinearLayout calendarRow = new LinearLayout(this);
        calendarRow.setOrientation(LinearLayout.HORIZONTAL);
        calendarRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        state.gregorianButton = button("ميلادي", Color.rgb(239, 239, 249), COLOR_PRIMARY);
        state.hijriButton = button("هجري", Color.rgb(239, 239, 249), COLOR_MUTED);
        state.gregorianButton.setOnClickListener(v -> setCalendarMode(state, false));
        state.hijriButton.setOnClickListener(v -> setCalendarMode(state, true));
        calendarRow.addView(state.gregorianButton,
                new LinearLayout.LayoutParams(0, dp(42), 1));
        LinearLayout.LayoutParams hijriParams =
                new LinearLayout.LayoutParams(0, dp(42), 1);
        hijriParams.setMargins(dp(6), 0, dp(6), 0);
        calendarRow.addView(state.hijriButton, hijriParams);
        form.addView(calendarRow, topMargin(8));

        state.issueButton = button("تاريخ الإصدار: " + formatDate(state.issueMillis),
                Color.rgb(239, 239, 249), COLOR_PRIMARY);
        state.issueButton.setOnClickListener(v -> openDatePicker(state, true));
        form.addView(state.issueButton, topMargin(8));

        state.expiryButton = button(
                state.expiryMillis == 0 ? "اختر تاريخ الانتهاء"
                        : "تاريخ الانتهاء: " + formatDate(state.expiryMillis),
                Color.rgb(239, 239, 249), COLOR_PRIMARY);
        state.expiryButton.setOnClickListener(v -> openDatePicker(state, false));
        form.addView(state.expiryButton, topMargin(8));

        if (existing == null) {
            boolean hasPdf = !state.pdfFileName.isEmpty();
            state.issueButton.setEnabled(hasPdf);
            state.expiryButton.setEnabled(hasPdf);
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "إضافة مستند" : "تعديل بيانات المستند")
                .setView(form)
                .setNegativeButton("إلغاء", null)
                .setPositiveButton(existing == null ? "إضافة" : "حفظ", null)
                .create();
        state.dialog = dialog;
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> saveDocument(state, nameInput.getText().toString(), dialog)));
        dialog.setOnDismissListener(ignored -> {
            if (!state.saved && state.pdfChanged) {
                deletePdfFile(state.pdfFileName);
            }
            if (activeDialogState == state) {
                activeDialogState = null;
            }
        });
        dialog.show();
    }

    private void saveDocument(DocumentDialogState state, String rawName, AlertDialog dialog) {
        String name = rawName.trim();
        if (name.isEmpty()) {
            Toast.makeText(this, "اكتب اسم المستند", Toast.LENGTH_SHORT).show();
            return;
        }
        if (state.issueMillis <= 0 || state.expiryMillis <= 0) {
            Toast.makeText(this, "حدد تاريخ الإصدار والانتهاء", Toast.LENGTH_SHORT).show();
            return;
        }
        if (dayNumber(state.expiryMillis) <= dayNumber(state.issueMillis)) {
            Toast.makeText(this, "يجب أن يكون تاريخ الانتهاء بعد تاريخ الإصدار", Toast.LENGTH_SHORT)
                    .show();
            return;
        }

        if (state.existing == null) {
            RenewalDocument document = new RenewalDocument(
                    state.id, System.currentTimeMillis(), name,
                    state.issueMillis, state.expiryMillis, state.pdfFileName);
            documents.add(document);
            scheduleReminder(document);
        } else {
            RenewalDocument document = state.existing;
            boolean datesChanged = document.issueMillis != state.issueMillis
                    || document.expiryMillis != state.expiryMillis;
            if (datesChanged) {
                document.history.add(new RenewalRecord(
                        System.currentTimeMillis(),
                        document.issueMillis,
                        document.expiryMillis,
                        state.issueMillis,
                        state.expiryMillis));
            }
            String oldPdfFileName = document.pdfFileName;
            document.name = name;
            document.issueMillis = state.issueMillis;
            document.expiryMillis = state.expiryMillis;
            document.pdfFileName = state.pdfFileName;
            scheduleReminder(document);
            if (!oldPdfFileName.isEmpty() && !oldPdfFileName.equals(document.pdfFileName)) {
                deletePdfFile(oldPdfFileName);
            }
        }
        state.saved = true;
        saveDocuments();
        dialog.dismiss();
        render();
        requestNotificationPermissionIfNeeded();
        showExpiryAlert();
    }

    private void openDatePicker(DocumentDialogState state, boolean issueDate) {
        if (state.useHijri) {
            openHijriDatePicker(state, issueDate);
            return;
        }
        Calendar initial = Calendar.getInstance();
        long current = issueDate ? state.issueMillis : state.expiryMillis;
        if (current > 0) {
            initial.setTimeInMillis(current);
        }
        DatePickerDialog picker = new DatePickerDialog(this,
                (view, year, month, day) -> {
                    Calendar selected = Calendar.getInstance();
                    selected.set(year, month, day, 23, 59, 59);
                    selected.set(Calendar.MILLISECOND, 999);
                    long value = selected.getTimeInMillis();
                    if (issueDate) {
                        state.issueMillis = value;
                        state.issueManuallyChosen = true;
                        state.issueButton.setText("تاريخ الإصدار: " + formatDate(value));
                    } else {
                        state.expiryMillis = value;
                        state.expiryManuallyChosen = true;
                        state.expiryButton.setText("تاريخ الانتهاء: " + formatDate(value));
                    }
                },
                initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH));
        picker.show();
    }

    private void setCalendarMode(DocumentDialogState state, boolean useHijri) {
        state.useHijri = useHijri;
        state.gregorianButton.setTextColor(useHijri ? COLOR_MUTED : COLOR_PRIMARY);
        state.hijriButton.setTextColor(useHijri ? COLOR_PRIMARY : COLOR_MUTED);
        updateDateButtonLabels(state);
    }

    private void openHijriDatePicker(DocumentDialogState state, boolean issueDate) {
        long current = issueDate ? state.issueMillis : state.expiryMillis;
        int[] initial = current > 0
                ? CalendarDateFormatter.millisToHijri(current)
                : new int[]{1447, 1, 1};

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(8), dp(22), 0);
        EditText dayInput = new EditText(this);
        dayInput.setHint("اليوم");
        dayInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        dayInput.setText(String.valueOf(initial[2]));
        EditText monthInput = new EditText(this);
        monthInput.setHint("الشهر (1 إلى 12)");
        monthInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        monthInput.setText(String.valueOf(initial[1]));
        EditText yearInput = new EditText(this);
        yearInput.setHint("السنة الهجرية");
        yearInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        yearInput.setText(String.valueOf(initial[0]));
        form.addView(dayInput);
        form.addView(monthInput);
        form.addView(yearInput);

        AlertDialog picker = new AlertDialog.Builder(this)
                .setTitle(issueDate ? "تاريخ الإصدار الهجري" : "تاريخ الانتهاء الهجري")
                .setView(form)
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("اختيار", null)
                .create();
        picker.setOnShowListener(ignored -> picker.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    try {
                        int day = Integer.parseInt(dayInput.getText().toString().trim());
                        int month = Integer.parseInt(monthInput.getText().toString().trim());
                        int year = Integer.parseInt(yearInput.getText().toString().trim());
                        long millis = CalendarDateFormatter.hijriToMillis(year, month, day);
                        if (millis <= 0) {
                            throw new IllegalArgumentException();
                        }
                        if (issueDate) {
                            state.issueMillis = millis;
                            state.issueManuallyChosen = true;
                        } else {
                            state.expiryMillis = millis;
                            state.expiryManuallyChosen = true;
                        }
                        updateDateButtonLabels(state);
                        picker.dismiss();
                    } catch (NumberFormatException | IllegalArgumentException invalid) {
                        Toast.makeText(this, "تحقق من التاريخ الهجري",
                                Toast.LENGTH_SHORT).show();
                    }
                }));
        picker.show();
    }

    private void updateDateButtonLabels(DocumentDialogState state) {
        state.issueButton.setText("تاريخ الإصدار: " + formatDate(state.issueMillis));
        state.expiryButton.setText(state.expiryMillis == 0
                ? "اختر تاريخ الانتهاء"
                : "تاريخ الانتهاء: " + formatDate(state.expiryMillis));
    }

    private void choosePdf(DocumentDialogState state) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        try {
            startActivityForResult(intent, REQUEST_PDF);
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, "لا يوجد تطبيق لاختيار الملفات", Toast.LENGTH_LONG).show();
        }
    }

    private void openPdf(RenewalDocument document) {
        try {
            File file = DocumentBackup.safePdfFile(
                    DocumentBackup.documentsDirectory(this), document.pdfFileName);
            Uri uri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/pdf");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (IOException error) {
            Log.e(TAG, "تعذر فتح ملف PDF", error);
            Toast.makeText(this, "تعذر فتح ملف PDF", Toast.LENGTH_LONG).show();
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, "لا يوجد تطبيق لفتح ملفات PDF", Toast.LENGTH_LONG).show();
        }
    }

    private void openDialogPdf(DocumentDialogState state) {
        if (state.pdfFileName.isEmpty()) {
            Toast.makeText(this, "ارفع المستند أولًا", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File file = DocumentBackup.safePdfFile(
                    DocumentBackup.documentsDirectory(this), state.pdfFileName);
            Uri uri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/pdf");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (IOException error) {
            Log.e(TAG, "تعذر فتح المستند داخل النافذة", error);
            Toast.makeText(this, "تعذر فتح المستند", Toast.LENGTH_LONG).show();
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, "لا يوجد تطبيق لفتح ملفات PDF", Toast.LENGTH_LONG).show();
        }
    }

    private void copyPdf(Uri sourceUri, DocumentDialogState state) {
        String fileName = state.id + "_" + System.nanoTime() + ".pdf";
        try {
            File directory = DocumentBackup.documentsDirectory(this);
            if (!directory.exists() && !directory.mkdirs()) {
                throw new IOException("تعذر إنشاء مجلد المستندات");
            }
            File target = DocumentBackup.safePdfFile(directory, fileName);
            InputStream input = getContentResolver().openInputStream(sourceUri);
            if (input == null) {
                throw new IOException("تعذر قراءة ملف PDF");
            }
            try (InputStream source = input; OutputStream output = new FileOutputStream(target)) {
                byte[] buffer = new byte[8192];
                int total = 0;
                int count;
                while ((count = source.read(buffer)) != -1) {
                    total += count;
                    if (total > 50 * 1024 * 1024) {
                        throw new IOException("حجم ملف PDF أكبر من 50 ميجابايت");
                    }
                    output.write(buffer, 0, count);
                }
            }
            if (state.pdfChanged) {
                deletePdfFile(state.pdfFileName);
            }
            state.pdfFileName = fileName;
            state.pdfChanged = true;
            state.pdfButton.setText("جارٍ قراءة التواريخ...");
            state.openPdfButton.setEnabled(true);
            state.openPdfButton.setTextColor(COLOR_PRIMARY);
            if (state.existing == null) {
                state.issueButton.setEnabled(true);
                state.expiryButton.setEnabled(true);
            }
            Toast.makeText(this, "تم حفظ ملف PDF", Toast.LENGTH_SHORT).show();
            readDatesFromPdf(target, state);
        } catch (IOException error) {
            Log.e(TAG, "تعذر حفظ ملف PDF", error);
            Toast.makeText(this, "تعذر رفع ملف PDF: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void readDatesFromPdf(File pdfFile, DocumentDialogState state) {
        new Thread(() -> {
            PdfDateExtractor.Suggestions suggestions;
            try {
                suggestions = PdfDateExtractor.extract(getApplicationContext(), pdfFile);
            } catch (IOException | RuntimeException error) {
                Log.e(TAG, "تعذرت قراءة التواريخ من PDF", error);
                runOnUiThread(() -> {
                    if (state.dialog != null && state.dialog.isShowing()) {
                        state.pdfButton.setText(pdfButtonText(state.pdfFileName));
                        Toast.makeText(this, "تعذرت قراءة PDF؛ أدخل التواريخ يدويًا",
                                Toast.LENGTH_LONG).show();
                    }
                });
                return;
            }
            runOnUiThread(() -> {
                if (state.dialog == null || !state.dialog.isShowing()) {
                    return;
                }
                if (suggestions.issueMillis != null && !state.issueManuallyChosen) {
                    state.issueMillis = suggestions.issueMillis;
                    state.issueButton.setText("تاريخ الإصدار: " + formatDate(state.issueMillis));
                }
                if (suggestions.expiryMillis != null && !state.expiryManuallyChosen) {
                    state.expiryMillis = suggestions.expiryMillis;
                    state.expiryButton.setText("تاريخ الانتهاء: " + formatDate(state.expiryMillis));
                }
                state.pdfButton.setText(pdfButtonText(state.pdfFileName));
                if (suggestions.hasDates()) {
                    Toast.makeText(this, "استخرجت تواريخ من PDF؛ راجعها قبل الحفظ",
                            Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this,
                            "لم أتمكن من قراءة التواريخ؛ راجع الملف وأدخلها يدويًا",
                            Toast.LENGTH_LONG).show();
                }
            });
        }, "pdf-date-reader").start();
    }

    private void deletePdfFile(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return;
        }
        try {
            File file = DocumentBackup.safePdfFile(
                    DocumentBackup.documentsDirectory(this), fileName);
            if (file.exists() && !file.delete()) {
                Log.w(TAG, "تعذر حذف ملف PDF قديم: " + fileName);
            }
        } catch (IOException error) {
            Log.e(TAG, "تعذر حذف ملف PDF", error);
        }
    }

    private void confirmDelete(RenewalDocument document) {
        new AlertDialog.Builder(this)
                .setTitle("حذف المستند")
                .setMessage("هل تريد حذف \"" + document.name + "\" وسجله؟")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حذف", (dialog, which) -> {
                    documents.remove(document);
                    cancelReminder(document);
                    deletePdfFile(document.pdfFileName);
                    saveDocuments();
                    render();
                })
                .show();
    }

    private void requestBackup() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_TITLE, "document-renewal-backup.zip");
        startActivityForResult(intent, REQUEST_BACKUP);
    }

    private void requestRestore() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        startActivityForResult(intent, REQUEST_RESTORE);
    }

    private void requestReport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_TITLE, "document-renewal-report.pdf");
        startActivityForResult(intent, REQUEST_REPORT);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQUEST_PDF) {
            if (activeDialogState != null) {
                copyPdf(uri, activeDialogState);
            }
        } else if (requestCode == REQUEST_BACKUP) {
            writeBackup(uri);
        } else if (requestCode == REQUEST_RESTORE) {
            confirmRestore(uri);
        } else if (requestCode == REQUEST_REPORT) {
            writeReport(uri);
        }
    }

    private void writeBackup(Uri uri) {
        try {
            OutputStream output = getContentResolver().openOutputStream(uri);
            if (output == null) {
                throw new IOException("تعذر فتح مكان حفظ النسخة");
            }
            try (OutputStream stream = output) {
                DocumentBackup.write(this, stream, documents);
            }
            Toast.makeText(this, "تم إنشاء النسخة الاحتياطية", Toast.LENGTH_LONG).show();
        } catch (IOException | JSONException error) {
            Log.e(TAG, "تعذر إنشاء النسخة الاحتياطية", error);
            Toast.makeText(this, "تعذر إنشاء النسخة: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void confirmRestore(Uri uri) {
        new AlertDialog.Builder(this)
                .setTitle("استعادة النسخة")
                .setMessage("سيتم استبدال السجلات الحالية بمحتوى النسخة الاحتياطية. هل تريد المتابعة؟")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("استعادة", (dialog, which) -> restoreBackup(uri))
                .show();
    }

    private void restoreBackup(Uri uri) {
        try {
            InputStream input = getContentResolver().openInputStream(uri);
            if (input == null) {
                throw new IOException("تعذر قراءة النسخة الاحتياطية");
            }
            ArrayList<RenewalDocument> restored;
            try (InputStream stream = input) {
                restored = DocumentBackup.read(this, stream);
            }
            for (RenewalDocument document : documents) {
                cancelReminder(document);
            }
            documents.clear();
            documents.addAll(restored);
            saveDocuments();
            for (RenewalDocument document : documents) {
                scheduleReminder(document);
            }
            render();
            showExpiryAlert();
            Toast.makeText(this, "تمت استعادة السجلات", Toast.LENGTH_LONG).show();
        } catch (IOException | JSONException error) {
            Log.e(TAG, "تعذرت استعادة النسخة الاحتياطية", error);
            Toast.makeText(this, "تعذرت الاستعادة: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void writeReport(Uri uri) {
        try {
            OutputStream output = getContentResolver().openOutputStream(uri);
            if (output == null) {
                throw new IOException("تعذر فتح مكان حفظ التقرير");
            }
            try (OutputStream stream = output) {
                PdfReport.write(stream, documents, System.currentTimeMillis());
            }
            Toast.makeText(this, "تم إنشاء تقرير PDF", Toast.LENGTH_LONG).show();
        } catch (IOException error) {
            Log.e(TAG, "تعذر إنشاء تقرير PDF", error);
            Toast.makeText(this, "تعذر إنشاء التقرير: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showExpiryAlert() {
        ArrayList<RenewalDocument> urgent = new ArrayList<>();
        long today = dayNumber(System.currentTimeMillis());
        for (RenewalDocument document : documents) {
            long days = dayNumber(document.expiryMillis) - today;
            if (days >= 0 && days < 30) {
                urgent.add(document);
            }
        }
        if (urgent.isEmpty() || isFinishing()) {
            return;
        }
        StringBuilder message = new StringBuilder();
        for (RenewalDocument document : urgent) {
            long days = dayNumber(document.expiryMillis) - today;
            message.append("• ").append(document.name).append(": متبقي ")
                    .append(days).append(" يوم\n");
        }
        AlertDialog alert = new AlertDialog.Builder(this)
                .setTitle("تنبيه: موعد التجديد قريب")
                .setMessage(message.toString().trim())
                .setPositiveButton("حسنًا", null)
                .create();
        alert.setOnShowListener(ignored -> {
            ToneGenerator tone = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90);
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 700);
            new Handler(Looper.getMainLooper()).postDelayed(tone::release, 900);
        });
        alert.show();
    }

    private void loadDocuments() {
        String raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_ITEMS, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                documents.add(RenewalDocument.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException error) {
            throw new IllegalStateException("تعذر قراءة بيانات المستندات المحفوظة", error);
        }
    }

    private void saveDocuments() {
        JSONArray array = new JSONArray();
        try {
            for (RenewalDocument document : documents) {
                array.put(document.toJson());
            }
        } catch (JSONException error) {
            throw new IllegalStateException("تعذر حفظ بيانات المستندات", error);
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_ITEMS, array.toString())
                .apply();
    }

    private void scheduleReminder(RenewalDocument document) {
        ExpiryReminderReceiver.schedule(this, document.id, document.name, document.expiryMillis);
    }

    private void cancelReminder(RenewalDocument document) {
        ExpiryReminderReceiver.cancel(this, document.id);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    ExpiryReminderReceiver.CHANNEL_ID,
                    "تذكيرات انتهاء المستندات",
                    NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("تنبيه قبل موعد انتهاء المستند");
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_NOTIFICATIONS);
        }
    }

    private String pdfButtonText(String fileName) {
        return fileName == null || fileName.isEmpty() ? "رفع ملف PDF" : "تم إرفاق ملف PDF";
    }

    private Button navButton(String label, boolean selected, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        button.setTextColor(selected ? COLOR_PRIMARY : COLOR_MUTED);
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private Button button(String label, int background, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(13);
        button.setTextColor(foreground);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(background));
        button.setMinHeight(dp(42));
        button.setPadding(dp(8), 0, dp(8), 0);
        return button;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.RIGHT);
        if (bold) {
            view.setTypeface(null, Typeface.BOLD);
        }
        return view;
    }

    private LinearLayout card() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(16), dp(15), dp(16), dp(15));
        layout.setBackgroundColor(Color.WHITE);
        layout.setElevation(dp(2));
        layout.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return layout;
    }

    private View emptyState(String title, String detail) {
        LinearLayout state = new LinearLayout(this);
        state.setOrientation(LinearLayout.VERTICAL);
        state.setGravity(Gravity.CENTER);
        state.setPadding(dp(20), dp(52), dp(20), dp(52));
        state.addView(text(title, 17, COLOR_TEXT, true));
        state.addView(text(detail, 14, COLOR_MUTED, false), topMargin(8));
        return state;
    }

    private LinearLayout.LayoutParams topMargin(int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(margin), 0, 0);
        return params;
    }

    private LinearLayout.LayoutParams bottomMargin(int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(margin));
        return params;
    }

    private long dateAtEndOfDay(long millis) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(millis);
        calendar.set(Calendar.HOUR_OF_DAY, 23);
        calendar.set(Calendar.MINUTE, 59);
        calendar.set(Calendar.SECOND, 59);
        calendar.set(Calendar.MILLISECOND, 999);
        return calendar.getTimeInMillis();
    }

    private long dayNumber(long millis) {
        Calendar local = Calendar.getInstance();
        local.setTimeInMillis(millis);
        Calendar utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
        return Math.floorDiv(utc.getTimeInMillis(), TimeUnit.DAYS.toMillis(1));
    }

    private String formatDate(long millis) {
        return CalendarDateFormatter.both(millis);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private final class DocumentDialogState {
        final long id;
        final RenewalDocument existing;
        final String originalPdfFileName;
        long issueMillis;
        long expiryMillis;
        String pdfFileName;
        boolean pdfChanged;
        boolean saved;
        boolean issueManuallyChosen;
        boolean expiryManuallyChosen;
        boolean useHijri;
        Button issueButton;
        Button expiryButton;
        Button pdfButton;
        Button openPdfButton;
        Button gregorianButton;
        Button hijriButton;
        AlertDialog dialog;

        DocumentDialogState(long id, RenewalDocument existing, long issueMillis,
                            long expiryMillis, String pdfFileName) {
            this.id = id;
            this.existing = existing;
            this.issueMillis = issueMillis;
            this.expiryMillis = expiryMillis;
            this.pdfFileName = pdfFileName;
            this.originalPdfFileName = pdfFileName;
        }
    }
}
