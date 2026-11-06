// Secure page shell. Private text moves over this native Port in memory; it is never put in the address, storage or logs.
// The app sends {c:"hello",tok} first; every later message in both directions carries that token. The page keeps nothing on disk.
var P = (location.search.match(/[?&]p=([a-z_]{1,16})/) || [])[1] || "";
var port = browser.runtime.connectNative("tiwariSecure");
var tok = "";
function send(op, b) { if (tok) port.postMessage({ tok: tok, k: "doc", op: op, b: Object.assign({ p: P }, b || {}) }); }
window.TW_ACT = function (q, v, g) { send("act", g ? { q: q, v: v, g: g } : { q: q, v: v }); };
port.onMessage.addListener(function (m) {
  if (!m || typeof m !== "object") return;
  if (m.c === "hello" && typeof m.tok === "string" && !tok) { tok = m.tok; send("ready"); return; }
  if (m.tok !== tok) return;
  if (m.c === "refresh") { send("ready"); return; }
  if (m.c === "doc" && typeof m.doc === "object") render(m.doc);
});
document.addEventListener("visibilitychange", function () { if (document.hidden) send("leave"); else send("ready"); });
window.addEventListener("pagehide", function () { send("leave"); });
