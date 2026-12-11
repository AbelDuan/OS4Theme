#!/usr/bin/env bash
# OS4Themer 本机（aarch64 proot）构建：aapt2 → javac → d8 → 组装 → zipalign → 签名
# 工具链统一走 /root/.dsh/toolchain（官方 build-tools 为 x86_64，由包装脚本走 qemu）。
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)

. /root/.dsh/toolchain/env.sh

LIBXP=$DSH_TOOLCHAIN/libs/libxposed-api-102.jar
KS=$DSH_TOOLCHAIN/keystore/lsp-module.jks
KS_ALIAS=os4ffx

SRC=$HERE/app/src/main
OUT=$HERE/build

VER=$(sed -n "s/.*versionName '\{0,1\}\([0-9.]*\).*/\1/p" "$HERE/app/build.gradle" | head -1)
VCODE=$(sed -n 's/.*versionCode \([0-9]*\).*/\1/p' "$HERE/app/build.gradle" | head -1)

rm -rf "$OUT"; mkdir -p "$OUT/res" "$OUT/gen" "$OUT/classes" "$HERE/dist"

# aapt2 link 用 android-37 资源表；compileSdk / roundIcon 这类装饰属性在构建副本里去掉即可
python3 - "$HERE" "$VCODE" "$VER" <<'PYGEN'
import re, sys
root = sys.argv[1]; vcode = sys.argv[2]; ver = sys.argv[3]
s = open(root + '/app/src/main/AndroidManifest.xml').read()
for pat in [r'\s+android:compileSdkVersion="[^"]*"',
            r'\s+android:compileSdkVersionCodename="[^"]*"',
            r'\s+android:roundIcon="[^"]*"',
            r'\s+android:directBootAware="[^"]*"']:
    s = re.sub(pat, '', s)
s = re.sub(r'(android:versionCode=")[^"]*"', r'\g<1>' + vcode + '"', s, count=1)
s = re.sub(r'(android:versionName=")[^"]*"', r'\g<1>' + ver + '"', s, count=1)
open(root + '/build/AndroidManifest.xml', 'w').write(s)
PYGEN

# module.prop 的版本号必须与 gradle 同步，否则 LSPosed 记录会滞后（HANDOFF 10.5）
sed -i "s/^version=.*/version=$VER/; s/^versionCode=.*/versionCode=$VCODE/" \
    "$SRC/resources/META-INF/xposed/module.prop"

echo "== 1/6 aapt2 compile =="
"$AAPT2" compile --dir "$SRC/res" -o "$OUT/res.zip"

echo "== 2/6 aapt2 link =="
"$AAPT2" link -o "$OUT/base.apk" -I "$ANDROID_JAR" \
    --manifest "$OUT/AndroidManifest.xml" \
    -R "$OUT/res.zip" --auto-add-overlay --java "$OUT/gen" \
    --min-sdk-version 35 --target-sdk-version 37 \
    --version-code "$VCODE" --version-name "$VER"

echo "== 3/6 javac =="
find "$SRC/java" -name '*.java' > "$OUT/java-sources.txt"
find "$OUT/gen" -name '*.java' >> "$OUT/java-sources.txt"
"$JAVA_HOME/bin/javac" -nowarn -source 17 -target 17 -encoding UTF-8 \
    -classpath "$ANDROID_JAR:$LIBXP" \
    -d "$OUT/classes" @"$OUT/java-sources.txt"

echo "== 4/6 d8 =="
"$JAVA_HOME/bin/java" -cp "$D8_JAR" com.android.tools.r8.D8 \
    --release --min-api 33 --lib "$ANDROID_JAR" --classpath "$LIBXP" \
    --output "$OUT" $(find "$OUT/classes" -name '*.class')

echo "== 5/6 组装 =="
cp -f "$OUT/base.apk" "$OUT/app-unsigned.apk"
( cd "$OUT" && mkdir -p zip-stage && cp classes*.dex zip-stage/ && cd zip-stage && zip -q -X "$OUT/app-unsigned.apk" classes*.dex )
( cd "$SRC/resources" && zip -q -X -r "$OUT/app-unsigned.apk" META-INF )
"$ZIPALIGN" -f -p 4 "$OUT/app-unsigned.apk" "$OUT/app-aligned.apk"

echo "== 6/6 签名 =="
APK="$HERE/dist/OS4Themer-v$VER.apk"
"$JAVA_HOME/bin/java" -jar "$APKSIGNER_JAR" sign --ks "$KS" --ks-pass pass:android \
    --ks-key-alias "$KS_ALIAS" --key-pass pass:android \
    --out "$APK" "$OUT/app-aligned.apk"
"$JAVA_HOME/bin/java" -jar "$APKSIGNER_JAR" verify "$APK" >/dev/null && echo "签名校验通过"
echo
echo "产物：$APK"
unzip -l "$APK" | grep -E "classes.*dex|META-INF/xposed|AndroidManifest" || true
