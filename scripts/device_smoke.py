#!/usr/bin/env python3
"""On-device smoke test for Arcane Arithmetic using adb + uiautomator.

Requires: a connected device/emulator with the debug APK installed, e.g.

    ./gradlew :android-app:assembleDebug
    adb install -r android-app/build/outputs/apk/debug/android-app-debug.apk
    python3 scripts/device_smoke.py

Checks:
  1. keypad compute          1 + 2 = -> "Result 3"
  2. session persistence     GraphActivity restores the saved plot
  3. PNG export              MediaStore gains a graph-*.png under Pictures
  4. image share             share sheet resolves "Share 1 image"
  5. provider security       un-granted read of the provider URI is denied
  6. no crashes              logcat has no FATAL/AndroidRuntime crash for this app
"""

import re
import subprocess
import sys
import time

PKG = 'calc.and.debug'
MAIN = 'calc.and.debug/calc.app.ui.MainActivity'
UI = '/sdcard/ui.xml'

PASS = []
FAIL = []


def sh(*args):
    r = subprocess.run(['adb', *args], capture_output=True, text=True)
    out = r.stdout
    if r.stderr:
        out += ('' if out.endswith('\n') else '\n') + r.stderr
    return out.strip()


def check(name, ok, detail=''):
    (PASS if ok else FAIL).append(name)
    print(f'  [{"PASS" if ok else "FAIL"}] {name}' + (f'  ({detail})' if detail else ''))


def dump():
    sh('shell', 'uiautomator', 'dump', UI)
    xml = sh('shell', 'cat', UI)
    nodes = []
    for m in re.finditer(r'<node[^>]*?>', xml):
        tag = m.group(0)
        bm = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if not bm:
            continue
        text = re.search(r'text="([^"]*)"', tag)
        desc = re.search(r'content-desc="([^"]*)"', tag)
        label = (text.group(1) if text else '') or (desc.group(1) if desc else '')
        x1, y1, x2, y2 = map(int, bm.groups())
        nodes.append({'label': label, 'cx': (x1 + x2) // 2, 'cy': (y1 + y2) // 2})
    return [n for n in nodes if n['label']]


def find(nodes, *fragments):
    for n in nodes:
        if any(f in n['label'] for f in fragments):
            return n
    return None


def find_exact(nodes, *labels):
    for n in nodes:
        if any(n['label'] == l for l in labels):
            return n
    return None


def tap(node):
    sh('shell', 'input', 'tap', str(node['cx']), str(node['cy']))
    time.sleep(0.9)


def start(component):
    sh('shell', 'am', 'start', '-S', '-n', component)
    time.sleep(1.5)


def keytap(label_frag, r=0.8, exact=False):
    """Tap a keypad key by its label (fragment or exact label)."""
    for _ in range(6):
        nodes = dump()
        n = find_exact(nodes, label_frag) if exact else find(nodes, label_frag)
        if n:
            tap(n)
            return True
        time.sleep(0.5)
    print(f'  ! could not find key "{label_frag}"')
    return False


def main():
    if not re.search(r'\tdevice$', sh('devices'), re.M):
        print('No device connected.')
        sys.exit(2)

    # Start from a clean log buffer so the crash check below only sees this run.
    sh('logcat', '-c')

    # ------------------------------------------------------------- 1. compute
    print('\n[1] compute 1 + 2 = 3')
    start(MAIN)
    keytap('AC', exact=True)
    keytap('1', exact=True) and keytap('Pol')  # key '1', '+'
    keytap('2', exact=True)
    keytap('\u2248')                          # '=' key label is "≈\n="
    nodes = dump()
    result = find(nodes, 'Result')
    check('compute shows Result 3', result is not None and '3' in result['label'],
          result['label'] if result else 'no result node')

    # ------------------------------------------------- 2. session persistence
    print('\n[2] graph session persistence')
    start(MAIN)
    # open the MODE picker (≡ key), then tap GRAPH
    keytap('\u2261', exact=True)
    nodes = dump()
    g = find(nodes, 'GRAPH')
    check('MODE picker offers GRAPH', g is not None)
    if g:
        tap(g)
    nodes = dump()
    plot = find(nodes, 'Show plot')
    check('graph restored a saved plot', plot is not None)

    # ---------------------------------------------------------- 3. PNG export
    print('\n[3] export to Pictures')
    before = sh('shell', 'content', 'query', '--uri',
                'content://media/external/images/media', '--projection',
                '_display_name').count('graph-')
    export = find(dump(), 'Export')
    if export:
        tap(export)
        time.sleep(1.5)
    after = sh('shell', 'content', 'query', '--uri',
               'content://media/external/images/media', '--projection',
               '_display_name')
    check('MediaStore gained graph-*.png', after.count('graph-') == before + 1)

    # --------------------------------------------------------- 4. image share
    print('\n[4] share sheet')
    share = find(dump(), 'Share')
    if share:
        tap(share)
        time.sleep(1.5)
    nodes = dump()
    header = find(nodes, 'Share 1 image', 'image')
    check('share sheet resolves as image', header is not None,
          header['label'] if header else '')
    # dismiss the sheet
    sh('shell', 'input', 'keyevent', '4')
    time.sleep(0.5)

    # ------------------------------------------------- 5. provider security
    print('\n[5] provider denies un-granted reads')
    out = sh('shell', 'content', 'read', '--uri',
             'content://' + PKG + '.exports/graph-share.png')
    check('un-granted read denied', 'SecurityException' in out)

    # ---------------------------------------------------------- 6. crashes
    print('\n[6] crashes')
    log = sh('logcat', '-d')
    crash = re.search(r'FATAL EXCEPTION.*' + PKG, log, re.S)
    check('no FATAL EXCEPTION for app', crash is None)

    # ------------------------------------------------------------ summary
    print(f'\n{len(PASS)} passed, {len(FAIL)} failed')
    if FAIL:
        print('FAILED:', ', '.join(FAIL))
        sys.exit(1)


if __name__ == '__main__':
    main()