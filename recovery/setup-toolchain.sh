#!/bin/bash
# Toolchain setup for a fresh box: JDK17, Gradle 9.8.2, Android SDK (platforms 36/37.2, build-tools 36.0.0/37.0.0, platform-tools). No secrets.
set -e; mkdir -p ~/bt ~/dl; cd ~/dl
curl -sL -o jdk17.tgz "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
curl -sL -o gradle.zip https://services.gradle.org/distributions/gradle-9.8.2-bin.zip
curl -sL -o cmd.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
cd ~/bt && tar xzf ~/dl/jdk17.tgz && mv jdk-17* jdk17x && unzip -q ~/dl/gradle.zip
mkdir -p sdk/cmdline-tools && cd sdk/cmdline-tools && unzip -q ~/dl/cmd.zip && mv cmdline-tools latest
export JAVA_HOME=~/bt/jdk17x
yes | ~/bt/sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root=$HOME/bt/sdk "platforms;android-36" "platforms;android-37.2" "build-tools;36.0.0" "build-tools;37.0.0" "platform-tools" > /tmp/sdk.log 2>&1
cat > ~/env.sh <<'EOT'
export JAVA_HOME=$HOME/bt/jdk17x
export ANDROID_HOME=$HOME/bt/sdk ANDROID_SDK_ROOT=$HOME/bt/sdk
export PATH=$JAVA_HOME/bin:$HOME/bt/gradle-9.8.2/bin:$HOME/bt/sdk/platform-tools:$PATH
export GRADLE_OPTS="-Xmx96m -XX:+UseSerialGC"
EOT
echo SETUP-DONE > ~/dl/setup.done
