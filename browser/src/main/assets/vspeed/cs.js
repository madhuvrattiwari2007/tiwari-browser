// Per-tab video speed. This script is bundled with the app; it talks only to the app's own
// native port and only ever applies a {"rate": <number>} message to this tab's media elements.
// It reads nothing from the page. Besides the speed it accepts one more fixed message, {"night": true|false}, which
// adds or removes ONE bundled style element (data-tiwari-night; the page's own styles are never edited)  in the TOP frame only; it answers {"nightAck": <requested>, "ok": 0|1}.
(function () {
  var rate = 1.0;
  var port = null;
  function applyTo(el) {
    try { el.playbackRate = rate; } catch (e) {}
  }
  // Returns how many media elements were found; the ack reports it so the app never says "applied" when there was nothing to apply to.
  function applyAll(root) {
    var n = 0, ok = 0;
    try {
      var list = (root || document).querySelectorAll("video, audio");
      for (var i = 0; i < list.length; i++) { applyTo(list[i]); n++; try { if (Math.abs(list[i].playbackRate - rate) < 0.001) ok++; } catch (e) {} }
    } catch (e) {}
    return { n: n, ok: ok };
  }
  // Sites that replace or reload a player: re-apply when media metadata loads anywhere in the tree.
  try {
    document.addEventListener("loadedmetadata", function (ev) {
      if (ev && ev.target && (ev.target.tagName === "VIDEO" || ev.target.tagName === "AUDIO")) applyTo(ev.target);
    }, true);
  } catch (e) {}
  try {
    new MutationObserver(function (muts) {
      for (var i = 0; i < muts.length; i++) {
        var n = muts[i].addedNodes;
        for (var j = 0; j < n.length; j++) {
          var el = n[j];
          if (el && el.tagName === "VIDEO" || el && el.tagName === "AUDIO") applyTo(el);
          else if (el && el.querySelectorAll) applyAll(el);
        }
      }
    }).observe(document.documentElement, { childList: true, subtree: true });
  } catch (e) {}
  // Night mode: one fixed, bundled rule. Nothing from the page is read except whether the rule took effect.
  var NIGHT_CSS = "html{filter:invert(1) hue-rotate(180deg) !important;background:#fff !important}" +
    "img,video,canvas,iframe,embed,object{filter:invert(1) hue-rotate(180deg) !important}";
  var nightEl = null;
  function nightSet(on) {
    try {
      if (window.top !== window) return null;   // iframes are not styled separately: they sit inside the inverted page
      if (nightEl && nightEl.parentNode) nightEl.parentNode.removeChild(nightEl);
      nightEl = null;
      if (on) {
        nightEl = document.createElement("style");
        nightEl.setAttribute("data-tiwari-night", "1");
        nightEl.textContent = NIGHT_CSS;
        (document.head || document.documentElement).appendChild(nightEl);
        var f = ""; try { f = getComputedStyle(document.documentElement).filter || ""; } catch (e) {}
        return f.indexOf("invert") >= 0;   // false when the page's own security policy blocked the style
      }
      return true;
    } catch (e) { return false; }
  }
  try {
    port = browser.runtime.connectNative("tiwariSpeed");
    port.onMessage.addListener(function (m) {
      if (m && Object.prototype.hasOwnProperty.call(m, "night")) {   // a night message never falls through to the speed branch
        if (typeof m.night !== "boolean") return;
        var ok = nightSet(m.night);
        if (ok !== null) { try { port.postMessage({ nightAck: m.night, ok: ok ? 1 : 0 }); } catch (e) {} }
        return;
      }
      // Fixed shape only: {"rate": number}; range checked here too, the app never sends outside it.
      if (m && typeof m.rate === "number" && m.rate >= 0.25 && m.rate <= 4) {
        rate = m.rate;
        var r = applyAll();
        // reply with what this frame found and how many elements read the requested rate back right after it was set
        try { port.postMessage({ ack: rate, media: r.n, ok: r.ok }); } catch (e) {}
      }
    });
  } catch (e) {}
})();
