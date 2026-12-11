package com.example.documentrenewal;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;

final class RenewalDocument {
    final long id;
    final long createdAtMillis;
    String name;
    long issueMillis;
    long expiryMillis;
    String pdfFileName;
    int serialNumber;
    final ArrayList<RenewalRecord> history = new ArrayList<>();

    RenewalDocument(long id, long createdAtMillis, String name, long issueMillis,
                    long expiryMillis, String pdfFileName) {
        this.id = id;
        this.createdAtMillis = createdAtMillis;
        this.name = name;
        this.issueMillis = issueMillis;
        this.expiryMillis = expiryMillis;
        this.pdfFileName = pdfFileName == null ? "" : pdfFileName;
    }

    JSONObject toJson() throws JSONException {
        JSONObject object = new JSONObject();
        object.put("id", id);
        object.put("createdAt", createdAtMillis);
        object.put("name", name);
        object.put("issued", issueMillis);
        object.put("expiry", expiryMillis);
        object.put("pdfFile", pdfFileName);
        object.put("serialNumber", serialNumber);
        JSONArray records = new JSONArray();
        for (RenewalRecord record : history) {
            records.put(record.toJson());
        }
        object.put("history", records);
        return object;
    }

    static RenewalDocument fromJson(JSONObject object) throws JSONException {
        long id = object.getLong("id");
        long expiryMillis = object.getLong("expiry");
        RenewalDocument document = new RenewalDocument(
                id,
                object.optLong("createdAt", id),
                object.getString("name"),
                object.optLong("issued", id),
                expiryMillis,
                object.optString("pdfFile", ""));
        JSONArray records = object.optJSONArray("history");
        if (records != null) {
            for (int i = 0; i < records.length(); i++) {
                document.history.add(RenewalRecord.fromJson(records.getJSONObject(i)));
            }
        }
        document.serialNumber = object.optInt("serialNumber", 0);
        return document;
    }
}
