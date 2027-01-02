"""The trial's own test pages, each with a height that is known."""
import http.server, threading, functools, os
HEAD = '<!doctype html><meta name=viewport content="width=device-width,initial-scale=1"><style>body{margin:0;font:18px sans-serif}p{margin:0;height:50px}</style>'
# what a page could notice: changes in its own document, names in its window, and the look of its own root
WATCH = '''<script>
let seen=[]; const names=Object.getOwnPropertyNames(window).length;
new MutationObserver(l=>l.forEach(m=>{ if(!m.target.closest||!m.target.closest("#own")) seen.push(m.type+" "+(m.attributeName||"")+" "+m.target.nodeName)})).observe(document,{attributes:true,childList:true,subtree:true});
addEventListener("message",()=>seen.push("message"));
window.notices=()=>({changes:seen.filter(x=>!x.startsWith("childList")||!/BODY|HTML/.test(x)||document.readyState=="complete"), sheets:document.styleSheets.length, adopted:document.adoptedStyleSheets.length,
 names:Object.getOwnPropertyNames(window).length-names, width:getComputedStyle(document.documentElement).scrollbarWidth, style:document.documentElement.getAttribute("style")});
setInterval(()=>{ let n=notices(); document.getElementById("own").textContent="scrollbar-width "+n.width+", sheets "+n.sheets+", changes "+n.changes.length },500);
</script>'''
def lines(n): return ''.join(f'<p>line {i}</p>' for i in range(n))
PAGES = {
 'long.html': HEAD+'<p id=own></p><p><a href="short.html" style="display:block;height:50px;background:#cde">a link to another page</a></p>'+lines(397)+'<p id=end>the end</p>'+WATCH,   # 400 * 50 = 20000
 'short.html': HEAD+'<p>short</p>',
 'middle.html': HEAD+lines(100),   # 5000
 'grow.html': HEAD+'<div id=l>'+lines(60)+'</div><script>addEventListener("scroll",()=>{ if(scrollY+innerHeight>document.documentElement.scrollHeight-600) l.insertAdjacentHTML("beforeend","<p>more</p>".repeat(40)) })</script>',
 'box.html': HEAD+'<style>html,body{height:100%;overflow:hidden}#b{height:100%;overflow:auto}</style><div id=b>'+lines(300)+'</div>',
 'frame.html': HEAD+'<iframe src="long.html" style="width:100%;height:400px;border:0"></iframe>'+lines(100),
 'over.html': HEAD+'<style>html,body{height:100%}</style><div style="height:100%;overflow:visible">'+lines(200)+'</div>',   # only what runs over makes it long
 'same.html': HEAD+'<div id=l>'+lines(100)+'</div><script>setTimeout(()=>{ history.pushState(0,"","/other"); l.innerHTML="<p>x</p>".repeat(300) },3000)</script>',
 'fast.html': HEAD+'<div id=l></div>'+lines(20)+'<script>setInterval(()=>l.insertAdjacentHTML("beforeend","<p>f</p>"),10)</script>',
 'quirks.html': '<style>p{margin:0;height:50px}body{margin:0}</style>'+lines(100),
}
class H(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        b = PAGES.get(self.path.strip('/').split('?')[0])
        self.send_response(200 if b else 404); self.send_header('Content-Type','text/html; charset=utf-8'); self.end_headers(); self.wfile.write((b or 'nothing').encode())
    def log_message(self,*a): pass
def serve(port=8000):
    s = http.server.ThreadingHTTPServer(('0.0.0.0', port), H); threading.Thread(target=s.serve_forever, daemon=True).start(); return s
SITES = {
 'long article': 'https://en.wikipedia.org/wiki/History_of_video_games',
 'endless': 'https://infinite-scroll.com/demo/full-page/',
 'fixed head': 'https://developer.mozilla.org/en-US/docs/Web/HTML/Reference/Elements',
 'fixed head 2': 'https://getbootstrap.com/docs/5.3/components/navbar/',
 'box 1': 'https://rust-lang.github.io/mdBook/guide/creating.html',
 'box 2': 'https://m3.material.io/components/buttons/overview',
 'box 3': 'https://squoosh.app/',
 'box 4': 'https://www.openstreetmap.org/history',
 'box 5': 'https://play.rust-lang.org/',
 'pdf': 'https://arxiv.org/pdf/1706.03762',
 'ads': 'https://adblock-tester.com/',
 'heavy': 'https://html.spec.whatwg.org/',
 'news': 'https://www.theguardian.com/international',
 'shop': 'https://store.steampowered.com/',
 'github': 'https://github.com/torvalds/linux',
}
