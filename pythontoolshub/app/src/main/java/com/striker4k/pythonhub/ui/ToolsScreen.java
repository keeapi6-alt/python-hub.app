package com.striker4k.pythonhub.ui;

import android.content.Context;
import android.content.Intent;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.striker4k.pythonhub.R;
import com.striker4k.pythonhub.data.Tool;
import com.striker4k.pythonhub.data.ToolDatabase;

import java.util.List;
import java.util.Locale;

public class ToolsScreen extends Screen {
    private static final long NEW_WINDOW_MS = 24L * 60 * 60 * 1000;

    private LinearLayout list;
    private EditText search;
    private String query = "";

    public ToolsScreen(MainActivity a) {
        super(a);
    }

    @Override
    protected View onCreateView(LayoutInflater inflater) {
        View v = inflater.inflate(R.layout.view_tools, null);
        list = (LinearLayout) v.findViewById(R.id.tools_list);
        search = (EditText) v.findViewById(R.id.tools_search_input);
        v.findViewById(R.id.tools_search_btn).setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                boolean show = search.getVisibility() != View.VISIBLE;
                search.setVisibility(show ? View.VISIBLE : View.GONE);
                InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (show) {
                    search.requestFocus();
                    imm.showSoftInput(search, 0);
                } else {
                    search.setText("");
                    imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
                }
            }
        });
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            public void afterTextChanged(Editable e) {
                query = e.toString().trim().toLowerCase(Locale.getDefault());
                refresh();
            }
        });
        return v;
    }

    @Override
    public void refresh() {
        list.removeAllViews();
        List<Tool> tools = ToolDatabase.get(activity).getAllTools();
        LayoutInflater inflater = LayoutInflater.from(activity);
        long now = System.currentTimeMillis();
        Tool newest = tools.isEmpty() ? null : tools.get(tools.size() - 1);
        int shown = 0;

        for (final Tool t : tools) {
            if (query.length() > 0
                    && !t.name.toLowerCase(Locale.getDefault()).contains(query)
                    && !t.description.toLowerCase(Locale.getDefault()).contains(query)) {
                continue;
            }
            shown++;
            View row = inflater.inflate(R.layout.item_tool_row, null);
            ((ImageView) row.findViewById(R.id.row_icon)).setImageResource(Ui.toolIcon(t.icon));
            ((TextView) row.findViewById(R.id.row_name)).setText(t.name);
            ((TextView) row.findViewById(R.id.row_desc)).setText(t.description);
            if (t == newest && now - t.createdAt < NEW_WINDOW_MS) {
                row.setBackgroundResource(R.drawable.bg_card_highlight);
                row.findViewById(R.id.row_new).setVisibility(View.VISIBLE);
            }
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Intent i = new Intent(activity, ToolDetailActivity.class);
                    i.putExtra(ToolDetailActivity.EXTRA_TOOL_ID, t.id);
                    activity.startActivity(i);
                }
            });
            list.addView(row);
        }

        if (shown == 0) {
            TextView tv = new TextView(activity);
            tv.setText(tools.isEmpty()
                    ? "No tools yet.\nOpen Menu › New Feature to add your first Python tool."
                    : "No tools match your search.");
            tv.setTextColor(0xFF6F7FA3);
            tv.setTextSize(14);
            tv.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 24), Ui.dp(activity, 8), 0);
            list.addView(tv);
        }
    }
}
