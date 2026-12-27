package com.workbuddy.wbchargenotify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

/** 开机自启实时功率通知服务（仅充电中启动，未充电时不拉起以免无谓占用） */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            Intent b = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int st = b == null ? -1 : b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            if (st != BatteryManager.BATTERY_STATUS_CHARGING) return;
            Intent i = new Intent(context, ChargeNotifyService.class);
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(i);
            } else {
                context.startService(i);
            }
        } catch (Throwable ignored) {
        }
    }
}
