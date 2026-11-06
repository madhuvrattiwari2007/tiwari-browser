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
if mode=='fieldread':
    marker=sys.argv[4] if len(sys.argv)>4 else ''
    try:
        import xml.etree.ElementTree as ET; ET.fromstring(d)
    except Exception:
        print('ui.py: UNSAFE: invalid XML (fail-closed)', file=sys.stderr); sys.exit(2)
    for m in re.finditer(r'<node [^>]*>',d):
        n=m.group(0)
        t=re.search(r' text="([^"]*)"',n); cd=re.search(r'content-desc="([^"]*)"',n)
        tv=t.group(1) if t else ''; cv=cd.group(1) if cd else ''
        vals=[tv.lower(),cv.lower()]
        if any((v==needle if exact else needle in v) for v in vals if v):
            if marker and marker.lower() in tv.lower():
                print('fieldread: marker present on the intended node (text length %d; value never logged)' % len(tv)); sys.exit(0)
    sys.exit(1)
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
hits=[]
def walk(n,inwv,chain):
    t=n.get('text','').lower(); cd=n.get('content-desc','').lower(); rid=n.get('resource-id','')
    vals=[t,cd]
    if any((v==needle if exact else needle in v) for v in vals if v) or (rid and rid.lower()==needle):
        b=[int(x) for x in re.findall(r'\d+',n.get('bounds',''))]
        if len(b)==4: hits.append((b,inwv,chain,n.get('class','')))
    wv=inwv+1 if 'webview' in n.get('class','').lower() else inwv
    for ch in n: walk(ch,wv,chain+[n])
walk(root,0,[])
if not hits: sys.exit(1)
pick=None
for b,inwv,chain,cls in hits:
    if pick is None: pick=(b,inwv,chain)
    if FIELD and 'android.widget.EditText' in cls: pick=(b,inwv,chain); break
b,inwv,chain=pick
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
