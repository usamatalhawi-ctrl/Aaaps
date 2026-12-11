package com.example.documentrenewal;

import org.json.JSONException;
import org.json.JSONObject;

final class RenewalRecord {
    final long changedAtMillis;
    final long previousIssueMillis;
    final long previousExpiryMillis;
    final long newIssueMillis;
    final long newExpiryMillis;

    RenewalRecord(long changedAtMillis, long previousIssueMillis, long previousExpiryMillis,
                  long newIssueMillis, long newExpiryMillis) {
        this.changedAtMillis = changedAtMillis;
        this.previousIssueMillis = previousIssueMillis;
        this.previousExpiryMillis = previousExpiryMillis;
        this.newIssueMillis = newIssueMillis;
        this.newExpiryMillis = newExpiryMillis;
    }

    JSONObject toJson() throws JSONException {
        JSONObject object = new JSONObject();
        object.put("changedAt", changedAtMillis);
        object.put("previousIssue", previousIssueMillis);
        object.put("previousExpiry", previousExpiryMillis);
        object.put("newIssue", newIssueMillis);
        object.put("newExpiry", newExpiryMillis);
        return object;
    }

    static RenewalRecord fromJson(JSONObject object) throws JSONException {
        long previousExpiry = object.getLong("previousExpiry");
        long newExpiry = object.getLong("newExpiry");
        return new RenewalRecord(
                object.optLong("changedAt", object.optLong("renewedAt", 0)),
                object.optLong("previousIssue", 0),
                previousExpiry,
                object.optLong("newIssue", 0),
                newExpiry);
    }
}
