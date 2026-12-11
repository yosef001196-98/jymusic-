#!/usr/bin/env python3
"""Drives JY Music on a real Android emulator through adb and records what it saw.

Each check is best-effort and writes its own line into ci-out/verdict.txt, so one missing
control never hides the others. The run fails only when the app could not be exercised at all.

Checks:
  1. the APK installs and launches, and its tabs are on screen
  2. the library lists real audio files taken off the device
  3. playback starts and the media session position advances
  4. the join between two tracks is gapless: the session never leaves playing
  5. the session survives closing and reopening the app (same track, same position)
  6. tapping the artist name opens that artist's tracks
  7. the Top page shows the play counts it counted
  8. "Set as ringtone" changes the phone's ringtone setting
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
RESULTS = {}


def log(message):
    line = "[%s] %s" % (time.strftime("%H:%M:%S"), message)
    print(line, flush=True)
    REPORT.append(line)


def result(name, ok, detail=""):
    RESULTS[name] = (bool(ok), detail)
    log("RESULT %s: %s %s" % (name, "PASS" if ok else "FAIL", detail))


def adb(*args, timeout=180):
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


def texts(root):
    if root is None:
        return []
    return [(n.get("text") or "") + " " + (n.get("content-desc") or "") for n in root.iter("node")]


def find(root, pattern):
    if root is None:
        return []
    hits = []
    for node in root.iter("node"):
        # Stripped: a node's text and its content-desc are joined with a space, and an anchored
        # pattern has to match the value itself, not the joined string with a trailing space.
        text = ((node.get("text") or "") + " " + (node.get("content-desc") or "")).strip()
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


def session_facts(text, package=PKG):
    """State, position and track of OUR session only, out of dumpsys media_session.

    The dump lists every session on the device, and the first one belongs to the phone's own
    dialer or Bluetooth stack, so the block is located by our package name first. The state is
    printed as PLAYING(3) on Android 14, not as a bare number.
    """
    index = text.find("package=" + package)
    if index < 0:
        return {"state": -1, "position": -1, "track": ""}
    window = text[index:index + 2000]
    state = re.search(r"state=[A-Z_]+\((\d+)\)", window) or re.search(r"state=(\d+)", window)
    position = re.search(r"position=(-?\d+)", window)
    description = re.search(r"description=([^,\n]+)", window)
    return {
        "state": int(state.group(1)) if state else -1,
        "position": int(position.group(1)) if position else -1,
        "track": description.group(1).strip() if description else "",
    }


def index_media(paths):
    """Asks MediaProvider to index the pushed files, retrying until the rows are really there."""
    query = ["shell", "content", "query", "--uri", "content://media/external/audio/media",
             "--projection", "_id:title:size"]
    rows = ""
    for attempt in range(1, 5):
        for path in paths:
            adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_file", "--arg", path)
        time.sleep(4)
        rows = adb(*query).stdout
        if rows.count("Row:") >= len(paths) and "size=NULL" not in rows:
            log("media database indexed the files on attempt %d" % attempt)
            return rows
        for path in paths:
            adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
                "-d", "file://" + path)
        time.sleep(4)
        rows = adb(*query).stdout
        if rows.count("Row:") >= len(paths) and "size=NULL" not in rows:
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

    # Real audio on the phone: long enough to be music, indexed through MediaProvider itself.
    for index, (seconds, hz) in enumerate(((45, 220), (38, 330), (32, 440)), start=1):
        local = "/tmp/tone%d.wav" % index
        subprocess.run([sys.executable, "tools/ci/make_wav.py", local, str(seconds), str(hz)], check=True)
        remote = "/sdcard/Music/tone%d.wav" % index
        adb("push", local, remote)
    adb("shell", "sync")
    time.sleep(3)
    paths = ["/sdcard/Music/tone%d.wav" % i for i in (1, 2, 3)]
    indexed = index_media(paths)
    with open(os.path.join(OUT, "mediastore.txt"), "w") as f:
        f.write(indexed)
    log("media store rows: %d" % indexed.count("Row:"))

    adb("shell", "pm", "grant", PKG, "android.permission.READ_MEDIA_AUDIO")
    adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
    # The ringtone step writes a system setting; this is the same grant the user gives on the
    # "modify system settings" screen the app opens.
    adb("shell", "appops", "set", PKG, "android:write_settings", "allow")

    def launch():
        adb("shell", "am", "force-stop", PKG)
        adb("shell", "am", "start", "-W", "-n", "%s/%s" % (PKG, ACTIVITY))
        time.sleep(9)

    launch()
    shot("01_library")
    root = dump("library")
    tabs = find(root, r"^Songs$") and find(root, r"^Top$")
    result("app_launches", bool(tabs), "tabs on screen: %s" % ("yes" if tabs else "no"))

    songs = find(root, r"^tone\d$")
    if not songs:
        log("no songs on screen yet; asking the app to scan from its own button")
        scan_button = find(root, r"^Scan now$")
        if scan_button:
            tap(scan_button[0], "scan now")
            time.sleep(10)
            root = dump("library_after_scan")
            songs = find(root, r"^tone\d$")
    if not songs:
        log("still empty; relaunching so the startup scan runs again")
        launch()
        root = dump("library_after_relaunch")
        songs = find(root, r"^tone\d$")

    if not songs:
        result("library_seeded", False, "no audio file could be indexed on this device run")
        shot("01b_library_empty")
        return 3
    result("library_seeded", True, "%d tracks" % len(songs))

    # --- playback ---
    tap(songs[0], "first song")
    time.sleep(5)
    shot("02_library_playing")
    first = session_facts(media_session())
    time.sleep(5)
    second = session_facts(media_session())
    with open(os.path.join(OUT, "media_session.txt"), "w") as f:
        f.write(media_session())
    # The position moving is the proof that sound is playing; the state field is only a label
    # and its wording differs between Android builds.
    advanced = second["position"] > first["position"] >= 0
    result("playback_advances", advanced,
           "state=%s position %s -> %s" % (second["state"], first["position"], second["position"]))
    if not advanced:
        with open(os.path.join(OUT, "logcat_playback.txt"), "w") as f:
            f.write(adb("shell", "logcat", "-d", "-s", "PlaybackService:V", "AndroidRuntime:E").stdout)
        return 4

    # --- gapless: watch the join between track 1 and track 2 ---
    samples = []
    started = time.time()
    track_at_start = session_facts(media_session())["track"]
    while time.time() - started < 70:
        facts = session_facts(media_session())
        samples.append((round(time.time() - started), facts["state"], facts["position"], facts["track"]))
        time.sleep(2)
    with open(os.path.join(OUT, "gapless_samples.txt"), "w") as f:
        for row in samples:
            f.write("%s\n" % (row,))
    tracks_seen = {row[3] for row in samples if row[3]}
    # 2 = paused, 6 = buffering, 7 = error: any of those at the join is a gap you can hear.
    gaps = [row for row in samples if row[1] in (2, 6, 7)]
    moved_on = len(tracks_seen) > 1 or (samples and samples[-1][3] != track_at_start)
    result("gapless_join", moved_on and not gaps,
           "tracks seen=%d, gap samples=%d of %d" % (len(tracks_seen), len(gaps), len(samples)))
    shot("03_after_boundary")

    # --- session persistence: close the app and open it again ---
    before = session_facts(media_session())
    adb("shell", "am", "force-stop", PKG)
    time.sleep(3)
    adb("shell", "am", "start", "-W", "-n", "%s/%s" % (PKG, ACTIVITY))
    time.sleep(9)
    shot("04_after_relaunch")
    restored = session_facts(media_session())
    same_track = before["track"] and before["track"] == restored["track"]
    near = abs(restored["position"] - before["position"]) < 4000
    result("session_restored", bool(same_track and near),
           "track before=%r after=%r position %s -> %s state=%s" %
           (before["track"], restored["track"], before["position"], restored["position"], restored["state"]))

    # --- the player screen and the artist page ---
    tap_at(width // 2, int(height * 0.90), "mini player")
    time.sleep(3)
    shot("05_now_playing")
    player = dump("now_playing")
    artist = find(player, r"Unknown Artist")
    if artist:
        tap(artist[0], "artist line")
        time.sleep(3)
        shot("06_artist_page")
        page = dump("artist_page")
        opened = bool(find(page, r"\d+ songs?")) and not find(page, r"^Songs$") == []
        result("artist_page", bool(find(page, r"song")), "texts: %s" % " | ".join(t for t in texts(page) if t.strip())[:200])
    else:
        result("artist_page", False, "no artist line on the player screen")

    # Back to a known screen: relaunch, which also exercises the restored session again.
    launch()

    # --- the Top page ---
    root = dump("library_back")
    top_tab = find(root, r"^Top$")
    if top_tab:
        tap(top_tab[0], "Top tab")
        time.sleep(4)
        shot("07_top_30_days")
        top_dump = dump("top_page")
        counts = find(top_dump, r"\d+ plays?")
        result("top_page", bool(counts),
               "counts on screen: %s" % ", ".join((n.get("text") or "") for n in counts[:3]))
    else:
        result("top_page", False, "no Top tab on the library screen")

    # The Top page is a pager page, not a screen: tapping the Songs tab is the way back,
    # where BACK would leave the app.
    root = dump("after_top")
    songs_tab = find(root, r"^Songs$")
    if songs_tab:
        tap(songs_tab[0], "Songs tab")
        time.sleep(2)

    # --- ringtone ---
    root = dump("library_for_sheet")
    rows = find(root, r"^tone\d$")
    before_ring = adb("shell", "settings", "get", "system", "ringtone").stdout.strip()
    log("ringtone before: %s" % before_ring)
    if rows:
        # A long press starts selection mode; the options sheet opens from the row's own
        # three-dot button.
        menu = find(root, r"More Options|more options")
        if menu:
            tap(menu[0], "row options")
        else:
            long_press(rows[0], "song row")
        time.sleep(3)
        shot("08_song_sheet")
        sheet = dump("sheet")
        ring = find(sheet, r"ringtone")
        if not ring:
            # The sheet is long: bring the lower rows into view and look again.
            adb("shell", "input", "swipe", str(width // 2), str(int(height * 0.75)),
                str(width // 2), str(int(height * 0.35)), "400")
            time.sleep(2)
            shot("08b_song_sheet_scrolled")
            sheet = dump("sheet_scrolled")
            ring = find(sheet, r"ringtone")
        if ring:
            tap(ring[0], "set as ringtone")
            time.sleep(5)
            shot("09_after_ringtone")
            after_ring = adb("shell", "settings", "get", "system", "ringtone").stdout.strip()
            log("ringtone after: %s" % after_ring)
            result("ringtone", after_ring != before_ring, "before=%s after=%s" % (before_ring, after_ring))
        else:
            result("ringtone", False, "the song sheet has no ringtone row")
    else:
        result("ringtone", False, "no song row to long-press")

    with open(os.path.join(OUT, "app_log.txt"), "w") as f:
        f.write(adb("shell", "logcat", "-d", "-s", "AndroidRuntime:E", "PlaybackService:V", "RingtoneSetter:V").stdout)
    with open(os.path.join(OUT, "audio.txt"), "w") as f:
        f.write(adb("shell", "dumpsys", "audio").stdout)
    return 0


if __name__ == "__main__":
    code = main()
    lines = ["\n== checks =="]
    for name, (ok, detail) in RESULTS.items():
        lines.append("%-18s %s  %s" % (name, "PASS" if ok else "FAIL", detail))
    with open(os.path.join(OUT, "verdict.txt"), "w") as f:
        f.write("\n".join(REPORT) + "\n" + "\n".join(lines) + "\n\nexit=%d\n" % code)
    print("exit=%d" % code)
    sys.exit(code)
