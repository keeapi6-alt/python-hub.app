package com.striker4k.pythonhub.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

/** Two dark themes: Dark Navy (default, matches the design) and Pure Black. */
public final class ThemeManager {
    private ThemeManager() {}

    public static final int NAVY = 0;
    public static final int BLACK = 1;
    private static final String PREFS = "settings";
    private static final String KEY = "theme";

    public static int get(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, NAVY);
    }

    public static void set(Context c, int theme) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY, theme).apply();
    }

    public static void apply(View root) {
        int[] colors;
        if (get(root.getContext()) == BLACK) {
            colors = new int[]{0xFF000000, 0xFF000000};
        } else {
            colors = new int[]{0xFF0B1F5C, 0xFF060F2E, 0xFF02040A};
        }
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors));
    }
}
