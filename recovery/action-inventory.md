# Action-surface inventory for the in-tab pages (first cut, 2026-11-05, source v434)

METHOD: literal action keys extracted per page from InternalDocs.kt builders (bt/ch/tg/inp/sl/rb
calls). 169 distinct literal keys across 40 pages. CAVEATS: (a) parameterized key FAMILIES
(row actions like bm.sh.$i, note.del.<id>.ok, history/download/session row actions) are
generated at runtime and NOT in this count - the real surface is larger; (b) "named in a host
test" means the key string appears in some test file, which ranges from a functional act()
call to a mere render assertion - this is a coverage FLOOR map, not functional acceptance;
(c) no device/visual acceptance is implied for any key.

COVERAGE FLOOR: 115/169 literal keys named in at least one host test; 54 unexercised:
ABOUT (0): 
ABOUTME (0): 
ACCESS (5): access.autofont access.dtz access.inzoom access.scale access.zoom
APPACCESS (2): aa.open aa.refresh
APPEARANCE (5): look.accent look.cols look.look look.theme look.web
APPLANG (1): applang.pick
AUTOFILL (2): autofill.on autofill.svc
BLOCKED (2): blocked.add blocked.rm.
BOOKMARKS (15): bm.all.ask bm.all.ok bm.copyall bm.copyfound bm.delfound.ask bm.delfound.ok bm.dup.ask bm.dup.ok bm.export bm.import bm.paste bm.q bm.share bm.sort bm.up
BROWSING (10): browse.bang.add.ok browse.bangs.ask browse.bangs.copy browse.bangs.ok browse.bgmedia browse.custom browse.desktop browse.engine browse.keepon browse.tm.refresh
CALC (3): calc.clear calc.copy calc.in
CLOSED (3): closed.all closed.clear.ask closed.clear.ok
CRASHES (1): crashes.clear
DINO (0): 
DLRULES (2): dlr.roam dlr.wifi
DLSET (2): dl.ask dl.sys
DOWNLOADS (8): dl.clear.ask dl.clear.ok dl.failed dl.folder dl.kind dl.q dl.refresh dl.sort
FLAGS (1): flags.reset
GUIDE (0): 
HISTORY (3): hist.copyfound hist.export hist.q
HOMEPAGE (4): home.bg home.default home.style home.url
LANG (1): lang.pref
LINKCLEAN (4): lc.clear lc.copy lc.in lc.open
LIST (0): 
NOTES (1): note.orig.copy
NOTIF (1): notif.sys
OFFLINE (13): off.all.ask off.all.ok off.back off.del.ask off.del.ok off.left.ask off.left.ok off.orig off.read. off.recover off.reset.ask off.reset.ok off.search
PASSGEN (3): pg.copy pg.gen pg.len
PERMS (1): perm.reload
PRIVACY (21): priv.bounce priv.cookie priv.del.ask priv.del.ok priv.dns priv.dnt priv.fonts priv.fp priv.https priv.img priv.jit priv.lock priv.name priv.orig.copy priv.orig.fix.ask priv.orig.fix.ok priv.preload priv.pw.native priv.share priv.social priv.strip
QRCODE (2): qr.clear qr.in
READ_LATER (3): rl.all.ask rl.all.ok rl.sort
REMINDERS (2): rem.all.ask rem.all.ok
SESSIONS (0): 
SETTINGS (0): 
SITES (2): sites.autoplay sites.js
STARTSITES (2): ss.pin ss.showall
STORAGE (0): 
TABS (38): tabs.bmall.ask tabs.bmall.ok tabs.closeall.ask tabs.closeall.ok tabs.cm.ask tabs.cm.ok tabs.dupes.ask tabs.dupes.ok tabs.gcur tabs.gsite.ask tabs.gsite.ok tabs.hist tabs.links.copy tabs.links.share tabs.new tabs.q tabs.reopen tabs.seg.0 tabs.seg.1 tabs.sel.all tabs.sel.bm tabs.sel.bm.ok tabs.sel.close.ask tabs.sel.close.ok tabs.sel.done tabs.sel.gnew tabs.sel.inv tabs.sel.pin tabs.sel.share tabs.sel.share.ok tabs.sel.site tabs.sel.unpin tabs.select tabs.sess.open tabs.sess.save tabs.settings tabs.sort.site tabs.sort.title
TABSET (1): tabs.restore

UNEXERCISED (by page, first 8 each):
  ACCESS: access.autofont access.dtz access.inzoom access.zoom
  APPACCESS: aa.refresh
  AUTOFILL: autofill.on autofill.svc
  BOOKMARKS: bm.all.ask bm.all.ok bm.copyall bm.delfound.ask bm.delfound.ok bm.dup.ask bm.dup.ok bm.export bm.import bm.paste bm.share bm.sort bm.up
  BROWSING: browse.bangs.ask browse.bangs.ok
  CLOSED: closed.all
  DLSET: dl.ask dl.sys
  DOWNLOADS: dl.failed dl.folder dl.refresh dl.sort
  HISTORY: hist.export
  LINKCLEAN: lc.open
  NOTES: note.orig.copy
  NOTIF: notif.sys
  OFFLINE: off.all.ask off.all.ok off.left.ask off.left.ok off.orig off.reset.ok
  PERMS: perm.reload
  PRIVACY: priv.orig.copy priv.orig.fix.ask priv.orig.fix.ok
  READ_LATER: rl.all.ask rl.all.ok
  SITES: sites.autoplay sites.js
  STARTSITES: ss.showall
  TABS: tabs.sel.bm.ok tabs.sel.done tabs.sel.inv tabs.sel.share.ok tabs.sel.unpin
  TABSET: tabs.restore

## Refresh v437 (2026-11-05, after Bulk/Row/Settings host tests)
Method unchanged: literal first-arg keys in InternalDocs registration helpers + acts[...] entries, dynamic `$` templates excluded (row families qualified behaviorally in RowActionsTest instead). Counts regenerated against current source:
- 173 literal keys / 95 dynamic templates; 144 named in host tests; 29 unexercised.
- Unexercised now: aa.refresh, bm.export, bm.import, bm.paste, bm.share, bm.sort, bm.up, browse.bangs.ask, browse.bangs.ok, crashes.clear, dl.ask, dl.failed, dl.folder, dl.refresh, dl.sort, dl.sys, lc.open, look.solar.perm, note.orig.copy, off.orig, off.reset.ok, perm.reload, priv.orig.copy, priv.orig.fix.ask, priv.orig.fix.ok, ss.showall, tabs.restore, tabs.sel.done, tabs.sel.unpin.
- Caveat stands: named-key presence is not functional acceptance; the v435-v437 classes assert behavior (state, callbacks, confirm gating, intents), while older name-only mentions remain floor coverage.

## Refresh v439 (2026-11-05, after MiscActionsTest)
173/173 literal keys now named in host tests (0 unexercised). MiscActionsTest (22 tests) qualified the last 29 behaviorally: prefs round-trips, callbacks, ask-then-confirm pairs, clipboard/intent effects, real store state (incl. oversized-index unreadable-offline reset and bookmark repair-after-confirm). Caveats: bangs clear qualified on the in-tab builder (userInputInTab=true); secure-transport coverage of every section is a separate per-page question. Dynamic row families: see the family coverage statement in the v439 report - large per-row families (bm./hist./rl./note./sess./rem. rows, tabs group management) remain host-unexercised even though all literal keys are now named.
