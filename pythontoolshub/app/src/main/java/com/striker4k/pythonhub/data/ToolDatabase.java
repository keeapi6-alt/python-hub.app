package com.striker4k.pythonhub.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** SQLite storage for custom tools and their execution history. */
public class ToolDatabase extends SQLiteOpenHelper {
    private static final String DB_NAME = "tools.db";
    private static final int DB_VERSION = 1;
    private static final int MAX_HISTORY_PER_TOOL = 50;

    private static ToolDatabase instance;
    private final Context appContext;

    public static synchronized ToolDatabase get(Context c) {
        if (instance == null) instance = new ToolDatabase(c.getApplicationContext());
        return instance;
    }

    private ToolDatabase(Context c) {
        super(c, DB_NAME, null, DB_VERSION);
        appContext = c;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE tools ("
                + "id TEXT PRIMARY KEY, name TEXT NOT NULL, description TEXT, "
                + "code TEXT NOT NULL, created_at INTEGER NOT NULL, "
                + "icon INTEGER NOT NULL DEFAULT 0, inputs TEXT)");
        db.execSQL("CREATE TABLE history ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, tool_id TEXT NOT NULL, "
                + "ran_at INTEGER NOT NULL, ok INTEGER NOT NULL, "
                + "output TEXT, duration_ms INTEGER)");
        db.execSQL("CREATE INDEX idx_history_tool ON history(tool_id)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 only.
    }

    // ---- tools ----------------------------------------------------------

    public void insertTool(Tool t) {
        getWritableDatabase().insertOrThrow("tools", null, toValues(t));
    }

    public void updateTool(Tool t) {
        getWritableDatabase().update("tools", toValues(t), "id=?", new String[]{t.id});
    }

    public void deleteTool(String id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("history", "tool_id=?", new String[]{id});
        db.delete("tools", "id=?", new String[]{id});
    }

    public List<Tool> getAllTools() {
        List<Tool> list = new ArrayList<Tool>();
        Cursor c = getReadableDatabase().query("tools", null, null, null, null, null, "created_at ASC");
        try {
            while (c.moveToNext()) list.add(fromCursor(c));
        } finally {
            c.close();
        }
        return list;
    }

    public Tool getTool(String id) {
        Cursor c = getReadableDatabase().query("tools", null, "id=?", new String[]{id}, null, null, null);
        try {
            return c.moveToFirst() ? fromCursor(c) : null;
        } finally {
            c.close();
        }
    }

    public int getToolCount() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM tools", null);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    private ContentValues toValues(Tool t) {
        ContentValues v = new ContentValues();
        v.put("id", t.id);
        v.put("name", t.name);
        v.put("description", t.description);
        v.put("code", t.code);
        v.put("created_at", t.createdAt);
        v.put("icon", t.icon);
        v.put("inputs", t.inputsJson);
        return v;
    }

    private Tool fromCursor(Cursor c) {
        Tool t = new Tool();
        t.id = c.getString(c.getColumnIndexOrThrow("id"));
        t.name = c.getString(c.getColumnIndexOrThrow("name"));
        t.description = c.getString(c.getColumnIndexOrThrow("description"));
        t.code = c.getString(c.getColumnIndexOrThrow("code"));
        t.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        t.icon = c.getInt(c.getColumnIndexOrThrow("icon"));
        t.inputsJson = c.getString(c.getColumnIndexOrThrow("inputs"));
        return t;
    }

    // ---- history --------------------------------------------------------

    public void addHistory(String toolId, boolean ok, String output, long durationMs) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("tool_id", toolId);
        v.put("ran_at", System.currentTimeMillis());
        v.put("ok", ok ? 1 : 0);
        if (output != null && output.length() > 2000) output = output.substring(0, 2000);
        v.put("output", output);
        v.put("duration_ms", durationMs);
        db.insert("history", null, v);
        db.execSQL("DELETE FROM history WHERE tool_id=? AND _id NOT IN "
                + "(SELECT _id FROM history WHERE tool_id=? ORDER BY _id DESC LIMIT "
                + MAX_HISTORY_PER_TOOL + ")", new Object[]{toolId, toolId});
    }

    public List<HistoryEntry> getHistory(String toolId, int limit) {
        List<HistoryEntry> list = new ArrayList<HistoryEntry>();
        Cursor c = getReadableDatabase().query("history", null, "tool_id=?", new String[]{toolId},
                null, null, "_id DESC", String.valueOf(limit));
        try {
            while (c.moveToNext()) {
                HistoryEntry h = new HistoryEntry();
                h.ranAt = c.getLong(c.getColumnIndexOrThrow("ran_at"));
                h.ok = c.getInt(c.getColumnIndexOrThrow("ok")) == 1;
                h.output = c.getString(c.getColumnIndexOrThrow("output"));
                h.durationMs = c.getLong(c.getColumnIndexOrThrow("duration_ms"));
                list.add(h);
            }
        } finally {
            c.close();
        }
        return list;
    }

    public void clearHistory() {
        getWritableDatabase().delete("history", null, null);
    }

    public long databaseSizeBytes() {
        File f = appContext.getDatabasePath(DB_NAME);
        return f.exists() ? f.length() : 0;
    }
}
