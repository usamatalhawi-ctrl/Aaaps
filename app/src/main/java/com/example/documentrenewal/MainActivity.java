package com.example.documentrenewal;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREFS = "documents";
    private static final String KEY_ITEMS = "items";
    private static final int NOTIFICATION_PERMISSION_REQUEST = 24;
    private static final int COLOR_PRIMARY = Color.rgb(82, 71, 190);
    private static final int COLOR_TEXT = Color.rgb(37, 43, 61);
    private static final int COLOR_MUTED = Color.rgb(112, 119, 137);
    private static final int COLOR_BACKGROUND = Color.rgb(246, 247, 251);

    private final ArrayList<RenewalDocument> documents = new ArrayList<>();
    private boolean showingHistory;
    private LinearLayout pageContent;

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
        TextView title = text("تجديد مستنداتي", 23, COLOR_TEXT, true);
        TextView subtitle = text("تابع مواعيد انتهاء مستنداتك", 14, COLOR_MUTED, false);
        titleBlock.addView(title);
        titleBlock.addView(subtitle);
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
        TextView heading = text("المستندات القادمة", 18, COLOR_TEXT, true);
        pageContent.addView(heading, bottomMargin(12));
        long today = startOfToday();
        ArrayList<RenewalDocument> upcoming = new ArrayList<>();
        for (RenewalDocument document : documents) {
            if (document.expiryMillis >= today) {
                upcoming.add(document);
            }
        }
        Collections.sort(upcoming, Comparator.comparingLong(d -> d.expiryMillis));

        if (upcoming.isEmpty()) {
            pageContent.addView(emptyState(
                    "ما عندك مستندات قادمة",
                    "أضف مستندًا وسنذكّرك قبل موعد انتهائه."));
            return;
        }
        for (RenewalDocument document : upcoming) {
            pageContent.addView(documentCard(document, false), bottomMargin(12));
        }
    }

    private void renderHistory() {
        TextView heading = text("السجل", 18, COLOR_TEXT, true);
        pageContent.addView(heading, bottomMargin(12));
        boolean hasEntries = false;
        long today = startOfToday();
        for (RenewalDocument document : documents) {
            if (document.expiryMillis < today) {
                hasEntries = true;
                pageContent.addView(documentCard(document, true), bottomMargin(12));
            }
            for (RenewalRecord record : document.history) {
                hasEntries = true;
                pageContent.addView(renewalCard(document, record), bottomMargin(12));
            }
        }
        if (!hasEntries) {
            pageContent.addView(emptyState(
                    "السجل فارغ حاليًا",
                    "ستظهر هنا المستندات المنتهية وعمليات التجديد."));
        }
    }

    private View documentCard(RenewalDocument document, boolean expired) {
        LinearLayout card = card();
        TextView name = text(document.name, 17, COLOR_TEXT, true);
        TextView date = text((expired ? "انتهى في " : "ينتهي في ")
                + formatDate(document.expiryMillis), 14, COLOR_MUTED, false);
        card.addView(name);
        card.addView(date, topMargin(5));

        if (!expired) {
            long days = Math.max(0, (document.expiryMillis - startOfToday()) / 86_400_000L);
            String remaining = days == 0 ? "ينتهي اليوم" : "متبقي " + days + " يوم";
            card.addView(text(remaining, 13, COLOR_PRIMARY, true), topMargin(8));
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        Button renew = button("تجديد", COLOR_PRIMARY, Color.WHITE);
        renew.setOnClickListener(v -> showDocumentDialog(document));
        actions.addView(renew);
        Button delete = button("حذف", Color.rgb(245, 235, 238), Color.rgb(164, 54, 74));
        delete.setOnClickListener(v -> confirmDelete(document));
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(-2, dp(42));
        deleteParams.setMargins(dp(8), 0, 0, 0);
        actions.addView(delete, deleteParams);
        card.addView(actions, topMargin(12));
        return card;
    }

    private View renewalCard(RenewalDocument document, RenewalRecord record) {
        LinearLayout card = card();
        card.addView(text(document.name, 16, COLOR_TEXT, true));
        card.addView(text("تم التجديد " + formatDate(record.renewedAtMillis), 13, COLOR_MUTED, false),
                topMargin(5));
        card.addView(text("تاريخ الانتهاء السابق: " + formatDate(record.previousExpiryMillis),
                13, COLOR_MUTED, false), topMargin(3));
        card.addView(text("تاريخ الانتهاء الجديد: " + formatDate(record.newExpiryMillis),
                13, COLOR_PRIMARY, true), topMargin(3));
        return card;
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
        button.setTextSize(14);
        button.setTextColor(foreground);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(background));
        button.setMinHeight(dp(42));
        button.setPadding(dp(12), 0, dp(12), 0);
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

    private void showDocumentDialog(RenewalDocument existing) {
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

        final long[] expiry = {existing == null ? 0 : existing.expiryMillis};
        Button dateButton = button(
                expiry[0] == 0 ? "اختر تاريخ الانتهاء" : formatDate(expiry[0]),
                Color.rgb(239, 239, 249), COLOR_PRIMARY);
        dateButton.setOnClickListener(v -> openDatePicker(expiry, dateButton));
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(-1, dp(48));
        dateParams.setMargins(0, dp(10), 0, 0);
        form.addView(dateButton, dateParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "إضافة مستند" : "تجديد المستند")
                .setView(form)
                .setNegativeButton("إلغاء", null)
                .setPositiveButton(existing == null ? "إضافة" : "حفظ", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String name = nameInput.getText().toString().trim();
                    if (name.isEmpty()) {
                        nameInput.setError("اكتب اسم المستند");
                        return;
                    }
                    if (expiry[0] == 0) {
                        Toast.makeText(this, "اختر تاريخ الانتهاء", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (existing == null) {
                        RenewalDocument document = new RenewalDocument(
                                System.currentTimeMillis(), name, expiry[0]);
                        documents.add(document);
                        scheduleReminder(document);
                    } else {
                        existing.name = name;
                        if (expiry[0] != existing.expiryMillis) {
                            existing.history.add(new RenewalRecord(
                                    System.currentTimeMillis(), existing.expiryMillis, expiry[0]));
                            existing.expiryMillis = expiry[0];
                            scheduleReminder(existing);
                        }
                    }
                    saveDocuments();
                    dialog.dismiss();
                    render();
                    if (Build.VERSION.SDK_INT >= 33
                            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(
                                new String[]{Manifest.permission.POST_NOTIFICATIONS},
                                NOTIFICATION_PERMISSION_REQUEST);
                    }
                }));
        dialog.show();
    }

    private void openDatePicker(long[] target, Button dateButton) {
        Calendar initial = Calendar.getInstance();
        if (target[0] > 0) {
            initial.setTimeInMillis(target[0]);
        }
        DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day, 23, 59, 59);
            selected.set(Calendar.MILLISECOND, 999);
            target[0] = selected.getTimeInMillis();
            dateButton.setText(formatDate(target[0]));
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH));
        picker.show();
    }

    private void confirmDelete(RenewalDocument document) {
        new AlertDialog.Builder(this)
                .setTitle("حذف المستند")
                .setMessage("هل تريد حذف \"" + document.name + "\" وسجله؟")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حذف", (dialog, which) -> {
                    documents.remove(document);
                    cancelReminder(document);
                    saveDocuments();
                    render();
                })
                .show();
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

    private long startOfToday() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    private String formatDate(long millis) {
        DateFormat format = DateFormat.getDateInstance(DateFormat.MEDIUM, new Locale("ar"));
        return format.format(new Date(millis));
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

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}

final class RenewalDocument {
    final long id;
    String name;
    long expiryMillis;
    final ArrayList<RenewalRecord> history = new ArrayList<>();

    RenewalDocument(long id, String name, long expiryMillis) {
        this.id = id;
        this.name = name;
        this.expiryMillis = expiryMillis;
    }

    JSONObject toJson() throws JSONException {
        JSONObject object = new JSONObject();
        object.put("id", id);
        object.put("name", name);
        object.put("expiry", expiryMillis);
        JSONArray records = new JSONArray();
        for (RenewalRecord record : history) {
            records.put(record.toJson());
        }
        object.put("history", records);
        return object;
    }

    static RenewalDocument fromJson(JSONObject object) throws JSONException {
        RenewalDocument document = new RenewalDocument(
                object.getLong("id"), object.getString("name"), object.getLong("expiry"));
        JSONArray records = object.optJSONArray("history");
        if (records != null) {
            for (int i = 0; i < records.length(); i++) {
                document.history.add(RenewalRecord.fromJson(records.getJSONObject(i)));
            }
        }
        return document;
    }
}

final class RenewalRecord {
    final long renewedAtMillis;
    final long previousExpiryMillis;
    final long newExpiryMillis;

    RenewalRecord(long renewedAtMillis, long previousExpiryMillis, long newExpiryMillis) {
        this.renewedAtMillis = renewedAtMillis;
        this.previousExpiryMillis = previousExpiryMillis;
        this.newExpiryMillis = newExpiryMillis;
    }

    JSONObject toJson() throws JSONException {
        JSONObject object = new JSONObject();
        object.put("renewedAt", renewedAtMillis);
        object.put("previousExpiry", previousExpiryMillis);
        object.put("newExpiry", newExpiryMillis);
        return object;
    }

    static RenewalRecord fromJson(JSONObject object) throws JSONException {
        return new RenewalRecord(
                object.getLong("renewedAt"),
                object.getLong("previousExpiry"),
                object.getLong("newExpiry"));
    }
}
