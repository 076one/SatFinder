# builds /workspace/work/SatFinder-v0.1.20.apk, signed with key.jks (alias satfinder, password in .kspass)
set -e
. /tmp/a/bin/env.sh
P=/workspace/work/satfinder; OUT=/workspace/work/SatFinder-v0.1.20.apk
cd $P
B=/tmp/cb_satfinder; rm -rf $B; mkdir -p $B/gen $B/classes $B/dex
AJ=/tmp/a/android-10/android.jar
aapt package -f -M AndroidManifest.xml -S res -I $AJ -F $B/app.unsigned.apk -J $B/gen
javac -nowarn -source 8 -target 8 -encoding UTF-8 -bootclasspath $AJ -classpath $AJ -d $B/classes $B/gen/R.java $(find src -name '*.java') > $B/javac.log 2>&1 || { grep -E "error|\.java:[0-9]+" -A2 $B/javac.log; echo JAVAC FAILED; exit 1; }
java -cp /tmp/a/r8.jar com.android.tools.r8.D8 --lib $AJ --min-api 21 --release --output $B/dex $(find $B/classes -name '*.class')
cd $B/dex && aapt add ../app.unsigned.apk classes.dex >/dev/null && cd $B
zipalign -f 4 app.unsigned.apk app.aligned.apk
PW=${KS_PASS:?set KS_PASS}
apksigner sign --ks $P/key.jks --ks-key-alias satfinder --ks-pass pass:$PW --key-pass pass:$PW --out $OUT app.aligned.apk
rm -f $OUT.idsig
cp $OUT $P/SatFinder.apk
apksigner verify $OUT && ls -la $OUT
