package com.striker4k.pythonhub.python;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Result of validating (never executing) a script. */
public final class Validation {
    public boolean ok;
    public String error = "";
    public boolean hasRun;
    public String inputsJson = "[]";

    public static Validation fromJson(String json, String bridgeError) {
        Validation v = new Validation();
        if (json == null) {
            v.error = bridgeError != null ? bridgeError : "No response from the Python sandbox.";
            return v;
        }
        try {
            JSONObject o = new JSONObject(json);
            v.ok = o.optBoolean("ok");
            v.error = o.optString("error", "");
            v.hasRun = o.optBoolean("has_run");
            JSONArray a = o.optJSONArray("inputs");
            v.inputsJson = a != null ? a.toString() : "[]";
        } catch (JSONException e) {
            v.ok = false;
            v.error = "Invalid response from sandbox: " + e.getMessage();
        }
        return v;
    }
}
