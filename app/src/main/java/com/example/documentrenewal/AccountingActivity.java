package com.example.documentrenewal;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

public class AccountingActivity extends Activity {
    private static final int REQUEST_ACCOUNTING_PDF = 45;
    private static final String COMPANY_PREFS = "company_settings";
    private static final String COMPANY_NAME_KEY = "company_name";
    private static final String COMPANY_TYPE_KEY = "company_type";
    private static final int PRIMARY = Color.rgb(38, 99, 169);
    private static final int GREEN = Color.rgb(38, 139, 99);
    private static final int RED = Color.rgb(180, 67, 67);
    private static final int TEXT = Color.rgb(35, 42, 55);
    private static final int MUTED = Color.rgb(104, 113, 130);
    private static final int BACKGROUND = Color.rgb(244, 247, 250);

    private AccountingStore store;
    private LinearLayout content;
    private String section = "شجرة الحسابات";
    private int renderGeneration;
    private final String[] sections = {
            "شجرة الحسابات", "قيود اليومية", "كشف حساب",
            "الموردون", "المبيعات", "المشتريات", "المخزون",
            "التحويلات", "المصاريف", "التصنيع", "كشف عميل", "كشف مورد",
            "ميزان العملاء", "ميزان الموردين", "ميزان المراجعة",
            "الميزانية العمومية", "التقارير"
    };
    private String selectedAccountCode = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            store = new AccountingStore(this);
            store.migrateLegacySupplierBalances();
            render();
        } catch (Exception error) {
            TextView failure = new TextView(this);
            failure.setText("تعذر تشغيل التطبيق. أعد التثبيت بعد حذف النسخة القديمة.");
            failure.setTextSize(18);
            failure.setGravity(Gravity.CENTER);
            failure.setPadding(dp(24), dp(24), dp(24), dp(24));
            setContentView(failure);
        }
    }

    private void render() {
        renderGeneration++;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BACKGROUND);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(18), dp(16), dp(18), dp(10));
        TextView title = text("نظام المحاسبة الشامل", 21, TEXT, true);
        TextView currency = text("الريال السعودي • SAR", 13, MUTED, false);
        header.addView(title);
        header.addView(currency);
        LinearLayout companyRow = new LinearLayout(this);
        companyRow.setOrientation(LinearLayout.HORIZONTAL);
        companyRow.setGravity(Gravity.CENTER_VERTICAL);
        companyRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView company = text(currentCompanyName() + " • " + currentCompanyType(),
                15, PRIMARY, true);
        companyRow.addView(company,
                new LinearLayout.LayoutParams(0, -2, 1));
        Button editCompany = button("تعديل اسم الشركة", PRIMARY, Color.WHITE);
        editCompany.setOnClickListener(v -> showCompanyNameDialog());
        companyRow.addView(editCompany);
        header.addView(companyRow, topMargin(8));
        root.addView(header);

        ScrollView navScroll = new ScrollView(this);
        navScroll.setHorizontalScrollBarEnabled(true);
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        nav.setPadding(dp(10), dp(4), dp(10), dp(8));
        for (String item : sections) {
            nav.addView(navButton(item), new LinearLayout.LayoutParams(-2, dp(44)));
        }
        navScroll.addView(nav);
        root.addView(navScroll);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(8), dp(14), dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        renderSection();
    }

    private String currentCompanyName() {
        String name = getSharedPreferences(COMPANY_PREFS, MODE_PRIVATE)
                .getString(COMPANY_NAME_KEY, "اسم الشركة");
        return name == null || name.trim().isEmpty() ? "اسم الشركة" : name.trim();
    }

    private void showCompanyNameDialog() {
        LinearLayout form = form();
        EditText name = input(form, "اسم الشركة");
        name.setText(currentCompanyName());
        Spinner type = spinner(form, new String[]{
                "شركة ذات مسؤولية محدودة",
                "مؤسسة فردية",
                "شركة مساهمة",
                "شركة تضامن",
                "غير محدد"
        });
        selectSpinnerValue(type, currentCompanyType());
        AlertDialog dialog = dialog("إعداد اسم الشركة", form, () -> {
            String value = name.getText().toString().trim();
            if (value.isEmpty()) {
                Toast.makeText(this, "أدخل اسم الشركة", Toast.LENGTH_SHORT).show();
                return;
            }
            getSharedPreferences(COMPANY_PREFS, MODE_PRIVATE).edit()
                    .putString(COMPANY_NAME_KEY, value)
                    .putString(COMPANY_TYPE_KEY,
                            type.getSelectedItem().toString())
                    .apply();
            render();
        });
        dialog.show();
    }

    private String currentCompanyType() {
        String type = getSharedPreferences(COMPANY_PREFS, MODE_PRIVATE)
                .getString(COMPANY_TYPE_KEY, "شركة ذات مسؤولية محدودة");
        return type == null || type.trim().isEmpty()
                ? "شركة ذات مسؤولية محدودة" : type.trim();
    }

    private void selectSpinnerValue(Spinner spinner, String value) {
        for (int i = 0; i < spinner.getCount(); i++) {
            if (value.equals(spinner.getItemAtPosition(i).toString())) {
                spinner.setSelection(i);
                return;
            }
        }
        spinner.setSelection(0);
    }

    private Button navButton(String name) {
        Button button = new Button(this);
        button.setText(name);
        button.setAllCaps(false);
        button.setTextColor(name.equals(section) ? Color.WHITE : PRIMARY);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                name.equals(section) ? PRIMARY : Color.rgb(229, 236, 244)));
        button.setPadding(dp(12), 0, dp(12), 0);
        button.setOnClickListener(v -> {
            section = name;
            render();
        });
        return button;
    }

    private void renderSection() {
        content.removeAllViews();
        switch (section) {
            case "شجرة الحسابات":
                renderChartOfAccounts();
                break;
            case "الفواتير":
                renderInvoices();
                break;
            case "المبيعات":
                renderInvoices();
                break;
            case "المشتريات":
                renderPurchases();
                break;
            case "قيود اليومية":
                renderJournal();
                break;
            case "كشف حساب":
                renderAccountStatement();
                break;
            case "كشف عميل":
                renderCustomerStatement();
                break;
            case "كشف مورد":
                renderSupplierStatement();
                break;
            case "ميزان العملاء":
                renderCustomerBalances();
                break;
            case "ميزان الموردين":
                renderSupplierBalances();
                break;
            case "ميزان المراجعة":
                renderTrialBalance();
                break;
            case "المخزون":
                renderInventory();
                break;
            case "الموردون":
                renderSuppliers();
                break;
            case "التقارير":
                renderReports();
                break;
            case "الميزانية العمومية":
                renderBalanceSheet();
                break;
            case "التحويلات":
                renderTransfers();
                break;
            case "المصاريف":
                renderExpenses();
                break;
            case "التصنيع":
                renderProduction();
                break;
            default:
                section = "شجرة الحسابات";
                renderChartOfAccounts();
        }
    }

    private void renderInvoices() {
        sectionHeader("الفواتير", "فاتورة جديدة",
                () -> showInvoiceDialog());
        try {
            JSONArray items = store.invoices();
            if (items.length() == 0) {
                content.addView(emptyState("لا توجد فواتير", "أنشئ أول فاتورة."));
                return;
            }
            for (int i = items.length() - 1; i >= 0; i--) {
                JSONObject item = items.getJSONObject(i);
                LinearLayout card = card();
                card.addView(text("فاتورة رقم " + item.optInt("number"),
                        13, MUTED, true));
                card.addView(text(item.optString("partyCode") + " • "
                        + item.optString("party"), 17, TEXT, true), topMargin(4));
                card.addView(text(money(item.optDouble("amount")) + " ر.س",
                        16, PRIMARY, true), topMargin(4));
                card.addView(text("التاريخ: " + item.optString("date")
                                + " • " + item.optString("status"),
                        13, MUTED, false), topMargin(4));
                content.addView(card, bottomMargin(10));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة الفواتير", 14, RED, true));
        }
    }

    private void renderPurchases() {
        sectionHeader("المشتريات", "فاتورة شراء",
                () -> showPurchaseDialog());
        try {
            JSONArray items = store.purchases();
            if (items.length() == 0) {
                content.addView(emptyState("لا توجد مشتريات", "سجّل أول فاتورة شراء."));
                return;
            }
            for (int i = items.length() - 1; i >= 0; i--) {
                JSONObject item = items.getJSONObject(i);
                LinearLayout card = card();
                card.addView(text("شراء رقم " + item.optInt("number"),
                        13, MUTED, true));
                card.addView(text(item.optString("supplierCode") + " • "
                        + item.optString("supplier"), 16, TEXT, true), topMargin(4));
                card.addView(text(money(item.optDouble("amount")) + " ر.س",
                        16, RED, true), topMargin(4));
                card.addView(text(item.optString("date") + " • "
                                + item.optString("status"),
                        13, MUTED, false), topMargin(4));
                content.addView(card, bottomMargin(10));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة المشتريات", 14, RED, true));
        }
    }

    private void renderInventory() {
        sectionHeader("المخزون", "صنف جديد",
                () -> showInventoryDialog());
        try {
            JSONArray items = store.inventory();
            if (items.length() == 0) {
                content.addView(emptyState("المخزون فارغ",
                        "أضف الأصناف، الكميات، وتكاليفها."));
                return;
            }
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                LinearLayout card = card();
                card.addView(text(item.optString("name"), 16, TEXT, true));
                card.addView(text("الكمية: " + formatQuantity(item.optDouble("quantity"))
                                + " • تكلفة الوحدة: "
                                + money(item.optDouble("cost")) + " ر.س",
                        14, PRIMARY, true), topMargin(4));
                card.addView(text("إجمالي المخزون: "
                                + money(item.optDouble("quantity")
                                * item.optDouble("cost")) + " ر.س",
                        13, MUTED, false), topMargin(4));
                content.addView(card, bottomMargin(10));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة المخزون", 14, RED, true));
        }
    }

    private void renderSuppliers() {
        sectionHeader("الموردون", "مورد جديد",
                () -> showSupplierDialog());
        try {
            JSONArray items = store.suppliers();
            if (items.length() == 0) {
                content.addView(emptyState("لا يوجد موردون",
                        "أضف الموردين وأرصدة الذمم."));
                return;
            }
            for (int i = items.length() - 1; i >= 0; i--) {
                JSONObject item = items.getJSONObject(i);
                LinearLayout card = card();
                card.addView(text(item.optString("code") + " • "
                        + item.optString("name"), 16, TEXT, true));
                double balance = item.optDouble("balance", 0)
                        - store.partyBalance("مورد", item.optString("code"));
                card.addView(text("الرصيد المستحق: "
                                + money(balance) + " ر.س",
                        15, RED, true), topMargin(4));
                card.addView(text("الهاتف: " + item.optString("phone")
                                + " • " + item.optString("note"),
                        13, MUTED, false), topMargin(4));
                content.addView(card, bottomMargin(10));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة الموردين", 14, RED, true));
        }
    }

    private void renderChartOfAccounts() {
        sectionHeader("شجرة الحسابات", "حساب جديد",
                () -> showAccountDialog());
        LinearLayout chartActions = row();
        chartActions.addView(actionButton("قيد يومية جديد",
                () -> showJournalEntryDialog()));
        chartActions.addView(actionButton("عميل جديد",
                () -> showCustomerDialog()));
        chartActions.addView(actionButton("مورد جديد",
                () -> showSupplierDialog()));
        content.addView(chartActions, bottomMargin(10));
        try {
            JSONArray accounts = chartAccounts();
            if (accounts.length() == 0) {
                content.addView(emptyState("لا توجد حسابات",
                        "أضف الحسابات الرئيسية للمنشأة."));
                return;
            }
            for (int i = 0; i < accounts.length(); i++) {
                JSONObject account = accounts.getJSONObject(i);
                LinearLayout card = card();
                card.addView(text(account.optString("code")
                                + " • " + account.optString("name"),
                        16, TEXT, true));
                card.addView(text("الفئة: " + account.optString("type"),
                        13, MUTED, false), topMargin(4));
                card.addView(text("الرصيد الافتتاحي: "
                                + money(account.optDouble("openingBalance", 0)) + " ر.س",
                        13, PRIMARY, true), topMargin(4));
                card.addView(text("الرصيد الحالي: "
                                + money(store.accountBalance(account.optString("code")))
                                + " ر.س",
                        14, GREEN, true), topMargin(4));
                content.addView(card, bottomMargin(8));
            }
            JSONArray customers = store.customers();
            if (customers.length() > 0) {
                content.addView(text("العملاء المشفرون", 16, PRIMARY, true),
                        topMargin(8));
                for (int i = 0; i < customers.length(); i++) {
                    JSONObject customer = customers.getJSONObject(i);
                    LinearLayout card = card();
                    card.addView(text(customer.optString("code") + " • "
                            + customer.optString("name"), 15, TEXT, true));
                    card.addView(text("عميل | يُستخدم في قيود اليومية والمبيعات",
                            12, MUTED, false), topMargin(4));
                    content.addView(card, bottomMargin(6));
                }
            }
            JSONArray suppliers = store.suppliers();
            if (suppliers.length() > 0) {
                content.addView(text("الموردون المشفرون", 16, PRIMARY, true),
                        topMargin(8));
                for (int i = 0; i < suppliers.length(); i++) {
                    JSONObject supplier = suppliers.getJSONObject(i);
                    LinearLayout card = card();
                    card.addView(text(supplier.optString("code") + " • "
                            + supplier.optString("name"), 15, TEXT, true));
                    card.addView(text("مورد | يُستخدم في قيود اليومية والمشتريات",
                            12, MUTED, false), topMargin(4));
                    content.addView(card, bottomMargin(6));
                }
            }
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة شجرة الحسابات", 14, RED, true));
        }
    }

    private void showAccountDialog() {
        LinearLayout form = form();
        EditText code = input(form, "رمز الحساب");
        try {
            code.setText(nextAccountCode(chartAccounts()));
        } catch (JSONException error) {
            Toast.makeText(this, "تعذر إنشاء رمز الحساب", Toast.LENGTH_SHORT).show();
        }
        EditText name = input(form, "اسم الحساب");
        EditText openingBalance = input(form, "الرصيد الافتتاحي (ر.س)");
        openingBalance.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        Spinner type = spinner(form, new String[]{
                "أصول", "خصوم", "حقوق ملكية", "إيرادات",
                "مصروفات", "مصاريف تشغيلية"
        });
        AlertDialog dialog = dialog("حساب رئيسي", form, () -> {
            String accountCode = code.getText().toString().trim();
            String accountName = name.getText().toString().trim();
            if (accountCode.isEmpty() || accountName.isEmpty()) {
                Toast.makeText(this, "أدخل رمز الحساب واسم الحساب",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                JSONArray accounts = chartAccounts();
                for (int i = 0; i < accounts.length(); i++) {
                    JSONObject existing = accounts.getJSONObject(i);
                    if (accountCode.equals(existing.optString("code"))
                            || accountName.equalsIgnoreCase(
                            existing.optString("name").trim())) {
                        Toast.makeText(this, "رمز الحساب أو اسمه مستخدم بالفعل",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                }
                double opening = parseAmount(openingBalance);
                if (!isNonNegativeFinite(opening)) {
                    Toast.makeText(this, "الرصيد الافتتاحي لا يمكن أن يكون سالبًا",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                JSONObject account = new JSONObject();
                account.put("code", accountCode);
                account.put("name", accountName);
                account.put("type", type.getSelectedItem().toString());
                account.put("openingBalance", opening);
                accounts.put(account);
                store.saveChartAccounts(accounts);
                section = "شجرة الحسابات";
                render();
            } catch (Exception error) {
                Toast.makeText(this, "تعذر حفظ الحساب", Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    private JSONArray chartAccounts() throws JSONException {
        return store.chartAccounts();
    }

    private String nextAccountCode(JSONArray accounts) throws JSONException {
        int max = 0;
        for (int i = 0; i < accounts.length(); i++) {
            String code = accounts.getJSONObject(i).optString("code");
            try {
                max = Math.max(max, Integer.parseInt(code));
            } catch (NumberFormatException ignored) {
                // Custom non-numeric codes do not affect the suggested numeric code.
            }
        }
        int next = ((max / 100) + 1) * 100;
        String candidate = Integer.toString(next);
        while (hasCode(accounts, candidate)) {
            next += 100;
            candidate = Integer.toString(next);
        }
        return candidate;
    }

    private boolean hasCode(JSONArray items, String code) throws JSONException {
        for (int i = 0; i < items.length(); i++) {
            if (code.equals(items.getJSONObject(i).optString("code"))) {
                return true;
            }
        }
        return false;
    }

    private String nextPartyCode(JSONArray parties, String prefix) throws JSONException {
        int max = 0;
        for (int i = 0; i < parties.length(); i++) {
            String code = parties.getJSONObject(i).optString("code");
            if (code.startsWith(prefix)) {
                try {
                    max = Math.max(max, Integer.parseInt(code.substring(prefix.length())));
                } catch (NumberFormatException ignored) {
                    // Skip malformed legacy codes.
                }
            }
        }
        return String.format(Locale.US, "%s%04d", prefix, max + 1);
    }

    private String[] partyOptions(JSONArray parties) {
        String[] options = new String[parties.length()];
        for (int i = 0; i < parties.length(); i++) {
            JSONObject party = parties.optJSONObject(i);
            options[i] = party == null ? "" : party.optString("code")
                    + " • " + party.optString("name");
        }
        return options;
    }

    private ArrayList<JSONObject> journalPartyOptions() throws JSONException {
        ArrayList<JSONObject> options = new ArrayList<>();
        JSONObject none = new JSONObject();
        none.put("label", "بدون طرف");
        none.put("name", "");
        none.put("type", "");
        options.add(none);

        JSONArray customers = store.customers();
        for (int i = 0; i < customers.length(); i++) {
            JSONObject customer = customers.getJSONObject(i);
            JSONObject party = new JSONObject();
            party.put("label", "عميل | " + customer.optString("code")
                    + " • " + customer.optString("name"));
            party.put("name", customer.optString("name"));
            party.put("type", "عميل");
            options.add(party);
        }

        JSONArray suppliers = store.suppliers();
        for (int i = 0; i < suppliers.length(); i++) {
            JSONObject supplier = suppliers.getJSONObject(i);
            JSONObject party = new JSONObject();
            party.put("label", "مورد | " + supplier.optString("code")
                    + " • " + supplier.optString("name"));
            party.put("name", supplier.optString("name"));
            party.put("type", "مورد");
            options.add(party);
        }

        JSONArray accounts = chartAccounts();
        for (int i = 0; i < accounts.length(); i++) {
            JSONObject account = accounts.getJSONObject(i);
            JSONObject party = new JSONObject();
            party.put("label", "حساب | " + account.optString("code")
                    + " • " + account.optString("name"));
            party.put("name", account.optString("name"));
            party.put("type", "حساب");
            options.add(party);
        }
        return options;
    }

    private JSONObject selectedParty(JSONArray parties, Spinner spinner)
            throws JSONException {
        int index = spinner.getSelectedItemPosition();
        if (index < 0 || index >= parties.length()) {
            throw new IllegalArgumentException("Select a party.");
        }
        return parties.getJSONObject(index);
    }

    private void renderCustomers() {
        sectionHeader("العملاء", "عميل جديد",
                () -> showCustomerDialog());
        try {
            JSONArray customers = store.customers();
            if (customers.length() == 0) {
                content.addView(emptyState("لا يوجد عملاء",
                        "أضف العملاء برموز ثابتة قبل تسجيل فواتير البيع."));
                return;
            }
            for (int i = customers.length() - 1; i >= 0; i--) {
                JSONObject customer = customers.getJSONObject(i);
                LinearLayout card = card();
                card.addView(text(customer.optString("code") + " • "
                        + customer.optString("name"), 16, TEXT, true));
                card.addView(text("الهاتف: " + customer.optString("phone"),
                        13, MUTED, false), topMargin(4));
                content.addView(card, bottomMargin(8));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة العملاء", 14, RED, true));
        }
    }

    private void showCustomerDialog() {
        LinearLayout form = form();
        EditText code = input(form, "كود العميل");
        EditText name = input(form, "اسم العميل");
        EditText phone = input(form, "رقم الهاتف");
        try {
            code.setText(nextPartyCode(store.customers(), "C"));
        } catch (JSONException error) {
            Toast.makeText(this, "تعذر إنشاء كود العميل", Toast.LENGTH_SHORT).show();
        }
        AlertDialog dialog = dialog("عميل جديد", form, () -> {
            String customerCode = code.getText().toString().trim();
            String customerName = name.getText().toString().trim();
            if (customerCode.isEmpty() || customerName.isEmpty()) {
                Toast.makeText(this, "أدخل كود العميل واسمه", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                JSONArray customers = store.customers();
                for (int i = 0; i < customers.length(); i++) {
                    JSONObject existing = customers.getJSONObject(i);
                    if (customerCode.equals(existing.optString("code"))
                            || customerName.equalsIgnoreCase(
                            existing.optString("name").trim())) {
                        Toast.makeText(this, "كود العميل أو اسمه مستخدم بالفعل",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                }
                JSONObject customer = new JSONObject();
                customer.put("code", customerCode);
                customer.put("name", customerName);
                customer.put("phone", phone.getText().toString().trim());
                customer.put("createdAt", System.currentTimeMillis());
                store.addCustomer(customer);
                section = "شجرة الحسابات";
                render();
            } catch (JSONException error) {
                Toast.makeText(this, "تعذر حفظ العميل", Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    private void renderReports() {
        content.addView(text("التقارير المالية", 18, TEXT, true), bottomMargin(10));
        LinearLayout reportActions = row();
        reportActions.addView(actionButton("تصدير PDF", this::requestAccountingPdfReport));
        content.addView(reportActions, bottomMargin(10));
        try {
            content.addView(summaryCard("مبيعات الفواتير",
                    store.sumInvoices(), PRIMARY), bottomMargin(8));
            content.addView(summaryCard("المشتريات",
                    store.sumPurchases(), RED), bottomMargin(8));
            content.addView(summaryCard("المصاريف",
                    store.sumExpenses(), RED), bottomMargin(8));
            content.addView(summaryCard("قيمة المخزون",
                    store.inventoryValue(), PRIMARY), bottomMargin(8));
            double supplierBalance = Math.max(0,
                    -accountBalanceByName("الموردون"));
            content.addView(summaryCard("ذمم الموردين من الأستاذ",
                    supplierBalance, RED), bottomMargin(8));
            double netIncome = ledgerProfit();
            content.addView(summaryCard("صافي نتيجة الأستاذ",
                    netIncome, netIncome >= 0 ? GREEN : RED), bottomMargin(8));
        } catch (JSONException error) {
            content.addView(text("تعذر إنشاء التقرير", 14, RED, true));
        }
    }

    private double ledgerProfit() throws JSONException {
        double revenue = 0;
        double expenses = 0;
        JSONArray accounts = chartAccounts();
        for (int i = 0; i < accounts.length(); i++) {
            JSONObject account = accounts.getJSONObject(i);
            double balance = store.accountBalance(account.optString("code"));
            String type = account.optString("type");
            if ("إيرادات".equals(type)) {
                revenue -= balance;
            } else if ("مصروفات".equals(type)
                    || "مصاريف تشغيلية".equals(type)) {
                expenses += balance;
            }
        }
        return revenue - expenses;
    }

    private double accountBalanceByName(String name) throws JSONException {
        JSONArray accounts = chartAccounts();
        for (int i = 0; i < accounts.length(); i++) {
            JSONObject account = accounts.getJSONObject(i);
            if (name.equals(account.optString("name"))) {
                return store.accountBalance(account.optString("code"));
            }
        }
        return 0;
    }

    private void renderJournal() {
        sectionHeader("قيود اليومية", "قيد يومية جديد",
                () -> showJournalEntryDialog());
        try {
            JSONArray entries = store.journal();
            if (entries.length() == 0) {
                content.addView(emptyState("لا توجد قيود",
                        "تضاف القيود تلقائيًا عند تسجيل المبيعات والمشتريات والمصاريف."));
                return;
            }
            for (int i = entries.length() - 1; i >= 0; i--) {
                JSONObject line = entries.getJSONObject(i);
                LinearLayout card = card();
                card.addView(text(line.optString("date")
                                + " • قيد " + line.optString("reference"),
                        13, MUTED, true));
                card.addView(text(line.optString("accountCode") + " • "
                                + line.optString("account"), 16, TEXT, true),
                        topMargin(4));
                card.addView(text(line.optString("description"), 13, MUTED, false),
                        topMargin(3));
                if (!line.optString("partyCode").isEmpty()) {
                    card.addView(text(line.optString("partyCode") + " • "
                            + line.optString("party"), 13, MUTED, false),
                            topMargin(3));
                }
                double debit = line.optDouble("debit", 0);
                double credit = line.optDouble("credit", 0);
                card.addView(text("مدين " + money(debit)
                                + " • دائن " + money(credit) + " ر.س",
                        14, debit > 0 ? PRIMARY : RED, true), topMargin(4));
                content.addView(card, bottomMargin(8));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة القيود", 14, RED, true));
        }
    }

    private void showJournalEntryDialog() {
        LinearLayout form = form();
        JSONArray accounts;
        try {
            accounts = chartAccounts();
        } catch (JSONException error) {
            Toast.makeText(this, "تعذر قراءة شجرة الحسابات", Toast.LENGTH_SHORT).show();
            return;
        }
        if (accounts.length() < 2) {
            Toast.makeText(this, "أضف حسابين على الأقل قبل تسجيل القيد",
                    Toast.LENGTH_LONG).show();
            return;
        }
        String[] options = new String[accounts.length()];
        try {
            for (int i = 0; i < accounts.length(); i++) {
                JSONObject account = accounts.getJSONObject(i);
                options[i] = account.optString("code") + " • "
                        + account.optString("name");
            }
        } catch (JSONException error) {
            Toast.makeText(this, "تعذر قراءة الحسابات", Toast.LENGTH_SHORT).show();
            return;
        }
        EditText reference = input(form, "رقم / مرجع القيد");
        reference.setText("JE-" + System.currentTimeMillis());
        EditText description = input(form, "شرح القيد");
        Spinner debitAccount = spinner(form, options);
        Spinner creditAccount = spinner(form, options);
        if (accounts.length() > 1) {
            creditAccount.setSelection(1);
        }
        ArrayList<JSONObject> journalParties = journalPartyOptions();
        String[] journalPartyLabels = new String[journalParties.size()];
        for (int i = 0; i < journalParties.size(); i++) {
            journalPartyLabels[i] = journalParties.get(i).optString("label");
        }
        form.addView(text("الطرف المرتبط بالقيد (اختياري)", 13, MUTED, true),
                topMargin(10));
        Spinner journalParty = spinner(form, journalPartyLabels);
        EditText amount = input(form, "المبلغ (ر.س)");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        final String[] date = {today()};
        Button dateButton = button("التاريخ: " + date[0], PRIMARY, Color.WHITE);
        dateButton.setOnClickListener(v -> chooseDate(dateButton, date));
        form.addView(dateButton, topMargin(8));

        AlertDialog dialog = dialog("قيد يومية جديد", form, () -> {
            String referenceValue = reference.getText().toString().trim();
            String descriptionValue = description.getText().toString().trim();
            String amountText = amount.getText().toString().trim();
            if (referenceValue.isEmpty() || descriptionValue.isEmpty()
                    || amountText.isEmpty()) {
                Toast.makeText(this, "أدخل المرجع والشرح والمبلغ",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                JSONObject debit = selectedParty(accounts, debitAccount);
                JSONObject credit = selectedParty(accounts, creditAccount);
                if (debit.optString("code").equals(credit.optString("code"))) {
                    Toast.makeText(this, "اختر حسابين مختلفين للقيد",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                double value = Double.parseDouble(amountText);
                if (Double.isNaN(value) || Double.isInfinite(value) || value <= 0) {
                    Toast.makeText(this, "المبلغ يجب أن يكون أكبر من صفر",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                JSONObject selectedParty = journalParties.get(
                        journalParty.getSelectedItemPosition());
                store.addJournalEntry(date[0], referenceValue, descriptionValue,
                        selectedParty.optString("name"),
                        selectedParty.optString("type"),
                        debit.optString("code"), credit.optString("code"), value);
                section = "قيود اليومية";
                render();
            } catch (Exception error) {
                Toast.makeText(this, "تعذر حفظ القيد؛ راجع الحسابات والمبلغ",
                        Toast.LENGTH_LONG).show();
            }
        });
        dialog.show();
    }

    private void renderAccountStatement() {
        content.addView(text("كشف حساب الأستاذ", 18, TEXT, true), bottomMargin(8));
        try {
            JSONArray accounts = chartAccounts();
            if (accounts.length() == 0) {
                content.addView(emptyState("لا توجد حسابات",
                        "أضف حسابات من شجرة الحسابات أولًا."));
                return;
            }
            String[] options = new String[accounts.length()];
            int selectedIndex = 0;
            for (int i = 0; i < accounts.length(); i++) {
                JSONObject account = accounts.getJSONObject(i);
                options[i] = account.optString("code") + " • "
                        + account.optString("name");
                if (selectedAccountCode.equals(account.optString("code"))) {
                    selectedIndex = i;
                }
            }
            if (selectedAccountCode.isEmpty()) {
                selectedAccountCode = accounts.getJSONObject(0).optString("code");
            }
            LinearLayout selector = form();
            Spinner accountSpinner = spinner(selector, options);
            accountSpinner.setSelection(selectedIndex);
            Button showButton = button("عرض كشف الحساب", PRIMARY, Color.WHITE);
            showButton.setOnClickListener(v -> {
                try {
                    selectedAccountCode = accounts.getJSONObject(
                            accountSpinner.getSelectedItemPosition()).optString("code");
                        render();
                } catch (JSONException error) {
                    Toast.makeText(this, "تعذر اختيار الحساب", Toast.LENGTH_SHORT).show();
                }
            });
            selector.addView(showButton, topMargin(8));
            content.addView(selector, bottomMargin(10));

            JSONObject selected = accountAt(accounts, selectedAccountCode);
            if (selected == null) {
                return;
            }
            content.addView(text(selected.optString("code") + " • "
                    + selected.optString("name"), 16, PRIMARY, true), bottomMargin(6));
            double running = store.openingBalance(selectedAccountCode);
            content.addView(summaryCard("الرصيد الافتتاحي", running,
                    running >= 0 ? PRIMARY : RED), bottomMargin(8));
            double totalDebit = 0;
            double totalCredit = 0;
            java.util.ArrayList<JSONObject> lines = store.journalLines();
            for (JSONObject line : lines) {
                if (!selectedAccountCode.equals(line.optString("accountCode"))) {
                    continue;
                }
                double debit = line.optDouble("debit", 0);
                double credit = line.optDouble("credit", 0);
                running += debit - credit;
                totalDebit += debit;
                totalCredit += credit;
                LinearLayout card = card();
                card.addView(text(line.optString("date") + " • "
                        + line.optString("reference"), 13, MUTED, true));
                card.addView(text(line.optString("description"), 15, TEXT, true),
                        topMargin(4));
                card.addView(text("مدين " + money(debit)
                        + " • دائن " + money(credit) + " • رصيد "
                        + money(running) + " ر.س", 14, PRIMARY, true),
                        topMargin(4));
                content.addView(card, bottomMargin(8));
            }
            content.addView(summaryCard("إجمالي المدين", totalDebit, PRIMARY),
                    topMargin(6));
            content.addView(summaryCard("إجمالي الدائن", totalCredit, RED),
                    topMargin(6));
            content.addView(summaryCard("الرصيد الختامي", running,
                    running >= 0 ? GREEN : RED), topMargin(6));
        } catch (JSONException error) {
            content.addView(text("تعذر إنشاء كشف الحساب", 14, RED, true));
        }
    }

    private JSONObject accountAt(JSONArray accounts, String code) throws JSONException {
        for (int i = 0; i < accounts.length(); i++) {
            JSONObject account = accounts.getJSONObject(i);
            if (code.equals(account.optString("code"))) {
                return account;
            }
        }
        return null;
    }

    private void renderCustomerStatement() {
        content.addView(text("كشف حساب عميل", 18, TEXT, true), bottomMargin(8));
        try {
            JSONArray customers = store.customers();
            if (customers.length() == 0) {
                content.addView(emptyState("لا يوجد عملاء",
                        "أضف العملاء من تبويب العملاء أولًا."));
                return;
            }
            for (int i = 0; i < customers.length(); i++) {
                JSONObject customer = customers.getJSONObject(i);
                double balance = store.partyBalance("عميل",
                        customer.optString("code"));
                LinearLayout card = card();
                card.addView(text(customer.optString("code") + " • "
                        + customer.optString("name"), 16, TEXT, true));
                card.addView(text("الرصيد المستحق: "
                                + money(Math.max(0, balance)) + " ر.س",
                        14, balance > 0 ? RED : GREEN, true),
                        topMargin(4));
                content.addView(card, bottomMargin(8));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر إنشاء كشف العملاء", 14, RED, true));
        }
    }

    private void renderSupplierStatement() {
        content.addView(text("كشف حساب مورد", 18, TEXT, true), bottomMargin(8));
        try {
            JSONArray suppliers = store.suppliers();
            if (suppliers.length() == 0) {
                content.addView(emptyState("لا يوجد موردون",
                        "أضف موردًا أو سجّل فاتورة شراء."));
                return;
            }
            for (int i = 0; i < suppliers.length(); i++) {
                JSONObject supplier = suppliers.getJSONObject(i);
                String name = supplier.optString("name", "").trim();
                if (name.isEmpty()) {
                    continue;
                }
                LinearLayout card = card();
                card.addView(text(supplier.optString("code") + " • " + name,
                        16, TEXT, true));
                card.addView(text("الرصيد المستحق: "
                                + money(store.partyBalance("مورد",
                                supplier.optString("code"))
                                * -1 + supplier.optDouble("balance", 0))
                                + " ر.س",
                        14, RED, true), topMargin(4));
                content.addView(card, bottomMargin(8));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر إنشاء كشف الموردين", 14, RED, true));
        }
    }

    private void renderCustomerBalances() {
        content.addView(text("ميزان عملاء تفصيلي", 18, TEXT, true), bottomMargin(8));
        try {
            JSONArray customers = store.customers();
            if (customers.length() == 0) {
                content.addView(emptyState("لا توجد أرصدة عملاء",
                        "أضف العملاء وسجّل المبيعات."));
                return;
            }
            double total = 0;
            for (int i = 0; i < customers.length(); i++) {
                JSONObject customer = customers.getJSONObject(i);
                double balance = store.partyBalance("عميل",
                        customer.optString("code"));
                total += balance;
                LinearLayout card = card();
                card.addView(text(customer.optString("code") + " • "
                        + customer.optString("name"), 16, TEXT, true));
                card.addView(text(money(balance) + " ر.س",
                        15, balance > 0 ? RED : GREEN, true), topMargin(4));
                content.addView(card, bottomMargin(8));
            }
            content.addView(summaryCard("إجمالي ميزان العملاء", total, RED),
                    topMargin(6));
        } catch (JSONException error) {
            content.addView(text("تعذر إنشاء ميزان العملاء", 14, RED, true));
        }
    }

    private void renderSupplierBalances() {
        content.addView(text("ميزان موردين تفصيلي", 18, TEXT, true), bottomMargin(8));
        try {
            JSONArray suppliers = store.suppliers();
            if (suppliers.length() == 0) {
                content.addView(emptyState("لا توجد أرصدة موردين",
                        "ستظهر الأرصدة بعد تسجيل المشتريات."));
                return;
            }
            double total = 0;
            for (int i = 0; i < suppliers.length(); i++) {
                JSONObject supplier = suppliers.getJSONObject(i);
                String name = supplier.optString("name", "").trim();
                double balance = supplier.optDouble("balance", 0)
                        - store.partyBalance("مورد", supplier.optString("code"));
                total += balance;
                LinearLayout card = card();
                card.addView(text(supplier.optString("code") + " • " + name,
                        16, TEXT, true));
                card.addView(text(money(balance) + " ر.س",
                        15, RED, true), topMargin(4));
                content.addView(card, bottomMargin(8));
            }
            content.addView(summaryCard("إجمالي ميزان الموردين", total, RED),
                    topMargin(6));
        } catch (JSONException error) {
            content.addView(text("تعذر إنشاء ميزان الموردين", 14, RED, true));
        }
    }

    private void renderTrialBalance() {
        content.addView(text("ميزان المراجعة", 18, TEXT, true), bottomMargin(8));
        try {
            double totalDebit = 0;
            double totalCredit = 0;
            JSONArray accounts = chartAccounts();
            for (int i = 0; i < accounts.length(); i++) {
                JSONObject account = accounts.getJSONObject(i);
                double balance = store.accountBalance(account.optString("code"));
                if (Math.abs(balance) < 0.005) {
                    continue;
                }
                double debit = balance > 0 ? balance : 0;
                double credit = balance < 0 ? -balance : 0;
                totalDebit += debit;
                totalCredit += credit;
                LinearLayout card = card();
                card.addView(text(account.optString("code") + " • "
                        + account.optString("name"), 16, TEXT, true));
                card.addView(text("مدين " + money(debit)
                                + " • دائن " + money(credit) + " ر.س",
                        14, debit > 0 ? PRIMARY : RED, true), topMargin(4));
                content.addView(card, bottomMargin(8));
            }
            content.addView(summaryCard("إجمالي مدين",
                    totalDebit, PRIMARY), topMargin(6));
            content.addView(summaryCard("إجمالي دائن",
                    totalCredit, RED), bottomMargin(8));
            content.addView(summaryCard("فرق ميزان المراجعة",
                    totalDebit - totalCredit,
                    Math.abs(totalDebit - totalCredit) < 0.01 ? GREEN : RED),
                    bottomMargin(8));
        } catch (JSONException error) {
            content.addView(text("تعذر إنشاء ميزان المراجعة", 14, RED, true));
        }
    }

    private void renderBalanceSheet() {
        sectionHeader("الميزانية العمومية", "شجرة الحسابات",
                () -> {
                    section = "شجرة الحسابات";
                    render();
                });
        try {
            double assets = 0;
            double liabilities = 0;
            double equity = 0;
            double revenue = 0;
            double expenses = 0;
            JSONArray accounts = chartAccounts();
            for (int i = 0; i < accounts.length(); i++) {
                JSONObject account = accounts.getJSONObject(i);
                double balance = store.accountBalance(account.optString("code"));
                String type = account.optString("type");
                if ("أصول".equals(type)) {
                    assets += balance;
                } else if ("خصوم".equals(type)) {
                    liabilities -= balance;
                } else if ("حقوق ملكية".equals(type)) {
                    equity -= balance;
                } else if ("إيرادات".equals(type)) {
                    revenue -= balance;
                } else if ("مصروفات".equals(type)
                        || "مصاريف تشغيلية".equals(type)) {
                    expenses += balance;
                }
            }
            double profit = revenue - expenses;
            equity += profit;
            double difference = assets - liabilities - equity;

            content.addView(text("الأصول", 16, PRIMARY, true), bottomMargin(6));
            content.addView(summaryCard("إجمالي الأصول", assets, GREEN), bottomMargin(10));
            content.addView(text("الخصوم", 16, RED, true), bottomMargin(6));
            content.addView(summaryCard("إجمالي الخصوم", liabilities, RED),
                    bottomMargin(10));
            content.addView(text("حقوق الملكية", 16, GREEN, true), bottomMargin(6));
            content.addView(summaryCard("حقوق الملكية بعد نتيجة الفترة",
                    equity, equity >= 0 ? GREEN : RED), bottomMargin(6));
            content.addView(summaryCard("الإيرادات", revenue, GREEN), bottomMargin(6));
            content.addView(summaryCard("المصروفات", expenses, RED), bottomMargin(6));
            content.addView(summaryCard("صافي نتيجة الفترة",
                    profit, profit >= 0 ? GREEN : RED), bottomMargin(10));
            content.addView(summaryCard("فرق الميزانية",
                    difference, Math.abs(difference) < 0.01 ? GREEN : RED),
                    bottomMargin(6));
        } catch (JSONException error) {
            content.addView(text("تعذر إعداد الميزانية العمومية", 14, RED, true));
        }
    }

    private void showPurchaseDialog() {
        LinearLayout form = form();
        JSONArray suppliers;
        try {
            suppliers = store.suppliers();
            if (suppliers.length() == 0) {
                Toast.makeText(this, "أضف المورد أولًا من تبويب الموردون",
                        Toast.LENGTH_LONG).show();
                return;
            }
        } catch (JSONException error) {
            Toast.makeText(this, "تعذر قراءة الموردين", Toast.LENGTH_SHORT).show();
            return;
        }
        Spinner supplier = spinner(form, partyOptions(suppliers));
        EditText itemName = input(form, "اسم الصنف المشتري");
        EditText quantity = input(form, "الكمية");
        EditText amount = input(form, "قيمة فاتورة الشراء (ر.س)");
        quantity.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amount.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner status = spinner(form, new String[]{"مدفوعة", "غير مدفوعة"});
        final String[] date = {today()};
        Button dateButton = button("التاريخ: " + date[0], 239, PRIMARY);
        dateButton.setOnClickListener(v -> chooseDate(dateButton, date));
        form.addView(dateButton, topMargin(8));

        AlertDialog dialog = dialog("فاتورة شراء", form, () -> {
            if (amount.getText().toString().trim().isEmpty()
                    || itemName.getText().toString().trim().isEmpty()) {
                Toast.makeText(this, "أكمل بيانات الصنف والقيمة",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                JSONObject selectedSupplier = selectedParty(suppliers, supplier);
                String supplierName = selectedSupplier.optString("name");
                double purchaseAmount = Double.parseDouble(
                        amount.getText().toString().trim());
                double purchasedQuantity = parseAmount(quantity);
                if (!isPositiveFinite(purchaseAmount)
                        || !isPositiveFinite(purchasedQuantity)) {
                    Toast.makeText(this, "القيمة والكمية يجب أن تكونا أكبر من صفر",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                JSONObject purchase = new JSONObject();
                JSONArray purchases = store.purchases();
                purchase.put("number", store.nextNumber(purchases));
                purchase.put("supplierCode", selectedSupplier.optString("code"));
                purchase.put("supplier", supplierName);
                purchase.put("item", itemName.getText().toString().trim());
                purchase.put("quantity", purchasedQuantity);
                purchase.put("amount", purchaseAmount);
                purchase.put("status", status.getSelectedItem().toString());
                purchase.put("date", date[0]);
                purchase.put("createdAt", System.currentTimeMillis());
                store.addPurchase(purchase);

                addOrUpdateInventory(itemName.getText().toString().trim(),
                        purchasedQuantity, purchaseAmount);

                findOrCreateSupplier(supplierName);
                store.addJournalEntry(
                        date[0],
                        "شراء-" + purchase.optInt("number"),
                        "فاتورة شراء " + itemName.getText().toString().trim(),
                        supplierName,
                        "مورد",
                        "المخزون",
                        "مدفوعة".equals(status.getSelectedItem().toString())
                                ? "النقدية والبنوك" : "الموردون",
                        purchaseAmount);
                section = "المشتريات";
                render();
            } catch (Exception error) {
                Toast.makeText(this, "تحقق من بيانات الشراء", Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    private void showInventoryDialog() {
        LinearLayout form = form();
        EditText name = input(form, "اسم الصنف");
        EditText quantity = input(form, "الكمية الافتتاحية");
        EditText cost = input(form, "تكلفة الوحدة (ر.س)");
        quantity.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        cost.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        AlertDialog dialog = dialog("صنف مخزني", form, () -> {
            if (name.getText().toString().trim().isEmpty()) {
                Toast.makeText(this, "أدخل اسم الصنف", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                double qty = parseAmount(quantity);
                double unitCost = parseAmount(cost);
                if (!isNonNegativeFinite(qty) || !isNonNegativeFinite(unitCost)) {
                    Toast.makeText(this, "أدخل كمية وتكلفة صحيحتين",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                JSONArray items = store.inventory();
                int existing = findInventoryIndex(items,
                        name.getText().toString().trim());
                if (existing >= 0) {
                    Toast.makeText(this, "الصنف موجود؛ سجّل الكمية الإضافية من المشتريات",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                JSONObject item = new JSONObject();
                item.put("number", store.nextNumber(items));
                item.put("name", name.getText().toString().trim());
                item.put("quantity", qty);
                item.put("cost", unitCost);
                item.put("updatedAt", System.currentTimeMillis());
                items.put(item);
                store.saveInventory(items);
                double openingValue = qty * unitCost;
                if (openingValue > 0) {
                    store.addJournalEntry(today(),
                            "OPEN-INV-" + item.optInt("number"),
                            "رصيد افتتاحي للمخزون " + item.optString("name"),
                            "", "", "المخزون", "رأس المال", openingValue);
                }
                section = "المخزون";
                render();
            } catch (Exception error) {
                Toast.makeText(this, "تحقق من كمية وتكلفة الصنف",
                        Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    private void showSupplierDialog() {
        LinearLayout form = form();
        EditText code = input(form, "كود المورد");
        EditText name = input(form, "اسم المورد");
        EditText phone = input(form, "رقم الهاتف");
        EditText balance = input(form, "الرصيد الافتتاحي المستحق");
        EditText note = input(form, "ملاحظات");
        balance.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        try {
            code.setText(nextPartyCode(store.suppliers(), "V"));
        } catch (JSONException error) {
            Toast.makeText(this, "تعذر إنشاء كود المورد", Toast.LENGTH_SHORT).show();
        }

        AlertDialog dialog = dialog("مورد جديد", form, () -> {
            String supplierCode = code.getText().toString().trim();
            String supplierName = name.getText().toString().trim();
            if (supplierCode.isEmpty() || supplierName.isEmpty()) {
                Toast.makeText(this, "أدخل كود المورد واسمه", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                JSONArray suppliers = store.suppliers();
                for (int i = 0; i < suppliers.length(); i++) {
                    JSONObject existing = suppliers.getJSONObject(i);
                    if (supplierCode.equals(existing.optString("code"))
                            || supplierName.equalsIgnoreCase(
                            existing.optString("name").trim())) {
                        Toast.makeText(this, "كود المورد أو اسمه مستخدم بالفعل",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                }
                JSONObject supplier = new JSONObject();
                supplier.put("number", store.nextNumber(suppliers));
                supplier.put("code", supplierCode);
                supplier.put("name", supplierName);
                supplier.put("phone", phone.getText().toString().trim());
                supplier.put("openingPosted", true);
                double openingBalance = parseAmount(balance);
                if (!isNonNegativeFinite(openingBalance)) {
                    Toast.makeText(this, "الرصيد الافتتاحي لا يمكن أن يكون سالبًا",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                supplier.put("balance", 0);
                supplier.put("note", note.getText().toString().trim());
                supplier.put("createdAt", System.currentTimeMillis());
                store.addSupplier(supplier);
                if (openingBalance > 0) {
                    store.addJournalEntry(today(), "OPEN-" + supplierCode,
                            "الرصيد الافتتاحي للمورد " + supplierName,
                            supplierName, "مورد", "رأس المال", "الموردون",
                            openingBalance);
                }
                section = "الموردون";
                render();
            } catch (Exception error) {
                Toast.makeText(this, "تحقق من بيانات المورد", Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    private void showOpeningBalanceDialog() {
        LinearLayout form = form();
        EditText assets = input(form, "أصول افتتاحية (ر.س)");
        EditText liabilities = input(form, "خصوم افتتاحية (ر.س)");
        EditText equity = input(form, "حقوق ملكية افتتاحية (ر.س)");
        assets.setText(formatOpening(store.openingAssets()));
        liabilities.setText(formatOpening(store.openingLiabilities()));
        equity.setText(formatOpening(store.openingEquity()));
        for (EditText field : new EditText[]{assets, liabilities, equity}) {
            field.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_FLAG_DECIMAL
                    | InputType.TYPE_NUMBER_FLAG_SIGNED);
        }
        AlertDialog dialog = dialog("أرصدة الافتتاح", form, () -> {
            try {
                store.saveOpeningBalances(
                        parseAmount(assets),
                        parseAmount(liabilities),
                        parseAmount(equity));
                section = "الميزانية العمومية";
                render();
            } catch (Exception error) {
                Toast.makeText(this, "تحقق من الأرصدة الافتتاحية",
                        Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    private void addOrUpdateInventory(String name, double quantity,
                                      double purchaseAmount)
            throws JSONException {
        if (quantity <= 0) {
            quantity = 0;
        }
        JSONArray items = store.inventory();
        int index = findInventoryIndex(items, name);
        JSONObject item = index >= 0 ? items.getJSONObject(index) : new JSONObject();
        double oldQuantity = item.optDouble("quantity", 0);
        double oldCost = item.optDouble("cost", 0);
        double newQuantity = oldQuantity + quantity;
        double unitCost = newQuantity > 0
                ? (oldQuantity * oldCost + purchaseAmount) / newQuantity : oldCost;
        item.put("number", index >= 0 ? item.optInt("number") : store.nextNumber(items));
        item.put("name", name);
        item.put("quantity", newQuantity);
        item.put("cost", unitCost);
        item.put("updatedAt", System.currentTimeMillis());
        if (index >= 0) {
            items.put(index, item);
        } else {
            items.put(item);
        }
        store.saveInventory(items);
    }

    private int findInventoryIndex(JSONArray items, String name) throws JSONException {
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            if (name.equals(item.optString("name"))) {
                return i;
            }
        }
        return -1;
    }

    private JSONObject findOrCreateSupplier(String name) throws JSONException {
        JSONArray items = store.suppliers();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            if (name.equals(item.optString("name"))) {
                return item;
            }
        }
        JSONObject item = new JSONObject();
        item.put("number", store.nextNumber(items));
        item.put("code", nextPartyCode(items, "V"));
        item.put("name", name);
        item.put("phone", "");
        item.put("balance", 0);
        item.put("note", "");
        item.put("createdAt", System.currentTimeMillis());
        items.put(item);
        store.put("suppliers", items);
        return item;
    }

    private String expenseAccountName(String category) {
        switch (category) {
            case "رواتب":
                return "الرواتب";
            case "إيجار":
                return "الإيجار";
            case "كهرباء وماء":
                return "الكهرباء والماء";
            case "نقل":
            case "صيانة":
            case "مواد تشغيل":
                return "مصروفات تشغيلية";
            default:
                return "المصاريف";
        }
    }

    private String formatOpening(double value) {
        DecimalFormat format = new DecimalFormat("0.##");
        return format.format(value);
    }

    private void requestAccountingPdfReport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_TITLE, "accounting-financial-reports.pdf");
        startActivityForResult(intent, REQUEST_ACCOUNTING_PDF);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_ACCOUNTING_PDF
                || resultCode != RESULT_OK
                || data == null
                || data.getData() == null) {
            return;
        }
        try {
            Uri uri = data.getData();
            OutputStream output = getContentResolver().openOutputStream(uri);
            if (output == null) {
                throw new IOException("تعذر فتح مكان حفظ التقرير");
            }
            try (OutputStream stream = output) {
                AccountingPdfReport.write(stream, store,
                        currentCompanyName() + " • " + currentCompanyType());
            }
            Toast.makeText(this, "تم إنشاء تقرير PDF المحاسبي",
                    Toast.LENGTH_LONG).show();
        } catch (IOException | JSONException error) {
            Toast.makeText(this, "تعذر إنشاء تقرير PDF",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void renderTransfers() {
        sectionHeader("التحويلات", "تحويل جديد",
                () -> showTransferDialog());
        try {
            JSONArray items = store.transfers();
            if (items.length() == 0) {
                content.addView(emptyState("لا توجد تحويلات", "سجّل أول تحويل."));
                return;
            }
            for (int i = items.length() - 1; i >= 0; i--) {
                JSONObject item = items.getJSONObject(i);
                LinearLayout card = card();
                card.addView(text("تحويل رقم " + item.optInt("number"),
                        13, MUTED, true));
                card.addView(text(item.optString("party"), 16, TEXT, true), topMargin(4));
                card.addView(text(item.optString("type") + " • "
                                + money(item.optDouble("amount")) + " ر.س",
                        15, "وارد".equals(item.optString("type")) ? GREEN : RED, true),
                        topMargin(4));
                card.addView(text("من: " + item.optString("from")
                                + " • إلى: " + item.optString("to")
                                + " • " + item.optString("date"),
                        13, MUTED, false), topMargin(4));
                content.addView(card, bottomMargin(10));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة التحويلات", 14, RED, true));
        }
    }

    private void renderExpenses() {
        sectionHeader("المصاريف", "مصروف جديد",
                () -> showExpenseDialog());
        try {
            JSONArray items = store.expenses();
            if (items.length() == 0) {
                content.addView(emptyState("لا توجد مصاريف", "سجّل أول مصروف."));
                return;
            }
            for (int i = items.length() - 1; i >= 0; i--) {
                JSONObject item = items.getJSONObject(i);
                LinearLayout card = card();
                card.addView(text("مصروف رقم " + item.optInt("number"),
                        13, MUTED, true));
                card.addView(text(item.optString("category"), 16, TEXT, true), topMargin(4));
                card.addView(text(money(item.optDouble("amount")) + " ر.س",
                        16, RED, true), topMargin(4));
                card.addView(text(item.optString("note") + " • " + item.optString("date"),
                        13, MUTED, false), topMargin(4));
                content.addView(card, bottomMargin(10));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة المصاريف", 14, RED, true));
        }
    }

    private void renderProduction() {
        sectionHeader("تكلفة التصنيع", "دفعة تصنيع",
                () -> showProductionDialog());
        try {
            JSONArray items = store.production();
            if (items.length() == 0) {
                content.addView(emptyState("لا توجد دفعات تصنيع",
                        "أدخل مواد وعمالة ومصروفات تشغيل لحساب تكلفة الوحدة."));
                return;
            }
            for (int i = items.length() - 1; i >= 0; i--) {
                JSONObject item = items.getJSONObject(i);
                LinearLayout card = card();
                card.addView(text("دفعة رقم " + item.optInt("number"),
                        13, MUTED, true));
                card.addView(text(item.optString("product"), 16, TEXT, true), topMargin(4));
                card.addView(text("تكلفة الوحدة: "
                                + money(item.optDouble("unitCost")) + " ر.س",
                        16, PRIMARY, true), topMargin(4));
                card.addView(text("الكمية " + formatQuantity(item.optDouble("quantity"))
                                + " • مواد " + money(item.optDouble("materials"))
                                + " • عمالة " + money(item.optDouble("labor"))
                                + " • تشغيل " + money(item.optDouble("indirect")),
                        13, MUTED, false), topMargin(4));
                content.addView(card, bottomMargin(10));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة دفعات التصنيع", 14, RED, true));
        }
    }

    private void showInvoiceDialog() {
        LinearLayout form = form();
        JSONArray customers;
        try {
            customers = store.customers();
            if (customers.length() == 0) {
                Toast.makeText(this, "أضف العميل أولًا من تبويب العملاء",
                        Toast.LENGTH_LONG).show();
                return;
            }
        } catch (JSONException error) {
            Toast.makeText(this, "تعذر قراءة العملاء", Toast.LENGTH_SHORT).show();
            return;
        }
        Spinner customer = spinner(form, partyOptions(customers));
        EditText amount = input(form, "قيمة الفاتورة (ر.س)");
        EditText paidAmount = input(form, "المبلغ المحصل (للفاتورة الجزئية)");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        paidAmount.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner status = spinner(form, new String[]{"مدفوعة", "غير مدفوعة", "جزئية"});
        final String[] date = {today()};
        Button dateButton = button("التاريخ: " + date[0], 239, PRIMARY);
        dateButton.setOnClickListener(v -> chooseDate(dateButton, date));
        form.addView(dateButton, topMargin(8));

        AlertDialog dialog = dialog("فاتورة جديدة", form,
                () -> saveInvoice(customers, customer, amount, paidAmount,
                        status, date[0]));
        dialog.show();
    }

    private void saveInvoice(JSONArray customers, Spinner customer, EditText amount,
                             EditText paidAmount, Spinner status, String date) {
        if (amount.getText().toString().trim().isEmpty()) {
            Toast.makeText(this, "أدخل قيمة الفاتورة", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            JSONObject selectedCustomer = selectedParty(customers, customer);
            JSONObject item = new JSONObject();
            JSONArray list = store.invoices();
            double invoiceAmount = Double.parseDouble(amount.getText().toString().trim());
            if (!isPositiveFinite(invoiceAmount)) {
                Toast.makeText(this, "قيمة الفاتورة يجب أن تكون أكبر من صفر",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            double collectedAmount;
            if ("مدفوعة".equals(status.getSelectedItem().toString())) {
                collectedAmount = invoiceAmount;
            } else if ("جزئية".equals(status.getSelectedItem().toString())) {
                collectedAmount = parseAmount(paidAmount);
                if (!isPositiveFinite(collectedAmount)
                        || collectedAmount >= invoiceAmount) {
                    Toast.makeText(this, "التحصيل الجزئي يجب أن يكون بين صفر وقيمة الفاتورة",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
            } else {
                collectedAmount = 0;
            }
            item.put("number", store.nextNumber(list));
            item.put("partyCode", selectedCustomer.optString("code"));
            item.put("party", selectedCustomer.optString("name"));
            item.put("amount", invoiceAmount);
            item.put("paidAmount", collectedAmount);
            item.put("status", status.getSelectedItem().toString());
            item.put("date", date);
            item.put("createdAt", System.currentTimeMillis());
            store.addInvoice(item);
            double saleAmount = item.optDouble("amount", 0);
            store.addJournalEntry(
                    date,
                    "بيع-" + item.optInt("number"),
                    "فاتورة مبيعات للعميل " + item.optString("party"),
                    item.optString("party"),
                    "عميل",
                    "العملاء",
                    "المبيعات",
                    saleAmount);
            if (collectedAmount > 0) {
                store.addJournalEntry(
                        date,
                        "تحصيل-" + item.optInt("number"),
                        "تحصيل فاتورة مبيعات",
                        item.optString("party"),
                        "عميل",
                        "النقدية والبنوك",
                        "العملاء",
                        collectedAmount);
            }
            section = "المبيعات";
            render();
        } catch (Exception error) {
            Toast.makeText(this, "قيمة الفاتورة غير صحيحة", Toast.LENGTH_SHORT).show();
        }
    }

    private void showTransferDialog() {
        LinearLayout form = form();
        EditText party = input(form, "الجهة / الحساب");
        Spinner type = spinner(form, new String[]{"وارد", "صادر"});
        JSONArray accounts;
        try {
            accounts = chartAccounts();
        } catch (JSONException error) {
            Toast.makeText(this, "تعذر قراءة شجرة الحسابات", Toast.LENGTH_SHORT).show();
            return;
        }
        Spinner from = spinner(form, partyOptions(accounts));
        Spinner to = spinner(form, partyOptions(accounts));
        if (accounts.length() > 1) {
            to.setSelection(1);
        }
        EditText amount = input(form, "قيمة التحويل (ر.س)");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        final String[] date = {today()};
        Button dateButton = button("التاريخ: " + date[0], 239, PRIMARY);
        dateButton.setOnClickListener(v -> chooseDate(dateButton, date));
        form.addView(dateButton, topMargin(8));

        AlertDialog dialog = dialog("تحويل جديد", form, () -> {
            if (amount.getText().toString().trim().isEmpty()) {
                Toast.makeText(this, "أدخل قيمة التحويل", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                JSONObject fromAccount = selectedParty(accounts, from);
                JSONObject toAccount = selectedParty(accounts, to);
                if (fromAccount.optString("code").equals(toAccount.optString("code"))) {
                    Toast.makeText(this, "اختر حسابين مختلفين للتحويل",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                JSONObject item = new JSONObject();
                JSONArray list = store.transfers();
                item.put("number", store.nextNumber(list));
                item.put("party", party.getText().toString().trim());
                item.put("type", type.getSelectedItem().toString());
                item.put("fromCode", fromAccount.optString("code"));
                item.put("from", fromAccount.optString("name"));
                item.put("toCode", toAccount.optString("code"));
                item.put("to", toAccount.optString("name"));
                double transferAmount = Double.parseDouble(
                        amount.getText().toString().trim());
                if (!isPositiveFinite(transferAmount)) {
                    Toast.makeText(this, "قيمة التحويل يجب أن تكون أكبر من صفر",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                item.put("amount", transferAmount);
                item.put("date", date[0]);
                item.put("createdAt", System.currentTimeMillis());
                store.addTransfer(item);
                store.addJournalEntry(
                        date[0],
                        "تحويل-" + item.optInt("number"),
                        "تحويل من " + item.optString("from")
                                + " إلى " + item.optString("to"),
                        item.optString("party"),
                        "حساب",
                        toAccount.optString("code"),
                        fromAccount.optString("code"),
                        transferAmount);
                section = "التحويلات";
                render();
            } catch (Exception error) {
                Toast.makeText(this, "قيمة التحويل غير صحيحة", Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    private void showExpenseDialog() {
        LinearLayout form = form();
        Spinner category = spinner(form, new String[]{
                "رواتب", "إيجار", "كهرباء وماء",
                "نقل", "صيانة", "مواد تشغيل", "أخرى"
        });
        EditText amount = input(form, "قيمة المصروف (ر.س)");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText note = input(form, "تفاصيل المصروف");
        final String[] date = {today()};
        Button dateButton = button("التاريخ: " + date[0], 239, PRIMARY);
        dateButton.setOnClickListener(v -> chooseDate(dateButton, date));
        form.addView(dateButton, topMargin(8));

        AlertDialog dialog = dialog("مصروف جديد", form, () -> {
            if (amount.getText().toString().trim().isEmpty()) {
                Toast.makeText(this, "أدخل قيمة المصروف", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                JSONObject item = new JSONObject();
                JSONArray list = store.expenses();
                item.put("number", store.nextNumber(list));
                item.put("category", category.getSelectedItem().toString());
                double expenseAmount = Double.parseDouble(
                        amount.getText().toString().trim());
                if (!isPositiveFinite(expenseAmount)) {
                    Toast.makeText(this, "قيمة المصروف يجب أن تكون أكبر من صفر",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                item.put("amount", expenseAmount);
                item.put("note", note.getText().toString().trim());
                item.put("date", date[0]);
                item.put("createdAt", System.currentTimeMillis());
                store.addExpense(item);
                store.addJournalEntry(
                        date[0],
                        "مصروف-" + item.optInt("number"),
                        "مصروف " + item.optString("category"),
                        item.optString("category"),
                        "مصروف",
                        expenseAccountName(item.optString("category")),
                        "النقدية والبنوك",
                        item.optDouble("amount", 0));
                section = "المصاريف";
                render();
            } catch (Exception error) {
                Toast.makeText(this, "قيمة المصروف غير صحيحة", Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    private void showProductionDialog() {
        LinearLayout form = form();
        EditText product = input(form, "اسم المنتج / البضاعة");
        EditText quantity = input(form, "الكمية المنتجة");
        EditText materials = input(form, "تكلفة المواد الخام");
        EditText labor = input(form, "تكلفة العمالة");
        EditText indirect = input(form, "المصاريف الصناعية غير المباشرة");
        quantity.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        for (EditText field : new EditText[]{materials, labor, indirect}) {
            field.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        }
        AlertDialog dialog = dialog("دفعة تصنيع", form, () -> {
            if (product.getText().toString().trim().isEmpty()) {
                Toast.makeText(this, "أدخل اسم المنتج", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                double quantityValue = parseAmount(quantity);
                double materialsValue = parseAmount(materials);
                double laborValue = parseAmount(labor);
                double indirectValue = parseAmount(indirect);
                if (quantityValue <= 0) {
                    Toast.makeText(this, "الكمية يجب أن تكون أكبر من صفر",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                JSONObject item = new JSONObject();
                JSONArray list = store.production();
                item.put("number", store.nextNumber(list));
                item.put("product", product.getText().toString().trim());
                item.put("quantity", quantityValue);
                item.put("materials", materialsValue);
                item.put("labor", laborValue);
                item.put("indirect", indirectValue);
                item.put("unitCost",
                        (materialsValue + laborValue + indirectValue) / quantityValue);
                item.put("createdAt", System.currentTimeMillis());
                item.put("date", today());
                store.addProduction(item);
                section = "التصنيع";
                render();
            } catch (Exception error) {
                Toast.makeText(this, "تحقق من بيانات تكلفة التصنيع",
                        Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    private AlertDialog dialog(String title, LinearLayout form, Runnable save) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(form)
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حفظ", null)
                .create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    int generationBeforeSave = renderGeneration;
                    save.run();
                    if (dialog.isShowing()
                            && renderGeneration != generationBeforeSave) {
                        dialog.dismiss();
                    }
                }));
        return dialog;
    }

    private void chooseDate(Button button, String[] date) {
        Calendar calendar = Calendar.getInstance();
        DatePickerDialog picker = new DatePickerDialog(this,
                (view, year, month, day) ->
                        dateButtonPressed(button, date, year, month, day),
                calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH));
        picker.show();
    }

    private void dateButtonPressed(Button button, String[] date,
                                   int year, int month, int day) {
        date[0] = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day);
        button.setText("التاريخ: " + date[0]);
    }

    private double parseAmount(EditText field) throws NumberFormatException {
        String value = field.getText().toString().trim();
        return value.isEmpty() ? 0 : Double.parseDouble(value);
    }

    private boolean isPositiveFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value) && value > 0;
    }

    private boolean isNonNegativeFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value) && value >= 0;
    }

    private LinearLayout sectionHeader(String title, String action, Runnable listener) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(text(title, 18, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        Button button = button(action, PRIMARY, Color.WHITE);
        button.setOnClickListener(v -> listener.run());
        header.addView(button);
        content.addView(header, bottomMargin(10));
        return header;
    }

    private LinearLayout summaryCard(String label, double amount, int color) {
        LinearLayout card = card();
        card.addView(text(label, 14, MUTED, false));
        card.addView(text(money(amount) + " ر.س", 20, color, true), topMargin(4));
        return card;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return row;
    }

    private Button actionButton(String label, Runnable listener) {
        Button button = button(label, PRIMARY, Color.WHITE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, dp(48), 1);
        params.setMargins(dp(4), 0, dp(4), 0);
        button.setLayoutParams(params);
        button.setOnClickListener(v -> listener.run());
        return button;
    }

    private LinearLayout form() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(8), dp(22), 0);
        return form;
    }

    private EditText input(LinearLayout form, String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setGravity(Gravity.RIGHT);
        form.addView(input, topMargin(6));
        return input;
    }

    private Spinner spinner(LinearLayout form, String[] values) {
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, values));
        form.addView(spinner, topMargin(6));
        return spinner;
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackgroundColor(Color.WHITE);
        card.setElevation(dp(2));
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return card;
    }

    private View emptyState(String title, String detail) {
        LinearLayout state = new LinearLayout(this);
        state.setOrientation(LinearLayout.VERTICAL);
        state.setGravity(Gravity.CENTER);
        state.setPadding(dp(20), dp(48), dp(20), dp(48));
        state.addView(text(title, 17, TEXT, true));
        state.addView(text(detail, 14, MUTED, false), topMargin(8));
        return state;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.RIGHT);
        if (bold) {
            view.setTypeface(null, android.graphics.Typeface.BOLD);
        }
        return view;
    }

    private Button button(String label, int background, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(foreground);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(background));
        button.setPadding(dp(10), 0, dp(10), 0);
        return button;
    }

    private LinearLayout.LayoutParams topMargin(int margin) {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(margin), 0, 0);
        return params;
    }

    private LinearLayout.LayoutParams bottomMargin(int margin) {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(margin));
        return params;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(
                Calendar.getInstance().getTime());
    }

    private String formatQuantity(double quantity) {
        DecimalFormat format = new DecimalFormat("0.###");
        return format.format(quantity);
    }

    private String money(double amount) {
        DecimalFormat format = new DecimalFormat("#,##0.00");
        return format.format(amount);
    }
}
