package com.striker4k.pythonhub.python;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.Process;
import android.os.RemoteException;

import java.util.ArrayDeque;

/**
 * Client side of the Python sandbox. Calls are queued and run one at a time
 * in the separate ":sandbox" process, so the UI never blocks. If a call
 * exceeds its hard timeout the sandbox process is killed and restarted.
 */
public final class PythonBridge {
    public static final int TIMEOUT_SECONDS = 10;
    public static final int MAX_OUTPUT_CHARS = 65536;
    private static final long HARD_EXTRA_MS = 10000;

    public interface RawCallback {
        void onDone(String json, String error);
    }

    public interface ValidationCallback {
        void onValidation(Validation v);
    }

    public interface ResultCallback {
        void onResult(PyResult r);
    }

    private static class Request {
        int id;
        String fn;
        String[] args;
        long hardTimeoutMs;
        RawCallback cb;
    }

    private static PythonBridge instance;

    public static synchronized PythonBridge get(Context c) {
        if (instance == null) instance = new PythonBridge(c.getApplicationContext());
        return instance;
    }

    private final Context ctx;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayDeque<Request> queue = new ArrayDeque<Request>();
    private final Messenger reply;
    private Request active;
    private Runnable timeoutTask;
    private Messenger service;
    private ServiceConnection connection;
    private boolean binding;
    private int servicePid;
    private int nextId = 1;

    private PythonBridge(Context c) {
        ctx = c;
        reply = new Messenger(new Handler(Looper.getMainLooper()) {
            @Override
            public void handleMessage(Message m) {
                onReply(m);
            }
        });
    }

    // ---- public API -------------------------------------------------------

    public void validate(String code, final ValidationCallback cb) {
        enqueue("validate", new String[]{code}, 20000, new RawCallback() {
            public void onDone(String json, String error) {
                cb.onValidation(Validation.fromJson(json, error));
            }
        });
    }

    public void execute(String code, String inputsJson, final ResultCallback cb) {
        long hard = TIMEOUT_SECONDS * 1000L + HARD_EXTRA_MS;
        enqueue("execute", new String[]{code, inputsJson}, hard, new RawCallback() {
            public void onDone(String json, String error) {
                cb.onResult(PyResult.fromJson(json, error));
            }
        });
    }

    public void info(RawCallback cb) {
        enqueue("info", new String[0], 20000, cb);
    }

    // ---- internals --------------------------------------------------------

    private void enqueue(String fn, String[] args, long hardMs, RawCallback cb) {
        Request r = new Request();
        r.id = nextId++;
        r.fn = fn;
        r.args = args;
        r.hardTimeoutMs = hardMs;
        r.cb = cb;
        queue.add(r);
        pump();
    }

    private void pump() {
        if (active != null || queue.isEmpty()) return;
        if (service == null) {
            ensureBound();
            return;
        }
        final Request r = queue.poll();
        active = r;
        Message m = Message.obtain(null, RunnerService.MSG_CALL);
        Bundle b = new Bundle();
        b.putInt("id", r.id);
        b.putString("fn", r.fn);
        b.putStringArray("args", r.args);
        m.setData(b);
        m.replyTo = reply;
        try {
            service.send(m);
        } catch (RemoteException e) {
            finishActive(null, "Cannot reach the Python sandbox.");
            return;
        }
        timeoutTask = new Runnable() {
            public void run() {
                onHardTimeout(r);
            }
        };
        main.postDelayed(timeoutTask, r.hardTimeoutMs);
    }

    private void ensureBound() {
        if (binding) return;
        binding = true;
        final ServiceConnection conn = new ServiceConnection() {
            public void onServiceConnected(ComponentName name, IBinder binder) {
                if (connection != this) return;
                service = new Messenger(binder);
                binding = false;
                pump();
            }

            public void onServiceDisconnected(ComponentName name) {
                if (connection != this) return;
                service = null;
                binding = false;
                servicePid = 0;
                if (active != null) {
                    finishActive(null, "The Python sandbox process stopped unexpectedly.");
                }
            }
        };
        connection = conn;
        boolean ok = ctx.bindService(new Intent(ctx, RunnerService.class), conn, Context.BIND_AUTO_CREATE);
        if (!ok) {
            binding = false;
            connection = null;
            failAll("Could not start the Python sandbox.");
        }
    }

    private void onReply(Message m) {
        Bundle b = m.getData();
        if (m.what == RunnerService.MSG_STARTED) {
            if (active != null && active.id == m.arg1) servicePid = m.arg2;
        } else if (m.what == RunnerService.MSG_RESULT) {
            int id = b.getInt("id");
            if (active != null && active.id == id) {
                finishActive(b.getString("json"), b.getString("error"));
            }
        }
    }

    private void onHardTimeout(Request r) {
        if (active != r) return;
        tearDownService();
        finishActive(null, "Execution stopped: the script did not finish in time and was terminated.");
    }

    private void tearDownService() {
        ServiceConnection conn = connection;
        connection = null;
        service = null;
        binding = false;
        if (conn != null) {
            try {
                ctx.unbindService(conn);
            } catch (IllegalArgumentException e) {
                // already unbound
            }
        }
        if (servicePid > 0) Process.killProcess(servicePid);
        servicePid = 0;
    }

    private void finishActive(String json, String error) {
        if (timeoutTask != null) main.removeCallbacks(timeoutTask);
        timeoutTask = null;
        Request r = active;
        active = null;
        if (r != null) r.cb.onDone(json, error);
        pump();
    }

    private void failAll(String error) {
        while (!queue.isEmpty()) queue.poll().cb.onDone(null, error);
    }
}
