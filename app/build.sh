#!/bin/bash
set -e
ROOT="X:/书香门第/企鹅家/2026-11-10-20-16-23"
JH="$ROOT/tools/jdk17/bin"
BT="$ROOT/tools/sdk/build-tools/34.0.0"
AJAR="$ROOT/tools/sdk/platforms/android-34/android.jar"
KS="$ROOT/build/charging_display/key.jks"
WORK="/c/wb_px/charge_notify"

rm -rf "$WORK" && mkdir -p "$WORK"
cp -r "$ROOT/build/charge_notify/." "$WORK/"
cd "$WORK"
mkdir -p classes dex out

echo "[1/6] javac"
"$JH/javac.exe" -encoding UTF-8 -source 8 -target 8 -bootclasspath "$AJAR" \
  -classpath "$AJAR" -d classes $(find src -name "*.java")

echo "[2/6] d8"
"$JH/java.exe" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 \
  --output dex --min-api 30 --lib "$AJAR" $(find classes -name "*.class")

echo "[3/6] aapt2"
"$BT/aapt2.exe" compile --dir res -o out/res.zip 2>/dev/null || true
"$BT/aapt2.exe" link -o out/unsigned.apk -I "$AJAR" --manifest AndroidManifest.xml \
  $([ -f out/res.zip ] && echo out/res.zip)

echo "[4/6] merge"
python - <<'EOF'
import zipfile
with zipfile.ZipFile('out/unsigned.apk') as zi, zipfile.ZipFile('out/with_dex.apk','w') as zo:
    for n in zi.namelist():
        info = zi.getinfo(n)
        new = zipfile.ZipInfo(n, date_time=info.date_time)
        new.compress_type = zipfile.ZIP_STORED if n == 'resources.arsc' else zipfile.ZIP_DEFLATED
        new.external_attr = info.external_attr
        zo.writestr(new, zi.read(n))
    new = zipfile.ZipInfo('classes.dex', date_time=(2026,12,26,23,0,0))
    new.compress_type = zipfile.ZIP_STORED
    new.external_attr = 0o644 << 16
    zo.writestr(new, open('dex/classes.dex','rb').read())
EOF

echo "[5/6] zipalign + sign"
"$BT/zipalign.exe" -p -f 4 out/with_dex.apk out/aligned.apk
"$JH/java.exe" -jar "$BT/lib/apksigner.jar" sign --ks "$KS" \
  --ks-key-alias wbc --ks-pass pass:wbcharge --key-pass pass:wbcharge \
  --out WbChargeNotify_v1.apk out/aligned.apk

echo "[6/6] verify"
"$BT/zipalign.exe" -c 4 WbChargeNotify_v1.apk
"$JH/java.exe" -jar "$BT/lib/apksigner.jar" verify WbChargeNotify_v1.apk
md5sum WbChargeNotify_v1.apk
cp WbChargeNotify_v1.apk "$ROOT/build/charge_notify/WbChargeNotify_v1.apk"
