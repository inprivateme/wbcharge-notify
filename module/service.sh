#!/system/bin/sh
# 独立实时充电功率通知：开机自装 APK、授权、充电时启动并保活
# 不依赖 LSPosed / PixelXpert / Xposed
MODDIR=${0%/*}
PKG=com.workbuddy.wbchargenotify
SVC=$PKG/.ChargeNotifyService

until [ "$(getprop sys.boot_completed)" = "1" ]; do
  sleep 3
done
sleep 5

# 未安装则自模块目录安装
if ! pm path "$PKG" >/dev/null 2>&1; then
  cp "$MODDIR/chargenotify.apk" /data/local/tmp/wbcharge_notify.apk
  chmod 644 /data/local/tmp/wbcharge_notify.apk
  pm install -r /data/local/tmp/wbcharge_notify.apk >/dev/null 2>&1
fi

pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1

# 仅在系统状态为 Charging 或 Full（满电仍扣在充电器上）时拉起前台服务；未插电不启动
while true; do
  st=$(cat /sys/class/power_supply/battery/status 2>/dev/null)
  if [ "$st" = "Charging" ] || [ "$st" = "Full" ]; then
    if ! dumpsys activity services "$PKG" 2>/dev/null | grep -q "ChargeNotifyService"; then
      am start-foreground-service -n "$SVC" >/dev/null 2>&1
    fi
  fi
  sleep 5
done
