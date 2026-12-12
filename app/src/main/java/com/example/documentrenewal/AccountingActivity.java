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
    private String section = "نظرة عامة";
    private final String[] sections = {
            "نظرة عامة", "شجرة الحسابات", "المبيعات", "المشتريات", "المخزون",
            "الموردون", "قيود اليومية", "كشف عميل", "كشف مورد",
            "ميزان العملاء", "ميزان الموردين", "ميزان المراجعة",
            "الميزانية العمومية", "التقارير"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new AccountingStore(this);
        render();
    }

    private void render() {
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
            case "سجل المستندات":
                startActivity(new Intent(this, MainActivity.class));
                section = "نظرة عامة";
                render();
                break;
            default:
                renderOverview();
        }
    }

    private void renderOverview() {
        content.addView(text("ملخص الحسابات", 18, TEXT, true), bottomMargin(8));
        try {
            double sales = store.sumInvoices();
            double paid = store.sumPaidInvoices();
            double expenses = store.sumExpenses();
            double production = store.sumProduction();
            double incoming = store.sumTransfersIn();
            double outgoing = store.sumTransfersOut();
            double receivable = sales - paid;
            content.addView(summaryCard("إجمالي الفواتير", sales, PRIMARY));
            content.addView(summaryCard("المبالغ المحصلة", paid, GREEN), topMargin(8));
            content.addView(summaryCard("الذمم المستحقة", receivable, RED), topMargin(8));
            content.addView(summaryCard("المصاريف", expenses, RED), topMargin(8));
            content.addView(summaryCard("تكلفة التصنيع", production, PRIMARY), topMargin(8));
            content.addView(summaryCard("صافي التحويلات",
                    incoming - outgoing, incoming >= outgoing ? GREEN : RED), topMargin(8));

            LinearLayout actions = row();
            actions.addView(actionButton("فاتورة جديدة", () -> showInvoiceDialog()));
            actions.addView(actionButton("تحويل", () -> showTransferDialog()));
            actions.addView(actionButton("مصروف", () -> showExpenseDialog()));
            content.addView(actions, topMargin(14));
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة بيانات المحاسبة", 15, RED, true));
        }
    }

    private void renderInvoices() {
        content.addView(sectionHeader("الفواتير", "فاتورة جديدة",
                () -> showInvoiceDialog()));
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
                card.addView(text(item.optString("party"), 17, TEXT, true), topMargin(4));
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
        content.addView(sectionHeader("المشتريات", "فاتورة شراء",
                () -> showPurchaseDialog()));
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
                card.addView(text(item.optString("supplier"), 16, TEXT, true), topMargin(4));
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
        content.addView(sectionHeader("المخزون", "صنف جديد",
                () -> showInventoryDialog()));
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
        content.addView(sectionHeader("الموردون", "مورد جديد",
                () -> showSupplierDialog()));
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
                card.addView(text("مورد رقم " + item.optInt("number"),
                        13, MUTED, true));
                card.addView(text(item.optString("name"), 16, TEXT, true), topMargin(4));
                card.addView(text("الرصيد المستحق: "
                                + money(item.optDouble("balance")) + " ر.س",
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
        content.addView(sectionHeader("شجرة الحسابات", "حساب جديد",
                () -> showAccountDialog()));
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
                content.addView(card, bottomMargin(8));
            }
        } catch (JSONException error) {
            content.addView(text("تعذر قراءة شجرة الحسابات", 14, RED, true));
        }
    }

    private void showAccountDialog() {
        LinearLayout form = form();
        EditText code = input(form, "رمز الحساب");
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
                JSONObject account = new JSONObject();
                account.put("code", accountCode);
                account.put("name", accountName);
                account.put("type", type.getSelectedItem().toString());
                account.put("openingBalance", parseAmount(openingBalance));
                accounts.put(account);
                getSharedPreferences("accounting", MODE_PRIVATE).edit()
                        .putString("chart_accounts", accounts.toString())
                        .apply();
                section = "شجرة الحسابات";
                render();
            } catch (JSONException error) {
                Toast.makeText(this, "تعذر حفظ الحساب", Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    private JSONArray chartAccounts() throws JSONException {
        String raw = getSharedPreferences("accounting", MODE_PRIVATE)
                .getString("chart_accounts", null);
        if (raw == null) {
            JSONArray accounts = new JSONArray();
            String[][] defaults = {
                    {"1000", "النقدية والبنوك", "أصول"},
                    {"1100", "العملاء", "أصول"},
                    {"1200", "المخزون", "أصول"},
                    {"2000", "الموردون", "خصوم"},
                    {"3000", "رأس المال", "حقوق ملكية"},
                    {"4000", "المبيعات", "إيرادات"},
                    {"5000", "المشتريات", "مصروفات"},
                    {"6000", "المصاريف", "مصروفات"},
                    {"6100", "الرواتب", "مصاريف تشغيلية"},
                    {"6200", "الإيجار", "مصاريف تشغيلية"},
                    {"6300", "الكهرباء والماء", "مصاريف تشغيلية"},
                    {"6400", "مصروفات تشغيلية", "مصاريف تشغيلية"}
            };
            for (String[] values : defaults) {
                JSONObject account = new JSONObject();
                account.put("code", values[0]);
                account.put("name", values[1]);
                account.put("type", values[2]);
                account.put("openingBalance", 0);
                accounts.put(account);
            }
            getSharedPreferences("accounting", MODE_PRIVATE).edit()
                    .putString("chart_accounts", accounts.toString())
                    .apply();
            return accounts;
        }
        return new JSONArray(raw);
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
            content.addView(summaryCard("ذمم الموردين",
                    store.sumUnpaidPurchases(), RED), bottomMargin(8));
            double grossProfit = store.sumPaidInvoices()
                    - store.sumPurchases() - store.sumExpenses();
            content.addView(summaryCard("صافي الربح التقديري",
                    grossProfit, grossProfit >= 0 ? GREEN : RED), bottomMargin(8));
        } catch (JSONException error) {
            content.addView(text("تعذر إنشاء التقرير", 14, RED, true));
        }
    }

    private void renderJournal() {
        content.addView(text("قيود اليومية", 18, TEXT, true), bottomMargin(8));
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
                card.addView(text(line.optString("account"), 16, TEXT, true),
                        topMargin(4));
                card.addView(text(line.optString("description"), 13, MUTED, false),
                        topMargin(3));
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

    private void renderCustomerStatement() {
        content.addView(text("كشف حساب عميل", 18, TEXT, true), bottomMargin(8));
        try {
            JSONArray invoices = store.invoices();
            if (invoices.length() == 0) {
                content.addView(emptyState("لا يوجد عملاء",
                        "سجّل فاتورة مبيعات أولًا."));
                return;
            }
            LinearLayout names = new LinearLayout(this);
            names.setOrientation(LinearLayout.VERTICAL);
            java.util.LinkedHashMap<String, Double> balances =
                    new java.util.LinkedHashMap<>();
            for (int i = 0; i < invoices.length(); i++) {
                JSONObject item = invoices.getJSONObject(i);
                String party = item.optString("party", "").trim();
                if (!party.isEmpty()) {
                    double balance = store.partyBalance("عميل", party);
                    balances.put(party, balance);
                }
            }
            for (java.util.Map.Entry<String, Double> entry : balances.entrySet()) {
                LinearLayout card = card();
                card.addView(text(entry.getKey(), 16, TEXT, true));
                card.addView(text("الرصيد المستحق: "
                                + money(Math.max(0, entry.getValue())) + " ر.س",
                        14, entry.getValue() > 0 ? RED : GREEN, true),
                        topMargin(4));
                names.addView(card, bottomMargin(8));
            }
            content.addView(names);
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
                card.addView(text(name, 16, TEXT, true));
                card.addView(text("الرصيد المستحق: "
                                + money(store.partyBalance("مورد", name) + supplier.optDouble("balance", 0))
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
            JSONArray invoices = store.invoices();
            java.util.LinkedHashMap<String, Double> balances =
                    new java.util.LinkedHashMap<>();
            for (int i = 0; i < invoices.length(); i++) {
                JSONObject item = invoices.getJSONObject(i);
                String party = item.optString("party", "").trim();
                if (!party.isEmpty()) {
                    double amount = store.partyBalance("عميل", party);
                    balances.put(party, amount);
                }
            }
            if (balances.isEmpty()) {
                content.addView(emptyState("لا توجد أرصدة عملاء",
                        "ستظهر الأرصدة بعد تسجيل المبيعات."));
                return;
            }
            double total = 0;
            for (java.util.Map.Entry<String, Double> entry : balances.entrySet()) {
                double balance = entry.getValue();
                total += balance;
                LinearLayout card = card();
                card.addView(text(entry.getKey(), 16, TEXT, true));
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
                        + store.partyBalance("مورد", name);
                total += balance;
                LinearLayout card = card();
                card.addView(text(name, 16, TEXT, true));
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
        String[] accounts = {
                "النقدية والبنوك",
                "العملاء",
                "المخزون",
                "الموردون",
                "المبيعات",
                "المشتريات",
                "المصاريف",
                "إيرادات أخرى",
                "مصروفات تشغيلية"
        };
        try {
            double totalDebit = 0;
            double totalCredit = 0;
            for (String account : accounts) {
                double balance = store.accountBalance(account);
                if (Math.abs(balance) < 0.005) {
                    continue;
                }
                double debit = balance > 0 ? balance : 0;
                double credit = balance < 0 ? -balance : 0;
                totalDebit += debit;
                totalCredit += credit;
                LinearLayout card = card();
                card.addView(text(account, 16, TEXT, true));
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
        content.addView(sectionHeader("الميزانية العمومية", "أرصدة الافتتاح",
                () -> showOpeningBalanceDialog()));
        try {
            double receivables = store.sumInvoices() - store.sumPaidInvoices();
            double inventory = store.inventoryValue();
            double cash = store.sumTransfersIn() - store.sumTransfersOut()
                    + store.sumPaidInvoices();
            double assets = store.openingAssets() + cash + receivables + inventory;
            double supplierLiabilities = store.sumUnpaidPurchases()
                    + store.supplierBalances();
            double liabilities = store.openingLiabilities() + supplierLiabilities;
            double profit = store.sumPaidInvoices() - store.sumPurchases()
                    - store.sumExpenses();
            double equity = store.openingEquity() + profit;
            double difference = assets - liabilities - equity;

            content.addView(text("الأصول", 16, PRIMARY, true), bottomMargin(6));
            content.addView(summaryCard("النقدية وما يعادلها", cash, GREEN), bottomMargin(6));
            content.addView(summaryCard("الذمم المدينة", receivables, GREEN), bottomMargin(6));
            content.addView(summaryCard("المخزون", inventory, PRIMARY), bottomMargin(6));
            content.addView(summaryCard("أصول افتتاحية", store.openingAssets(),
                    PRIMARY), bottomMargin(10));

            content.addView(text("الخصوم", 16, RED, true), bottomMargin(6));
            content.addView(summaryCard("ذمم الموردين",
                    supplierLiabilities, RED), bottomMargin(6));
            content.addView(summaryCard("خصوم افتتاحية",
                    store.openingLiabilities(), RED), bottomMargin(10));

            content.addView(text("حقوق الملكية", 16, GREEN, true), bottomMargin(6));
            content.addView(summaryCard("حقوق الملكية الافتتاحية",
                    store.openingEquity(), PRIMARY), bottomMargin(6));
            content.addView(summaryCard("النتيجة التقديرية",
                    profit, profit >= 0 ? GREEN : RED), bottomMargin(10));

            content.addView(summaryCard("إجمالي الأصول",
                    assets, PRIMARY), bottomMargin(6));
            content.addView(summaryCard("إجمالي الخصوم وحقوق الملكية",
                    liabilities + equity, PRIMARY), bottomMargin(6));
            content.addView(summaryCard("فرق الميزانية",
                    difference, Math.abs(difference) < 0.01 ? GREEN : RED),
                    bottomMargin(6));
        } catch (JSONException error) {
            content.addView(text("تعذر إعداد الميزانية العمومية", 14, RED, true));
        }
    }

    private void showPurchaseDialog() {
        LinearLayout form = form();
        EditText supplier = input(form, "اسم المورد");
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
            if (supplier.getText().toString().trim().isEmpty()
                    || amount.getText().toString().trim().isEmpty()
                    || itemName.getText().toString().trim().isEmpty()) {
                Toast.makeText(this, "أكمل بيانات المورد والصنف والقيمة",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                double purchaseAmount = Double.parseDouble(
                        amount.getText().toString().trim());
                double purchasedQuantity = parseAmount(quantity);
                JSONObject purchase = new JSONObject();
                JSONArray purchases = store.purchases();
                purchase.put("number", store.nextNumber(purchases));
                purchase.put("supplier", supplier.getText().toString().trim());
                purchase.put("item", itemName.getText().toString().trim());
                purchase.put("quantity", purchasedQuantity);
                purchase.put("amount", purchaseAmount);
                purchase.put("status", status.getSelectedItem().toString());
                purchase.put("date", date[0]);
                purchase.put("createdAt", System.currentTimeMillis());
                store.addPurchase(purchase);

                addOrUpdateInventory(itemName.getText().toString().trim(),
                        purchasedQuantity, purchaseAmount);

                JSONObject supplierRecord = findOrCreateSupplier(
                        supplier.getText().toString().trim());
                if (!"مدفوعة".equals(status.getSelectedItem().toString())) {
                    supplierRecord.put("balance",
                            supplierRecord.optDouble("balance", 0) + purchaseAmount);
                    saveSupplierRecord(supplierRecord);
                }
                store.addJournalEntry(
                        date[0],
                        "شراء-" + purchase.optInt("number"),
                        "فاتورة شراء " + itemName.getText().toString().trim(),
                        supplier.getText().toString().trim(),
                        "مورد",
                        "المشتريات",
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
                JSONArray items = store.inventory();
                int existing = findInventoryIndex(items,
                        name.getText().toString().trim());
                JSONObject item = existing >= 0
                        ? items.getJSONObject(existing) : new JSONObject();
                item.put("number", existing >= 0
                        ? item.optInt("number")
                        : store.nextNumber(items));
                item.put("name", name.getText().toString().trim());
                item.put("quantity", existing >= 0
                        ? item.optDouble("quantity", 0) + qty : qty);
                item.put("cost", unitCost);
                item.put("updatedAt", System.currentTimeMillis());
                if (existing >= 0) {
                    items.put(existing, item);
                } else {
                    items.put(item);
                }
                store.saveInventory(items);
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
        EditText name = input(form, "اسم المورد");
        EditText phone = input(form, "رقم الهاتف");
        EditText balance = input(form, "الرصيد الافتتاحي المستحق");
        EditText note = input(form, "ملاحظات");
        balance.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        AlertDialog dialog = dialog("مورد جديد", form, () -> {
            if (name.getText().toString().trim().isEmpty()) {
                Toast.makeText(this, "أدخل اسم المورد", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                JSONObject supplier = new JSONObject();
                JSONArray suppliers = store.suppliers();
                supplier.put("number", store.nextNumber(suppliers));
                supplier.put("name", name.getText().toString().trim());
                supplier.put("phone", phone.getText().toString().trim());
                supplier.put("balance", parseAmount(balance));
                supplier.put("note", note.getText().toString().trim());
                supplier.put("createdAt", System.currentTimeMillis());
                store.addSupplier(supplier);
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
        double unitCost = quantity > 0 ? purchaseAmount / quantity : oldCost;
        item.put("number", index >= 0 ? item.optInt("number") : store.nextNumber(items));
        item.put("name", name);
        item.put("quantity", oldQuantity + quantity);
        item.put("cost", quantity > 0 ? unitCost : oldCost);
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
        item.put("name", name);
        item.put("phone", "");
        item.put("balance", 0);
        item.put("note", "");
        item.put("createdAt", System.currentTimeMillis());
        items.put(item);
        store.put("suppliers", items);
        return item;
    }

    private void saveSupplierRecord(JSONObject supplier) throws JSONException {
        JSONArray items = store.suppliers();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            if (supplier.optString("name").equals(item.optString("name"))) {
                items.put(i, supplier);
                store.put("suppliers", items);
                return;
            }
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
        content.addView(sectionHeader("التحويلات", "تحويل جديد",
                () -> showTransferDialog()));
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
        content.addView(sectionHeader("المصاريف", "مصروف جديد",
                () -> showExpenseDialog()));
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
        content.addView(sectionHeader("تكلفة التصنيع", "دفعة تصنيع",
                () -> showProductionDialog()));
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
        EditText party = input(form, "اسم العميل");
        EditText amount = input(form, "قيمة الفاتورة (ر.س)");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner status = spinner(form, new String[]{"مدفوعة", "غير مدفوعة", "جزئية"});
        final String[] date = {today()};
        Button dateButton = button("التاريخ: " + date[0], 239, PRIMARY);
        dateButton.setOnClickListener(v -> chooseDate(dateButton, date));
        form.addView(dateButton, topMargin(8));

        AlertDialog dialog = dialog("فاتورة جديدة", form,
                () -> saveInvoice(party, amount, status, date[0]));
        dialog.show();
    }

    private void saveInvoice(EditText party, EditText amount,
                             Spinner status, String date) {
        if (party.getText().toString().trim().isEmpty()
                || amount.getText().toString().trim().isEmpty()) {
            Toast.makeText(this, "أدخل اسم العميل وقيمة الفاتورة", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            JSONObject item = new JSONObject();
            JSONArray list = store.invoices();
            item.put("number", store.nextNumber(list));
            item.put("party", party.getText().toString().trim());
            item.put("amount", Double.parseDouble(amount.getText().toString().trim()));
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
            if ("مدفوعة".equals(item.optString("status"))) {
                store.addJournalEntry(
                        date,
                        "تحصيل-" + item.optInt("number"),
                        "تحصيل فاتورة مبيعات",
                        item.optString("party"),
                        "عميل",
                        "النقدية والبنوك",
                        "العملاء",
                        saleAmount);
            }
            section = "الفواتير";
            render();
        } catch (Exception error) {
            Toast.makeText(this, "قيمة الفاتورة غير صحيحة", Toast.LENGTH_SHORT).show();
        }
    }

    private void showTransferDialog() {
        LinearLayout form = form();
        EditText party = input(form, "الجهة / الحساب");
        Spinner type = spinner(form, new String[]{"وارد", "صادر"});
        EditText from = input(form, "الحساب أو البنك المرسل");
        EditText to = input(form, "الحساب أو البنك المستقبل");
        EditText amount = input(form, "قيمة التحويل (ر.س)");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        final String[] date = {today()};
        Button dateButton = button("التاريخ: " + date[0], 239, PRIMARY);
        dateButton.setOnClickListener(v -> chooseDate(dateButton, date));
        form.addView(dateButton, topMargin(8));

        AlertDialog dialog = dialog("تحويل جديد", form, () -> {
            if (party.getText().toString().trim().isEmpty()
                    || amount.getText().toString().trim().isEmpty()) {
                Toast.makeText(this, "أدخل بيانات التحويل وقيمته", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                JSONObject item = new JSONObject();
                JSONArray list = store.transfers();
                item.put("number", store.nextNumber(list));
                item.put("party", party.getText().toString().trim());
                item.put("type", type.getSelectedItem().toString());
                item.put("from", from.getText().toString().trim());
                item.put("to", to.getText().toString().trim());
                item.put("amount", Double.parseDouble(amount.getText().toString().trim()));
                item.put("date", date[0]);
                item.put("createdAt", System.currentTimeMillis());
                store.addTransfer(item);
                double transferAmount = item.optDouble("amount", 0);
                store.addJournalEntry(
                        date[0],
                        "تحويل-" + item.optInt("number"),
                        "تحويل من " + item.optString("from")
                                + " إلى " + item.optString("to"),
                        item.optString("party"),
                        "حساب",
                        "النقدية والبنوك",
                        "النقدية والبنوك",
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
                item.put("amount", Double.parseDouble(amount.getText().toString().trim()));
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
                        "المصاريف",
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
                    save.run();
                    if (dialog.isShowing()) {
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
