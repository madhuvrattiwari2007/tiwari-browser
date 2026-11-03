// Relay between the app (native port) and the account-page content scripts.
// The background script never answers account state itself: Google's sign-in pages are the only
// place whose cookies can say who is signed in, so with no live account page it replies "nocheck"
// and the app keeps its last verified state or shows "check again" - never a false "signed out".
var port = browser.runtime.connectNative("tiwariAccount");
var csPorts = [];
function send(o) { try { port.postMessage(o); } catch (e) {} }
browser.runtime.onConnect.addListener(function (p) {
  if (p.name !== "acctcs") return;
  csPorts.push(p);
  p.onMessage.addListener(function (m) { if (m && typeof m.t === "string") send(m); });
  p.onDisconnect.addListener(function () {
    for (var i = csPorts.length - 1; i >= 0; i--) if (csPorts[i] === p) csPorts.splice(i, 1);
  });
});
port.onMessage.addListener(function (m) {
  if (!m || m.c !== "check") return;
  var asked = false;
  for (var i = 0; i < csPorts.length; i++) { try { csPorts[i].postMessage({ c: "check" }); asked = true; } catch (e) {} }
  if (!asked) send({ t: "nocheck" });
});
