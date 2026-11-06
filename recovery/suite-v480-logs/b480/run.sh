#!/bin/bash
cd ~/work
export JAVA_HOME=~/bt/jdk17x
G=~/bt/gradle-9.8.2/bin/gradle
rm -rf /tmp/suite-out-v480; mkdir -p /tmp/suite-out-v480
for f in /tmp/b480/b??; do
  n=$(basename $f)
  args=""; while read c; do args="$args --tests $c"; done < $f
  timeout 300 $G --offline --no-daemon -q -Dorg.gradle.workers.max=1 :browser:testDebugUnitTest $args > /tmp/b480/$n.log 2>&1
  echo "$n rc=$?"
  mkdir -p /tmp/suite-out-v480/$n
  cp browser/build/test-results/testDebugUnitTest/TEST-*.xml /tmp/suite-out-v480/$n/ 2>/dev/null
done
python3 - <<'PY'
import glob, re
t=s=f=e=0; files=0
for x in glob.glob('/tmp/suite-out-v480/*/TEST-*.xml'):
    files+=1
    m=re.search(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"', open(x).read())
    if m: t+=int(m.group(1)); s+=int(m.group(2)); f+=int(m.group(3)); e+=int(m.group(4))
print(f"TOTAL files={files} tests={t} skipped={s} failures={f} errors={e}")
PY
