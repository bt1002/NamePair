"""Walks through the Compare tab with sample picks. Usage: python3 tools/compare_test.py OUT_FOLDER"""
import json
from xml.sax.saxutils import escape
from phone import *

w, h = map(int, re.findall(r'(\d+)x(\d+)', sh('wm size'))[-1])
settle()
sh('cmd connectivity airplane-mode enable')  # or the live list replaces the sample one
time.sleep(3)
start()
sh(f'am force-stop {APP}')
love = ['theodore', 'henry', 'owen', 'jack', 'miles', 'august']
state = {
    'me': 'a', 'code': 'SAMPLE234567', 'nameA': 'Brad', 'nameB': 'Partner', 'middle': 'James', 'last': '',
    'a': {'votes': {**{n: 'y' for n in love}, 'leo': 'y', 'felix': 'm', 'mason': 'n', 'hunter': 'n', 'logan': 'n', 'asher': 'n', 'ezra': 'm', 'wells': 'y'}, 'stars': {'theodore': True}, 'duels': {'henry|theodore': 'theodore', 'henry|owen': 'owen'}},
    'b': {'votes': {**{n: 'y' for n in love}, 'leo': 'm', 'felix': 'y', 'mason': 'n', 'logan': 'y', 'ezra': 'm'}, 'stars': {'theodore': True, 'owen': True}, 'duels': {'henry|theodore': 'theodore'}},
    'custom': {'wells': {'name': 'Wells', 'note': 'Family', 'by': 'a'}}, 'seenMatches': love, 'filters': {'first': [], 'last': [], 'length': [], 'origin': [], 'style': []},
}
xml = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map><string name=\"state\">" + escape(json.dumps(state), {'"': '&quot;'}) + '</string></map>'
adb('shell', f'run-as {APP} sh -c "cat > shared_prefs/namepair.xml"', input=xml.encode())
start()
tap('Matches')
shot('1-matches')
tap('Compare')
shot('2-compare')
print([n[0] for n in nodes() if n[0]])
for t in ['14 swiped', '11 swiped', 'All 14', 'Both love 6', 'Love, maybe 2', 'Love, pass 1', 'Both pass 1', 'Other 1', 'One swiped 3', '14 names']: expect(t)
def scroll(up=True):
    a, b = (int(h * .75), int(h * .3)) if up else (int(h * .3), int(h * .8))
    sh(f'input swipe {w//2} {a} {w//2} {b} 500')
    time.sleep(1.5)
scroll(); scroll()
shot('3-list')
scroll(False); scroll(False); scroll(False)
tap('Love, maybe 2')
expect('2 names')
tap('Clear')
drop = [n for n in nodes() if n[0] == 'Partner'][1]  # the first is the totals card
sh(f'input tap {drop[2]} {drop[3]}')
time.sleep(1)
shot('4-dropdown')
tap('Not swiped')
sh('input keyevent 4')
time.sleep(1)
expect('3 names')
tap('Clear')
tap('Sort: Name')
tap('US rank')
expect('Sort: US rank')
scroll()
shot('5-sorted')
scroll(False); scroll(False)
tap('Search names or meanings')
sh('input text Henry')
sh('input keyevent 4')
time.sleep(1)
expect('1 name')
tap('Clear')
tap('Export CSV')
time.sleep(4)
shot('6-save')
save = [n for n in nodes() if (n[0] or '').upper() == 'SAVE'][0]
sh(f'input tap {save[2]} {save[3]}')
time.sleep(3)
expect('Saved 14 names.')
print('ok: file', sh('cat /sdcard/Download/namepair.csv')[:400], flush=True)
sh('cmd uimode night yes')
time.sleep(4)
shot('7-dark')
crash = sh('logcat -d -b crash')
print('CRASH LOG:', crash[-3000:] or 'none')
sys.exit(1 if APP in crash else 0)
