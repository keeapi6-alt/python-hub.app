package com.striker4k.pythonhub.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.striker4k.pythonhub.R;

public class MainActivity extends Activity {
    public static final String EXTRA_TAB = "tab";
    public static final int HOME = 0, TOOLS = 1, SETTINGS = 2, MENU = 3;

    private static final int COLOR_ACTIVE = 0xFF2D7BFF;
    private static final int COLOR_INACTIVE = 0xFFA5B4D4;

    private FrameLayout content;
    private final Screen[] screens = new Screen[4];
    private final int[] navIds = {R.id.nav_home, R.id.nav_tools, R.id.nav_settings, R.id.nav_menu};
    private final int[] iconIds = {R.id.nav_home_icon, R.id.nav_tools_icon, R.id.nav_settings_icon, R.id.nav_menu_icon};
    private final int[] labelIds = {R.id.nav_home_label, R.id.nav_tools_label, R.id.nav_settings_label, R.id.nav_menu_label};
    private int current = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Ui.styleWindow(this);
        ThemeManager.apply(findViewById(R.id.root));
        content = (FrameLayout) findViewById(R.id.content);

        for (int i = 0; i < navIds.length; i++) {
            final int tab = i;
            findViewById(navIds[i]).setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    select(tab);
                }
            });
        }
        select(getIntent().getIntExtra(EXTRA_TAB, HOME));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        select(intent.getIntExtra(EXTRA_TAB, HOME));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (current >= 0 && screens[current] != null) screens[current].refresh();
    }

    @Override
    public void onBackPressed() {
        if (current != HOME) select(HOME);
        else super.onBackPressed();
    }

    public void applyTheme() {
        ThemeManager.apply(findViewById(R.id.root));
    }

    public void select(int tab) {
        if (screens[tab] == null) screens[tab] = createScreen(tab);
        current = tab;
        content.removeAllViews();
        content.addView(screens[tab].getView(), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        screens[tab].refresh();
        for (int i = 0; i < navIds.length; i++) {
            int color = (i == tab) ? COLOR_ACTIVE : COLOR_INACTIVE;
            ((ImageView) findViewById(iconIds[i])).setColorFilter(color);
            ((TextView) findViewById(labelIds[i])).setTextColor(color);
        }
    }

    private Screen createScreen(int tab) {
        switch (tab) {
            case TOOLS:
                return new ToolsScreen(this);
            case SETTINGS:
                return new SettingsScreen(this);
            case MENU:
                return new MenuScreen(this);
            default:
                return new HomeScreen(this);
        }
    }
}
