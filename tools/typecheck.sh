#!/bin/bash
# Compiles the app (core + src) on the host with the tree's Kotlin compiler against the framework jar of a
# previous build. A quick check before a full build; it builds no APK.
#   tools/typecheck.sh [WORK_DIR]
# The jars come from out/soong/.intermediates, or from the directory in $PCADBLOCK_JARS (it holds
# framework.jar, copied from a machine that built the tree).
set -e
HERE=$(cd "$(dirname "$0")/.." && pwd)
TOP=${ANDROID_BUILD_TOP:-$(cd "$HERE/../../.." && pwd)}
WORK=${1:-$HERE/build/typecheck}
FRAMEWORK=$TOP/out/soong/.intermediates/frameworks/base/framework-minus-apex/android_common/combined/framework.jar
[ -n "$PCADBLOCK_JARS" ] && FRAMEWORK=$PCADBLOCK_JARS/framework.jar
rm -rf "$WORK" && mkdir -p "$WORK/gen"
cat > "$WORK/gen/R.kt" <<'KT'
package org.lineageos.pcadblock

object R {
    object string {
        const val app_name = 1
    }
}
KT
JAVA_OPTS="-Xmx1536m" nice -n 19 "$TOP/external/kotlinc/bin/kotlinc" -no-reflect -jvm-target 21 \
  -cp "$FRAMEWORK" -d "$WORK/out" "$HERE/core/src" "$HERE/src" "$WORK/gen"
echo "typecheck: ok"
