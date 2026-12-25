package kr.ygpehev.overlayclock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || "android.intent.action.QUICKBOOT_POWERON".equals(action)) {
            SharedPreferences prefs = context.getSharedPreferences(
                    OverlayClockService.PREFS_NAME, Context.MODE_PRIVATE);
            if (prefs.getBoolean(OverlayClockService.KEY_ENABLED, true)) {
                context.startService(new Intent(context, OverlayClockService.class));
            }
        }
    }
}
