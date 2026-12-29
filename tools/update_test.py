"""Installs an old build (version 1), then updates it from inside the app to the latest GitHub release.
Usage: python3 tools/update_test.py OUT_FOLDER"""
from phone import *

settle()
start()
type_in('Your name', 'Brad')
tap('Start swiping')
tap('Love it')
time.sleep(1.5)
expect('1008 left')
sh(f'appops set {APP} REQUEST_INSTALL_PACKAGES allow')
tap('Settings')
tap('Check for updates')
wait_for('Update')
shot('1-update-offered')
tap('Update')
version = ''
for _ in range(40):
    version = re.search(r'versionName=(\S+)', sh(f'dumpsys package {APP}'))[1]
    if version != '1.1': break
    ask = [n for n in nodes() if n[0] in ('Update', 'Install')]
    if any('Do you want to update' in n[0] or 'want to install' in n[0] for n in nodes()) and ask:
        shot('2-android-asks')
        sh(f'input tap {ask[-1][2]} {ask[-1][3]}')
    time.sleep(3)
print('ok: version is now', version)
if version == '1.1':
    shot('stuck')
    raise SystemExit(f'Did not update: {[n[0] for n in nodes() if n[0]]}')
time.sleep(4)
start()
wait_for('1008 left')
shot('3-updated')
