package com.striker4k.pythonhub.ui;

import android.app.Activity;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.striker4k.pythonhub.R;
import com.striker4k.pythonhub.data.HistoryEntry;
import com.striker4k.pythonhub.data.Tool;
import com.striker4k.pythonhub.data.ToolDatabase;
import com.striker4k.pythonhub.data.ToolInputs;
import com.striker4k.pythonhub.python.PyResult;
import com.striker4k.pythonhub.python.PythonBridge;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Dedicated screen of a custom tool: inputs, Run / Run Again, output, Edit, Delete, history. */
public class ToolDetailActivity extends Activity {
    public static final String EXTRA_TOOL_ID = "tool_id";

    private Tool tool;
    private LinearLayout inputsBox, historyBox;
    private View outputBox;
    private TextView tvOutput, tvOutLabel;
    private ImageView ivOutIcon;
    private Button btnRun;
    private final List<EditText> fields = new ArrayList<EditText>();
    private final List<String> fieldNames = new ArrayList<String>();
    private boolean hasRun;
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tool_detail);
        Ui.styleWindow(this);
        ThemeManager.apply(findViewById(R.id.root));

        inputsBox = (LinearLayout) findViewById(R.id.td_inputs);
        historyBox = (LinearLayout) findViewById(R.id.td_history);
        outputBox = findViewById(R.id.td_output_box);
        tvOutput = (TextView) findViewById(R.id.td_output);
        tvOutLabel = (TextView) findViewById(R.id.td_out_label);
        ivOutIcon = (ImageView) findViewById(R.id.td_out_icon);
        btnRun = (Button) findViewById(R.id.td_run);

        View.OnClickListener back = new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        };
        findViewById(R.id.td_back).setOnClickListener(back);
        findViewById(R.id.td_back_btn).setOnClickListener(back);
        btnRun.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                runTool();
            }
        });
        findViewById(R.id.td_edit).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(ToolDetailActivity.this, NewFeatureActivity.class);
                i.putExtra(NewFeatureActivity.EXTRA_TOOL_ID, tool.id);
                startActivity(i);
            }
        });
        findViewById(R.id.td_delete).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                confirmDelete();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        String id = getIntent().getStringExtra(EXTRA_TOOL_ID);
        tool = id == null ? null : ToolDatabase.get(this).getTool(id);
        if (tool == null) {
            finish();
            return;
        }
        ((TextView) findViewById(R.id.td_title)).setText(tool.name);
        ((TextView) findViewById(R.id.td_name)).setText(tool.name);
        ((TextView) findViewById(R.id.td_desc)).setText(tool.description);
        ((ImageView) findViewById(R.id.td_icon)).setImageResource(Ui.toolIcon(tool.icon));
        buildInputs();
        renderHistory();
    }

    private void buildInputs() {
        // keep typed values if the tool is re-shown
        List<String> old = new ArrayList<String>();
        for (EditText e : fields) old.add(e.getText().toString());
        inputsBox.removeAllViews();
        fields.clear();
        fieldNames.clear();
        List<ToolInputs.Field> defs = ToolInputs.parse(tool.inputsJson);
        for (int i = 0; i < defs.size(); i++) {
            ToolInputs.Field f = defs.get(i);
            TextView label = new TextView(this);
            label.setText(f.label);
            label.setTextColor(0xFFA5B4D4);
            label.setTextSize(13);
            label.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), 0, Ui.dp(this, 4));
            inputsBox.addView(label);

            EditText et = new EditText(this);
            et.setBackgroundResource(R.drawable.bg_input);
            et.setTextColor(0xFFFFFFFF);
            et.setTextSize(14);
            et.setSingleLine(true);
            et.setInputType(InputType.TYPE_CLASS_TEXT);
            et.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
            et.setText(i < old.size() && old.size() == defs.size() ? old.get(i) : f.def);
            inputsBox.addView(et, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));
            fields.add(et);
            fieldNames.add(f.name);
        }
    }

    private void runTool() {
        if (busy) return;
        JSONObject inputs = new JSONObject();
        for (int i = 0; i < fields.size(); i++) {
            try {
                inputs.put(fieldNames.get(i), fields.get(i).getText().toString());
            } catch (JSONException e) {
                // skip
            }
        }
        busy = true;
        btnRun.setEnabled(false);
        outputBox.setVisibility(View.VISIBLE);
        outputBox.setBackgroundResource(R.drawable.bg_output_ok);
        ivOutIcon.setImageResource(R.drawable.ic_info);
        ivOutIcon.setColorFilter(0xFF4DA3FF);
        tvOutLabel.setText("Running…");
        tvOutLabel.setTextColor(0xFF4DA3FF);
        tvOutput.setText("");

        PythonBridge.get(this).execute(tool.code, inputs.toString(), new PythonBridge.ResultCallback() {
            public void onResult(PyResult r) {
                busy = false;
                btnRun.setEnabled(true);
                hasRun = true;
                btnRun.setText("Run Again");
                String text = r.displayText();
                if (tool != null) {
                    ToolDatabase.get(ToolDetailActivity.this).addHistory(tool.id, r.ok, text, r.durationMs);
                }
                if (isFinishing()) return;
                int color = r.ok ? 0xFF39E36B : 0xFFFF5C6C;
                outputBox.setBackgroundResource(r.ok ? R.drawable.bg_output_ok : R.drawable.bg_output_error);
                ivOutIcon.setImageResource(r.ok ? R.drawable.ic_check_circle : R.drawable.ic_close);
                ivOutIcon.setColorFilter(color);
                tvOutLabel.setText(r.ok ? "Output:" : "Error:");
                tvOutLabel.setTextColor(color);
                tvOutput.setTextColor(color);
                tvOutput.setText(text);
                renderHistory();
            }
        });
    }

    private void renderHistory() {
        historyBox.removeAllViews();
        List<HistoryEntry> list = ToolDatabase.get(this).getHistory(tool.id, 10);
        if (list.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("No runs yet.");
            none.setTextColor(0xFF6F7FA3);
            none.setTextSize(13);
            none.setPadding(Ui.dp(this, 4), 0, 0, 0);
            historyBox.addView(none);
            return;
        }
        for (HistoryEntry h : list) {
            TextView row = new TextView(this);
            String preview = h.output == null ? "" : h.output.replace('\n', ' ');
            if (preview.length() > 90) preview = preview.substring(0, 90) + "…";
            row.setText((h.ok ? "✓  " : "✗  ") + Ui.date(h.ranAt) + "  •  " + h.durationMs + " ms\n" + preview);
            row.setTextColor(h.ok ? 0xFFA5B4D4 : 0xFFFF8A96);
            row.setTextSize(12);
            row.setMaxLines(2);
            row.setBackgroundResource(R.drawable.bg_card);
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 6);
            historyBox.addView(row, lp);
        }
    }

    private void confirmDelete() {
        Ui.dialog(this).setTitle("Delete tool?")
                .setMessage("“" + tool.name + "” and its history will be removed permanently.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        ToolDatabase.get(ToolDetailActivity.this).deleteTool(tool.id);
                        finish();
                    }
                }).show();
    }
}
