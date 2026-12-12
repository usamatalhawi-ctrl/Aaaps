package com.example.documentrenewal;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

final class AccountingStore {
    private static final String PREFS = "accounting";
    private static final String KEY_ACCOUNTS = "chart_accounts";
    private static final String KEY_CUSTOMERS = "customers";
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
        JSONArray list = new JSONArray(prefs.getString(KEY_SUPPLIERS, "[]"));
        boolean changed = false;
        int nextCode = nextCodeNumber(list, "V");
        for (int i = 0; i < list.length(); i++) {
            JSONObject supplier = list.getJSONObject(i);
            if (supplier.optString("code").trim().isEmpty()) {
                supplier.put("code", formatCode("V", nextCode++));
                changed = true;
            }
        }
        if (changed) {
            put(KEY_SUPPLIERS, list);
        }
        JSONArray oldPurchases = purchases();
        boolean purchasesChanged = false;
        for (int i = 0; i < oldPurchases.length(); i++) {
            JSONObject purchase = oldPurchases.getJSONObject(i);
            if (!purchase.optString("supplierCode").isEmpty()) {
                continue;
            }
            String supplierName = purchase.optString("supplier");
            int supplierIndex = findPartyIndex(list, supplierName);
            if (supplierIndex >= 0) {
                purchase.put("supplierCode",
                        list.getJSONObject(supplierIndex).optString("code"));
                purchasesChanged = true;
            }
        }
        if (purchasesChanged) {
            put(KEY_PURCHASES, oldPurchases);
        }
        return list;
    }

    JSONArray customers() throws JSONException {
        JSONArray list = new JSONArray(prefs.getString(KEY_CUSTOMERS, "[]"));
        boolean changed = false;
        int nextCode = nextCodeNumber(list, "C");
        JSONArray oldInvoices = invoices();
        for (int i = 0; i < oldInvoices.length(); i++) {
            String name = oldInvoices.getJSONObject(i).optString("party").trim();
            if (name.isEmpty() || findPartyIndex(list, name) >= 0) {
                continue;
            }
            JSONObject customer = new JSONObject();
            customer.put("code", formatCode("C", nextCode++));
            customer.put("name", name);
            customer.put("phone", "");
            customer.put("createdAt", System.currentTimeMillis());
            list.put(customer);
            changed = true;
        }
        for (int i = 0; i < list.length(); i++) {
            JSONObject customer = list.getJSONObject(i);
            if (customer.optString("code").trim().isEmpty()) {
                customer.put("code", formatCode("C", nextCode++));
                changed = true;
            }
        }
        if (changed) {
            put(KEY_CUSTOMERS, list);
        }
        boolean invoicesChanged = false;
        for (int i = 0; i < oldInvoices.length(); i++) {
            JSONObject invoice = oldInvoices.getJSONObject(i);
            if (!invoice.optString("partyCode").isEmpty()) {
                continue;
            }
            int customerIndex = findPartyIndex(list, invoice.optString("party"));
            if (customerIndex >= 0) {
                invoice.put("partyCode",
                        list.getJSONObject(customerIndex).optString("code"));
                invoicesChanged = true;
            }
        }
        if (invoicesChanged) {
            put(KEY_INVOICES, oldInvoices);
        }
        return list;
    }

    void addCustomer(JSONObject customer) throws JSONException {
        JSONArray list = customers();
        list.put(customer);
        put(KEY_CUSTOMERS, list);
    }

    JSONArray chartAccounts() throws JSONException {
        String raw = prefs.getString(KEY_ACCOUNTS, null);
        if (raw != null) {
            return new JSONArray(raw);
        }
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
        saveChartAccounts(accounts);
        return accounts;
    }

    void saveChartAccounts(JSONArray accounts) {
        put(KEY_ACCOUNTS, accounts);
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
        JSONArray list = new JSONArray(prefs.getString(KEY_JOURNAL, "[]"));
        boolean changed = false;
        JSONArray accounts = chartAccounts();
        for (int i = 0; i < list.length(); i++) {
            JSONObject line = list.getJSONObject(i);
            if (line.optString("accountCode").isEmpty()) {
                JSONObject account = findAccount(accounts, line.optString("account"));
                if (account != null) {
                    line.put("accountCode", account.optString("code"));
                    changed = true;
                }
            }
            if (line.optString("partyCode").isEmpty()) {
                String code = partyCode(line.optString("partyType"),
                        line.optString("party"));
                if (!code.isEmpty()) {
                    line.put("partyCode", code);
                    changed = true;
                }
            }
        }
        if (changed) {
            put(KEY_JOURNAL, list);
        }
        return list;
    }

    ArrayList<JSONObject> journalLines() throws JSONException {
        JSONArray entries = journal();
        ArrayList<JSONObject> lines = new ArrayList<>();
        for (int i = 0; i < entries.length(); i++) {
            lines.add(entries.getJSONObject(i));
        }
        Collections.sort(lines, new Comparator<JSONObject>() {
            @Override
            public int compare(JSONObject left, JSONObject right) {
                int dateOrder = left.optString("date").compareTo(right.optString("date"));
                if (dateOrder != 0) {
                    return dateOrder;
                }
                return Long.compare(left.optLong("createdAt", 0),
                        right.optLong("createdAt", 0));
            }
        });
        return lines;
    }

    void addJournalEntry(String date, String reference, String description,
                         String party, String partyType,
                         String debitAccount, String creditAccount,
                         double amount) throws JSONException {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount <= 0) {
            throw new IllegalArgumentException("Journal amount must be positive.");
        }
        if (date == null || date.trim().isEmpty()
                || reference == null || reference.trim().isEmpty()
                || description == null || description.trim().isEmpty()) {
            throw new IllegalArgumentException("Journal date, reference, and description are required.");
        }
        JSONArray accounts = chartAccounts();
        JSONObject debit = findAccount(accounts, debitAccount);
        JSONObject credit = findAccount(accounts, creditAccount);
        if (debit == null || credit == null) {
            throw new IllegalArgumentException("Journal accounts must exist in the chart.");
        }
        if (debit.optString("code").equals(credit.optString("code"))) {
            throw new IllegalArgumentException("Journal accounts must be different.");
        }
        long now = System.currentTimeMillis();
        String entryId = java.util.UUID.randomUUID().toString();
        String partyCode = partyCode(partyType, party);
        JSONObject debitLine = journalLine(date, reference, description, party,
                partyType, partyCode, debit, amount, 0, entryId, now);
        JSONObject creditLine = journalLine(date, reference, description, party,
                partyType, partyCode, credit, 0, amount, entryId, now);
        JSONArray list = journal();
        list.put(debitLine);
        list.put(creditLine);
        put(KEY_JOURNAL, list);
    }

    private JSONObject journalLine(String date, String reference,
                                   String description, String party,
                                   String partyType, String partyCode,
                                   JSONObject account, double debit, double credit,
                                   String entryId, long createdAt) throws JSONException {
        JSONObject line = new JSONObject();
        line.put("entryId", entryId);
        line.put("date", date);
        line.put("reference", reference);
        line.put("description", description);
        line.put("party", party);
        line.put("partyType", partyType);
        line.put("partyCode", partyCode);
        line.put("accountCode", account.optString("code"));
        line.put("account", account.optString("name"));
        line.put("debit", debit);
        line.put("credit", credit);
        line.put("createdAt", createdAt);
        return line;
    }

    double accountBalance(String accountCode) throws JSONException {
        double balance = openingBalance(accountCode);
        JSONArray list = journal();
        for (int i = 0; i < list.length(); i++) {
            JSONObject line = list.getJSONObject(i);
            if (accountCode.equals(line.optString("accountCode"))) {
                balance += line.optDouble("debit", 0)
                        - line.optDouble("credit", 0);
            }
        }
        return balance;
    }

    double partyBalance(String partyType, String partyCodeOrName) throws JSONException {
        double balance = 0;
        JSONArray list = journal();
        String controlAccountName = "مورد".equals(partyType) ? "الموردون" : "العملاء";
        JSONObject controlAccount = findAccount(chartAccounts(), controlAccountName);
        String controlCode = controlAccount == null ? "" : controlAccount.optString("code");
        for (int i = 0; i < list.length(); i++) {
            JSONObject line = list.getJSONObject(i);
            boolean sameParty = partyCodeOrName.equals(line.optString("partyCode"))
                    || partyCodeOrName.equals(line.optString("party"));
            boolean sameAccount = controlCode.isEmpty()
                    || controlCode.equals(line.optString("accountCode"));
            if (partyType.equals(line.optString("partyType"))
                    && sameParty && sameAccount) {
                balance += line.optDouble("debit", 0)
                        - line.optDouble("credit", 0);
            }
        }
        return balance;
    }

    double openingBalance(String accountCode) throws JSONException {
        JSONObject account = findAccount(chartAccounts(), accountCode);
        if (account == null) {
            return 0;
        }
        double amount = account.optDouble("openingBalance", 0);
        String type = account.optString("type");
        return "أصول".equals(type) || "مصروفات".equals(type)
                || "مصاريف تشغيلية".equals(type) ? amount : -amount;
    }

    private JSONObject findAccount(JSONArray accounts, String codeOrName)
            throws JSONException {
        for (int i = 0; i < accounts.length(); i++) {
            JSONObject account = accounts.getJSONObject(i);
            if (codeOrName.equals(account.optString("code"))
                    || codeOrName.equals(account.optString("name"))) {
                return account;
            }
        }
        return null;
    }

    private String partyCode(String partyType, String name) throws JSONException {
        if (name == null || name.trim().isEmpty()) {
            return "";
        }
        JSONArray parties = "مورد".equals(partyType) ? suppliers()
                : "عميل".equals(partyType) ? customers() : new JSONArray();
        for (int i = 0; i < parties.length(); i++) {
            JSONObject party = parties.getJSONObject(i);
            if (name.equals(party.optString("name"))
                    || name.equals(party.optString("code"))) {
                return party.optString("code");
            }
        }
        return "";
    }

    private int findPartyIndex(JSONArray parties, String name) throws JSONException {
        for (int i = 0; i < parties.length(); i++) {
            if (name.equals(parties.getJSONObject(i).optString("name"))) {
                return i;
            }
        }
        return -1;
    }

    private int nextCodeNumber(JSONArray list, String prefix) throws JSONException {
        int max = 0;
        for (int i = 0; i < list.length(); i++) {
            String code = list.getJSONObject(i).optString("code");
            if (code.startsWith(prefix)) {
                try {
                    max = Math.max(max,
                            Integer.parseInt(code.substring(prefix.length())));
                } catch (NumberFormatException ignored) {
                    // Keep malformed legacy codes from affecting generated codes.
                }
            }
        }
        return max + 1;
    }

    private String formatCode(String prefix, int number) {
        return String.format(java.util.Locale.US, "%s%04d", prefix, number);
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

    void migrateLegacySupplierBalances() throws JSONException {
        JSONArray list = suppliers();
        JSONArray oldPurchases = purchases();
        boolean changed = false;
        String date = new java.text.SimpleDateFormat(
                "yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
        for (int i = 0; i < list.length(); i++) {
            JSONObject supplier = list.getJSONObject(i);
            if (supplier.optBoolean("openingPosted", false)) {
                continue;
            }
            String code = supplier.optString("code");
            String name = supplier.optString("name");
            double oldBalance = supplier.optDouble("balance", 0);
            double unpaidPurchases = 0;
            for (int j = 0; j < oldPurchases.length(); j++) {
                JSONObject purchase = oldPurchases.getJSONObject(j);
                boolean sameSupplier = code.equals(purchase.optString("supplierCode"))
                        || name.equals(purchase.optString("supplier"));
                if (sameSupplier && !"مدفوعة".equals(purchase.optString("status"))) {
                    unpaidPurchases += purchase.optDouble("amount", 0);
                }
            }
            double openingBalance = Math.max(0, oldBalance - unpaidPurchases);
            String reference = "OPEN-" + code;
            if (openingBalance > 0 && !hasReference(journal(), reference)) {
                addJournalEntry(date, reference, "الرصيد الافتتاحي للمورد " + name,
                        name, "مورد", "رأس المال", "الموردون", openingBalance);
            }
            supplier.put("balance", 0);
            supplier.put("openingPosted", true);
            changed = true;
        }
        if (changed) {
            put(KEY_SUPPLIERS, list);
        }
    }

    private boolean hasReference(JSONArray journal, String reference)
            throws JSONException {
        for (int i = 0; i < journal.length(); i++) {
            if (reference.equals(journal.getJSONObject(i).optString("reference"))) {
                return true;
            }
        }
        return false;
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
            total += item.has("paidAmount")
                    ? item.optDouble("paidAmount", 0)
                    : ("مدفوعة".equals(item.optString("status"))
                    ? item.optDouble("amount", 0) : 0);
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
