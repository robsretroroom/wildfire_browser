"""One page froze the emulator: the same page with the script (WITH) and in an app built without it (WITHOUT), each in a newly started emulator."""
import os, subprocess, sys, time
P = 'app.hearth.wildfire.firelight.debug'; what = sys.argv[1]
def sh(c, t=60):
    try: return subprocess.run(['adb', 'shell', c], capture_output=True, timeout=t).stdout.decode(errors='replace')
    except subprocess.TimeoutExpired: return None
def picture():
    t = time.time()
    try: n = len(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True, timeout=60).stdout)
    except subprocess.TimeoutExpired: return 'FROZEN'
    return f'{n} bytes in {time.time() - t:.1f} s'
sh('settings put secure immersive_mode_confirmations confirmed; settings put system accelerometer_rotation 0; wm size 1080x1920; wm density 320')
subprocess.run(['adb', 'uninstall', P], capture_output=True); print(subprocess.run(['adb', 'install', '-g', sys.argv[2]], capture_output=True, timeout=300).stdout)
prefs = '<map>' + ''.join(f'<boolean name="{k}" value="{v}" />' for k, v in dict(setupDone='true', tourDone='true', diagLine='true', checkUpdates='false', weeklyBackup='false').items()) + '</map>'
subprocess.run(['adb', 'shell', f'run-as {P} sh -c "mkdir -p shared_prefs; cat > shared_prefs/wildfire.xml"'], input=prefs.encode(), timeout=60)
sh(f"am start -W -a android.intent.action.VIEW -d 'https://store.steampowered.com/' -n {P}/app.hearth.wildfire.MainActivity")
for i in range(8):
    time.sleep(10); sh('input swipe 500 1300 500 600 300'); print('STEAM', what, 10 * (i + 1), 's:', picture(), flush=True)
l = subprocess.run(['adb', 'logcat', '-d', '-s', 'WildfireBar'], capture_output=True, timeout=60).stdout.decode(errors='replace').splitlines(); print('STEAM', what, 'log', [x[-60:] for x in l[1:5]])
