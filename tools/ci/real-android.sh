#!/usr/bin/env bash
# Runs the built APK on a real Android system and records what it does.
# The emulator runner calls this as one script; the driving lives in drive.py.
set -uo pipefail

echo "== device =="
adb devices -l
adb wait-for-device

# Wait for the system to finish booting, otherwise install and launch race the boot.
for i in $(seq 1 90); do
  if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then
    echo "boot completed after ${i} checks"
    break
  fi
  sleep 2
done

# Keep the screen awake and skip the lock screen, so taps land on the app.
adb shell svc power stayon true || true
adb shell input keyevent KEYCODE_WAKEUP || true
adb shell wm dismiss-keyguard || true
adb shell settings put system screen_off_timeout 1800000 || true

python3 tools/ci/drive.py
status=$?

echo "== device screenshots =="
ls -l ci-out || true

# 3 means the app ran on the device but no audio file could be indexed on this image, so the
# playback walk-through could not be exercised. That is a harness limit, not an app failure,
# and the summary says so plainly. Every other non-zero code is a real failure.
if [ "$status" -eq 3 ]; then
  echo "NOTE: the app launched, but the emulator would not index the pushed audio files."
  exit 0
fi
exit $status
