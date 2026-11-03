#!/bin/bash
# usage: runbatch.sh K N [task] -> batch K of N over /tmp/good.txt. Low-memory: one worker, heap 640m, serial GC, capped metaspace, no daemon.
k=$1; n=$2; task=${3:-testDebugUnitTest}; args=""
i=0; while read c; do if [ $((i % n)) -eq $k ]; then args="$args --tests com.tiwari.browser.$c"; fi; i=$((i+1)); done < /tmp/good.txt
for p in $(pgrep -f '[g]radle'); do kill -9 $p; done; sleep 2; . ~/env.sh; cd ~/tb
[ "$task" = compile ] && { task=compileDebugKotlin; args=""; }
timeout -s KILL 600 gradle :browser:$task $args --no-daemon --console=plain --max-workers=1 -Dorg.gradle.jvmargs="-Xmx640m -XX:MaxMetaspaceSize=256m -XX:+UseSerialGC -XX:TieredStopAtLevel=1" -Pkotlin.compiler.execution.strategy=in-process > /tmp/b$k.log 2>&1
echo "batch $k: $(grep -E '^e: |FAILED|BUILD|137|disappeared' /tmp/b$k.log | head -3 | tr '\n' ' ')"
