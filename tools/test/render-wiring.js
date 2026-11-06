// render-wiring.js - pins the JS half of the internal-page row wiring: feeds the REAL secure renderer
// (browser/src/main/assets/secure/render.js) the exact read-later doc shape pinned by RowWiringTest.kt
// (host/Robolectric) and asserts which act key each rendered row's click delivers, in visual order.
// Harness test only; proves nothing about a device.
'use strict';
const fs = require('fs');
const src = fs.readFileSync(__dirname + '/../../browser/src/main/assets/secure/render.js', 'utf8');

// minimal DOM stub
function El(tag) {
  return { tag: tag, children: [], parent: null, style: { set cssText(v) { this._c = v; }, get cssText() { return this._c || ''; } },
    className: '', textContent: '', onclick: null, href: '', type: '', value: '', maxLength: 0, rows: 0,
    rect: { left: 10, top: 20, right: 100, bottom: 60 },
    getBoundingClientRect() { return this.rect; },
    closest(sel) { let n = this; while (n) { if (sel === '.row' && (' ' + n.className + ' ').indexOf(' row ') >= 0) return n; n = n.parent; } return null; },
    setAttribute(k, v) { (this.attrs = this.attrs || {})[k] = v; }, appendChild(ch) { ch.parent = this; this.children.push(ch); return ch; } };
}
let root = El('div');
const acts = [];
global.document = {
  createElement: t => El(t),
  createElementNS: (ns, t) => El(t),
  createTextNode: t => ({ text: t }),
  getElementById: id => (id === 'r' ? root : null),
  documentElement: El('html'), title: ''
};
global.window = { innerWidth: 700, innerHeight: 900, pageYOffset: 0, TW_ACT: (q, v, g) => acts.push([q, v, g]) };
global.location = { hash: '', href: '' };
global.atob = s => Buffer.from(s, 'base64').toString('binary');

const render = new Function(src + "; return render;")();

// The exact doc shape for ONE read-later entry with a blank title (the run54 fixture state),
// kept in lockstep with RowWiringTest.readLaterDocRowsExactOrderKeysLabels.
const FIX = 'http://10.0.2.2:8000/privmark.html?f=rlt-fixture';
const doc = { p: 'read_later', a: 'tiwari://read-later', t: 'Read later (1)', d: false, b: [
  { k: 'b', q: 'rl.open.0', x: FIX, s: FIX, d: false },
  { k: 'b', q: 'rl.tab.0', x: 'Open in new tab', s: '', d: false },
  { k: 'b', q: 'rl.copy.0', x: 'Copy link', s: '', d: false },
  { k: 'b', q: 'rl.move.0', x: 'Move to bookmarks', s: '', d: false },
  { k: 'b', q: 'rl.rm.0', x: 'Delete', s: '', d: true } ] };

render(doc);

// collect rows in visual (DOM append) order: the card's <a class=row> children
function walk(n, out) { (n.children || []).forEach(ch => { if (ch.tag === 'a' && String(ch.className).startsWith('row')) out.push(ch); walk(ch, out); }); return out; }
const rows = walk(root, []);
const labelOf = r => { const tx = (r.children || [])[0]; const a = (tx && tx.children || [])[0]; return a ? a.textContent : ''; };
const keys = [];
rows.forEach(r => { acts.length = 0; r.onclick({ preventDefault() {} }); keys.push(acts.length ? acts[0][0] : null); });

const labels = rows.map(labelOf);
const expect5 = ['rl.open.0', 'rl.tab.0', 'rl.copy.0', 'rl.move.0', 'rl.rm.0'];
let fails = 0;
function chk(name, cond, detail) { if (cond) console.log('ok   ' + name); else { console.log('FAIL ' + name + ' - ' + detail); fails++; } }

chk('five rows rendered', rows.length === 5, 'got ' + rows.length + ': ' + JSON.stringify(labels));
chk('row labels in visual order', JSON.stringify(labels.slice(1)) === JSON.stringify(['Open in new tab', 'Copy link', 'Move to bookmarks', 'Delete']), JSON.stringify(labels));
chk('click "Move to bookmarks" delivers rl.move.0', keys[3] === 'rl.move.0', 'got ' + keys[3]);
chk('click "Delete" delivers rl.rm.0', keys[4] === 'rl.rm.0', 'got ' + keys[4]);
chk('all row keys in doc order', JSON.stringify(keys) === JSON.stringify(expect5), JSON.stringify(keys));
chk('no key bleed across rows (move row never carries rm)', keys[3] !== 'rl.rm.0' && keys.indexOf('rl.move.0') === 3, JSON.stringify(keys));
// TEST_BUILD page-capability gate + click-handler geometry path (fixed numbers only, never keys/text)
const innerOf = r => { const tx = (r.children || [])[0]; return (tx && tx.children || [])[0]; };
acts.length = 0; rows[3].onclick({ preventDefault() {}, target: innerOf(rows[3]), clientX: 55, clientY: 35 });
chk('production-shaped doc (no dbg capability) gathers NO geometry', acts.length === 1 && (acts[0][2] === null || acts[0][2] === undefined), JSON.stringify(acts[0]));

const doc2 = Object.assign({}, doc, { dbg: 1 });
root = El('div'); render(doc2);
const rows2 = walk(root, []);
rows2[3].rect = { left: 32, top: 534, right: 736, bottom: 636 };
acts.length = 0; rows2[3].onclick({ preventDefault() {}, target: innerOf(rows2[3]), clientX: 55, clientY: 35 });
const g1 = acts.length === 1 ? acts[0][2] : null;
chk('TEST_BUILD dbg doc: Move click delivers key rl.move.0', acts.length === 1 && acts[0][0] === 'rl.move.0', JSON.stringify(acts[0] && acts[0][0]));
chk('TEST_BUILD dbg doc: geometry is 10 fixed numbers', Array.isArray(g1) && g1.length === 10 && g1.every(n => typeof n === 'number' && isFinite(n)), JSON.stringify(g1));
chk('geometry carries rect+event+viewport+same-row', !!g1 && g1[0] === 32 && g1[1] === 534 && g1[2] === 736 && g1[3] === 636 && g1[4] === 55 && g1[5] === 35 && g1[6] === 700 && g1[7] === 900 && g1[8] === 0 && g1[9] === 1, JSON.stringify(g1));
acts.length = 0; rows2[3].onclick({ preventDefault() {}, target: innerOf(rows2[4]), clientX: 55, clientY: 35 });
chk('event target outside the row yields same-row=0', acts.length === 1 && acts[0][2] && acts[0][2][9] === 0, JSON.stringify(acts[0] && acts[0][2]));
chk('geometry carries no key/text fields', !!g1 && typeof g1.join(',').match(/^[0-9,-]+$/)?.[0] === 'string', JSON.stringify(g1));

console.log(fails === 0 ? 'RENDER-WIRING OK' : 'render-wiring failures: ' + fails);
process.exit(fails === 0 ? 0 : 1);
