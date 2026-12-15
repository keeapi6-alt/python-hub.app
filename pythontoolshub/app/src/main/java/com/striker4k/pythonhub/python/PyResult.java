package com.striker4k.pythonhub.python;

import org.json.JSONException;
import org.json.JSONObject;

/** Result of running a script. */
public final class PyResult {
    public boolean ok;
    public String stdout = "";
    public String result = "";
    public String error = "";
    public String notes = "";
    public long durationMs;

    public static PyResult fromJson(String json, String bridgeError) {
        PyResult r = new PyResult();
        if (json == null) {
            r.ok = false;
            r.error = bridgeError != null ? bridgeError : "No response from the Python sandbox.";
            return r;
        }
        try {
            JSONObject o = new JSONObject(json);
            r.ok = o.optBoolean("ok");
            r.stdout = o.optString("stdout", "");
            r.result = o.optString("result", "");
            r.error = o.optString("error", "");
            r.notes = o.optString("notes", "");
            r.durationMs = o.optLong("ms");
        } catch (JSONException e) {
            r.ok = false;
            r.error = "Invalid response from sandbox: " + e.getMessage();
        }
        return r;
    }

    private static String rtrim(String s) {
        int end = s.length();
        while (end > 0 && Character.isWhitespace(s.charAt(end - 1))) end--;
        return s.substring(0, end);
    }

    /** Text to show in an output area. */
    public String displayText() {
        StringBuilder sb = new StringBuilder();
        String out = rtrim(stdout);
        if (out.length() > 0) sb.append(out);
        String res = rtrim(result);
        if (res.length() > 0) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(res);
        }
        if (error.length() > 0) {
            if (sb.length() > 0) sb.append("\n\n");
            sb.append(error);
        }
        if (notes.length() > 0) {
            if (sb.length() > 0) sb.append("\n\n");
            sb.append(notes);
        }
        if (sb.length() == 0) sb.append(ok ? "(finished with no output)" : "Failed");
        return sb.toString();
    }
}
