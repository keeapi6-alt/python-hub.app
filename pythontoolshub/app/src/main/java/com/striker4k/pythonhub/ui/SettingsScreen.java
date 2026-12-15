package com.striker4k.pythonhub.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import com.striker4k.pythonhub.R;
import com.striker4k.pythonhub.data.ToolDatabase;
import com.striker4k.pythonhub.python.PythonBridge;

import org.json.JSONObject;

import java.io.File;

public class SettingsScreen extends Screen {
    private TextView runtime;
    private TextView storage;
    private View navyCheck;
    private View blackCheck;
    private boolean runtimeLoaded;

    public SettingsScreen(MainActivity a) {
        super(a);
    }

    @Override
    protected View onCreateView(LayoutInflater inflater) {
        View v = inflater.inflate(R.layout.view_settings, null);
        runtime = (TextView) v.findViewById(R.id.settings_runtime);
        storage = (TextView) v.findViewById(R.id.settings_storage);
        navyCheck = v.findViewById(R.id.theme_navy_check);
        blackCheck = v.findViewById(R.id.theme_black_check);

        v.findViewById(R.id.theme_navy).setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                setTheme(ThemeManager.NAVY);
            }
        });
        v.findViewById(R.id.theme_black).setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                setTheme(ThemeManager.BLACK);
            }
        });
        v.findViewById(R.id.settings_clear).setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                Ui.dialog(activity).setTitle("Clear execution history?")
                        .setMessage("This removes the run history of all tools. The tools themselves are kept.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Clear", new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int w) {
                                ToolDatabase.get(activity).clearHistory();
                                Toast.makeText(activity, "History cleared", Toast.LENGTH_SHORT).show();
                                refresh();
                            }
                        }).show();
            }
        });
        v.findViewById(R.id.settings_about).setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                MenuScreen.showAbout(activity);
            }
        });
        return v;
    }

    private void setTheme(int theme) {
        ThemeManager.set(activity, theme);
        activity.applyTheme();
        updateChecks();
    }

    private void updateChecks() {
        int t = ThemeManager.get(activity);
        navyCheck.setVisibility(t == ThemeManager.NAVY ? View.VISIBLE : View.INVISIBLE);
        blackCheck.setVisibility(t == ThemeManager.BLACK ? View.VISIBLE : View.INVISIBLE);
    }

    @Override
    public void refresh() {
        updateChecks();
        ToolDatabase db = ToolDatabase.get(activity);
        long sandbox = dirSize(new File(activity.getFilesDir(), "sandbox"));
        storage.setText("Custom tools: " + db.getToolCount()
                + "\nDatabase size: " + Ui.size(db.databaseSizeBytes())
                + "\nSandbox files: " + Ui.size(sandbox));

        if (!runtimeLoaded) {
            runtimeLoaded = true;
            PythonBridge.get(activity).info(new PythonBridge.RawCallback() {
                public void onDone(String json, String error) {
                    String text;
                    try {
                        JSONObject o = new JSONObject(json);
                        text = o.optString("implementation") + " " + o.optString("version")
                                + " (Chaquopy)\nArchitecture: " + o.optString("machine");
                    } catch (Exception e) {
                        runtimeLoaded = false;
                        text = "Runtime unavailable: " + (error != null ? error : e.getMessage());
                    }
                    runtime.setText(text + "\nTime limit: " + PythonBridge.TIMEOUT_SECONDS
                            + " s per run\nOutput limit: " + (PythonBridge.MAX_OUTPUT_CHARS / 1024)
                            + " KB\nRuns offline in an isolated process");
                }
            });
        }
    }

    private static long dirSize(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long total = 0;
        File[] children = f.listFiles();
        if (children != null) for (File c : children) total += dirSize(c);
        return total;
    }
}
