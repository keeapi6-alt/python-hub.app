package com.striker4k.pythonhub.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.striker4k.pythonhub.R;

public class MenuScreen extends Screen {

    public MenuScreen(MainActivity a) {
        super(a);
    }

    @Override
    protected View onCreateView(LayoutInflater inflater) {
        View v = inflater.inflate(R.layout.view_menu, null);
        v.findViewById(R.id.menu_back).setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                activity.select(MainActivity.HOME);
            }
        });
        LinearLayout list = (LinearLayout) v.findViewById(R.id.menu_list);

        add(inflater, list, R.drawable.ic_add_circle, "New Feature", "Add your own Python tool", true,
                new Runnable() {
                    public void run() {
                        activity.startActivity(new Intent(activity, NewFeatureActivity.class));
                    }
                });
        add(inflater, list, R.drawable.ic_settings, "Settings", null, false, new Runnable() {
            public void run() {
                activity.select(MainActivity.SETTINGS);
            }
        });
        add(inflater, list, R.drawable.ic_info, "About App", null, false, new Runnable() {
            public void run() {
                showAbout(activity);
            }
        });
        add(inflater, list, R.drawable.ic_help, "Help & Support", null, false, new Runnable() {
            public void run() {
                Ui.message(activity, "Help & Support",
                        "1. Menu › New Feature, write a Python script with a run() function.\n"
                                + "2. Tap Run Code to try it, then Add as Tool.\n"
                                + "3. Your tool appears on Home and in Tools.\n\n"
                                + "Inputs: add a line like\nINPUTS = [(\"a\", \"First number\", \"1\")]\n"
                                + "and write def run(a): … to get input fields.\n\n"
                                + "Blocked modules: os, sys, subprocess, socket and similar. "
                                + "open() only works inside the private sandbox folder.");
            }
        });
        add(inflater, list, R.drawable.ic_share, "Share App", null, false, new Runnable() {
            public void run() {
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("text/plain");
                send.putExtra(Intent.EXTRA_TEXT, "Python Tools Hub - Run, Create, Explore.\n"
                        + "https://play.google.com/store/apps/details?id=" + activity.getPackageName());
                activity.startActivity(Intent.createChooser(send, "Share App"));
            }
        });
        add(inflater, list, R.drawable.ic_star, "Rate App", null, false, new Runnable() {
            public void run() {
                String pkg = activity.getPackageName();
                try {
                    activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg)));
                } catch (ActivityNotFoundException e) {
                    try {
                        activity.startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://play.google.com/store/apps/details?id=" + pkg)));
                    } catch (ActivityNotFoundException e2) {
                        Ui.message(activity, "Rate App", "No app available to open the store page.");
                    }
                }
            }
        });
        add(inflater, list, R.drawable.ic_shield, "Privacy Policy", null, false, new Runnable() {
            public void run() {
                Ui.message(activity, "Privacy Policy",
                        "Python Tools Hub works completely offline. It requests no permissions "
                                + "(not even internet access), collects no data and sends nothing "
                                + "anywhere. Your tools, scripts and history are stored only in the "
                                + "app's private storage on this device and are deleted when you "
                                + "uninstall the app.");
            }
        });
        add(inflater, list, R.drawable.ic_exit, "Exit", null, false, new Runnable() {
            public void run() {
                activity.finishAffinity();
            }
        });
        return v;
    }

    private void add(LayoutInflater inflater, LinearLayout list, int icon, String title,
                     String subtitle, boolean highlight, final Runnable action) {
        View row = inflater.inflate(R.layout.item_menu_row, null);
        ((ImageView) row.findViewById(R.id.menu_icon)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.menu_title)).setText(title);
        TextView sub = (TextView) row.findViewById(R.id.menu_subtitle);
        if (subtitle != null) {
            sub.setText(subtitle);
            sub.setVisibility(View.VISIBLE);
        }
        if (highlight) {
            row.setBackgroundResource(R.drawable.bg_card_highlight);
            ((ImageView) row.findViewById(R.id.menu_icon)).setColorFilter(0xFF4DA3FF);
        }
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                action.run();
            }
        });
        list.addView(row);
    }

    public static void showAbout(MainActivity a) {
        Ui.message(a, "Python Tools Hub",
                "Version 1.0\nPackage: " + a.getPackageName()
                        + "\n\nRun scripts, explore tools and boost your productivity.\n"
                        + "Every tool is a Python script stored on this device and executed by an "
                        + "embedded Python runtime in an isolated process.");
    }
}
