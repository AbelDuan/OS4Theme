#!/usr/bin/env bash
# OS4Theme 本机（aarch64 proot）构建：aapt2 → javac → d8 → 组装 → zipalign → 签名
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)

JAVA_HOME=${JAVA_HOME:-/tmp/dsh-work/jdk-17.0.21.1+2}
PATH=$JAVA_HOME/bin:$PATH
export JAVA_HOME PATH

AAPT2=/usr/bin/aapt2                    # Debian 2.19 arm64
ZIPALIGN=/usr/bin/zipalign
# aapt2 2.19 只认 android-23 的资源表；编译仍用 android-36
RES_JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
ANDROID_JAR=/tmp/dsh-work/tools/sdk/platforms/android-36/android.jar
BT=/tmp/dsh-work/tools/sdk/build-tools/34.0.0
APKSIGNER_JAR=/tmp/dsh-work/Freeform/tools/android-tools/apksigner.jar
KS=/tmp/dsh-work/Freeform/keystore/os4freeformx.jks
LIBXP=$HERE/app/libs/libxposed-api-102.jar

SRC=$HERE/app/src/main
OUT=$HERE/build
# ⚠️ LSPosed 的 META-INF/xposed/module.prop 只接受 minApiVersion / targetApiVersion /
#    staticScope 三个键（对照 com.leon.superisland 的可用模块确认）。版本号改从
#    app/build.gradle 取，不要再写回 module.prop，否则模块会被 LSPosed 判定为无效而跳过。
VER=$(sed -n "s/.*versionName '\{0,1\}\([0-9.]*\).*/\1/p" "$HERE/app/build.gradle" | head -1)
VCODE=$(sed -n 's/.*versionCode \([0-9]*\).*/\1/p' "$HERE/app/build.gradle" | head -1)

rm -rf "$OUT"; mkdir -p "$OUT/res" "$OUT/gen" "$OUT/classes" "$HERE/dist"

# aapt2 2.19（arm64 只有这个版本）不认 API 31+ 的新清单属性，link 前去掉这 4 个元数据/装饰属性。
# 只作用于构建产物，源码 AndroidManifest.xml 不动：
#   compileSdkVersion / compileSdkVersionCodename —— 纯元数据
#   roundIcon —— 只影响圆形图标，icon 仍保留
#   directBootAware —— 模块 App 的 provider 在解锁后才被读写，不影响功能
python3 - "$HERE" "$VCODE" "$VER" <<'PYGEN'
import re, sys
root = sys.argv[1]; vcode = sys.argv[2]; ver = sys.argv[3]
s = open(root + '/app/src/main/AndroidManifest.xml').read()
for pat in [r'\s+android:compileSdkVersion="[^"]*"',
            r'\s+android:compileSdkVersionCodename="[^"]*"',
            r'\s+android:roundIcon="[^"]*"',
            r'\s+android:directBootAware="[^"]*"']:
    s = re.sub(pat, '', s)
import re as _re
s = _re.sub(r'(android:versionCode=")[^"]*"', r'\g<1>' + vcode + '"', s, count=1)
s = _re.sub(r'(android:versionName=")[^"]*"', r'\g<1>' + ver + '"', s, count=1)
open(root + '/build/AndroidManifest.xml', 'w').write(s)
PYGEN

echo "== 1/6 aapt2 compile =="
# aapt2 2.19 的 android-23 资源表没有 API 24+ 的 vector 渐变属性；
# 只在构建副本里去掉（只影响图标观感，不改源码、不改资源名/ID）。
rm -rf "$OUT/res-src"; cp -r "$SRC/res" "$OUT/res-src"
python3 - "$OUT/res-src" <<'PYPATCH'
import re, sys, pathlib
root = pathlib.Path(sys.argv[1])
attrs = ['android:startX', 'android:startY', 'android:endX', 'android:endY',
         'android:centerX', 'android:centerY', 'android:gradientRadius']
for f in root.rglob('*.xml'):
    t = f.read_text()
    if '<gradient' not in t:
        continue
    for a in attrs:
        t = re.sub(r'\s+' + re.escape(a) + r'="[^"]*"', '', t)
    f.write_text(t)
PYPATCH
( cd "$HERE" && "$AAPT2" compile --dir ./build/res-src -o ./build/res.zip )

echo "== 2/6 aapt2 link =="
( cd "$HERE" && "$AAPT2" link -o ./build/base.apk -I "$RES_JAR" \
    --manifest ./build/AndroidManifest.xml -R ./build/res.zip \
    --auto-add-overlay --java ./build/gen \
    --min-sdk-version 35 --target-sdk-version 37 \
    --version-code "$VCODE" --version-name "$VER" )

echo "== 3/6 javac =="
find "$SRC/java" -name '*.java' > "$OUT/java-sources.txt"
find "$OUT/gen" -name '*.java' >> "$OUT/java-sources.txt"
"$JAVA_HOME/bin/javac" -nowarn -source 17 -target 17 -encoding UTF-8 \
    -classpath "$ANDROID_JAR:$LIBXP" \
    -d "$OUT/classes" @"$OUT/java-sources.txt"

echo "== 4/6 d8 =="
"$BT/d8" --release --min-api 33 --lib "$ANDROID_JAR" --classpath "$LIBXP" \
    --output "$OUT" $(find "$OUT/classes" -name '*.class')

echo "== 5/6 组装 =="
cp -f "$OUT/base.apk" "$OUT/app-unsigned.apk"
( cd "$OUT" && mkdir -p zip-stage && cp classes.dex zip-stage/ && cd zip-stage && zip -q -X "$OUT/app-unsigned.apk" classes.dex )
( cd "$SRC/resources" && zip -q -X -r "$OUT/app-unsigned.apk" META-INF )
"$ZIPALIGN" -f -p 4 "$OUT/app-unsigned.apk" "$OUT/app-aligned.apk"

echo "== 6/6 签名 =="
APK="$HERE/dist/OS4Themer-v$VER.apk"
"$JAVA_HOME/bin/java" -jar "$APKSIGNER_JAR" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
    --out "$APK" "$OUT/app-aligned.apk"
"$JAVA_HOME/bin/java" -jar "$APKSIGNER_JAR" verify "$APK" >/dev/null && echo "签名校验通过"
echo
echo "产物：$APK"
unzip -l "$APK" | grep -E "classes.dex|META-INF/xposed|AndroidManifest" || true
