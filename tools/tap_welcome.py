#!/usr/bin/env python3
"""Dismiss a browser's welcome screen on a device, by tapping the button it shows.

The emulator-runner hands each line of the workflow script to /bin/sh separately, so a heredoc or a multi-line
python block breaks there ("import: not found"). This lives in the repo so the workflow runs it with one short line.

It prints every tap it makes, so the log says which button got past the welcome screen - which is the thing a real
agent would have to report anyway.
"""
import re
import subprocess
import sys
import time

WORDS = ["Accept & continue", "Accept", "No thanks", "No, thanks", "Next", "Got it", "Skip",
         "موافق", "متابعة", "تخطي", "قبول الكل", "ليس الآن"]


def adb(*args, text=False):
    return subprocess.run(["adb"] + list(args), capture_output=True, text=text)


def screen():
    adb("shell", "uiautomator", "dump", "/sdcard/welcome.xml")
    return adb("shell", "cat", "/sdcard/welcome.xml", text=True).stdout


def main():
    for attempt in range(1, 7):
        xml = screen()
        hit = None
        for word in WORDS:
            m = re.search(r'text="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % re.escape(word), xml)
            if m:
                hit = (word, tuple(int(x) for x in m.groups()))
                break
        if not hit:
            print("no welcome button on screen after %d attempts" % (attempt - 1))
            return 0
        word, (x1, y1, x2, y2) = hit
        x, y = (x1 + x2) // 2, (y1 + y2) // 2
        print("tapping «%s» at %d,%d" % (word, x, y))
        adb("shell", "input", "tap", str(x), str(y))
        time.sleep(8)
    print("stopped after 6 attempts")
    return 0


if __name__ == "__main__":
    sys.exit(main())
