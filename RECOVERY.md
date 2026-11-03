
## Low-memory build (2 GB box) - measured working config
- GRADLE_OPTS="-Xmx96m -XX:+UseSerialGC" for the client JVM.
- gradle :browser:compileDebugKotlin|testDebugUnitTest --no-daemon --max-workers=1 -Dorg.gradle.jvmargs="-Xmx640m -XX:MaxMetaspaceSize=256m -XX:+UseSerialGC -XX:TieredStopAtLevel=1" -Pkotlin.compiler.execution.strategy=in-process
- Result: compile 1m36s, InternalDocControlsTest 13/13 in 1m02s, peak ~1.2 GB. Run one stage at a time; -Xmx750m/900m with parallel stages hung the box. See recovery/runbatch.sh.
