package com.striker4k.pythonhub.ui;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;

/** One tab of the main activity. */
public abstract class Screen {
    protected final MainActivity activity;
    private View view;

    protected Screen(MainActivity activity) {
        this.activity = activity;
    }

    public View getView() {
        if (view == null) view = onCreateView(LayoutInflater.from(activity));
        return view;
    }

    protected abstract View onCreateView(LayoutInflater inflater);

    /** Called every time the tab is shown. */
    public void refresh() {}
}
