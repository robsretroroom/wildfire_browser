"""The trial in Android's emulator: the alpha with Firefox's real engine for this processor, on the trial's own pages and real sites."""
import glob, io, os, re, subprocess, sys, time
from PIL import Image
sys.path.insert(0, 'trial'); import pages
P = 'app.hearth.wildfire.firelight.debug'; OUT = 'trial/out'; os.makedirs(OUT, exist_ok=True); bad = []
def adb(*a, **k): return subprocess.run(['adb', *a], capture_output=True, timeout=120, **k).stdout
def sh(c): return adb('shell', c).decode(errors='replace')
def check(what, ok, more=''): print(('ok    ' if ok else 'WRONG ') + what, more, flush=True); ok or bad.append(what)
def log(): return [l.split('WildfireBar: ')[-1].strip() for l in adb('logcat', '-d', '-s', 'WildfireBar').decode(errors='replace').splitlines() if 'WildfireBar' in l]
def clear(): adb('logcat', '-c')
def shot(n):
    try: Image.open(io.BytesIO(adb('exec-out', 'screencap', '-p'))).convert('RGB').resize((960, 540)).save(f'{OUT}/{n}.jpg', quality=70)
    except Exception as e: print('no picture', n, e)
def swipe(up=True, ms=250): y = (800, 300) if up else (300, 800); sh(f'input swipe 900 {y[0]} 900 {y[1]} {ms}')
def open_(u): clear(); sh(f"am start -W -a android.intent.action.VIEW -d '{u}' -n {P}/app.hearth.wildfire.MainActivity")
def own(p, wait=4): open_('http://10.0.2.2:8000/' + p); time.sleep(wait)
def moves(l): return [tuple(map(float, re.findall(r'-?[\d.]+(?:E\d+)?', x))) for x in l if x.startswith('at ')]
def heights(l): return [int(x.split()[1]) for x in l if x.startswith('height')]
def dump():
    sh('uiautomator dump /sdcard/u.xml'); return sh('cat /sdcard/u.xml')
def find(words):
    for m in re.finditer(r'<node [^>]*>', dump()):
        if f'"{words}"' in m[0]:
            b = list(map(int, re.findall(r'\d+', re.search(r'bounds="([^"]*)"', m[0])[1]))); return (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
pages.serve()
sh('settings put secure immersive_mode_confirmations confirmed')
sh('settings put system accelerometer_rotation 0; settings put system user_rotation 0; wm size 1080x1920; wm density 320')
apk = glob.glob('app/build/outputs/apk/debug/*.apk')[0]; print(adb('install', '-r', '-g', apk).decode())
prefs = '<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map>' + ''.join(f'<boolean name="{k}" value="{v}" />' for k, v in dict(setupDone='true', tourDone='true', diagLine='true', checkUpdates='false', weeklyBackup='false', hideBars='true').items()) + '<int name="accent" value="1" /></map>'
subprocess.run(['adb', 'shell', f'run-as {P} sh -c "mkdir -p shared_prefs; cat > shared_prefs/wildfire.xml"'], input=prefs.encode())
own('long.html', 25); l = log(); print(l[:12])
check('the engine takes it as a built-in extension', any(x.startswith('ready') for x in l) and not any('refused' in x for x in l)); shot('00_first')
if not any(x.startswith('ready') for x in l): print(adb('logcat', '-d').decode(errors='replace')[-9000:]); sys.exit(1)
own('long.html'); l = log(); check('a long page', heights(l)[-1:] == [20000] and "engine's bar gone true" in l, l); shot('01_long_still')
clear(); swipe(); shot('02_long_moved'); time.sleep(.1); l = log(); check('it moves', len(moves(l)) > 3, moves(l)[-1:]); time.sleep(2); shot('03_long_rest')
own('long.html#end'); swipe(False); time.sleep(.6)
for i in range(3): swipe(ms=120); time.sleep(.4)
time.sleep(1); m = moves(log()); check('at the end the place and the height meet', bool(m) and abs(m[-1][0] + m[-1][1] - m[-1][2]) < 4, m[-1:]); swipe(ms=300); shot('04_end')
def zoomkey(k): sh(f'input gamepad keyevent {k}')
own('long.html'); swipe(); time.sleep(1); clear()
for i in range(4): zoomkey('KEYCODE_BUTTON_R2'); time.sleep(.5)
swipe(ms=300); shot('05_zoomed'); time.sleep(1); m = moves(log()); check('zoomed in: one unit', bool(m) and m[-1][3] > 2.1 and abs(m[-1][2] - 20000 * m[-1][3]) < 3 * m[-1][3], m[-1:])
own('grow.html'); before = heights(log())
for i in range(14): swipe(ms=120); time.sleep(.3)
shot('06_grow'); time.sleep(1); l = log(); check('an endless page', len(heights(l)) > 2 and heights(l)[-1] > before[-1], heights(l)); m = moves(l); check('never past its end', bool(m) and m[-1][0] + m[-1][1] <= m[-1][2] + 4, m[-1:])
own('box.html'); clear(); swipe(ms=300); shot('07_box'); check("a box that scrolls: ours isn't moved", not moves(log()), moves(log())[-1:])
own('frame.html'); l = log(); check('no script in a frame', sum(x.startswith('script begins') for x in l) == 1, l)
own('long.html'); swipe(); time.sleep(1); xy = None; swipe(False, 200); time.sleep(.3); swipe(False, 200); time.sleep(1.5); shot('08_before_link')
clear(); sh('input swipe 700 300 700 300 1200'); time.sleep(1.5); shot('09_link_menu'); xy = (450, 897)
if xy: sh(f'input tap {xy[0]} {xy[1]}'); time.sleep(4)
l = log(); check('a private tab', any('private true' in x and 'begins' in x for x in l), l[:6])
own('long.html'); clear(); sh('input tap 700 300'); time.sleep(3); l = log(); check('another page: the old script ends', 'script ends' in l, l); clear(); sh('input keyevent KEYCODE_BACK'); time.sleep(3); l = log(); check('back again: it begins again', 20000 in heights(l) and "engine's bar gone true" in l, l); swipe(ms=300); shot('10_back'); check('and the bar moves', bool(moves(log())), moves(log())[-1:])
def fresh(more=''):
    """Wildfire closed, without its tabs, then started again."""
    sh(f'am force-stop {P}'); subprocess.run(['adb', 'shell', f'run-as {P} sh -c "cat > shared_prefs/wildfire.xml"'], input=prefs.replace('</map>', more + '</map>').encode()); time.sleep(2)
def memory(): return ' '.join(sh("cat /proc/meminfo | grep -E 'MemAvail'").split()) + ' | ' + ' '.join(re.findall(r'TOTAL PSS:\s+\d+', sh(f'dumpsys meminfo {P}')))
fresh('<string name="desktopHosts">10.0.2.2</string>')
own('long.html', 12); l = log(); check('started again: it is there at once', any(x.startswith('ready') for x in l), l[:4]); clear()
for i in range(3): swipe(ms=300); time.sleep(.3)
shot('11_desktop'); time.sleep(1); m = moves(log()); check('desktop mode: one unit', bool(m) and abs(m[-1][2] - 20000 * m[-1][3]) < 4, m[-1:])
own('long.html#end'); swipe(False, 300); time.sleep(.6)
for i in range(4): swipe(ms=120); time.sleep(.4)
time.sleep(1); m = moves(log()); check('desktop mode: the end meets', bool(m) and abs(m[-1][0] + m[-1][1] - m[-1][2]) < 6, m[-1:])
fresh(); open_(pages.SITES['ads']); time.sleep(45); shot('12_ads_result')
fresh(); print('before the heavy page', memory()); open_(pages.SITES['heavy']); t0 = time.time(); got = None
while time.time() - t0 < 150:
    if heights(log()): got = time.time() - t0; break
    time.sleep(3)
print('heavy: height after', got, log()[:4], memory(), flush=True); check('a very large page', got is not None); clear()
for i in range(4): swipe(ms=300); time.sleep(.5)
shot('13_heavy'); time.sleep(1); m = moves(log()); check('and its bar moves', bool(m), m[-1:])
for name in ('shop', 'github', 'news', 'fixed head', 'long article'):
    fresh(); url = pages.SITES[name]; open_(url); time.sleep(20); swipe(ms=300); time.sleep(.3); swipe(ms=300); shot('s_' + name.replace(' ', '_')); time.sleep(1); l = log(); m = moves(l)
    print('SITE', name, url, 'script' if any(x.startswith('script begins') for x in l) else 'NO SCRIPT', 'heights', heights(l)[-3:], 'last', m[-1:], 'gone', "engine's bar gone true" in l, flush=True)
check('the emulator still answers', sh('echo yes').strip() == 'yes')
crash = adb('logcat', '-d', '-b', 'crash').decode(errors='replace'); check('nothing crashed', P not in crash, crash[-1500:] if P in crash else '')
print('EMULATOR', 'all right' if not bad else 'WRONG: ' + '; '.join(bad)); sys.exit(1 if bad else 0)
