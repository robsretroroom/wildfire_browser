#!/bin/bash
# Starts Android's emulator on GitHub's runner and runs trial/emulator.py in it.
set -e
export ANDROID_AVD_HOME="$HOME/.android/avd"; mkdir -p "$ANDROID_AVD_HOME"
S="$ANDROID_HOME/cmdline-tools/latest/bin"; IMG="system-images;android-34;google_apis;x86_64"
yes | "$S/sdkmanager" --install "emulator" "platform-tools" "$IMG" > /tmp/sdk.log 2>&1 || { tail -20 /tmp/sdk.log; exit 1; }
echo no | "$S/avdmanager" create avd -n trial -k "$IMG" -d pixel_5 --force > /dev/null
nohup "$ANDROID_HOME/emulator/emulator" -avd trial -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 4096 -cores 4 > /tmp/emulator.log 2>&1 &
export PATH="$ANDROID_HOME/platform-tools:$PATH"
timeout 300 adb wait-for-device || { tail -40 /tmp/emulator.log; exit 1; }
for i in $(seq 120); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 2; done
python3 -m pip install --break-system-packages -q pillow
python3 trial/emulator.py
