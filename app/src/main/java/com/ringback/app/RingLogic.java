package com.ringback.app;

import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.telephony.TelephonyManager;

/**
 * Core rule: 2 separate incoming calls within 10 minutes -> switch to Ring mode.
 *  - Same caller both times: switch as soon as the 2nd call starts ringing.
 *  - Different callers (or caller unknown): switch only after the 2nd call stops ringing
 *    (answered, missed or rejected).
 */
final class RingLogic {
    static final String PREFS = "ringback";
    static final String K_ENABLED = "enabled";
    static final String K_DND = "clear_dnd";

    static final long WINDOW_MS = 10L * 60L * 1000L;
    private static final long STALE_RING_MS = 2L * 60L * 1000L;

    private static final String K_LAST_STATE = "last_state";
    private static final String K_CUR_T = "cur_t";
    private static final String K_CUR_N = "cur_n";
    private static final String K_PREV_T = "prev_t";
    private static final String K_PREV_N = "prev_n";
    private static final String K_PENDING = "pending";

    private RingLogic() {}

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static synchronized void onPhoneState(Context ctx, String state, String number) {
        if (state == null) return;
        SharedPreferences p = prefs(ctx);
        if (!p.getBoolean(K_ENABLED, true)) return;

        if (TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
            long now = System.currentTimeMillis();
            String num = number == null ? "" : number;
            String last = p.getString(K_LAST_STATE, TelephonyManager.EXTRA_STATE_IDLE);
            long curT = p.getLong(K_CUR_T, 0);
            boolean alreadyRinging = TelephonyManager.EXTRA_STATE_RINGING.equals(last)
                    && curT != 0 && (now - curT) < STALE_RING_MS;

            SharedPreferences.Editor e = p.edit();
            if (!alreadyRinging) {
                // A new incoming call: shift current -> previous, store this one as current.
                e.putLong(K_PREV_T, curT);
                e.putString(K_PREV_N, p.getString(K_CUR_N, ""));
                e.putLong(K_CUR_T, now);
                e.putString(K_CUR_N, num);
                e.putBoolean(K_PENDING, false);
            } else if (!num.isEmpty() && p.getString(K_CUR_N, "").isEmpty()) {
                // Same call, number arrived in a later broadcast.
                e.putString(K_CUR_N, num);
            }
            e.putString(K_LAST_STATE, state);
            e.commit();
            evaluate(ctx, p);
        } else {
            p.edit().putString(K_LAST_STATE, state).commit();
            if (p.getBoolean(K_PENDING, false)) {
                // The 2nd call (different caller) has finished ringing.
                p.edit().putBoolean(K_PENDING, false)
                        .putLong(K_CUR_T, 0).putLong(K_PREV_T, 0).commit();
                switchToRing(ctx, p);
            }
        }
    }

    private static void evaluate(Context ctx, SharedPreferences p) {
        long cur = p.getLong(K_CUR_T, 0);
        long prev = p.getLong(K_PREV_T, 0);
        if (cur == 0 || prev == 0) return;
        if (cur < prev || cur - prev > WINDOW_MS) return;

        String a = tail(p.getString(K_CUR_N, ""));
        String b = tail(p.getString(K_PREV_N, ""));
        boolean sameCaller = !a.isEmpty() && a.equals(b);

        if (sameCaller) {
            // Same caller twice: ring right now, while the 2nd call is still ringing.
            p.edit().putBoolean(K_PENDING, false)
                    .putLong(K_CUR_T, 0).putLong(K_PREV_T, 0).commit();
            switchToRing(ctx, p);
        } else {
            // Different (or unknown) caller: wait until this call stops ringing.
            p.edit().putBoolean(K_PENDING, true).commit();
        }
    }

    private static String tail(String s) {
        StringBuilder d = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') d.append(c);
        }
        String x = d.toString();
        return x.length() > 10 ? x.substring(x.length() - 10) : x;
    }

    private static void switchToRing(Context ctx, SharedPreferences p) {
        Context app = ctx.getApplicationContext();
        AudioManager am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        NotificationManager nm = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);

        try {
            if (p.getBoolean(K_DND, false)
                    && nm.isNotificationPolicyAccessGranted()
                    && nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
            }
        } catch (Exception ignored) {
        }

        try {
            boolean changed = am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL;
            if (changed) {
                am.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
            }
            if (am.getStreamVolume(AudioManager.STREAM_RING) == 0) {
                int max = am.getStreamMaxVolume(AudioManager.STREAM_RING);
                am.setStreamVolume(AudioManager.STREAM_RING, Math.max(1, (max * 3) / 5), 0);
            }
        } catch (Exception ignored) {
            // Usually: Do Not Disturb access not granted.
        }
    }
}
