#!/bin/bash
# Serial test batches (the single full run OOMs on the 2 GB box). Usage: runbatch.sh K N  -> runs batch K of N (0-based) over the class list.
# Class list: python3 snippet in recovery/RECOVERY.md (discover) writes /tmp/good.txt, one class name per line.
k=$1; n=$2; args=""
i=0; while read c; do if [ $((i % n)) -eq $k ]; then args="$args --tests com.tiwari.browser.$c"; fi; i=$((i+1)); done < /tmp/good.txt
for p in $(pgrep -f '[g]radle'); do kill -9 $p; done; sleep 2; . ~/env.sh; cd ~/tb
timeout -s KILL 112 gradle :browser:testDebugUnitTest $args --no-daemon --console=plain --max-workers=1 -Dorg.gradle.jvmargs=-Xmx1100m -Pkotlin.compiler.execution.strategy=in-process > /tmp/b$k.log 2>&1
echo "batch $k: $(grep -E '^e: |FAILED|BUILD|137' /tmp/b$k.log | head -3 | tr '\n' ' ')"
