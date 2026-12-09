package com.example.screensize;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Point;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.IBinder;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

/**
 * Change the Android logical display size (same as "adb shell wm size WxH")
 * and density ("wm density N").
 *
 * Method 1: root (su).
 * Method 2: hidden IWindowManager API, needs WRITE_SECURE_SETTINGS granted once via ADB.
 *
 * After applying, a dialog asks to keep the change; if nobody taps "Keep"
 * within 15 seconds, it reverts automatically (protects against a size
 * that makes the touch screen unusable).
 */
public class MainActivity extends Activity {

    private EditText etW, etH, etDpi;
    private TextView tvInfo, tvLog;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int pad = dp(16);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("ปรับขนาดหน้าจอ (wm size)");
        title.setTextSize(22);
        root.addView(title);

        tvInfo = new TextView(this);
        tvInfo.setTextSize(16);
        tvInfo.setPadding(0, dp(8), 0, dp(8));
        root.addView(tvInfo);

        etW = field(root, "กว้าง (px)", "1920");
        etH = field(root, "สูง (px)", "1200");
        etDpi = field(root, "Density (dpi) เว้นว่าง = ไม่เปลี่ยน", "");

        TextView tLand = new TextView(this);
        tLand.setText("แนวนอน");
        root.addView(tLand);
        LinearLayout landscape = row(root);
        preset(landscape, "1920×1080", 1920, 1080);
        preset(landscape, "1920×1200", 1920, 1200);

        TextView tPort = new TextView(this);
        tPort.setText("แนวตั้ง");
        root.addView(tPort);
        LinearLayout portrait = row(root);
        preset(portrait, "1080×1920", 1080, 1920);
        preset(portrait, "1200×1920", 1200, 1920);
        preset(portrait, "1440×2560", 1440, 2560);

        LinearLayout actions = row(root);
        Button apply = new Button(this);
        apply.setText("ใช้ค่านี้");
        apply.setOnClickListener(v -> applyFromFields());
        actions.addView(apply, weight());

        Button reset = new Button(this);
        reset.setText("คืนค่าเดิม (Reset)");
        reset.setOnClickListener(v -> { reset(); refreshInfo(); });
        actions.addView(reset, weight());

        tvLog = new TextView(this);
        tvLog.setTextSize(13);
        tvLog.setPadding(0, dp(12), 0, 0);
        tvLog.setTextIsSelectable(true);
        root.addView(tvLog);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
        refreshInfo();
    }

    // ---------- UI helpers ----------

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private LinearLayout row(LinearLayout parent) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(r);
        return r;
    }

    private EditText field(LinearLayout parent, String label, String value) {
        TextView t = new TextView(this);
        t.setText(label);
        parent.addView(t);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(value);
        parent.addView(e);
        return e;
    }

    private void preset(LinearLayout r, String label, int w, int h) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setAllCaps(false);
        btn.setOnClickListener(v -> { etW.setText(String.valueOf(w)); etH.setText(String.valueOf(h)); });
        r.addView(btn, weight());
    }

    private void log(String s) { tvLog.append(s + "\n"); }

    private void refreshInfo() {
        Display d = getWindowManager().getDefaultDisplay();
        Point real = new Point();
        d.getRealSize(real);
        DisplayMetrics dm = new DisplayMetrics();
        d.getRealMetrics(dm);
        tvInfo.setText("ตอนนี้: " + real.x + " × " + real.y + " px, " + dm.densityDpi + " dpi");
    }

    // ---------- apply / reset ----------

    private void applyFromFields() {
        int w, h, dpi = -1;
        try {
            w = Integer.parseInt(etW.getText().toString().trim());
            h = Integer.parseInt(etH.getText().toString().trim());
            String ds = etDpi.getText().toString().trim();
            if (!ds.isEmpty()) dpi = Integer.parseInt(ds);
        } catch (NumberFormatException ex) {
            log("กรุณากรอกตัวเลขให้ถูกต้อง");
            return;
        }
        if (w < 320 || h < 320 || w > 8000 || h > 8000) { log("ค่ากว้าง/สูงต้องอยู่ระหว่าง 320–8000"); return; }
        if (dpi != -1 && (dpi < 72 || dpi > 1000)) { log("dpi ต้องอยู่ระหว่าง 72–1000"); return; }

        if (setSize(w, h, dpi)) {
            log("ตั้งเป็น " + w + "×" + h + (dpi > 0 ? (" @" + dpi + "dpi") : "") + " แล้ว");
            confirmOrRevert();
        } else {
            showAdbHelp(w, h, dpi);
        }
        tvInfo.postDelayed(this::refreshInfo, 800);
    }

    private boolean setSize(int w, int h, int dpi) {
        String cmd = "wm size " + w + "x" + h + (dpi > 0 ? (" && wm density " + dpi) : "");
        if (runSu(cmd)) { log("ใช้วิธี root (su)"); return true; }
        if (hiddenApiSetSize(w, h, dpi)) { log("ใช้วิธี WRITE_SECURE_SETTINGS"); return true; }
        return false;
    }

    private void reset() {
        if (runSu("wm size reset && wm density reset")) { log("คืนค่าเดิมแล้ว (root)"); return; }
        if (hiddenApiReset()) { log("คืนค่าเดิมแล้ว"); return; }
        log("คืนค่าไม่สำเร็จ ใช้คำสั่ง: adb shell wm size reset && adb shell wm density reset");
    }

    /** Auto-revert after 15 s unless the user confirms (like Windows display settings). */
    private void confirmOrRevert() {
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("ใช้ขนาดนี้ต่อไหม?")
                .setMessage("จะคืนค่าเดิมอัตโนมัติใน 15 วินาที")
                .setCancelable(false)
                .setPositiveButton("ใช้ต่อ", null)
                .setNegativeButton("คืนค่าเดิม", null)
                .create();
        final CountDownTimer timer = new CountDownTimer(15000, 1000) {
            @Override public void onTick(long ms) { dlg.setMessage("จะคืนค่าเดิมอัตโนมัติใน " + (ms / 1000 + 1) + " วินาที"); }
            @Override public void onFinish() { dlg.dismiss(); reset(); log("หมดเวลา คืนค่าเดิมอัตโนมัติ"); refreshInfo(); }
        };
        dlg.setOnShowListener(x -> {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> { timer.cancel(); dlg.dismiss(); log("บันทึกค่าแล้ว"); });
            dlg.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> { timer.cancel(); dlg.dismiss(); reset(); refreshInfo(); });
        });
        dlg.show();
        timer.start();
    }

    private void showAdbHelp(int w, int h, int dpi) {
        String pkg = getPackageName();
        String msg = "เครื่องนี้ไม่มี root และแอปยังไม่ได้รับสิทธิ์\n\n"
                + "วิธีที่ 1 ให้สิทธิ์แอป (ทำครั้งเดียว) ต่อ USB แล้วรัน:\n"
                + "adb shell pm grant " + pkg + " android.permission.WRITE_SECURE_SETTINGS\n\n"
                + "วิธีที่ 2 ตั้งค่าตรงด้วย ADB:\n"
                + "adb shell wm size " + w + "x" + h
                + (dpi > 0 ? ("\nadb shell wm density " + dpi) : "");
        log(msg);
        new AlertDialog.Builder(this).setTitle("ต้องใช้สิทธิ์เพิ่ม").setMessage(msg).setPositiveButton("ตกลง", null).show();
    }

    // ---------- method 1: root ----------

    private boolean runSu(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(p.getOutputStream());
            os.writeBytes(cmd + "\nexit\n");
            os.flush();
            int rc = p.waitFor();
            if (rc != 0) {
                BufferedReader er = new BufferedReader(new InputStreamReader(p.getErrorStream()));
                String line = er.readLine();
                if (line != null) log("su: " + line);
            }
            return rc == 0;
        } catch (Exception e) {
            return false; // no su binary
        }
    }

    // ---------- method 2: hidden IWindowManager (needs WRITE_SECURE_SETTINGS) ----------

    private Object windowManagerService() throws Exception {
        Class<?> sm = Class.forName("android.os.ServiceManager");
        IBinder binder = (IBinder) sm.getMethod("getService", String.class).invoke(null, "window");
        Class<?> stub = Class.forName("android.view.IWindowManager$Stub");
        return stub.getMethod("asInterface", IBinder.class).invoke(null, binder);
    }

    private boolean hiddenApiSetSize(int w, int h, int dpi) {
        try {
            Object wm = windowManagerService();
            Method size = wm.getClass().getMethod("setForcedDisplaySize", int.class, int.class, int.class);
            size.invoke(wm, Display.DEFAULT_DISPLAY, w, h);
            if (dpi > 0) setDensity(wm, dpi);
            return true;
        } catch (Throwable t) {
            log("hidden API: " + rootCause(t));
            return false;
        }
    }

    private void setDensity(Object wm, int dpi) throws Exception {
        try { // Android 7+
            wm.getClass().getMethod("setForcedDisplayDensityForUser", int.class, int.class, int.class)
                    .invoke(wm, Display.DEFAULT_DISPLAY, dpi, -2 /* UserHandle.USER_CURRENT */);
        } catch (NoSuchMethodException e) {
            wm.getClass().getMethod("setForcedDisplayDensity", int.class, int.class)
                    .invoke(wm, Display.DEFAULT_DISPLAY, dpi);
        }
    }

    private boolean hiddenApiReset() {
        try {
            Object wm = windowManagerService();
            wm.getClass().getMethod("clearForcedDisplaySize", int.class).invoke(wm, Display.DEFAULT_DISPLAY);
            try {
                wm.getClass().getMethod("clearForcedDisplayDensityForUser", int.class, int.class)
                        .invoke(wm, Display.DEFAULT_DISPLAY, -2);
            } catch (NoSuchMethodException e) {
                wm.getClass().getMethod("clearForcedDisplayDensity", int.class).invoke(wm, Display.DEFAULT_DISPLAY);
            }
            return true;
        } catch (Throwable t) {
            log("hidden API: " + rootCause(t));
            return false;
        }
    }

    private String rootCause(Throwable t) {
        while (t.getCause() != null) t = t.getCause();
        return t.getClass().getSimpleName() + (t.getMessage() != null ? (": " + t.getMessage()) : "");
    }
}
