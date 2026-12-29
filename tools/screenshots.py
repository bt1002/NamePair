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
sh(f'input swipe {w//2} {y} {int(w*.95)} {y} 250')
time.sleep(1.5)
expect('1008 left')
sh(f'input swipe {w//2} {y} {int(w*.05)} {y} 250')
time.sleep(1.5)
expect('1007 left')
tap('Undo')
expect('1008 left')
sh(f'input motionevent DOWN {w//2} {y}')
for i in range(1, 9): sh(f'input motionevent MOVE {w//2 + i*w//32} {y - i*4}')
shot('3-dragging')
sh(f'input motionevent UP {w//2} {y}')
time.sleep(1)

# Sample picks for both people, written into the debug app's own storage.
sh(f'am force-stop {APP}')
love = ['theodore', 'henry', 'owen', 'jack', 'miles', 'august']
state = {
    'me': 'a', 'code': 'SAMPLE234567', 'nameA': 'Brad', 'nameB': 'Partner', 'middle': 'James',
    'a': {'votes': {**{n: 'y' for n in love}, 'leo': 'y', 'felix': 'm', 'mason': 'n', 'hunter': 'n'}, 'stars': {'theodore': True}, 'duels': {'henry|theodore': 'theodore'}},
    'b': {'votes': {**{n: 'y' for n in love}, 'leo': 'm', 'felix': 'y'}, 'stars': {'theodore': True, 'owen': True}, 'duels': {}},
    'custom': {}, 'seenMatches': love[:-1], 'filters': {'first': [], 'last': [], 'length': [], 'origin': [], 'style': []},
}
xml = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map><string name=\"state\">" + escape(json.dumps(state), {'"': '&quot;'}) + '</string></map>'
adb('shell', f'run-as {APP} sh -c "cat > shared_prefs/namepair.xml"', input=xml.encode())
start()
shot('4-new-match')
tap('See matches')
shot('5-matches')
tap(next(n[0] for n in nodes() if n[0].startswith('Head to head')))
shot('6-head-to-head')
tap('Done')
tap('Names')
shot('7-names')
tap('Origin')
shot('8-filter')
sh('input keyevent 4')
time.sleep(1)
tap('Search names')
sh('input text Henry')
sh('input keyevent 4')
time.sleep(1)
tap('Henry', last=True)
shot('9-details')
tap('Done')
tap('Settings')
shot('10-settings')
sh('cmd uimode night yes')
time.sleep(3)
tap('Swipe')
shot('11-dark')
crash = sh('logcat -d -b crash')
print('CRASH LOG:', crash[-3000:] or 'none')
sys.exit(1 if APP in crash else 0)
# run
