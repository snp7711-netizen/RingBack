package com.ringback.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!RingLogic.prefs(context).getBoolean(RingLogic.K_ENABLED, true)) return;
        try {
            context.startForegroundService(new Intent(context, RingService.class));
        } catch (Exception ignored) {
        }
    }
}
