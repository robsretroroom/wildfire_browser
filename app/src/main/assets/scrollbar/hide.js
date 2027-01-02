// Hides the engine's scroll bar for a page, or brings it back. Only the page's own bar: a box that scrolls inside the page keeps its bar.
"use strict";
const LOOK = { code: ":root { scrollbar-width: none !important; }", cssOrigin: "user", frameId: 0, runAt: "document_start" };

browser.runtime.onMessage.addListener((what, from) => {
  if (!from.tab || from.frameId !== 0) return undefined;
  if (what === "hide") return browser.tabs.insertCSS(from.tab.id, LOOK);
  if (what === "show") return browser.tabs.removeCSS(from.tab.id, LOOK);
  return undefined;
});
