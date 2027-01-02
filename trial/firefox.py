"""The trial's script in the normal Firefox: the app's own files, with trial/fake.js in Wildfire's place."""
import json, os, shutil, sys, time
from selenium import webdriver
from selenium.webdriver.firefox.options import Options
sys.path.insert(0, 'trial'); import pages
out = '/tmp/ext'; shutil.rmtree(out, ignore_errors=True); shutil.copytree('app/src/main/assets/scrollbar', out); shutil.copy('trial/fake.js', out)
m = json.load(open(out + '/manifest.json')); m['permissions'] = [p for p in m['permissions'] if '/' in p]; m['content_scripts'][0]['js'].insert(0, 'fake.js'); json.dump(m, open(out + '/manifest.json', 'w'))
o = Options(); o.add_argument('-headless'); o.set_preference('privacy.reduceTimerPrecision', False); o.set_preference('widget.gtk.overlay-scrollbars.enabled', True); o.set_preference('xpinstall.signatures.required', False)
d = webdriver.Firefox(options=o); d.set_window_size(1280, 800); d.set_page_load_timeout(60); d.install_addon(out, temporary=True); pages.serve(); time.sleep(1)
js = d.execute_script; bad = []
def ask():
    js('dispatchEvent(new CustomEvent("trial-ask"))'); return json.loads(js('let t=document.documentElement.dataset.trial||"null"; delete document.documentElement.dataset.trial; return t'))
def true(): return js('return (document.scrollingElement||document.documentElement).scrollHeight')
def check(what, ok, more=''): print(('ok    ' if ok else 'WRONG ') + what, more); ok or bad.append(what)
def go(p): d.get('http://localhost:8000/' + p); time.sleep(1.2)
go('long.html'); h = ask(); n = js('return notices()')
check('the height of a long page', h['heights'][-1][1] == 20000, h['heights']); check("the engine's bar is gone", h['gone'] is True and n['width'] == 'none'); print('what the page can notice:', n)
go('middle.html'); d.back(); time.sleep(1.2); h = ask(); check('back to a page that was kept', h['heights'][-1][1] == 20000 and js('return getComputedStyle(document.documentElement).scrollbarWidth') == 'none', h)
go('quirks.html'); h = ask(); check('an old page without a doctype', h['heights'][-1][1] == true() == 5000, (h['heights'], true()))
go('over.html'); h = ask(); check('what runs over', h['heights'][-1][1] == true(), (h['heights'], true()))
js('document.querySelector("div").insertAdjacentHTML("beforeend","<p>x</p>".repeat(100))'); time.sleep(.5); js('scrollBy(0,50)'); time.sleep(.5); h = ask(); check('it grows without its size changing, found while scrolling', h['heights'][-1][1] == true(), (h['heights'], true()))
go('grow.html')
for i in range(12): js('scrollBy(0,900)'); time.sleep(.25)
time.sleep(.5); h = ask(); check('an endless page', h['heights'][-1][1] == true() and len(h['heights']) > 3, h['heights'])
go('fast.html'); time.sleep(3); h = ask()['heights']; gaps = [b[0] - a[0] for a, b in zip(h[1:], h[2:])]; check('five times a second at most', min(gaps) >= 190, gaps)
go('same.html'); time.sleep(3); h = ask(); check('a site that changes its page without loading', h['heights'][-1][1] == true() == 15000, h['heights'])
go('box.html'); h = ask(); check('a box that scrolls keeps its own bar', js('return getComputedStyle(b).scrollbarWidth') == 'auto', h['heights'])
go('frame.html'); js('return 1'); d.switch_to.frame(0); w = js('return getComputedStyle(document.documentElement).scrollbarWidth'); d.switch_to.default_content(); check('a frame keeps its own bar, no script in it', w == 'auto')
for name, url in pages.SITES.items():
    try: d.get(url)
    except Exception as e: print('SLOW', name, type(e).__name__)
    try:
        time.sleep(4)
        for i in range(8): js('scrollBy(0,700)'); time.sleep(.3)
        time.sleep(.6); h = ask(); t = true()
        info = js('let r=document.scrollingElement||document.documentElement, b=[...document.querySelectorAll("*")].filter(e=>e!==r&&e!==document.body&&e.scrollHeight>e.clientHeight+50&&/auto|scroll/.test(getComputedStyle(e).overflowY)).sort((a,b)=>b.clientHeight*b.clientWidth-a.clientHeight*a.clientWidth)[0]; return [innerHeight, scrollY, b?b.nodeName+"."+b.className+" "+b.clientHeight+"/"+b.scrollHeight:"no box", document.title, document.querySelectorAll("*").length]')
        if h is None: print('SITE', name, url, 'no script here', info); continue
        c = h['cost']; last = h['heights'][-1][1] if h['heights'] else None
        print('SITE', name, url, 'told', last, 'true', t, 'RIGHT' if last == t else 'OTHER', 'gone', h['gone'], 'times', len(h['heights']), f"cost: {len(c)} looks, {sum(c)/max(1,len(c)):.2f} ms each, most {max(c or [0]):.2f}", info)
    except Exception as e: print('SITE', name, url, 'failed', repr(e)[:200])
d.quit(); print('FIREFOX', 'all right' if not bad else 'WRONG: ' + '; '.join(bad)); sys.exit(1 if bad else 0)
