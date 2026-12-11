#!/usr/bin/env python3
"""Writes a small mono WAV file: a steady tone with a short fade, so the app has real audio
to scan, play and decode on the emulator. Usage: make_wav.py OUT_PATH SECONDS HZ"""
import math
import struct
import sys
import wave

out, seconds, hz = sys.argv[1], float(sys.argv[2]), float(sys.argv[3])
rate = 22050
frames = int(rate * seconds)
with wave.open(out, "w") as w:
    w.setnchannels(1)
    w.setsampwidth(2)
    w.setframerate(rate)
    data = bytearray()
    for i in range(frames):
        # Gentle envelope so the start and end are not clicks.
        env = min(1.0, i / (rate * 0.2), (frames - i) / (rate * 0.2))
        value = int(12000 * env * math.sin(2 * math.pi * hz * i / rate))
        data += struct.pack("<h", value)
    w.writeframes(bytes(data))
print("wrote %s (%d frames)" % (out, frames))
