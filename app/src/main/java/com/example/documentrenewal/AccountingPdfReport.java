package com.example.documentrenewal;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

final class AccountingPdfReport {
    private static final int WIDTH = 595;
    private static final int HEIGHT = 842;

    private AccountingPdfReport() {
    }

    static void write(OutputStream output, AccountingStore store, String companyName)
            throws IOException, JSONException {
        ArrayList<String> lines = makeLines(store);
        PdfDocument pdf = new PdfDocument();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setTextSize(14);
        paint.setTextLocale(new Locale("ar"));
        paint.setColor(0xff232a37);

        int pageNumber = 1;
        PdfDocument.Page page = pdf.startPage(
                new PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, pageNumber).create());
        Canvas canvas = page.getCanvas();
        paint.setTextSize(20);
        paint.setFakeBoldText(true);
        canvas.drawText(companyName, 555, 48, paint);
        paint.setTextSize(16);
        canvas.drawText("التقارير المحاسبية", 555, 74, paint);
        paint.setTextSize(11);
        paint.setFakeBoldText(false);
        canvas.drawText("تاريخ التقرير: "
                        + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()),
                555, 96, paint);

        float y = 110;
        paint.setTextSize(14);
        for (String line : lines) {
            if (y > HEIGHT - 45) {
                pdf.finishPage(page);
                pageNumber++;
                page = pdf.startPage(
                        new PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, pageNumber).create());
                canvas = page.getCanvas();
                y = 50;
            }
            canvas.drawText(line, 555, y, paint);
            y += 28;
        }
        pdf.finishPage(page);
        try {
            pdf.writeTo(output);
        } finally {
            pdf.close();
        }
    }

    private static ArrayList<String> makeLines(AccountingStore store)
            throws JSONException {
        ArrayList<String> lines = new ArrayList<>();
        double sales = store.sumInvoices();
        double paidSales = store.sumPaidInvoices();
        double purchases = store.sumPurchases();
        double unpaidPurchases = store.sumUnpaidPurchases();
        double expenses = store.sumExpenses();
        double inventory = store.inventoryValue();
        double cash = store.sumTransfersIn() - store.sumTransfersOut() + paidSales;
        double receivables = sales - paidSales;
        double liabilities = unpaidPurchases + store.supplierBalances()
                + store.openingLiabilities();
        double profit = paidSales - purchases - expenses;
        double assets = store.openingAssets() + cash + receivables + inventory;
        double equity = store.openingEquity() + profit;

        lines.add("ملخص التقرير");
        lines.add("إجمالي المبيعات: " + money(sales) + " ر.س");
        lines.add("المبيعات المحصلة: " + money(paidSales) + " ر.س");
        lines.add("الذمم المدينة للعملاء: " + money(receivables) + " ر.س");
        lines.add("إجمالي المشتريات: " + money(purchases) + " ر.س");
        lines.add("ذمم الموردين: " + money(liabilities) + " ر.س");
        lines.add("قيمة المخزون: " + money(inventory) + " ر.س");
        lines.add("إجمالي المصاريف: " + money(expenses) + " ر.س");
        lines.add("الربح التقديري: " + money(profit) + " ر.س");
        lines.add("");
        lines.add("الميزانية العمومية");
        lines.add("إجمالي الأصول: " + money(assets) + " ر.س");
        lines.add("إجمالي الخصوم: " + money(liabilities) + " ر.س");
        lines.add("حقوق الملكية: " + money(equity) + " ر.س");
        lines.add("فرق الميزانية: "
                + money(assets - liabilities - equity) + " ر.س");
        lines.add("");
        lines.add("الفواتير");
        JSONArray invoices = store.invoices();
        if (invoices.length() == 0) {
            lines.add("لا توجد فواتير.");
        }
        for (int i = 0; i < invoices.length(); i++) {
            JSONObject item = invoices.getJSONObject(i);
            lines.add("فاتورة " + item.optInt("number")
                    + " | " + item.optString("party")
                    + " | " + money(item.optDouble("amount", 0))
                    + " ر.س | " + item.optString("date")
                    + " | " + item.optString("status"));
        }
        lines.add("");
        lines.add("المشتريات والموردون");
        JSONArray purchasesList = store.purchases();
        if (purchasesList.length() == 0) {
            lines.add("لا توجد مشتريات.");
        }
        for (int i = 0; i < purchasesList.length(); i++) {
            JSONObject item = purchasesList.getJSONObject(i);
            lines.add("شراء " + item.optInt("number")
                    + " | " + item.optString("supplier")
                    + " | " + money(item.optDouble("amount", 0))
                    + " ر.س | " + item.optString("status"));
        }
        lines.add("");
        lines.add("المخزون");
        JSONArray inventoryList = store.inventory();
        if (inventoryList.length() == 0) {
            lines.add("لا توجد أصناف مخزنية.");
        }
        for (int i = 0; i < inventoryList.length(); i++) {
            JSONObject item = inventoryList.getJSONObject(i);
            lines.add(item.optString("name")
                    + " | الكمية " + formatQuantity(item.optDouble("quantity", 0))
                    + " | التكلفة " + money(item.optDouble("cost", 0)) + " ر.س");
        }
        lines.add("");
        lines.add("قيود اليومية");
        JSONArray journal = store.journal();
        if (journal.length() == 0) {
            lines.add("لا توجد قيود.");
        }
        for (int i = 0; i < journal.length(); i++) {
            JSONObject line = journal.getJSONObject(i);
            lines.add(line.optString("date")
                    + " | " + line.optString("account")
                    + " | مدين " + money(line.optDouble("debit", 0))
                    + " | دائن " + money(line.optDouble("credit", 0)));
        }
        return lines;
    }

    private static String money(double amount) {
        return new DecimalFormat("#,##0.00").format(amount);
    }

    private static String formatQuantity(double quantity) {
        return new DecimalFormat("0.###").format(quantity);
    }
}
