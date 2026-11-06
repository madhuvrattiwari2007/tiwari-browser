import os,sys,re
xml,needle=sys.argv[1],sys.argv[2].lower()
mode=sys.argv[3] if len(sys.argv)>3 else ''
ALL=mode=='bounds'; FIELD=mode=='field'
exact=needle.startswith('=')
needle=needle.lstrip('=')
d=open(xml,encoding='utf-8').read()
STUB_OK=os.environ.get('TIWARI_UI_STUB')=='1'   # explicit, isolated: flat fallback exists ONLY for stub fixtures
# exit codes: 0 coordinates | 1 no match | 2 UNSAFE (invalid XML / unsupported or ambiguous geometry) - fail
# closed: callers on a real device must never act on unverified coordinates.
if ALL:
    for m in re.finditer(r'<node [^>]*>',d):
        n=m.group(0)
        t=re.search(r' text="([^"]*)"',n); cd=re.search(r'content-desc="([^"]*)"',n); rid=re.search(r'resource-id="([^"]*)"',n)
        vals=[(t.group(1) if t else '').lower(),(cd.group(1) if cd else '').lower()]
        if any((v==needle if exact else needle in v) for v in vals if v) or (rid and rid.group(1).lower()==needle):
            b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
            x1,y1,x2,y2=map(int,b.groups())
            print('[%d,%d][%d,%d] clickable=%s centre=%d,%d' % (x1,y1,x2,y2,'true' if 'clickable="true"' in n else 'false',(x1+x2)//2,(y1+y2)//2))
    sys.exit(0)
def flat():
    for m in re.finditer(r'<node [^>]*>',d):
        n=m.group(0)
        t=re.search(r' text="([^"]*)"',n); cd=re.search(r'content-desc="([^"]*)"',n); rid=re.search(r'resource-id="([^"]*)"',n)
        vals=[(t.group(1) if t else '').lower(),(cd.group(1) if cd else '').lower()]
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
    t=n.get('text','').lower(); cd=n.get('content-desc','').lower(); rid=n.get('resource-id','')
    b=[int(x) for x in re.findall(r'\d+',n.get('bounds',''))]
    if len(b)==4:
        rec=(b,inwv,chain,n.get('class',''),t,cd,n.get('clickable','')=='true',n.get('focusable','')=='true')
        nodes.append(rec)
        vals=[t,cd]
        if any((v==needle if exact else needle in v) for v in vals if v) or (rid and rid.lower()==needle):
            hits.append(rec)
    wv=inwv+1 if 'webview' in n.get('class','').lower() else inwv
    for ch in n: walk(ch,wv,chain+[n])
walk(root,0,[])
def wvnode(chain):
    for a in chain:
        if 'webview' in a.get('class','').lower(): return a
    return None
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
                if vp is not None and (cb[1]>=vp[3] or cb[3]<=vp[1] or cb[0]>=vp[2] or cb[2]<=vp[0]): continue   # fully outside the visible viewport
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
