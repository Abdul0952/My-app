package com.abdul.videocall;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Util.prefs(context).getString("number", "").isEmpty()) {
            context.startForegroundService(new Intent(context, ListenService.class));
        }
    }
}
