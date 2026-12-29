"""Drives the installed debug app on an emulator and saves screenshots. Usage: python3 tools/screenshots.py OUT_FOLDER"""
import json, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET
from xml.sax.saxutils import escape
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

w, h = map(int, re.findall(r'(\d+)x(\d+)', sh('wm size'))[-1])
# A fresh emulator is busy for a while; its own pop-ups would cover the app.
sh('settings put global hide_error_dialogs 1')
time.sleep(45)
sh('logcat -c')
start()
shot('1-setup')
tap('Your name')
sh('input text Brad')
sh('input keyevent 4')
time.sleep(1)
tap('Start swiping')
shot('2-swipe')
y = int(h * .45)
def left(tag):
    time.sleep(2.5)
    print('ok:', tag, [n[0] for n in nodes() if ' left' in n[0] or n[0] in ('Done', 'Love')], flush=True)
print('ok: size', w, h, sh('settings get global animator_duration_scale'), flush=True)
sh(f'input swipe {w//2} {y} {int(w*.95)} {y} 250'); left('fast swipe')
shot('3-a')
sh(f'input swipe {w//2} {y} {int(w*.95)} {y} 1200'); left('slow swipe')
shot('4-b')
tap('Love it'); left('button')
shot('5-c')
sh(f'input motionevent DOWN {w//2} {y}')
for i in range(1, 9): sh(f'input motionevent MOVE {w//2 + i*w//20} {y}')
shot('6-d')
sh(f'input motionevent UP {w//2 + 8*w//20} {y}'); left('step drag')
shot('7-e')
print('ok: log', sh(f'logcat -d *:W | grep -iE "namepair|AndroidRuntime" | tail -15'))
