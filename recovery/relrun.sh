#!/bin/bash
# universal release build; KS_FILE/KS_PASS_FILE only in env; low-memory
. ~/env.sh; export KS_FILE=/tmp/ks.p12 KS_PASS_FILE=/tmp/ks.pass
for p in $(pgrep -f '[g]radle'); do kill -9 $p; done; sleep 2; cd ~/tb
gradle :browser:assembleRelease --no-daemon --console=plain --max-workers=1 -Dorg.gradle.jvmargs="-Xmx900m -XX:MaxMetaspaceSize=300m -XX:+UseSerialGC" -Pkotlin.compiler.execution.strategy=in-process > /tmp/rel.log 2>&1
echo "REL DONE $(grep -E 'BUILD|FAILED' /tmp/rel.log | head -2 | tr '\n' ' ')" > /tmp/rel.out
