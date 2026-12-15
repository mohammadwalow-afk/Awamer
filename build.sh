#!/bin/bash
# كل الملفات في مجلد واحد، والسكربت ينشئ المجلدات المؤقتة وقت البناء فقط
set -e
cd "$(dirname "$0")"
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
rm -rf work && mkdir -p work/res/drawable work/gen work/classes
cp icon.png work/res/drawable/
aapt package -f -m -J work/gen -M AndroidManifest.xml -S work/res -I $JAR
javac -encoding utf-8 -source 8 -target 8 -bootclasspath $JAR -d work/classes *.java work/gen/com/walow/awamer/R.java
dalvik-exchange --dex --output=work/classes.dex work/classes
aapt package -f -M AndroidManifest.xml -S work/res -I $JAR --min-sdk-version 23 --target-sdk-version 28 --version-code 1 --version-name 1.0 -F work/u.apk
(cd work && aapt add u.apk classes.dex >/dev/null)
zipalign -f 4 work/u.apk work/a.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass walow123 -keypass walow123 -alias a -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Walow
apksigner sign --ks key.jks --ks-pass pass:walow123 --out awamer.apk work/a.apk
