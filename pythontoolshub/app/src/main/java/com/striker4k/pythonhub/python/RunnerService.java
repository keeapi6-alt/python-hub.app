package com.striker4k.pythonhub.python;

import android.app.Service;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Message;
import android.os.Messenger;
import android.os.Process;
import android.os.RemoteException;

import android.content.Context;

import java.lang.reflect.InvocationTargetException;
import java.io.File;

/**
 * Hosts the embedded Python interpreter. Declared with android:process=":sandbox"
 * so scripts never run inside the UI process and can be killed at any time.
 */
public class RunnerService extends Service {
    public static final int MSG_CALL = 1;
    public static final int MSG_STARTED = 2;
    public static final int MSG_RESULT = 3;

    private HandlerThread thread;
    private Messenger messenger;

    @Override
    public void onCreate() {
        super.onCreate();
        thread = new HandlerThread("python-runner");
        thread.start();
        messenger = new Messenger(new Handler(thread.getLooper()) {
            @Override
            public void handleMessage(Message m) {
                if (m.what == MSG_CALL) handleCall(m);
            }
        });
    }

    @Override
    public IBinder onBind(Intent intent) {
        return messenger.getBinder();
    }

    @Override
    public void onDestroy() {
        thread.quit();
        super.onDestroy();
    }

    private void handleCall(Message m) {
        Bundle in = m.getData();
        int id = in.getInt("id");
        String fn = in.getString("fn");
        String[] args = in.getStringArray("args");
        Messenger to = m.replyTo;
        if (to == null) return;

        // Tell the client our pid so it can kill this process on a hard timeout.
        send(to, Message.obtain(null, MSG_STARTED, id, Process.myPid()));

        String json = null;
        String error = null;
        try {
            File sandbox = new File(getFilesDir(), "sandbox");
            sandbox.mkdirs();

            Object[] callArgs;
            if ("execute".equals(fn)) {
                callArgs = new Object[]{args[0], args[1],
                        String.valueOf(PythonBridge.TIMEOUT_SECONDS),
                        sandbox.getAbsolutePath(),
                        String.valueOf(PythonBridge.MAX_OUTPUT_CHARS)};
            } else if ("validate".equals(fn)) {
                callArgs = new Object[]{args[0]};
            } else {
                callArgs = new Object[0];
            }
            json = callPython(fn, callArgs);
        } catch (Throwable t) {
            Throwable root = (t instanceof InvocationTargetException && t.getCause() != null) ? t.getCause() : t;
            error = (root instanceof ClassNotFoundException)
                    ? "The embedded Python runtime (Chaquopy) is not part of this build. "
                    + "Build the project with Android Studio or the included GitHub Actions "
                    + "workflow to enable running scripts."
                    : root.getClass().getSimpleName() + ": " + root.getMessage();
        }

        Message reply = Message.obtain(null, MSG_RESULT);
        Bundle out = new Bundle();
        out.putInt("id", id);
        out.putString("json", json);
        out.putString("error", error);
        reply.setData(out);
        send(to, reply);
    }

    /**
     * Calls hub_runner.<fn>(args) through reflection. Chaquopy is only a build-time
     * Gradle plugin, so reflection lets the Java sources compile in IDEs that cannot
     * run that plugin (e.g. CodeAssist). Without Chaquopy, a clear error is reported
     * - nothing is simulated.
     */
    private String callPython(String fn, Object[] callArgs) throws Exception {
        Class<?> pythonCls = Class.forName("com.chaquo.python.Python");
        boolean started = (Boolean) pythonCls.getMethod("isStarted").invoke(null);
        if (!started) {
            Class<?> platformBase = Class.forName("com.chaquo.python.Python$Platform");
            Class<?> androidPlatform = Class.forName("com.chaquo.python.android.AndroidPlatform");
            Object platform = androidPlatform.getConstructor(Context.class).newInstance(this);
            pythonCls.getMethod("start", platformBase).invoke(null, platform);
        }
        Object py = pythonCls.getMethod("getInstance").invoke(null);
        Object module = pythonCls.getMethod("getModule", String.class).invoke(py, "hub_runner");
        Class<?> pyObjectCls = Class.forName("com.chaquo.python.PyObject");
        Object result = pyObjectCls.getMethod("callAttr", String.class, Object[].class)
                .invoke(module, fn, callArgs);
        return result.toString();
    }

    private void send(Messenger to, Message msg) {
        try {
            to.send(msg);
        } catch (RemoteException e) {
            // client is gone
        }
    }
}
