// Only for the trial in the normal Firefox: there a page's script can't talk to an app, so this stands in for Wildfire and writes down what it is told.
"use strict";
const engine = browser, later = setTimeout.bind(window), heard = { heights: [], cost: [], gone: null, ends: 0 };
globalThis.setTimeout = (f, ms) => later(() => { const t = performance.now(); f(); heard.cost.push(performance.now() - t); }, ms);
globalThis.browser = { runtime: {
  sendMessage: m => engine.runtime.sendMessage(m),
  connectNative() {
    let toScript = [], ended = [];
    const say = m => later(() => toScript.forEach(f => f(m)), 1);
    later(() => say({ tell: true }), 1);
    return { onMessage: { addListener: f => toScript.push(f) }, onDisconnect: { addListener: f => ended.push(f) }, disconnect() { heard.ends++; },
      postMessage(m) { if ("height" in m) { heard.heights.push([Math.round(performance.now()), m.height]); if (heard.gone === null) say({ have: true }); } if ("gone" in m) heard.gone = m.gone; } };
  },
} };
window.addEventListener("trial-ask", () => document.documentElement.setAttribute("data-trial", JSON.stringify(heard)));
