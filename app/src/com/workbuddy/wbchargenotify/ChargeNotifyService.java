package com.workbuddy.wbchargenotify;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.util.Locale;

public class ChargeNotifyService extends Service {
    private static final String CHANNEL = "wb_charge_live2";
    private static final int NOTIFY_ID = 20261226;
    private static final long INTERVAL_MS = 1200L;

    private NotificationManager nm;
    private BatteryManager bm;
    private Handler handler;
    private boolean foregrounded = false;
    private boolean fastMode = false;
    private int iconWireless;
    private int iconWired;

    private Notification build(int icon, String text, String sub) {
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(icon)
                .setContentTitle(text)
                .setContentText(sub)
                .setOngoing(true)
                .setAutoCancel(false)
                .setPriority(Notification.PRIORITY_HIGH)
                .setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .build();
    }

    private void goForeground(Notification n) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFY_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(NOTIFY_ID, n);
        }
        foregrounded = true;
    }

    private static String join(java.util.List<String> parts, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(parts.get(i).trim());
        }
        return sb.toString();
    }

    private String etaText(int level, int curUa) {
        try {
            if (level <= 0) return "";
            if (level >= 100) return "\u5df2\u5145\u6ee1";
            int cc = bm == null ? 0 : bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            if (cc <= 0 || cc == Integer.MIN_VALUE) return "";
            long fullUah = (long) cc * 100L / level;
            long remain = fullUah - cc;
            if (remain <= 0) return "";
            int mins = (int) Math.round((double) remain / Math.abs((double) curUa) * 60.0);
            if (mins <= 0) return "\u5373\u5c06\u5145\u6ee1";
            return "\u9884\u8ba1" + mins + "\u5206\u5145\u6ee1";
        } catch (Throwable ignored) {
            return "";
        }
    }

    private void tick() {
        try {
            Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int status = i == null ? -1 : i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            int voltMv = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            int tempTenth = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            int level = i == null ? -1 : i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int curUa = bm == null ? 0 : bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            int plugged = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            boolean wireless = plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS;
            boolean full = status == BatteryManager.BATTERY_STATUS_FULL && plugged != 0 && voltMv > 0;
            boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    && voltMv > 0 && curUa != Integer.MIN_VALUE && curUa != 0;
            if (charging || full) {
                float a = (curUa == Integer.MIN_VALUE ? 0 : Math.abs(curUa)) / 1000000f;
                float v = voltMv / 1000f;
                float w = a * v;
                float c = tempTenth / 10f;
                String base = wireless ? "\u65e0\u7ebf\u5145\u7535"
                        : (plugged == BatteryManager.BATTERY_PLUGGED_AC
                            || plugged == BatteryManager.BATTERY_PLUGGED_USB
                            ? "\u6709\u7ebf\u5145\u7535" : "\u5145\u7535");
                String title;
                if (full) {
                    title = base + " \u5df2\u5145\u6ee1";
                } else {
                    if (!fastMode && w >= 10f) fastMode = true;
                    else if (fastMode && w < 8f) fastMode = false;
                    String speed = fastMode ? "\u5feb\u5145" : "\u6162\u5145";
                    String eta = etaText(level, curUa);
                    title = base + " " + speed + String.format(Locale.US, " %.1fW", w)
                            + (eta.length() > 0 ? " " + eta : "");
                }
                String detail = String.format(Locale.US,
                        "\u7535\u6c60\u72b6\u6001\uff1a%.1fV %.1fA %.0f\u2103", v, a, c);
                if (c >= 45f) detail = detail + "\u8fc7\u9ad8";
                else if (c >= 40f) detail = detail + "\u504f\u9ad8";
                int icon = wireless ? iconWireless : iconWired;
                Notification n = build(icon, title, detail);
                if (!foregrounded) {
                    goForeground(n);
                } else {
                    nm.notify(NOTIFY_ID, n);
                }
            } else if (foregrounded) {
                stopForeground(STOP_FOREGROUND_REMOVE);
                foregrounded = false;
                stopSelf();
                return;
            }
        } catch (Throwable ignored) {
        }
        handler.postDelayed(new Runnable() {
            @Override public void run() { tick(); }
        }, INTERVAL_MS);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        bm = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
        if (nm != null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL, "\u5b9e\u65f6\u5145\u7535\u529f\u7387", NotificationManager.IMPORTANCE_HIGH);
            ch.setShowBadge(false);
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
        iconWireless = getResources().getIdentifier("ic_charge_wireless", "drawable", getPackageName());
        if (iconWireless == 0) iconWireless = android.R.drawable.stat_notify_sync;
        iconWired = getResources().getIdentifier("ic_charge_wired", "drawable", getPackageName());
        if (iconWired == 0) iconWired = android.R.drawable.stat_notify_sync;
        // Must call startForeground before the FGS timeout even when not charging
        try {
            Notification init = build(iconWired, "\u68c0\u6d4b\u5145\u7535\u4e2d", "\u7b49\u5f85\u8bfb\u6570");
            goForeground(init);
        } catch (Throwable ignored) {
        }
        handler = new Handler(Looper.getMainLooper());
        handler.post(new Runnable() {
            @Override public void run() { tick(); }
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        if (handler != null) handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
