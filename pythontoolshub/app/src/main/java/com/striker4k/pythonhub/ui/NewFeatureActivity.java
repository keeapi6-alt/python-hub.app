package com.striker4k.pythonhub.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.striker4k.pythonhub.R;
import com.striker4k.pythonhub.data.Tool;
import com.striker4k.pythonhub.data.ToolDatabase;
import com.striker4k.pythonhub.data.ToolInputs;
import com.striker4k.pythonhub.python.PyResult;
import com.striker4k.pythonhub.python.PythonBridge;
import com.striker4k.pythonhub.python.Validation;

import java.util.UUID;

/**
 * Create (or edit) a tool: name, description, code editor, validation,
 * Run Code and Add as Tool. Nothing is ever executed without a tap on Run.
 */
public class NewFeatureActivity extends Activity {
    public static final String EXTRA_TOOL_ID = "tool_id";
    private static final String DEFAULT_CODE =
            "def run():\n    return \"Hello from Python Tools Hub!\"\n";

    private interface OnValid {
        void onValid(Validation v);
    }

    private static final int ST_IDLE = 0, ST_OK = 1, ST_ERROR = 2, ST_BUSY = 3;

    private EditText etName, etDesc;
    private CodeEditorView editor;
    private TextView tvStatus, tvOutput, tvOutputLabel;
    private ImageView ivStatus;
    private View outputBox;
    private Button btnRun, btnSave, btnCheck;
    private Tool editing;
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_new_feature);
        Ui.styleWindow(this);
        ThemeManager.apply(findViewById(R.id.root));

        etName = (EditText) findViewById(R.id.nf_name);
        etDesc = (EditText) findViewById(R.id.nf_desc);
        editor = (CodeEditorView) findViewById(R.id.nf_editor);
        tvStatus = (TextView) findViewById(R.id.nf_status);
        ivStatus = (ImageView) findViewById(R.id.nf_status_icon);
        outputBox = findViewById(R.id.nf_output_box);
        tvOutput = (TextView) findViewById(R.id.nf_output);
        tvOutputLabel = (TextView) findViewById(R.id.nf_output_label);
        btnRun = (Button) findViewById(R.id.nf_run);
        btnSave = (Button) findViewById(R.id.nf_save);
        btnCheck = (Button) findViewById(R.id.nf_check);

        String id = getIntent().getStringExtra(EXTRA_TOOL_ID);
        if (id != null) editing = ToolDatabase.get(this).getTool(id);
        if (editing != null) {
            ((TextView) findViewById(R.id.nf_title)).setText("Edit Tool");
            ((TextView) findViewById(R.id.nf_heading)).setText("Edit Tool");
            etName.setText(editing.name);
            etDesc.setText(editing.description);
            editor.setCode(editing.code);
            btnSave.setText("Save Changes");
        } else {
            editor.setCode(DEFAULT_CODE);
        }

        editor.setOnCodeChanged(new Runnable() {
            public void run() {
                if (!busy) setStatus(ST_IDLE, "Not validated yet");
            }
        });
        findViewById(R.id.nf_back).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        btnCheck.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                validate(null);
            }
        });
        btnRun.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                runCode();
            }
        });
        btnSave.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                save();
            }
        });
    }

    private void setBusy(boolean b) {
        busy = b;
        btnRun.setEnabled(!b);
        btnSave.setEnabled(!b);
        btnCheck.setEnabled(!b);
    }

    private void setStatus(int kind, String text) {
        int color;
        int icon;
        switch (kind) {
            case ST_OK:
                color = 0xFF39E36B;
                icon = R.drawable.ic_check_circle;
                break;
            case ST_ERROR:
                color = 0xFFFF5C6C;
                icon = R.drawable.ic_close;
                break;
            case ST_BUSY:
                color = 0xFF4DA3FF;
                icon = R.drawable.ic_info;
                break;
            default:
                color = 0xFF6F7FA3;
                icon = R.drawable.ic_info;
        }
        ivStatus.setImageResource(icon);
        ivStatus.setColorFilter(color);
        tvStatus.setTextColor(color);
        tvStatus.setText(text);
    }

    private void validate(final OnValid next) {
        String code = editor.getCode();
        if (code.trim().length() == 0) {
            setStatus(ST_ERROR, "Write some Python code first.");
            return;
        }
        setBusy(true);
        setStatus(ST_BUSY, "Validating…");
        PythonBridge.get(this).validate(code, new PythonBridge.ValidationCallback() {
            public void onValidation(Validation v) {
                setBusy(false);
                if (isFinishing()) return;
                if (v.ok) {
                    setStatus(ST_OK, v.hasRun
                            ? "Valid Python — run() found"
                            : "Valid Python — no run() function, the script runs top to bottom");
                    if (next != null) next.onValid(v);
                } else {
                    setStatus(ST_ERROR, v.error);
                }
            }
        });
    }

    private void runCode() {
        validate(new OnValid() {
            public void onValid(Validation v) {
                setBusy(true);
                outputBox.setVisibility(View.VISIBLE);
                outputBox.setBackgroundResource(R.drawable.bg_output_ok);
                tvOutputLabel.setText("Running…");
                tvOutputLabel.setTextColor(0xFF4DA3FF);
                tvOutput.setText("");
                PythonBridge.get(NewFeatureActivity.this).execute(editor.getCode(),
                        ToolInputs.defaultsJson(v.inputsJson), new PythonBridge.ResultCallback() {
                            public void onResult(PyResult r) {
                                setBusy(false);
                                if (isFinishing()) return;
                                int color = r.ok ? 0xFF39E36B : 0xFFFF5C6C;
                                outputBox.setBackgroundResource(r.ok ? R.drawable.bg_output_ok : R.drawable.bg_output_error);
                                tvOutputLabel.setText(r.ok ? "Output:  (" + r.durationMs + " ms)" : "Error:");
                                tvOutputLabel.setTextColor(color);
                                tvOutput.setTextColor(color);
                                tvOutput.setText(r.displayText());
                            }
                        });
            }
        });
    }

    private void save() {
        final String name = etName.getText().toString().trim();
        if (name.length() == 0) {
            etName.setError("Enter a feature name");
            etName.requestFocus();
            return;
        }
        validate(new OnValid() {
            public void onValid(Validation v) {
                persist(name, v);
            }
        });
    }

    private void persist(String name, Validation v) {
        ToolDatabase db = ToolDatabase.get(this);
        String desc = etDesc.getText().toString().trim();
        if (desc.length() == 0) desc = "Custom Python tool";

        if (editing != null) {
            editing.name = name;
            editing.description = desc;
            editing.code = editor.getCode();
            editing.inputsJson = v.inputsJson;
            db.updateTool(editing);
            Toast.makeText(this, "Tool updated", Toast.LENGTH_SHORT).show();
            finish();
        } else {
            Tool t = new Tool();
            t.id = UUID.randomUUID().toString();
            t.name = name;
            t.description = desc;
            t.code = editor.getCode();
            t.createdAt = System.currentTimeMillis();
            t.icon = db.getToolCount() % Ui.TOOL_ICONS.length;
            t.inputsJson = v.inputsJson;
            db.insertTool(t);
            Intent i = new Intent(this, ToolAddedActivity.class);
            i.putExtra(ToolAddedActivity.EXTRA_NAME, name);
            startActivity(i);
            finish();
        }
    }
}
