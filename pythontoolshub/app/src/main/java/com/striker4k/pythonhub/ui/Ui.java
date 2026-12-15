package com.striker4k.pythonhub.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;

import com.striker4k.pythonhub.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Small shared UI helpers. */
public final class Ui {
    private Ui() {}

    public static final int[] TOOL_ICONS = {
            R.drawable.ic_tool_rocket, R.drawable.ic_tool_bolt, R.drawable.ic_tool_flask,
            R.drawable.ic_tool_cube, R.drawable.ic_tool_chart, R.drawable.ic_tool_star
    };

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static int toolIcon(int index) {
        return TOOL_ICONS[Math.abs(index) % TOOL_ICONS.length];
    }

    public static String date(long ms) {
        return new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(new Date(ms));
    }

    public static String size(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    public static void styleWindow(Activity a) {
        a.getWindow().setStatusBarColor(0xFF02040A);
        a.getWindow().setNavigationBarColor(0xFF02040A);
    }

    public static AlertDialog.Builder dialog(Activity a) {
        return new AlertDialog.Builder(a, android.R.style.Theme_Material_Dialog_Alert);
    }

    public static void message(Activity a, String title, String text) {
        dialog(a).setTitle(title).setMessage(text).setPositiveButton("OK", null).show();
    }
}
