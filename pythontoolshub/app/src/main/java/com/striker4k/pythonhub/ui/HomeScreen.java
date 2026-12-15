package com.striker4k.pythonhub.ui;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.striker4k.pythonhub.R;
import com.striker4k.pythonhub.data.Tool;
import com.striker4k.pythonhub.data.ToolDatabase;

import java.util.ArrayList;
import java.util.List;

public class HomeScreen extends Screen {
    private LinearLayout grid;
    private TextView count;
    private TextView empty;

    public HomeScreen(MainActivity a) {
        super(a);
    }

    @Override
    protected View onCreateView(LayoutInflater inflater) {
        View v = inflater.inflate(R.layout.view_home, null);
        grid = (LinearLayout) v.findViewById(R.id.home_grid);
        count = (TextView) v.findViewById(R.id.home_count);
        empty = (TextView) v.findViewById(R.id.home_empty);
        return v;
    }

    @Override
    public void refresh() {
        List<Tool> tools = ToolDatabase.get(activity).getAllTools();
        count.setText(tools.size() + (tools.size() == 1 ? " Tool" : " Tools"));
        empty.setVisibility(tools.isEmpty() ? View.VISIBLE : View.GONE);
        grid.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(activity);
        List<View> cells = new ArrayList<View>();
        for (final Tool t : tools) {
            View cell = inflater.inflate(R.layout.item_tool_card, null);
            ((ImageView) cell.findViewById(R.id.card_icon)).setImageResource(Ui.toolIcon(t.icon));
            ((TextView) cell.findViewById(R.id.card_name)).setText(t.name);
            cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Intent i = new Intent(activity, ToolDetailActivity.class);
                    i.putExtra(ToolDetailActivity.EXTRA_TOOL_ID, t.id);
                    activity.startActivity(i);
                }
            });
            cells.add(cell);
        }
        View more = inflater.inflate(R.layout.item_tool_card, null);
        ImageView moreIcon = (ImageView) more.findViewById(R.id.card_icon);
        moreIcon.setImageResource(R.drawable.ic_add);
        moreIcon.setColorFilter(0xFFA5B4D4);
        ((TextView) more.findViewById(R.id.card_name)).setText("More Tools");
        more.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                activity.select(MainActivity.TOOLS);
            }
        });
        cells.add(more);

        int margin = Ui.dp(activity, 4);
        for (int i = 0; i < cells.size(); i += 3) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < 3; j++) {
                View cell = (i + j < cells.size()) ? cells.get(i + j) : new View(activity);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(activity, 92), 1f);
                lp.setMargins(margin, margin, margin, margin);
                row.addView(cell, lp);
            }
            grid.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
    }
}
