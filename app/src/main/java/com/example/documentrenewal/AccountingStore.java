package com.example.documentrenewal;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;

final class AccountingStore {
    private static final String PREFS = "accounting";
    private static final String KEY_INVOICES = "invoices";
    private static final String KEY_TRANSFERS = "transfers";
    private static final String KEY_EXPENSES = "expenses";
    private static final String KEY_PRODUCTION = "production";
    private static final String KEY_PURCHASES = "purchases";
    private static final String KEY_INVENTORY = "inventory";
    private static final String KEY_SUPPLIERS = "suppliers";
    private static final String KEY_OPENING_ASSETS = "opening_assets";
    private static final String KEY_OPENING_LIABILITIES = "opening_liabilities";
    private static final String KEY_OPENING_EQUITY = "opening_equity";
    private static final String KEY_JOURNAL = "journal";
    private final SharedPreferences prefs;

    AccountingStore(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    JSONArray invoices() throws JSONException {
        return new JSONArray(prefs.getString(KEY_INVOICES, "[]"));
    }

    JSONArray transfers() throws JSONException {
        return new JSONArray(prefs.getString(KEY_TRANSFERS, "[]"));
    }

    JSONArray expenses() throws JSONException {
        return new JSONArray(prefs.getString(KEY_EXPENSES, "[]"));
    }

    JSONArray production() throws JSONException {
        return new JSONArray(prefs.getString(KEY_PRODUCTION, "[]"));
    }

    JSONArray purchases() throws JSONException {
        return new JSONArray(prefs.getString(KEY_PURCHASES, "[]"));
    }

    JSONArray inventory() throws JSONException {
        return new JSONArray(prefs.getString(KEY_INVENTORY, "[]"));
    }

    JSONArray suppliers() throws JSONException {
        return new JSONArray(prefs.getString(KEY_SUPPLIERS, "[]"));
    }

    void put(String key, JSONArray value) {
        prefs.edit().putString(key, value.toString()).apply();
    }

    void addInvoice(JSONObject invoice) throws JSONException {
        JSONArray list = invoices();
        list.put(invoice);
        put(KEY_INVOICES, list);
    }

    void addTransfer(JSONObject transfer) throws JSONException {
        JSONArray list = transfers();
        list.put(transfer);
        put(KEY_TRANSFERS, list);
    }

    void addExpense(JSONObject expense) throws JSONException {
        JSONArray list = expenses();
        list.put(expense);
        put(KEY_EXPENSES, list);
    }

    void addProduction(JSONObject batch) throws JSONException {
        JSONArray list = production();
        list.put(batch);
        put(KEY_PRODUCTION, list);
    }

    JSONArray journal() throws JSONException {
        return new JSONArray(prefs.getString(KEY_JOURNAL, "[]"));
    }

    void addJournalEntry(String date, String reference, String description,
                         String party, String partyType,
                         String debitAccount, String creditAccount,
                         double amount) throws JSONException {
        if (amount <= 0) {
            return;
        }
        JSONArray list = journal();
        long now = System.currentTimeMillis();
        JSONObject debit = new JSONObject();
        debit.put("date", date);
        debit.put("reference", reference);
        debit.put("description", description);
        debit.put("party", party);
        debit.put("partyType", partyType);
        debit.put("account", debitAccount);
        debit.put("debit", amount);
        debit.put("credit", 0);
        debit.put("createdAt", now);
        list.put(debit);

        JSONObject credit = new JSONObject();
        credit.put("date", date);
        credit.put("reference", reference);
        credit.put("description", description);
        credit.put("party", party);
        credit.put("partyType", partyType);
        credit.put("account", creditAccount);
        credit.put("debit", 0);
        credit.put("credit", amount);
        credit.put("createdAt", now);
        list.put(credit);
        put(KEY_JOURNAL, list);
    }

    double accountBalance(String account) throws JSONException {
        JSONArray list = journal();
        double balance = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject line = list.getJSONObject(i);
            if (account.equals(line.optString("account"))) {
                balance += line.optDouble("debit", 0)
                        - line.optDouble("credit", 0);
            }
        }
        return balance;
    }

    double partyBalance(String partyType, String party) throws JSONException {
        JSONArray list = journal();
        double balance = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject line = list.getJSONObject(i);
            if (partyType.equals(line.optString("partyType"))
                    && party.equals(line.optString("party"))) {
                balance += line.optDouble("debit", 0)
                        - line.optDouble("credit", 0);
            }
        }
        return balance;
    }

    void addPurchase(JSONObject purchase) throws JSONException {
        JSONArray list = purchases();
        list.put(purchase);
        put(KEY_PURCHASES, list);
    }

    void addSupplier(JSONObject supplier) throws JSONException {
        JSONArray list = suppliers();
        list.put(supplier);
        put(KEY_SUPPLIERS, list);
    }

    void saveInventory(JSONArray items) {
        put(KEY_INVENTORY, items);
    }

    double openingAssets() {
        return prefs.getString(KEY_OPENING_ASSETS, "0").matches("-?[0-9]+(?:\\.[0-9]+)?")
                ? Double.parseDouble(prefs.getString(KEY_OPENING_ASSETS, "0")) : 0;
    }

    double openingLiabilities() {
        return prefs.getString(KEY_OPENING_LIABILITIES, "0").matches("-?[0-9]+(?:\\.[0-9]+)?")
                ? Double.parseDouble(prefs.getString(KEY_OPENING_LIABILITIES, "0")) : 0;
    }

    double openingEquity() {
        return prefs.getString(KEY_OPENING_EQUITY, "0").matches("-?[0-9]+(?:\\.[0-9]+)?")
                ? Double.parseDouble(prefs.getString(KEY_OPENING_EQUITY, "0")) : 0;
    }

    void saveOpeningBalances(double assets, double liabilities, double equity) {
        prefs.edit()
                .putString(KEY_OPENING_ASSETS, Double.toString(assets))
                .putString(KEY_OPENING_LIABILITIES, Double.toString(liabilities))
                .putString(KEY_OPENING_EQUITY, Double.toString(equity))
                .apply();
    }

    double sumInvoices() throws JSONException {
        JSONArray list = invoices();
        double total = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            total += item.optDouble("amount", 0);
        }
        return total;
    }

    double sumPaidInvoices() throws JSONException {
        JSONArray list = invoices();
        double total = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            if ("مدفوعة".equals(item.optString("status"))) {
                total += item.optDouble("amount", 0);
            }
        }
        return total;
    }

    double sumExpenses() throws JSONException {
        JSONArray list = expenses();
        double total = 0;
        for (int i = 0; i < list.length(); i++) {
            total += list.getJSONObject(i).optDouble("amount", 0);
        }
        return total;
    }

    double sumTransfersIn() throws JSONException {
        JSONArray list = transfers();
        double total = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            if ("وارد".equals(item.optString("type"))) {
                total += item.optDouble("amount", 0);
            }
        }
        return total;
    }

    double sumTransfersOut() throws JSONException {
        JSONArray list = transfers();
        double total = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            if ("صادر".equals(item.optString("type"))) {
                total += item.optDouble("amount", 0);
            }
        }
        return total;
    }

    double sumProduction() throws JSONException {
        JSONArray list = production();
        double total = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            total += item.optDouble("unitCost", 0)
                    * item.optDouble("quantity", 0);
        }
        return total;
    }

    double sumPurchases() throws JSONException {
        JSONArray list = purchases();
        double total = 0;
        for (int i = 0; i < list.length(); i++) {
            total += list.getJSONObject(i).optDouble("amount", 0);
        }
        return total;
    }

    double sumUnpaidPurchases() throws JSONException {
        JSONArray list = purchases();
        double total = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            if (!"مدفوعة".equals(item.optString("status"))) {
                total += item.optDouble("amount", 0);
            }
        }
        return total;
    }

    double inventoryValue() throws JSONException {
        JSONArray list = inventory();
        double total = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            total += item.optDouble("quantity", 0)
                    * item.optDouble("cost", 0);
        }
        return total;
    }

    double supplierBalances() throws JSONException {
        JSONArray list = suppliers();
        double total = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            total += item.optDouble("balance", 0);
        }
        return total;
    }

    int nextNumber(JSONArray list) {
        int max = 0;
        for (int i = 0; i < list.length(); i++) {
            try {
                max = Math.max(max, list.getJSONObject(i).optInt("number", 0));
            } catch (JSONException ignored) {
                // Ignore malformed legacy entries.
            }
        }
        return max + 1;
    }
}
