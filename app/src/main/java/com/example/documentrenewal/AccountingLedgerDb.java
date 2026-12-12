package com.example.documentrenewal;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;

final class AccountingLedgerDb extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "accounting-ledger.db";
    private static final int DATABASE_VERSION = 1;
    private static final String TABLE_LINES = "journal_lines";
    private static final String TABLE_METADATA = "metadata";

    AccountingLedgerDb(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        database.execSQL("CREATE TABLE " + TABLE_LINES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "entry_id TEXT NOT NULL,"
                + "date TEXT NOT NULL,"
                + "reference TEXT NOT NULL,"
                + "description TEXT NOT NULL,"
                + "party TEXT NOT NULL,"
                + "party_type TEXT NOT NULL,"
                + "party_code TEXT NOT NULL,"
                + "account_code TEXT NOT NULL,"
                + "account_name TEXT NOT NULL,"
                + "debit REAL NOT NULL,"
                + "credit REAL NOT NULL,"
                + "created_at INTEGER NOT NULL"
                + ")");
        database.execSQL("CREATE INDEX journal_account_date_idx ON "
                + TABLE_LINES + "(account_code, date, created_at)");
        database.execSQL("CREATE INDEX journal_party_date_idx ON "
                + TABLE_LINES + "(party_type, party_code, date, created_at)");
        database.execSQL("CREATE INDEX journal_reference_idx ON "
                + TABLE_LINES + "(reference)");
        database.execSQL("CREATE TABLE " + TABLE_METADATA + " ("
                + "name TEXT PRIMARY KEY,"
                + "value TEXT NOT NULL"
                + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        throw new IllegalStateException("Unsupported accounting database upgrade.");
    }

    boolean legacyMigrationComplete() {
        try (Cursor cursor = getReadableDatabase().query(TABLE_METADATA,
                new String[]{"value"}, "name = ?", new String[]{"legacy_migrated"},
                null, null, null)) {
            return cursor.moveToFirst() && "1".equals(cursor.getString(0));
        }
    }

    void migrateLegacy(JSONArray legacyLines) throws JSONException {
        SQLiteDatabase database = getWritableDatabase();
        database.beginTransaction();
        try {
            if (legacyMigrationComplete()) {
                database.setTransactionSuccessful();
                return;
            }
            for (int i = 0; i < legacyLines.length(); i++) {
                insertLine(database, legacyLines.getJSONObject(i));
            }
            ContentValues marker = new ContentValues();
            marker.put("name", "legacy_migrated");
            marker.put("value", "1");
            database.insertWithOnConflict(TABLE_METADATA, null, marker,
                    SQLiteDatabase.CONFLICT_REPLACE);
            database.setTransactionSuccessful();
        } finally {
            database.endTransaction();
        }
    }

    void addPair(JSONObject debitLine, JSONObject creditLine) throws JSONException {
        String debitEntry = debitLine.optString("entryId");
        if (debitEntry.isEmpty()
                || !debitEntry.equals(creditLine.optString("entryId"))
                || debitLine.optDouble("debit", 0) <= 0
                || creditLine.optDouble("credit", 0) <= 0
                || debitLine.optDouble("debit", 0)
                != creditLine.optDouble("credit", 0)) {
            throw new IllegalArgumentException("Unbalanced journal transaction.");
        }
        SQLiteDatabase database = getWritableDatabase();
        database.beginTransaction();
        try {
            insertLine(database, debitLine);
            insertLine(database, creditLine);
            database.setTransactionSuccessful();
        } finally {
            database.endTransaction();
        }
    }

    JSONArray allLines() throws JSONException {
        JSONArray lines = new JSONArray();
        String order = "date ASC, created_at ASC, id ASC";
        try (Cursor cursor = getReadableDatabase().query(TABLE_LINES, null,
                null, null, null, null, order)) {
            while (cursor.moveToNext()) {
                lines.put(toJson(cursor));
            }
        }
        return lines;
    }

    ArrayList<JSONObject> sortedLines() throws JSONException {
        JSONArray entries = allLines();
        ArrayList<JSONObject> lines = new ArrayList<>(entries.length());
        for (int i = 0; i < entries.length(); i++) {
            lines.add(entries.getJSONObject(i));
        }
        return lines;
    }

    double accountMovementBalance(String accountCode) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(debit - credit), 0) FROM " + TABLE_LINES
                        + " WHERE account_code = ?", new String[]{accountCode})) {
            return cursor.moveToFirst() ? cursor.getDouble(0) : 0;
        }
    }

    double partyMovementBalance(String partyType, String accountCode,
                                String codeOrName) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(debit - credit), 0) FROM " + TABLE_LINES
                        + " WHERE party_type = ? AND account_code = ?"
                        + " AND (party_code = ? OR party = ?)",
                new String[]{partyType, accountCode, codeOrName, codeOrName})) {
            return cursor.moveToFirst() ? cursor.getDouble(0) : 0;
        }
    }

    boolean hasReference(String reference) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT 1 FROM " + TABLE_LINES + " WHERE reference = ? LIMIT 1",
                new String[]{reference})) {
            return cursor.moveToFirst();
        }
    }

    private void insertLine(SQLiteDatabase database, JSONObject line)
            throws JSONException {
        ContentValues values = new ContentValues();
        values.put("entry_id", line.optString("entryId"));
        values.put("date", line.optString("date"));
        values.put("reference", line.optString("reference"));
        values.put("description", line.optString("description"));
        values.put("party", line.optString("party"));
        values.put("party_type", line.optString("partyType"));
        values.put("party_code", line.optString("partyCode"));
        values.put("account_code", line.optString("accountCode"));
        values.put("account_name", line.optString("account"));
        values.put("debit", line.optDouble("debit", 0));
        values.put("credit", line.optDouble("credit", 0));
        values.put("created_at", line.optLong("createdAt", 0));
        if (database.insertOrThrow(TABLE_LINES, null, values) < 0) {
            throw new IllegalStateException("Could not save journal line.");
        }
    }

    private JSONObject toJson(Cursor cursor) throws JSONException {
        JSONObject line = new JSONObject();
        line.put("entryId", cursor.getString(cursor.getColumnIndexOrThrow("entry_id")));
        line.put("date", cursor.getString(cursor.getColumnIndexOrThrow("date")));
        line.put("reference", cursor.getString(cursor.getColumnIndexOrThrow("reference")));
        line.put("description", cursor.getString(
                cursor.getColumnIndexOrThrow("description")));
        line.put("party", cursor.getString(cursor.getColumnIndexOrThrow("party")));
        line.put("partyType", cursor.getString(cursor.getColumnIndexOrThrow("party_type")));
        line.put("partyCode", cursor.getString(cursor.getColumnIndexOrThrow("party_code")));
        line.put("accountCode", cursor.getString(
                cursor.getColumnIndexOrThrow("account_code")));
        line.put("account", cursor.getString(cursor.getColumnIndexOrThrow("account_name")));
        line.put("debit", cursor.getDouble(cursor.getColumnIndexOrThrow("debit")));
        line.put("credit", cursor.getDouble(cursor.getColumnIndexOrThrow("credit")));
        line.put("createdAt", cursor.getLong(cursor.getColumnIndexOrThrow("created_at")));
        return line;
    }
}
