package com.striker4k.pythonhub.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.striker4k.pythonhub.R;

/** "Tool Added Successfully!" confirmation screen. */
public class ToolAddedActivity extends Activity {
    public static final String EXTRA_NAME = "name";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tool_added);
        Ui.styleWindow(this);
        ThemeManager.apply(findViewById(R.id.root));

        String name = getIntent().getStringExtra(EXTRA_NAME);
        if (name != null) {
            ((TextView) findViewById(R.id.ta_message)).setText(
                    "“" + name + "” is now available\nin the Tools section.");
        }
        findViewById(R.id.ta_back).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        findViewById(R.id.ta_go).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(ToolAddedActivity.this, MainActivity.class);
                i.putExtra(MainActivity.EXTRA_TAB, MainActivity.TOOLS);
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
                finish();
            }
        });
    }
}
