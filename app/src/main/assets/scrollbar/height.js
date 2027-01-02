// Runs beside every http and https page, not in its frames. It tells Wildfire one number, how high the page is, when that changes and five times a
// second at most; and it has the engine's scroll bar hidden for the page once Wildfire has that number. It reads nothing else, keeps nothing, changes
// nothing in the page, and doesn't listen to what the page says. The page can't see it or reach it.
"use strict";
{
  const EVERY = 200;
  let port = null;      // to Wildfire
  let asked = false;    // Wildfire listens
  let told = 0;         // the height it knows
  let last = 0;
  let timer = 0;
  let hidden = false;   // the engine's bar, for this page
  let root = null, body = null;

  const sizes = new ResizeObserver(() => look());

  // a page can change its whole document: then the new one counts
  function watch() {
    if (root === document.documentElement && body === document.body) return;
    sizes.disconnect();
    root = document.documentElement;
    body = document.body;
    if (root) sizes.observe(root);
    if (body) sizes.observe(body);
  }

  function look() {
    if (!port || !asked || timer) return;
    timer = setTimeout(tell, Math.max(0, last + EVERY - Date.now()));
  }

  function tell() {
    timer = 0;
    if (!port) return;
    last = Date.now();
    watch();
    const page = document.scrollingElement || document.documentElement;
    const height = page ? page.scrollHeight : 0;
    if (height === told) return;
    told = height;
    port.postMessage({ height });
  }

  // says whether it worked: Wildfire draws its own bar only when the engine's is gone
  async function engineBar(hide) {
    if (hide === hidden) return true;
    try {
      await browser.runtime.sendMessage(hide ? "hide" : "show");
      hidden = hide;
      return true;
    } catch (e) { return false; }
  }

  function connect() {
    if (port) return;
    told = 0;
    asked = false;
    const mine = browser.runtime.connectNative("scrollbar");
    port = mine;
    mine.onMessage.addListener(async m => {
      if (m.tell) { asked = true; told = 0; last = 0; look(); }
      if (m.have) { const gone = await engineBar(true); if (port === mine) mine.postMessage({ gone }); }
    });
    mine.onDisconnect.addListener(() => { if (port === mine) { port = null; asked = false; engineBar(false); } });
  }

  // a page that one leaves can come back as it was, with this script in it: then it starts again
  window.addEventListener("pageshow", e => { if (e.isTrusted && e.persisted) connect(); });
  window.addEventListener("pagehide", e => { if (e.isTrusted && port) { const p = port; port = null; asked = false; p.disconnect(); } });
  // what grows without changing the size of the page itself is found while one scrolls
  window.addEventListener("scroll", e => { if (e.isTrusted) look(); }, { passive: true });
  window.addEventListener("load", look);
  window.addEventListener("resize", look);
  connect();
}
