package com.ringback.app;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = RingLogic.prefs(this);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        root.addView(label("RingBack", 26, true));
        root.addView(label("If you get 2 incoming calls within 10 minutes, the phone switches from "
                + "Silent/Vibrate to Ring mode:\n"
                + "- same caller both times: as soon as the 2nd call starts ringing\n"
                + "- different callers: after the 2nd call has finished ringing", 15, false));

        status = label("", 14, false);
        root.addView(status);

        root.addView(toggle("RingBack ON", RingLogic.K_ENABLED, true, () -> {
            syncService();
            refresh();
        }));
        root.addView(toggle("Also turn off Do Not Disturb when triggered", RingLogic.K_DND, false, this::refresh));

        root.addView(label("Setup (do all three once):", 16, true));
        root.addView(button("1. Allow phone permissions", this::requestNeededPermissions));
        root.addView(button("2. Allow Do Not Disturb access", () ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))));
        root.addView(button("3. Allow unrestricted battery use", this::askBattery));

        root.addView(label("Tip: also set RingBack to Autostart / allow background activity in the phone's "
                + "battery or app settings, otherwise the system may stop it.", 13, false));

        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        syncService();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        syncService();
        refresh();
    }

    private void syncService() {
        Intent i = new Intent(this, RingService.class);
        if (prefs.getBoolean(RingLogic.K_ENABLED, true)) {
            try {
                startForegroundService(i);
            } catch (Exception ignored) {
            }
        } else {
            stopService(i);
        }
    }

    private void requestNeededPermissions() {
        List<String> need = new ArrayList<>();
        addIfMissing(need, Manifest.permission.READ_PHONE_STATE);
        addIfMissing(need, Manifest.permission.READ_CALL_LOG);
        if (Build.VERSION.SDK_INT >= 33) addIfMissing(need, Manifest.permission.POST_NOTIFICATIONS);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 1);
    }

    private void addIfMissing(List<String> list, String perm) {
        if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) list.add(perm);
    }

    private void askBattery() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    private void refresh() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        boolean phone = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
        boolean log = checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED;
        boolean dnd = nm.isNotificationPolicyAccessGranted();
        boolean batt = pm.isIgnoringBatteryOptimizations(getPackageName());

        String mode;
        switch (am.getRingerMode()) {
            case AudioManager.RINGER_MODE_SILENT: mode = "Silent"; break;
            case AudioManager.RINGER_MODE_VIBRATE: mode = "Vibrate"; break;
            default: mode = "Ring"; break;
        }

        StringBuilder s = new StringBuilder();
        s.append("Current ringer mode: ").append(mode).append('\n');
        s.append("Phone permission: ").append(phone ? "OK" : "NOT GRANTED").append('\n');
        s.append("Call log permission (to recognise same caller): ").append(log ? "OK" : "NOT GRANTED").append('\n');
        s.append("Do Not Disturb access: ").append(dnd ? "OK" : "NOT GRANTED").append('\n');
        s.append("Battery unrestricted: ").append(batt ? "OK" : "NOT SET");
        status.setText(s.toString());
    }

    private TextView label(String text, int sp, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, dp(8), 0, dp(8));
        return tv;
    }

    private Button button(String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private Switch toggle(String text, String key, boolean def, Runnable after) {
        Switch s = new Switch(this);
        s.setText(text);
        s.setTextSize(16);
        s.setPadding(0, dp(10), 0, dp(10));
        s.setChecked(prefs.getBoolean(key, def));
        s.setOnCheckedChangeListener((view, on) -> {
            prefs.edit().putBoolean(key, on).apply();
            after.run();
        });
        return s;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
