#!/bin/bash
# Ubuntu 24.04: apt-get install android-sdk-platform-23 aapt apksigner zipalign dalvik-exchange openjdk-21-jdk
# Uso: CHAVE=copiloto.jks SENHA=arquivo-com-a-senha ./compilar.sh
set -e; cd "$(dirname "$0")"; J=/usr/lib/android-sdk/platforms/android-23/android.jar; rm -rf obra; mkdir -p obra/{gen,cls,tst}
aapt package -f -m -0 arsc -J obra/gen -M AndroidManifest.xml -S res -I $J -F obra/a.apk
javac -encoding UTF-8 -nowarn --release 8 -d obra/tst src/io/github/phlima721bit/copiloto/Leitor.java test/Teste.java 2>/dev/null
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp obra/tst Teste
javac -encoding UTF-8 -Xlint:-options -source 8 -target 8 -bootclasspath $J -d obra/cls $(find src obra/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=obra/classes.dex obra/cls
(cd obra && aapt add a.apk classes.dex >/dev/null); zipalign -f 4 obra/a.apk obra/b.apk
apksigner sign --ks "$CHAVE" --ks-pass file:"$SENHA" --out copiloto.apk obra/b.apk; apksigner verify --verbose copiloto.apk | head -5
