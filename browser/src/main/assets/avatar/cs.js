// Runs only on Google's own sign-in pages, whose first-party cookies make ListAccounts answer truthfully.
// On every account-page load (and when the app asks) it reports only a count, one email and one photo URL
// back through the background relay. Nothing else leaves the page, nothing is logged.
var URL_LIST = "https://accounts.google.com/ListAccounts?gpsia=1&source=ChromiumBrowser&json=standard";
var port = browser.runtime.connect({ name: "acctcs" });
function send(o) { try { port.postMessage(o); } catch (e) {} }
function minimal(t) {
  var j = JSON.parse(t);
  if (!Array.isArray(j) || j[0] !== "gaia.l.a.r" || !Array.isArray(j[1])) return { t: "bad" };
  var n = j[1].length, o = { t: "acct", n: n };
  if (n === 1 && Array.isArray(j[1][0]) && j[1][0][0] === "gaia.l.a") {
    if (typeof j[1][0][3] === "string") o.e = j[1][0][3].slice(0, 254);
    if (typeof j[1][0][4] === "string") o.p = j[1][0][4].slice(0, 600);
  }
  return o;
}
function check() {
  fetch(URL_LIST, { method: "POST", credentials: "include", cache: "no-store" })
    .then(function (r) { return r.ok ? r.text() : Promise.reject(new Error("http")); })
    .then(function (t) { send(minimal(t)); })
    .catch(function () { send({ t: "fail" }); });
}
port.onMessage.addListener(function (m) { if (m && m.c === "check") check(); });
check();
