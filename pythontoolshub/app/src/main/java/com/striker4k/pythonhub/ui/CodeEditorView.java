package com.striker4k.pythonhub.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.striker4k.pythonhub.R;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Native code editor: monospace font, line numbers, Python syntax
 * highlighting, auto-indent, Tab, copy / paste / select all / clear.
 */
public class CodeEditorView extends LinearLayout {

    private static class HlSpan extends ForegroundColorSpan {
        HlSpan(int color) {
            super(color);
        }
    }

    private static final int C_KEYWORD = 0xFFC678DD;
    private static final int C_BUILTIN = 0xFF61AFEF;
    private static final int C_NUMBER = 0xFFD19A66;
    private static final int C_STRING = 0xFFFFD479;
    private static final int C_COMMENT = 0xFF6A7BA2;

    private static final Pattern NUMBER = Pattern.compile("\\b\\d+(\\.\\d+)?\\b");
    private static final Pattern BUILTIN = Pattern.compile(
            "\\b(print|len|range|int|str|float|list|dict|set|tuple|sum|min|max|abs|round|sorted|"
                    + "enumerate|zip|map|filter|open|type|bool|reversed|any|all|isinstance)\\b");
    private static final Pattern KEYWORD = Pattern.compile(
            "\\b(def|class|return|if|elif|else|for|while|import|from|as|try|except|finally|with|"
                    + "lambda|pass|break|continue|in|is|not|and|or|None|True|False|raise|yield|"
                    + "global|nonlocal|assert|del)\\b");
    private static final Pattern STRING = Pattern.compile(
            "\"\"\"[\\s\\S]*?\"\"\"|'''[\\s\\S]*?'''|\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])*'");
    private static final Pattern COMMENT = Pattern.compile("#[^\\n]*");

    private final EditText input;
    private final TextView gutter;
    private boolean busy;
    private int indentPos = -1;
    private int lastLineCount = -1;
    private Runnable onChanged;

    public CodeEditorView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        LayoutInflater.from(context).inflate(R.layout.view_code_editor, this, true);
        input = (EditText) findViewById(R.id.ce_input);
        gutter = (TextView) findViewById(R.id.ce_gutter);

        OnTouchListener keepTouch = new OnTouchListener() {
            public boolean onTouch(View v, MotionEvent e) {
                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                return false;
            }
        };
        findViewById(R.id.ce_vscroll).setOnTouchListener(keepTouch);
        findViewById(R.id.ce_hscroll).setOnTouchListener(keepTouch);
        input.setOnTouchListener(keepTouch);
        input.setHorizontallyScrolling(true);

        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!busy && before == 0 && count == 1 && s.charAt(start) == '\n') {
                    indentPos = start + 1;
                } else {
                    indentPos = -1;
                }
            }

            public void afterTextChanged(Editable e) {
                if (busy) return;
                busy = true;
                try {
                    if (indentPos >= 0) {
                        applyAutoIndent(e, indentPos);
                        indentPos = -1;
                    }
                    highlight(e);
                    updateGutter(e);
                } finally {
                    busy = false;
                }
                if (onChanged != null) onChanged.run();
            }
        });

        findViewById(R.id.ce_tab).setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                int a = Math.min(input.getSelectionStart(), input.getSelectionEnd());
                int b = Math.max(input.getSelectionStart(), input.getSelectionEnd());
                if (a < 0) a = b = input.length();
                input.getText().replace(a, b, "    ");
            }
        });
        findViewById(R.id.ce_copy).setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                copy();
            }
        });
        findViewById(R.id.ce_paste).setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                paste();
            }
        });
        findViewById(R.id.ce_select_all).setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                input.requestFocus();
                input.selectAll();
            }
        });
        findViewById(R.id.ce_clear).setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                input.setText("");
            }
        });
        updateGutter(input.getText());
    }

    public String getCode() {
        return input.getText().toString();
    }

    public void setCode(String code) {
        input.setText(code);
        input.setSelection(input.length());
    }

    public void setOnCodeChanged(Runnable r) {
        onChanged = r;
    }

    private void copy() {
        int a = Math.min(input.getSelectionStart(), input.getSelectionEnd());
        int b = Math.max(input.getSelectionStart(), input.getSelectionEnd());
        String text = (a >= 0 && b > a) ? input.getText().subSequence(a, b).toString() : getCode();
        ClipboardManager cm = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("code", text));
        Toast.makeText(getContext(), "Copied", Toast.LENGTH_SHORT).show();
    }

    private void paste() {
        ClipboardManager cm = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip().getItemCount() == 0) return;
        CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(getContext());
        if (t == null) return;
        int a = Math.min(input.getSelectionStart(), input.getSelectionEnd());
        int b = Math.max(input.getSelectionStart(), input.getSelectionEnd());
        if (a < 0) a = b = input.length();
        input.getText().replace(a, b, t);
    }

    /** Keep the previous line's indentation; add 4 spaces after a trailing colon. */
    private void applyAutoIndent(Editable e, int pos) {
        int lineStart = pos - 2;
        while (lineStart >= 0 && e.charAt(lineStart) != '\n') lineStart--;
        lineStart++;
        int lineEnd = pos - 1;
        StringBuilder indent = new StringBuilder();
        int i = lineStart;
        while (i < lineEnd && (e.charAt(i) == ' ' || e.charAt(i) == '\t')) {
            indent.append(e.charAt(i));
            i++;
        }
        int j = lineEnd - 1;
        while (j >= lineStart && (e.charAt(j) == ' ' || e.charAt(j) == '\t')) j--;
        if (j >= lineStart && e.charAt(j) == ':') indent.append("    ");
        if (indent.length() > 0) {
            e.insert(pos, indent.toString());
            input.setSelection(pos + indent.length());
        }
    }

    private void updateGutter(Editable e) {
        int lines = 1;
        for (int i = 0; i < e.length(); i++) if (e.charAt(i) == '\n') lines++;
        if (lines == lastLineCount) return;
        lastLineCount = lines;
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= lines; i++) {
            if (i > 1) sb.append('\n');
            sb.append(i);
        }
        gutter.setText(sb);
    }

    private void highlight(Editable e) {
        HlSpan[] old = e.getSpans(0, e.length(), HlSpan.class);
        for (int i = 0; i < old.length; i++) e.removeSpan(old[i]);
        String s = e.toString();
        paint(e, s, NUMBER, C_NUMBER);
        paint(e, s, BUILTIN, C_BUILTIN);
        paint(e, s, KEYWORD, C_KEYWORD);
        paint(e, s, STRING, C_STRING);
        paint(e, s, COMMENT, C_COMMENT);
    }

    private void paint(Editable e, String s, Pattern p, int color) {
        Matcher m = p.matcher(s);
        while (m.find()) {
            e.setSpan(new HlSpan(color), m.start(), m.end(), Editable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }
}
