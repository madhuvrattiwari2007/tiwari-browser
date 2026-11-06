#!/bin/bash
cd ~/work
export JAVA_HOME=~/bt/jdk17x
for n in b01 b06 b07; do
  [ -f /tmp/b480/$n.done ] && continue
  args=""; while read c; do args="$args --tests $c"; done < /tmp/b480/$n
  timeout 280 ~/bt/gradle-9.8.2/bin/gradle --offline --no-daemon -q -Dorg.gradle.workers.max=1 :browser:testDebugUnitTest $args > /tmp/b480/$n.log2 2>&1
  echo "$n rc=$?" >> /tmp/b480/rerun.out
  rm -rf /tmp/suite-out-v480/$n; mkdir -p /tmp/suite-out-v480/$n
  cp browser/build/test-results/testDebugUnitTest/TEST-*.xml /tmp/suite-out-v480/$n/ 2>/dev/null
  touch /tmp/b480/$n.done
done
python3 - <<'PY' >> /tmp/b480/rerun.out
import glob, re
t=s=f=e=0; files=0
for x in glob.glob('/tmp/suite-out-v480/*/TEST-*.xml'):
    files+=1
    m=re.search(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"', open(x).read())
    if m: t+=int(m.group(1)); s+=int(m.group(2)); f+=int(m.group(3)); e+=int(m.group(4))
print(f"TOTAL files={files} tests={t} skipped={s} failures={f} errors={e}")
PY
