"""Helpers for driving the installed debug app on an emulator over adb."""
import os, re, subprocess, sys, time
import xml.etree.ElementTree as ET
OUT = sys.argv[1]
os.makedirs(OUT, exist_ok=True)
APP = 'com.namepair.app'

def adb(*a, **k): return subprocess.run(['adb', *a], capture_output=True, timeout=90, **k).stdout
def sh(c): return adb('shell', c).decode(errors='replace')
def shot(n):
    time.sleep(1.2)
    open(f'{OUT}/{n}.png', 'wb').write(adb('exec-out', 'screencap', '-p'))
    print('shot', n, flush=True)
def nodes():
    sh('uiautomator dump /sdcard/u.xml')
    out = []
    for n in ET.fromstring(adb('exec-out', 'cat', '/sdcard/u.xml')).iter('node'):
        b = list(map(int, re.findall(r'\d+', n.get('bounds'))))
        out.append((n.get('text'), n.get('content-desc'), (b[0] + b[2]) // 2, (b[1] + b[3]) // 2))
    return out
def tap(label, last=False):
    for _ in range(8):
        hit = [n for n in nodes() if label in (n[0], n[1])]
        if hit:
            n = hit[-1 if last else 0]
            sh(f'input tap {n[2]} {n[3]}')
            time.sleep(1)
            return
        time.sleep(1.5)
    shot('stuck')
    raise SystemExit(f'No "{label}" on screen: {[n[0] or n[1] for n in nodes()]}')
def expect(text):
    seen = [n[0] for n in nodes() if n[0]]
    assert text in seen, f'expected "{text}", saw {seen}'
    print('ok:', text, flush=True)
def start():
    sh(f'am start -W -n {APP}/.MainActivity')
    time.sleep(5)
def settle():
    """A fresh emulator is busy for a while; its own pop-ups would cover the app."""
    sh('settings put global hide_error_dialogs 1')
    time.sleep(45)
    sh('logcat -c')
def type_in(label, text):
    tap(label)
    sh(f'input text {text}')
    sh('input keyevent 4')
    time.sleep(1)
def wait_for(text, seconds=40):
    end = time.time() + seconds
    while time.time() < end:
        if any(text in (n[0], n[1]) for n in nodes()):
            print('ok:', text, flush=True)
            return
        time.sleep(1.5)
    shot('stuck')
    raise SystemExit(f'No "{text}" on screen: {[n[0] for n in nodes() if n[0]]}')
