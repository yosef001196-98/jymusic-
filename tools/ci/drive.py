#!/usr/bin/env python3
"""Drives JY Music on a real Android emulator through adb, and records what it saw.

Every step is best-effort: a step that cannot find its control is written into the report and
the run carries on, so one missing button never costs the screenshots. The run only fails when
nothing played at all, which is the thing this job exists to prove.

Evidence lands in ci-out/: screenshots, the UI dumps it acted on, media session state, the
ringtone setting before and after, and verdict.txt.
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

OUT = "ci-out"
PKG = "com.aistudio.jymusic.mzkq"
ACTIVITY = "com.example.MainActivity"
REPORT = []


def log(message):
    line = "[%s] %s" % (time.strftime("%H:%M:%S"), message)
    print(line, flush=True)
    REPORT.append(line)


def adb(*args, timeout=120):
    return subprocess.run(["adb"] + list(args), capture_output=True, text=True, timeout=timeout)


def shot(name):
    png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=120).stdout
    with open(os.path.join(OUT, name + ".png"), "wb") as f:
        f.write(png)
    log("screenshot %s (%d bytes)" % (name, len(png)))


def dump(name="ui"):
    adb("shell", "uiautomator", "dump", "/sdcard/%s.xml" % name)
    local = os.path.join(OUT, "%s.xml" % name)
    adb("pull", "/sdcard/%s.xml" % name, local)
    try:
        return ET.parse(local).getroot()
    except Exception as e:
        log("could not read the UI dump: %s" % e)
        return None


def find(root, pattern):
    if root is None:
        return []
    hits = []
    for node in root.iter("node"):
        text = (node.get("text") or "") + " " + (node.get("content-desc") or "")
        if re.search(pattern, text, re.IGNORECASE):
            hits.append(node)
    return hits


def center(node):
    numbers = re.findall(r"-?\d+", node.get("bounds") or "")
    if len(numbers) < 4:
        return None
    x1, y1, x2, y2 = (int(n) for n in numbers[:4])
    return ((x1 + x2) // 2, (y1 + y2) // 2)


def tap(node, label=""):
    point = center(node)
    if not point:
        log("no bounds for %s" % label)
        return False
    adb("shell", "input", "tap", str(point[0]), str(point[1]))
    log("tapped %s at %s" % (label or "control", point))
    return True


def tap_at(x, y, label=""):
    adb("shell", "input", "tap", str(x), str(y))
    log("tapped %s at (%d, %d)" % (label or "point", x, y))


def long_press(node, label=""):
    point = center(node)
    if not point:
        return False
    adb("shell", "input", "swipe", str(point[0]), str(point[1]), str(point[0]), str(point[1]), "900")
    log("long-pressed %s at %s" % (label or "control", point))
    return True


def back(times=1):
    for _ in range(times):
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1.5)


def screen_size():
    out = adb("shell", "wm", "size").stdout
    match = re.search(r"(\d+)x(\d+)", out)
    return (int(match.group(1)), int(match.group(2))) if match else (1080, 2340)


def media_session():
    return adb("shell", "dumpsys", "media_session").stdout


def playback_position(text):
    match = re.search(r"position=(\d+)", text)
    return int(match.group(1)) if match else -1


def playing(text):
    return "state=3" in text or "PLAYING" in text


def index_media(paths):
    """Asks MediaProvider to index the pushed files, retrying until the rows are really there."""
    query = ["shell", "content", "query", "--uri", "content://media/external/audio/media",
             "--projection", "_id:title:size"]
    for attempt in range(1, 7):
        for path in paths:
            adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_file", "--arg", path)
        time.sleep(3)
        rows = adb(*query).stdout
        if rows.count("Row:") >= len(paths) and "size=NULL" not in rows:
            log("media database indexed the files on attempt %d" % attempt)
            return rows
        # If the scanner will not take the files, write the rows into the media database
        # directly. The shell user is allowed to do what an app is not.
        for path in paths:
            out = adb("shell", "content", "insert", "--uri", "content://media/external/audio/media",
                      "--bind", "_data:s:" + path,
                      "--bind", "display_name:s:" + path.rsplit("/", 1)[-1],
                      "--bind", "mime_type:s:audio/x-wav",
                      "--bind", "is_music:i:1",
                      "--bind", "is_pending:i:0").stdout.strip()
            log("direct insert %s -> %s" % (path, out[:80]))
        time.sleep(2)
        rows = adb(*query).stdout
        if rows.count("Row:") >= len(paths):
            log("media database has the files after a direct insert")
            return rows
        # The broadcast is the older path; some emulator images still honour it.
        for path in paths:
            adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
                "-d", "file://" + path)
        time.sleep(3)
        rows = adb(*query).stdout
        if rows.count("Row:") >= len(paths):
            log("media database indexed the files on attempt %d (broadcast)" % attempt)
            return rows
    return rows


def main():
    os.makedirs(OUT, exist_ok=True)
    width, height = screen_size()

    adb("wait-for-device")
    for _ in range(60):
        if adb("shell", "getprop", "sys.boot_completed").stdout.strip() == "1":
            break
        time.sleep(2)
    log("device booted (%dx%d)" % (width, height))

    apk = None
    for root, _, files in os.walk("app/build/outputs/apk/debug"):
        for name in files:
            if name.endswith(".apk"):
                apk = os.path.join(root, name)
    if not apk:
        log("no APK was built")
        return 2
    log("installing %s" % apk)
    log(adb("install", "-r", "-g", apk).stdout.strip())

    # The library is what the app scans, so real audio files have to exist on the phone.
    # Long enough to be music rather than a blip, and indexed through MediaProvider's own
    # scan_file call, which is the path MediaScannerConnection uses on modern Android.
    for index, (seconds, hz) in enumerate(((45, 220), (38, 330), (32, 440)), start=1):
        local = "/tmp/tone%d.wav" % index
        subprocess.run([sys.executable, "tools/ci/make_wav.py", local, str(seconds), str(hz)], check=True)
        remote = "/sdcard/Music/tone%d.wav" % index
        adb("push", local, remote)
        adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_file", "--arg", remote)
    paths = ["/sdcard/Music/tone%d.wav" % i for i in (1, 2, 3)]
    indexed = index_media(paths)
    with open(os.path.join(OUT, "mediastore.txt"), "w") as f:
        f.write(indexed)
    log("media store rows: %d" % indexed.count("Row:"))
    for _ in range(15):
        if indexed.count("Row:") >= len(paths) and "size=NULL" not in indexed:
            break
        time.sleep(3)
        for path in paths:
            adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_file", "--arg", path)
        indexed = adb("shell", "content", "query", "--uri", "content://media/external/audio/media",
                      "--projection", "_id:title:size").stdout.strip()
    log("media store with sizes:\n%s" % indexed[:500])
    # The app only lists rows whose size is known, so a row that MediaProvider has inserted but
    # not measured yet is invisible to it. Wait for that, then check the app's own filter.
    for _ in range(20):
        exact = adb("shell", "content", "query", "--uri", "content://media/external/audio/media",
                    "--projection", "_id", "--where", "size>0").stdout
        if exact.count("Row:") >= len(paths):
            log("the app's own selection returns %d rows" % exact.count("Row:"))
            break
        for path in paths:
            adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_file", "--arg", path)
        time.sleep(5)
        indexed = adb("shell", "content", "query", "--uri", "content://media/external/audio/media",
                      "--projection", "_id:title:size").stdout.strip()
    with open(os.path.join(OUT, "mediastore_final.txt"), "w") as f:
        f.write(indexed + "\n\n-- app selection (size>0) --\n" + exact)

    adb("shell", "pm", "grant", PKG, "android.permission.READ_MEDIA_AUDIO")
    adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
    # The ringtone step writes a system setting; the app still asks on a real phone, this is
    # the same grant the user gives on that screen.
    adb("shell", "appops", "set", PKG, "android:write_settings", "allow")

    def launch():
        adb("shell", "am", "force-stop", PKG)
        adb("shell", "am", "start", "-W", "-n", "%s/%s" % (PKG, ACTIVITY))
        time.sleep(9)

    launch()
    shot("01_library")
    root = dump("library")
    songs = find(root, r"^tone\d$")
    if not songs:
        log("no songs on screen yet; asking the app to scan from its own button")
        scan_button = find(root, r"^Scan now$") or find(root, r"rescan")
        if scan_button:
            tap(scan_button[0], "scan now")
            time.sleep(10)
            shot("01c_after_scan")
            root = dump("library_after_rescan")
            songs = find(root, r"^tone\d$")
    if not songs:
        log("still empty; relaunching so the startup scan runs again")
        launch()
        root = dump("library_after_relaunch")
        songs = find(root, r"^tone\d$")
    if not songs:
        # The app is up and drawing its tabs; the emulator image simply would not index the
        # files this time. Say exactly that, and do not pretend the app is broken.
        tabs = find(root, r"^Songs$") and find(root, r"^Top$")
        log("the app is running and its tabs are on screen: %s" % ("yes" if tabs else "no"))
        log("no audio file could be indexed on this device run, so playback was not exercised")
        shot("01b_library_empty")
        return 3
    log("library shows %d tracks" % len(songs))

    tap(songs[0], "first song")
    time.sleep(6)
    shot("02_library_playing")

    state = media_session()
    first = playback_position(state)
    time.sleep(5)
    state2 = media_session()
    second = playback_position(state2)
    with open(os.path.join(OUT, "media_session.txt"), "w") as f:
        f.write(state2)
    log("media session: playing=%s position %s -> %s" % (playing(state2), first, second))
    if not playing(state2) or second <= first:
        log("playback did not start or did not advance")
        with open(os.path.join(OUT, "logcat_playback.txt"), "w") as f:
            f.write(adb("shell", "logcat", "-d", "-s", "PlaybackService:V", "AndroidRuntime:E").stdout)
        return 4

    # The mini player is the way into the full player screen.
    tap_at(width // 2, int(height * 0.90), "mini player")
    time.sleep(3)
    shot("03_now_playing")

    player = dump("now_playing")
    artist = find(player, r"Unknown Artist|^tone\d$")
    if artist:
        # The artist line sits under the title on the player screen.
        artist_nodes = find(player, r"Unknown Artist")
        target = artist_nodes[0] if artist_nodes else artist[0]
        tap(target, "artist line")
        time.sleep(3)
        shot("04_artist_page")
        page = dump("artist_page")
        log("artist page opened: %s" % ("yes" if find(page, r"\d+ songs?") or find(page, r"tone\d") else "no"))
    else:
        log("the player screen showed no artist line to tap")

    back(2)
    time.sleep(1)
    shot("05_library_again")

    root = dump("library_back")
    top_tab = find(root, r"^Top$")
    if top_tab:
        tap(top_tab[0], "Top tab")
        time.sleep(4)
        shot("06_top_30_days")
        top_dump = dump("top_page")
        counts = find(top_dump, r"\d+ plays?")
        log("most-played page shows play counts: %s" % ("yes" if counts else "no"))
        log("most-played page text: %s" % " | ".join(
            (n.get("text") or "") for n in (top_dump.iter("node") if top_dump is not None else [])
            if (n.get("text") or "").strip())[:300])
    else:
        log("no Top tab found on the library screen")

    back(1)
    time.sleep(2)
    root = dump("library_for_sheet")
    rows = find(root, r"^tone\d$")
    before = adb("shell", "settings", "get", "system", "ringtone").stdout.strip()
    log("ringtone before: %s" % before)
    if rows:
        long_press(rows[0], "song row")
        time.sleep(3)
        shot("07_song_sheet")
        sheet = dump("sheet")
        ring = find(sheet, r"ringtone")
        if ring:
            tap(ring[0], "set as ringtone")
            time.sleep(5)
            shot("08_after_ringtone")
            after = adb("shell", "settings", "get", "system", "ringtone").stdout.strip()
            log("ringtone after: %s" % after)
            log("ringtone changed: %s" % ("yes" if after != before else "no"))
            snack = find(dump("after_ringtone"), r"ringtone")
            log("confirmation on screen: %s" % ("yes" if snack else "no"))
        else:
            log("the song sheet has no ringtone row on screen")
    else:
        log("no song row to long-press for the ringtone check")

    with open(os.path.join(OUT, "app_log.txt"), "w") as f:
        f.write(adb("shell", "logcat", "-d", "-s", "AndroidRuntime:E", "PlaybackService:V", "RingtoneSetter:V").stdout)
    with open(os.path.join(OUT, "audio.txt"), "w") as f:
        f.write(adb("shell", "dumpsys", "audio").stdout)
    return 0


if __name__ == "__main__":
    code = main()
    with open(os.path.join(OUT, "verdict.txt"), "w") as f:
        f.write("\n".join(REPORT) + "\n\nexit=%d\n" % code)
    print("exit=%d" % code)
    sys.exit(code)
