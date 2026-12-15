package com.striker4k.pythonhub.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Helpers for the structured input fields declared by a tool's INPUTS list. */
public final class ToolInputs {
    private ToolInputs() {}

    public static class Field {
        public String name;
        public String label;
        public String def;
    }

    public static List<Field> parse(String json) {
        List<Field> out = new ArrayList<Field>();
        if (json == null || json.length() == 0) return out;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Field f = new Field();
                f.name = o.optString("name");
                f.label = o.optString("label", f.name);
                f.def = o.optString("default", "");
                out.add(f);
            }
        } catch (JSONException e) {
            // ignore: no inputs
        }
        return out;
    }

    public static String defaultsJson(String json) {
        JSONObject o = new JSONObject();
        for (Field f : parse(json)) {
            try {
                o.put(f.name, f.def);
            } catch (JSONException e) {
                // skip
            }
        }
        return o.toString();
    }
}
