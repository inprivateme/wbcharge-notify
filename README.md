# WbChargeNotify（实时充电功率通知）

一个独立的 Android 充电信息常驻通知：在**状态栏/锁屏通知区**实时显示充电功率、快充/慢充、预计充满时间与电池状态。

- 独立应用 + Magisk 模块，**不依赖 LSPosed / Xposed / PixelXpert**，不 hook 系统进程、不改系统文件
- 应用侧只用 `BatteryManager` 公开 API 读取电池数据，不需要 root
- 只在充电（`Charging`）或插电满电（`Full`）时运行，拔电自动停止、不留常驻进程

## 效果示例

```
[Qi / USB-C 图标]  无线充电 快充 13.4W 预计115分充满
                   电池状态：4.5V 0.5A 41℃偏高
```

- 第一行：充电方式 · 快充/慢充 · 功率 · 预计充满（总分钟数）；满电时显示 `已充满`
- 第二行：电池状态（电压 / 电流 / 温度）；≥40℃ 追加 `偏高`，≥45℃ 追加 `过高`
- 左侧小图标随充电方式切换：无线 = Qi 字形，有线 = USB-C 插头（自绘矢量图标）

## 判定规则

| 项目 | 规则 |
| --- | --- |
| 功率 | `abs(CURRENT_NOW) × EXTRA_VOLTAGE` |
| 快充 / 慢充 | 迟滞：功率 ≥10W 进入快充，跌破 8W 才回慢充（避免边界抖动） |
| 预计充满 | 由 `CHARGE_COUNTER` 与当前电量%估算满电容量，剩余容量 ÷ 当前电流，统一显示总分钟数 |
| 温度提示 | ≥40.0℃ `偏高`；≥45.0℃ `过高` |
| 满电 | 系统 `status=FULL` 且仍插电时显示 `已充满`，电量 100% 的 `CHARGING` 状态同样显示 `已充满` |

## 安装

1. 刷入 Magisk 模块包 `wbcharge_notify_v1.6.zip`（模块自带 APK，开机自动安装、授权并保活）。
2. 首次安装后开始一次充电，或执行：
   ```sh
   am start-foreground-service -n com.workbuddy.wbchargenotify/.ChargeNotifyService
   ```
3. 或直接安装 `WbChargeNotify_v1.apk` 并授予通知权限（保活/开机自启依赖 Magisk 模块）。

## 保活逻辑（module/service.sh）

- 每 5 秒读取 `/sys/class/power_supply/battery/status`
- 仅当状态为 `Charging` 或 `Full` 且服务未运行时，用 `am start-foreground-service` 拉起
- 未插电不拉起；服务自身在非充电状态会 `stopForeground + stopSelf` 自行退出

## 兼容性 / 注意

- Android 14 / 15（`minSdk 30`，`targetSdk 34`），已在 Xperia 1 IV（Android 14）、Xperia 1 V（Android 15）实测
- 需要通知权限 `POST_NOTIFICATIONS`（模块会自动 `pm grant`）
- 若安装了 Thanox 等后台管控，请把 `com.workbuddy.wbchargenotify` 加入常驻/白名单
- 锁屏通知单行宽度有限（实测约 710px），文案按最大长度实测压排（3 位数分钟与 `偏高/过高` 后缀均不截断）

## 目录结构

```
app/
  AndroidManifest.xml
  build.sh                      # 本地构建脚本（Windows 路径，需按环境修改 ROOT/JDK/SDK 路径）
  res/drawable/ic_charge_wireless.xml
  res/drawable/ic_charge_wired.xml
  src/com/workbuddy/wbchargenotify/ChargeNotifyService.java
  src/com/workbuddy/wbchargenotify/BootReceiver.java
module/
  module.prop
  service.sh
```

## 版本

- v1.6：新两行版式（去“中/功率/电压/电流/温度”字样）、Qi / USB-C 图标、满电 `FULL` 状态支持、快充迟滞、预计充满时间
- v1.5 及更早：见 commit 记录

## 许可

个人自用项目，未附许可证；如需使用请自行判断。
