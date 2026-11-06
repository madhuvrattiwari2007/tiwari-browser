import os,sys,re
xml,needle=sys.argv[1],sys.argv[2].lower()
mode=sys.argv[3] if len(sys.argv)>3 else ''
MINVIS=20   # device px; the app's own CSS gives real rows min-height 24 CSS px (48 device px at 2x), so <20 device px is a clipped edge, never a control
ALL=mode=='bounds'; FIELD=mode=='field'; HINT=mode=='hint'   # hint mode: match hint= attributes ONLY (v496 start-page identification); general matching NEVER reads hint= (ui-map regressions: hint collisions changed hit sets)
exact=needle.startswith('=')
needle=needle.lstrip('=')
d=open(xml,encoding='utf-8').read()
STUB_OK=os.environ.get('TIWARI_UI_STUB')=='1'   # explicit, isolated: flat fallback exists ONLY for stub fixtures
# exit codes: 0 coordinates | 1 no match | 2 UNSAFE (invalid XML / unsupported or ambiguous geometry) - fail
# closed: callers on a real device must never act on unverified coordinates.
if ALL:
    for m in re.finditer(r'<node [^>]*>',d):
        n=m.group(0)
        t=re.search(r' text="([^"]*)"',n); cd=re.search(r'content-desc="([^"]*)"',n); rid=re.search(r'resource-id="([^"]*)"',n); h=re.search(r' hint="([^"]*)"',n)
        vals=([(h.group(1) if h else '').lower()] if HINT else [(t.group(1) if t else '').lower(),(cd.group(1) if cd else '').lower()])
        if any((v==needle if exact else needle in v) for v in vals if v) or (rid and rid.group(1).lower()==needle):
            b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
            x1,y1,x2,y2=map(int,b.groups())
            print('[%d,%d][%d,%d] clickable=%s centre=%d,%d' % (x1,y1,x2,y2,'true' if 'clickable="true"' in n else 'false',(x1+x2)//2,(y1+y2)//2))
    sys.exit(0)
def flat():
    for m in re.finditer(r'<node [^>]*>',d):
        n=m.group(0)
        t=re.search(r' text="([^"]*)"',n); cd=re.search(r'content-desc="([^"]*)"',n); rid=re.search(r'resource-id="([^"]*)"',n); h=re.search(r' hint="([^"]*)"',n)
        vals=([(h.group(1) if h else '').lower()] if HINT else [(t.group(1) if t else '').lower(),(cd.group(1) if cd else '').lower()])
        if any((v==needle if exact else needle in v) for v in vals if v) or (rid and rid.group(1).lower()==needle):
            b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
            x1,y1,x2,y2=map(int,b.groups())
            print((x1+x2)//2,(y1+y2)//2); sys.exit(0)
    sys.exit(1)
import xml.etree.ElementTree as ET
try:
    root=ET.fromstring(d)
except Exception:
    if STUB_OK: flat()
    print('ui.py: UNSAFE: invalid XML (fail-closed; TIWARI_UI_STUB=1 enables the stub-only flat fallback)', file=sys.stderr); sys.exit(2)
nodes=[]; hits=[]
def walk(n,inwv,chain):
    t=n.get('text','').lower(); cd=n.get('content-desc','').lower(); rid=n.get('resource-id',''); hint=n.get('hint','').lower()
    b=[int(x) for x in re.findall(r'\d+',n.get('bounds',''))]
    if len(b)==4:
        rec=(b,inwv,chain,n.get('class',''),t,cd,n.get('clickable','')=='true',n.get('focusable','')=='true')
        nodes.append(rec)
        vals=[hint] if HINT else [t,cd]
        if any((v==needle if exact else needle in v) for v in vals if v) or (rid and rid.lower()==needle):
            hits.append(rec)
    wv=inwv+1 if 'webview' in n.get('class','').lower() else inwv
    for ch in n: walk(ch,wv,chain+[n])
walk(root,0,[])
def wvnode(chain):
    for a in chain:
        if 'webview' in a.get('class','').lower(): return a
    return None
def devclip(rec):
    # device-space bounds + native viewport for a web node: the a11y web subtree lives in the
    # double-origin space (webview overflows the srl container on both sides); srl is native, so its
    # bounds ARE device truth. Returns (dev_bounds, srl_bounds_or_None).
    srlb=None; wvb=None
    for a in rec[2]:
        if a.get('resource-id','').endswith(':id/srl'):
            sb=[int(x) for x in re.findall(r'\d+',a.get('bounds',''))]
            if len(sb)==4: srlb=sb
        if 'webview' in a.get('class','').lower():
            wb=[int(x) for x in re.findall(r'\d+',a.get('bounds',''))]
            if len(wb)==4: wvb=wb
    cb=rec[0]; corr=0
    if rec[1]>0 and srlb is not None and wvb is not None and wvb[1]>srlb[1] and wvb[3]>srlb[3]: corr=wvb[1]-srlb[1]
    return [cb[0],cb[1]-corr,cb[2],cb[3]-corr], srlb
def offscreen(rec):
    db,srlb=devclip(rec)
    if srlb is None: return False   # no native viewport determinable: visibility uncheckable, not excluded
    return db[1]>=srlb[3] or db[3]<=srlb[1] or db[0]>=srlb[2] or db[2]<=srlb[0]
pick=None
if FIELD or mode=='fieldread':
    # native EditText hit wins (unchanged legacy path)
    for rec in hits:
        if 'android.widget.EditText' in rec[3]: pick=rec; break
    if pick is None:
        # label-anchored web-input binding (CUR run 42154142076 lesson): Gecko web inputs are
        # android.view.View with empty text/cd, never EditText - the needle matches the LABEL or
        # any text containing it. Bind the label (exact text/cd match preferred), then the nearest
        # clickable+focusable node BELOW the label, left-aligned, inside the same WebView.
        # Fail closed: duplicate exact anchors at distinct bounds (stale double-render) -> rc=2;
        # no visible candidate -> rc=1; two plausible inputs within 48px of the nearest top -> rc=2.
        # Candidates must have positive size and intersect the visible viewport (the srl container
        # for web anchors - the a11y WebView node itself overflows it - or the nearest scrollable
        # ancestor for native anchors); a fully offscreen node is never bound.
        exacts=[rec for rec in hits if needle==rec[4] or needle==rec[5]]
        if len({tuple(rec[0]) for rec in exacts})>1:
            print('ui.py: UNSAFE: duplicate exact label anchors at distinct bounds (stale/ambiguous render)', file=sys.stderr); sys.exit(2)
        anchor=exacts[0] if exacts else None
        if anchor is None and hits: anchor=hits[0]
        cands=[]
        if anchor is not None:
            awv=wvnode(anchor[2]); ab=anchor[0]
            vp=None
            if anchor[1]>0:
                for a in anchor[2]:
                    if a.get('resource-id','').endswith(':id/srl'):
                        sb=[int(x) for x in re.findall(r'\d+',a.get('bounds',''))]
                        if len(sb)==4: vp=sb
            else:
                for a in reversed(anchor[2]):
                    if a.get('scrollable','')=='true':
                        sb=[int(x) for x in re.findall(r'\d+',a.get('bounds',''))]
                        if len(sb)==4: vp=sb; break
            for rec in nodes:
                if rec is anchor: continue
                if anchor[1]>0:
                    if rec[1]<1 or wvnode(rec[2]) is not awv: continue   # web label: same-WebView inputs only
                elif rec[1]>0: continue   # native label: native inputs only
                if not (rec[6] and rec[7]): continue
                cb=rec[0]
                if cb[2]<=cb[0] or cb[3]<=cb[1]: continue   # zero/negative size: not a real input
                if anchor[1]>0 and offscreen(rec): continue   # fully outside the visible viewport (device space)
                if anchor[1]==0 and vp is not None and (cb[1]>=vp[3] or cb[3]<=vp[1] or cb[0]>=vp[2] or cb[2]<=vp[0]): continue   # native: no correction exists
                gap=cb[1]-ab[3]
                if gap < -4 or gap > 200: continue
                if abs(cb[0]-ab[0]) > 40: continue
                cands.append(rec)
        if not cands:
            if mode=='fieldread': sys.exit(1)
            print('ui.py: no visible input node bound below the label (fail-closed)', file=sys.stderr); sys.exit(1)
        cands.sort(key=lambda r:(r[0][1],r[0][0]))
        if len([c for c in cands if abs(c[0][1]-cands[0][0][1])<=48])>1:
            print('ui.py: UNSAFE: multiple plausible inputs within 48px of the nearest top edge (ambiguous binding)', file=sys.stderr); sys.exit(2)
        pick=cands[0]
elif mode=='act':
    # Grounded web-action binding (CUR2 run 42159372491 lesson): scope to the WebView subtree ONLY -
    # native chrome/urlbar must never match (the url bar text "tiwari://link-cleaner" beat the real
    # Clean button; helper text "...are saved..." beat the Save button). Preference: exact text/cd
    # clickable > exact resolved to a clickable ANCESTOR strictly inside the viewport > substring
    # (marker rows) with the same rule. Zero grounded targets -> rc=1; >1 distinct -> rc=2. One
    # target, one tap - no blind coordinate variants. A non-clickable match with no clickable
    # ancestor is NEVER tapped (do not assume Gecko's exposure).
    def target_for(rec):
        if rec[6]: return rec[0]
        cb=rec[0]; wv=wvnode(rec[2])
        wt=[int(x) for x in re.findall(r'\d+',wv.get('bounds',''))] if wv is not None else None
        srl=None
        for a in rec[2]:
            if a.get('resource-id','').endswith(':id/srl'):
                sb=[int(x) for x in re.findall(r'\d+',a.get('bounds',''))]
                if len(sb)==4: srl=sb
        for a in reversed(rec[2]):
            if a.get('clickable','')!='true': continue
            ab=[int(x) for x in re.findall(r'\d+',a.get('bounds',''))]
            if len(ab)!=4: continue
            if wt is not None and len(wt)==4 and ab[0]<=wt[0] and ab[1]<=wt[1] and ab[2]>=wt[2] and ab[3]>=wt[3]: continue   # a whole-viewport "target" is a guess, not a control
            if ab[0]<=cb[0] and ab[1]<=cb[1] and ab[2]>=cb[2] and ab[3]>=cb[3]: return ab
        return None
    web=[rec for rec in hits if rec[1]>0]
    exacts=[rec for rec in web if needle==rec[4] or needle==rec[5]]
    tgts={}
    sliver=0
    for rec in (exacts if exacts else web):
        tb=target_for(rec)
        if tb is None or tb[2]<=tb[0] or tb[3]<=tb[1]: continue
        if offscreen((tb,rec[1],rec[2])): continue   # fully outside the visible viewport (device space)
        db,_=devclip((tb,rec[1],rec[2]))
        if db[2]-db[0]<MINVIS or db[3]-db[1]<MINVIS: sliver+=1; continue   # CUR3 run 42163009884: a viewport-edge CLIPPED SLIVER (a11y bounds clipped to a few px) is not a safely actionable target; the caller must expose-scroll first
        tgts[tuple(tb)]=rec
    if not tgts:
        if sliver: print('ui.py: only CLIPPED viewport-edge slivers matched (<%dpx after device-space correction; not safely actionable - expose-scroll the row first; fail-closed)'%MINVIS, file=sys.stderr); sys.exit(1)
        print('ui.py: no grounded web target for this action (label absent from the page content, or Gecko exposes no clickable node/ancestor; fail-closed)', file=sys.stderr); sys.exit(1)
    # nested targets (a clickable container and its clickable child both matched) collapse to the
    # innermost: they are the same logical control. Only genuinely distinct targets are ambiguous.
    ks=list(tgts.keys())
    inner=[k for k in ks if not any(j!=k and j[0]>=k[0] and j[1]>=k[1] and j[2]<=k[2] and j[3]<=k[3] for j in ks)]
    if len(inner)!=1:
        print('ui.py: UNSAFE: multiple distinct grounded targets for this action label (ambiguous; fail-closed)', file=sys.stderr); sys.exit(2)
    tb=inner[0]; rec=tgts[tb]
    pick=(list(tb),rec[1],rec[2],'','','')
else:
    for rec in hits:
        if pick is None: pick=rec
if pick is None: sys.exit(1)
if mode=='fieldread':
    marker=sys.argv[4] if len(sys.argv)>4 else ''
    tv=pick[4]
    if marker and marker.lower() in tv:
        print('fieldread: marker present on the bound input node (text length %d; value never logged)' % len(tv)); sys.exit(0)
    sys.exit(1)
b,inwv,chain=pick[0],pick[1],pick[2]
cx,cy=(b[0]+b[2])//2,(b[1]+b[3])//2
if inwv>0:
    if inwv>1:
        print('ui.py: UNSAFE: nested/multiple WebView ancestors (ambiguous geometry)', file=sys.stderr); sys.exit(2)
    srl=None; par=chain[-1] if chain else None
    for a in chain:
        if a.get('resource-id','').endswith(':id/srl'): srl=a
    if srl is None:
        print('ui.py: UNSAFE: web content outside the verified srl container (unsupported geometry)', file=sys.stderr); sys.exit(2)
    sb=[int(x) for x in re.findall(r'\d+',srl.get('bounds',''))]
    wv=None
    for a2 in chain:
        if 'webview' in a2.get('class','').lower(): wv=a2
    wt=[int(x) for x in re.findall(r'\d+',wv.get('bounds',''))] if wv is not None else []
    if len(sb)!=4 or len(wt)!=4 or sb[2]-sb[0]<100 or sb[3]-sb[1]<400:
        print('ui.py: UNSAFE: container/viewport dimensions implausible', file=sys.stderr); sys.exit(2)
    # correction ONLY for the verified signature: the a11y WebView node overflows the real container on BOTH
    # sides (double-counted origin). A WebView inside its container (legitimate padding/inset) is NOT corrected.
    if wt[1]>sb[1] and wt[3]>sb[3]:
        corr=wt[1]-sb[1]
        if corr>sb[3]-sb[1]:
            print('ui.py: UNSAFE: correction exceeds container height', file=sys.stderr); sys.exit(2)
        cy-=corr
print(cx,cy); sys.exit(0)
