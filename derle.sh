#!/bin/bash
# Gerekenler: JDK, aapt2, zipalign, apksigner, dalvik-exchange (Ubuntu apt) ve libs/android.jar (Maven: org.robolectric:android-all, Android 14)
set -euo pipefail; cd "$(dirname "$0")"; rm -rf build
# İlk derlemede Android çatısını Maven'dan indir
if [ ! -f libs/android.jar ]; then
  mkdir -p libs; V=14-robolectric-10818077
  curl -fL -o libs/android.jar.tmp "https://repo1.maven.org/maven2/org/robolectric/android-all/$V/android-all-$V.jar"
  mv libs/android.jar.tmp libs/android.jar
fi
# İmza parolası imza.sifre dosyasında durur; anahtar da parola da depoya girmez
[ -f imza.sifre ] || (umask 077; openssl rand -hex 24 > imza.sifre)
 mkdir -p build/{gen,cls,tst}
aapt2 compile --dir res -o build/res.zip
aapt2 link -I libs/android.jar --manifest AndroidManifest.xml --java build/gen -o build/ham.apk build/res.zip
javac -encoding UTF-8 -nowarn --release 8 -cp libs/android.jar -d build/cls $(find src build/gen -name '*.java')
javac -encoding UTF-8 -nowarn --release 8 -cp build/cls:libs/android.jar -d build/tst test/*.java
java -cp build/cls:build/tst:libs/android.jar app.kaymaz.KurallarTest
java -cp build/cls:build/tst app.kaymaz.HareketTest
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/cls
(cd build && zip -q ham.apk classes.dex); zipalign -f -p 4 build/ham.apk build/hizali.apk
[ -f kaymaz.jks ] || keytool -genkeypair -keystore kaymaz.jks -storepass:file imza.sifre -alias kaymaz -keyalg RSA -keysize 2048 -validity 10000 -dname CN=KAYMAZ
apksigner sign --ks kaymaz.jks --ks-pass file:imza.sifre --out KAYMAZ.apk build/hizali.apk
apksigner verify -v --min-sdk-version 26 KAYMAZ.apk | head -4
